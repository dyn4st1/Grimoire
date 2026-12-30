package com.grimoire.client.render;

import com.grimoire.GrimoireMod;
import com.grimoire.equipment.AppearanceMode;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Decouples player equipment appearance from actual equipment stats (v0.5.0):
 * - VANILLA: shows vanilla armor normally, hides 3D Magic Equipment models.
 * - MAGIC: temporarily suppresses vanilla armor visual slots during player entity rendering so
 *          {@link MagicEquipmentLayer} renders cleanly without clipping, then immediately restores
 *          the exact ItemStack references in {@code RenderPlayerEvent.Post}.
 * - HIDDEN: hides both vanilla armor and magic equipment models (shows pure player skin).
 *
 * Strictly client-visual-only: never alters server items, armor attributes, toughness, or cooldowns.
 * Does not touch first-person hand/tome rendering.
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VanillaArmorAppearanceHandler {
    private static final Map<Integer, ItemStack[]> SAVED_ARMOR = new ConcurrentHashMap<>();

    private VanillaArmorAppearanceHandler() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        MagicEquipmentLayer.ResolvedVisual vis = MagicEquipmentLayer.resolveVisualState(player);
        if (vis.mode() == AppearanceMode.VANILLA) return;

        NonNullList<ItemStack> armor = player.getInventory().armor;
        ItemStack[] snapshot = new ItemStack[armor.size()];
        boolean hadAny = false;
        for (int i = 0; i < armor.size(); i++) {
            snapshot[i] = armor.get(i);
            if (!snapshot[i].isEmpty()) {
                hadAny = true;
                armor.set(i, ItemStack.EMPTY);
            }
        }
        if (hadAny) {
            SAVED_ARMOR.put(player.getId(), snapshot);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderPlayerPost(RenderPlayerEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        ItemStack[] snapshot = SAVED_ARMOR.remove(player.getId());
        if (snapshot == null) return;

        NonNullList<ItemStack> armor = player.getInventory().armor;
        int limit = Math.min(snapshot.length, armor.size());
        for (int i = 0; i < limit; i++) {
            armor.set(i, snapshot[i]);
        }
    }
}
