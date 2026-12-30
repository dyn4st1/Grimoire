package com.grimoire.world;

import com.grimoire.GrimoireMod;
import com.grimoire.config.ServerConfig;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Manages active multi-tick SeveranceTask instances per dimension, strictly isolating tasks
 * to their origin world and cleaning up cleanly on dimension unload or server shutdown.
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SeveranceTaskManager {
    private static final Map<ResourceKey<Level>, List<SeveranceTask>> TASKS_BY_DIMENSION = new ConcurrentHashMap<>();

    // Dedicated small daemon worker pool strictly for pure-math candidate coordinate generation
    private static final ExecutorService MATH_EXECUTOR = Executors.newFixedThreadPool(2, runnable -> {
        Thread t = new Thread(runnable, "Grimoire-Severance-Math");
        t.setDaemon(true);
        return t;
    });

    private SeveranceTaskManager() {}

    /**
     * Enqueues a new progressive World Severance task for the specified ServerLevel.
     * Enforces a hard concurrency cap per level so no infinite task queues can ever accumulate.
     */
    public static boolean enqueue(int castId, ServerLevel level, UUID casterId, SeveranceGeometry geometry) {
        return enqueue(castId, level, casterId, geometry, true);
    }

    public static boolean enqueue(
            int castId,
            ServerLevel level,
            UUID casterId,
            SeveranceGeometry geometry,
            boolean enforceOnlinePlayerPermission
    ) {
        List<SeveranceTask> list = TASKS_BY_DIMENSION.computeIfAbsent(level.dimension(), k -> new ArrayList<>());
        int limit = ServerConfig.maxConcurrentTasksPerLevel();
        if (list.size() >= limit) {
            GrimoireMod.LOGGER.warn(
                    "Rejecting SeveranceTask {} in {}: concurrent task cap ({}) reached.",
                    castId, level.dimension().location(), limit
            );
            return false;
        }
        list.add(new SeveranceTask(castId, level, casterId, geometry, enforceOnlinePlayerPermission));
        return true;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (TASKS_BY_DIMENSION.isEmpty()) return;

        for (Map.Entry<ResourceKey<Level>, List<SeveranceTask>> entry : TASKS_BY_DIMENSION.entrySet()) {
            List<SeveranceTask> tasks = entry.getValue();
            if (tasks.isEmpty()) continue;

            Iterator<SeveranceTask> it = tasks.iterator();
            while (it.hasNext()) {
                SeveranceTask task = it.next();
                try {
                    task.tick();
                } catch (Exception ex) {
                    GrimoireMod.LOGGER.error("Unhandled exception ticking SeveranceTask {}", task.getCastId(), ex);
                    task.abort();
                }
                if (task.isFinished()) {
                    it.remove();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            List<SeveranceTask> removed = TASKS_BY_DIMENSION.remove(serverLevel.dimension());
            if (removed != null) {
                for (SeveranceTask task : removed) {
                    task.abort();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (List<SeveranceTask> tasks : TASKS_BY_DIMENSION.values()) {
            for (SeveranceTask task : tasks) {
                task.abort();
            }
            tasks.clear();
        }
        TASKS_BY_DIMENSION.clear();
    }
}
