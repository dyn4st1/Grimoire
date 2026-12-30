package com.grimoire.casting;

import com.grimoire.GrimoireMod;
import com.grimoire.api.ResourceCost;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.spell.CastType;
import com.grimoire.spell.InstantBehavior;
import com.grimoire.spell.SeveranceAngle;
import com.grimoire.spell.Spell;
import com.grimoire.spell.SpellRegistry;
import com.grimoire.spell.WorldSeveranceSpell;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Authoritative server-side universal casting manager (v0.4.1).
 *
 * Cleanly separates lifecycles:
 * 1. Only ONE long CHANTED session may run per player at a time (locked to its spell & castId).
 * 2. INSTANT spells respect InstantBehavior:
 *    - ALLOW_DURING_CHANT (Stone Aegis / 岩障): executes mid-chant WITHOUT resetting or cancelling the chant!
 *    - INTERRUPT_CHANT (Flash Step / 闪步): cleanly cancels any active chant and executes immediately!
 *    - BLOCK_DURING_CHANT (Wind Gust / 引风): refuses to clobber an active chant.
 * 3. Persistent active spell effects (Stone Aegis barrier, Ember Sigil ground zones) live independently
 *    in ActiveSpellEffectManager so multiple ongoing effects and chants coexist seamlessly.
 * 4. Strictly validates direct hotkey slot bindings (Alt+1..Alt+6), spell unlocks, and per-spell cooldowns.
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CastingManager {
    private static final UUID CHANT_SLOWDOWN_UUID = UUID.fromString("a7d39b4e-8f42-4c9a-9c5b-42d0d4e21a09");
    private static final String CHANT_SLOWDOWN_NAME = "grimoire_chanting_slowdown";
    private static final float MAX_ALLOWED_AIM_DIVERGENCE_DEG = 25.0F;

    private static final AtomicInteger NEXT_CAST_ID = new AtomicInteger(1);
    private static final Map<UUID, CastingSession> ACTIVE_SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<ResourceLocation, Long>> SPELL_COOLDOWN_ENDS = new ConcurrentHashMap<>();
    private static final Map<UUID, SeveranceAngle> PREFERRED_ANGLES = new ConcurrentHashMap<>();

    private CastingManager() {}

    public static SeveranceAngle getPreferredAngle(ServerPlayer player) {
        return PREFERRED_ANGLES.getOrDefault(player.getUUID(), SeveranceAngle.DEFAULT);
    }

    public static void setPreferredAngle(ServerPlayer player, SeveranceAngle angle) {
        if (angle == null) return;
        PREFERRED_ANGLES.put(player.getUUID(), angle);
        CastingSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session != null && !session.isReleased()) {
            session.setAngle(angle);
        }
    }

    public static int getRemainingCooldownTicks(ServerPlayer player, ResourceLocation spellId) {
        if (player == null || spellId == null || player.isCreative()) return 0;
        Map<ResourceLocation, Long> map = SPELL_COOLDOWN_ENDS.get(player.getUUID());
        if (map == null) return 0;
        long end = map.getOrDefault(spellId, 0L);
        long now = player.serverLevel().getGameTime();
        return (int) Math.max(0L, end - now);
    }

    @Nullable
    public static CastingSession getActiveSession(UUID playerId) {
        CastingSession s = ACTIVE_SESSIONS.get(playerId);
        return (s != null && !s.isTerminated()) ? s : null;
    }

    /** Backwards-compatible overload casting the player's currently selected skill slot. */
    public static boolean tryStartCasting(ServerPlayer player, InteractionHand hand, SeveranceAngle requestedAngle) {
        return tryStartCasting(player, hand, -1, HunterDataManager.getSelectedSpellId(player), requestedAngle);
    }

    /** Backwards-compatible 4-arg overload (used by existing tests / direct server calls). */
    public static boolean tryStartCasting(
            ServerPlayer player,
            InteractionHand hand,
            @Nullable ResourceLocation requestedSpellId,
            SeveranceAngle requestedAngle
    ) {
        return tryStartCasting(player, hand, -1, requestedSpellId, requestedAngle);
    }

    /**
     * Authoritatively validates slot binding, unlock status, concurrency policy, and per-spell cooldown.
     *
     * @param slotIndex -1 when cast via G (active selected slot) or direct server API; 0..5 for Alt+1..Alt+6
     */
    public static boolean tryStartCasting(
            ServerPlayer player,
            InteractionHand hand,
            int slotIndex,
            @Nullable ResourceLocation requestedSpellId,
            SeveranceAngle requestedAngle
    ) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        if (!TomeSlot.canCast(player) || player.isUsingItem()) {
            return false;
        }

        HunterProfile profile = HunterDataManager.getProfile(player);
        ResourceLocation spellId;

        if (slotIndex >= 0 && slotIndex < HunterProfile.RADIAL_SLOT_COUNT) {
            // Direct hotkey slot cast (Alt+1..Alt+6): server authoritatively reads the player's saved slot!
            ResourceLocation slotted = profile.getRadialSlot(slotIndex);
            if (slotted == null) {
                player.displayClientMessage(Component.translatable("grimoire.actionbar.slot_empty", slotIndex + 1), true);
                return false;
            }
            if (requestedSpellId != null && !slotted.equals(requestedSpellId) && !player.isCreative()) {
                return false;
            }
            spellId = slotted;
        } else {
            spellId = requestedSpellId != null ? requestedSpellId : profile.getSelectedSpellId();
        }

        if (spellId == null) {
            player.displayClientMessage(Component.translatable("grimoire.actionbar.no_spell_selected"), true);
            return false;
        }

        Spell spell = SpellRegistry.get(spellId).orElse(null);
        if (spell == null) {
            return false;
        }

        // Strict server-side unlock validation (Creative may test every spell; Survival must unlock it first)
        if (!profile.canCastSpell(spell.getId(), player.isCreative())) {
            player.displayClientMessage(
                    Component.translatable("grimoire.actionbar.spell_locked",
                            Component.translatable(spell.getTranslationKey())).withStyle(ChatFormatting.RED),
                    true
            );
            return false;
        }

        if (!validateResourceCost(player, spell.getResourceCost())) {
            return false;
        }

        long now = player.serverLevel().getGameTime();
        int remainingCooldown = getRemainingCooldownTicks(player, spell.getId());
        if (!player.isCreative() && remainingCooldown > 0) {
            double remainingSec = Math.ceil(remainingCooldown / 2.0) / 10.0;
            player.displayClientMessage(
                    Component.translatable("grimoire.actionbar.spell_cooldown",
                            Component.translatable(spell.getTranslationKey()),
                            String.format("%.1f", remainingSec)),
                    true
            );
            NetworkHandler.sendToPlayer(player, new CastingPackets.S2CInstantCastPacket(0, spell.getId(), remainingCooldown));
            return false;
        }

        SeveranceAngle angle = requestedAngle != null ? requestedAngle : getPreferredAngle(player);
        PREFERRED_ANGLES.put(player.getUUID(), angle);

        CastingSession activeChant = getActiveSession(player.getUUID());
        CastType castType = spell.getCastType();

        // ---- 1. INSTANT spell execution respecting concurrency policy ----
        if (castType == CastType.INSTANT) {
            InstantBehavior behavior = spell.getDefinition().instantBehavior();
            if (activeChant != null) {
                if (behavior == InstantBehavior.BLOCK_DURING_CHANT) {
                    return false;
                }
                if (behavior == InstantBehavior.INTERRUPT_CHANT) {
                    // Mobility skills like Flash Step cleanly interrupt the active chant before dashing!
                    cancelCasting(player, true);
                }
                // ALLOW_DURING_CHANT (Stone Aegis) intentionally leaves activeChant completely intact!
            }

            int castId = NEXT_CAST_ID.getAndIncrement();
            int cdTicks = applyCooldown(player, spell, now);
            NetworkHandler.sendToPlayer(player, new CastingPackets.S2CInstantCastPacket(castId, spell.getId(), cdTicks));
            spell.executeServer(player, castId, player.getYRot(), clampPitch(player.getXRot()), angle, 8);
            return true;
        }

        if (castType == CastType.CHANNELLED || castType == CastType.TOGGLE) {
            GrimoireMod.LOGGER.debug("CastType {} invoked for spell {} (reserved hook).", castType, spell.getId());
            return false;
        }

        // ---- 2. CHANTED spell: strictly ONE concurrent chant session per player ----
        if (activeChant != null) {
            return false;
        }

        int castId = NEXT_CAST_ID.getAndIncrement();
        int masteryLv = profile.getMastery().getLevel(spell.getId());
        int chantTicks = com.grimoire.spell.SpellMasteryRules.resolveScaledChantTicks(spell.getId(), spell.getChantDurationTicks(), masteryLv);
        CastingSession session = new CastingSession(
                castId,
                player.getUUID(),
                spell.getId(),
                player.serverLevel().dimension(),
                hand,
                player.getInventory().selected,
                now,
                chantTicks,
                spell.getMaxReadyHoldTicks(),
                angle
        );

        ACTIVE_SESSIONS.put(player.getUUID(), session);
        applySlowdown(player, spell.getDefinition().chantSlowdownMultiplier());
        syncState(player, castId, spell.getId(), session.getState(), angle, 0, chantTicks, 0.0F);
        return true;
    }

    /**
     * Authoritatively validates and executes a locked CHANTED spell on release.
     */
    public static void handleReleaseRequest(
            ServerPlayer player,
            int castId,
            float requestedYaw,
            float requestedPitch,
            SeveranceAngle requestedAngle,
            int clientViewDistanceChunks
    ) {
        if (player == null) return;

        CastingSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session == null || (castId != 0 && session.getCastId() != castId)) {
            removeSlowdown(player);
            return;
        }

        long now = player.serverLevel().getGameTime();
        if (!isPlayerStateValid(player, session)) {
            cancelCasting(player, true);
            return;
        }

        if (!session.isReady(now) || session.isReadyTimedOut(now)) {
            cancelCasting(player, true);
            return;
        }

        Spell spell = SpellRegistry.get(session.getSpellId()).orElse(null);
        if (spell == null || !HunterDataManager.canCastSpell(player, spell.getId())) {
            cancelCasting(player, true);
            return;
        }

        if (!player.isCreative() && getRemainingCooldownTicks(player, spell.getId()) > 0) {
            cancelCasting(player, true);
            return;
        }

        if (!session.tryMarkReleased()) {
            return;
        }
        ACTIVE_SESSIONS.remove(player.getUUID());
        removeSlowdown(player);

        float lockedYaw = validateYaw(player.getYRot(), requestedYaw);
        float lockedPitch = validatePitch(player.getXRot(), requestedPitch);
        SeveranceAngle lockedAngle = requestedAngle != null ? requestedAngle : session.getAngle();

        int cooldownTicks = applyCooldown(player, spell, now);
        GrimoireMod.LOGGER.info("Spell {} cast #{} released by {} (creative={}, cooldown={} ticks)",
                spell.getId(), session.getCastId(), player.getGameProfile().getName(), player.isCreative(), cooldownTicks);

        syncState(player, session.getCastId(), spell.getId(), CastingState.RELEASING, lockedAngle, cooldownTicks,
                session.getRequiredChantTicks(), 1.0F);
        spell.executeServer(player, session.getCastId(), lockedYaw, lockedPitch, lockedAngle, clientViewDistanceChunks);
    }

    public static void cancelCasting(ServerPlayer player, boolean notifyClient) {
        if (player == null) return;
        CastingSession session = ACTIVE_SESSIONS.remove(player.getUUID());
        removeSlowdown(player);
        if (session != null) {
            session.markCancelled();
            if (notifyClient) {
                syncState(player, session.getCastId(), session.getSpellId(), CastingState.CANCELLED,
                        session.getAngle(), 0, session.getRequiredChantTicks(), 0.0F);
            }
        } else if (notifyClient) {
            syncState(player, 0, HunterDataManager.getSelectedSpellId(player), CastingState.IDLE,
                    getPreferredAngle(player), 0, 0, 0.0F);
        }
    }

    public static boolean isPlayerCasting(UUID playerId) {
        CastingSession session = ACTIVE_SESSIONS.get(playerId);
        return session != null && !session.isTerminated();
    }

    private static int applyCooldown(ServerPlayer player, Spell spell, long now) {
        int masteryLv = HunterDataManager.getProfile(player).getMastery().getLevel(spell.getId());
        int scaledCd = com.grimoire.spell.SpellMasteryRules.resolveScaledCooldownTicks(spell.getId(), spell.getCooldownTicks(), masteryLv);
        int cooldownTicks = player.isCreative() ? 0 : scaledCd;
        Map<ResourceLocation, Long> map = SPELL_COOLDOWN_ENDS.computeIfAbsent(player.getUUID(), id -> new ConcurrentHashMap<>());
        if (cooldownTicks > 0) {
            map.put(spell.getId(), now + cooldownTicks);
            if (WorldSeveranceSpell.ID.equals(spell.getId())) {
                player.getCooldowns().addCooldown(com.grimoire.registry.ModItems.ANCIENT_GRIMOIRE.get(), cooldownTicks);
            }
        } else {
            map.remove(spell.getId());
        }
        return cooldownTicks;
    }

    private static boolean validateResourceCost(ServerPlayer player, ResourceCost cost) {
        return player.isCreative() || cost == null || cost.isFree();
    }

    private static boolean isPlayerStateValid(ServerPlayer player, CastingSession session) {
        if (!player.isAlive() || player.isSpectator() || player.hasDisconnected()) {
            return false;
        }
        if (!player.serverLevel().dimension().equals(session.getDimension())) {
            return false;
        }
        return TomeSlot.canCast(player) && !player.isUsingItem();
    }

    private static float validateYaw(float serverYaw, float clientYaw) {
        if (!Float.isFinite(clientYaw)) return serverYaw;
        float diff = Math.abs(wrapDegrees(clientYaw - serverYaw));
        return diff <= MAX_ALLOWED_AIM_DIVERGENCE_DEG ? clientYaw : serverYaw;
    }

    private static float validatePitch(float serverPitch, float clientPitch) {
        if (!Float.isFinite(clientPitch)) return clampPitch(serverPitch);
        float clampedClient = clampPitch(clientPitch);
        float diff = Math.abs(clampedClient - clampPitch(serverPitch));
        return diff <= MAX_ALLOWED_AIM_DIVERGENCE_DEG ? clampedClient : clampPitch(serverPitch);
    }

    private static float clampPitch(float pitch) {
        return Math.max(-90.0F, Math.min(90.0F, pitch));
    }

    private static float wrapDegrees(float deg) {
        float wrapped = deg % 360.0F;
        if (wrapped >= 180.0F) wrapped -= 360.0F;
        if (wrapped < -180.0F) wrapped += 360.0F;
        return wrapped;
    }

    private static void applySlowdown(ServerPlayer player, double spellSlowdownScale) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        speed.removeModifier(CHANT_SLOWDOWN_UUID);
        double reduction = Math.max(0.0, Math.min(0.90, ServerConfig.chantSpeedReduction() * spellSlowdownScale));
        if (reduction > 0.001) {
            speed.addTransientModifier(new AttributeModifier(
                    CHANT_SLOWDOWN_UUID,
                    CHANT_SLOWDOWN_NAME,
                    -reduction,
                    AttributeModifier.Operation.MULTIPLY_TOTAL
            ));
        }
    }

    public static void removeSlowdown(ServerPlayer player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(CHANT_SLOWDOWN_UUID) != null) {
            speed.removeModifier(CHANT_SLOWDOWN_UUID);
        }
    }

    private static void syncState(
            ServerPlayer player,
            int castId,
            @Nullable ResourceLocation spellId,
            CastingState state,
            SeveranceAngle angle,
            int cooldownTicks,
            int chantDurationTicks,
            float chantProgress
    ) {
        ResourceLocation safeSpellId = spellId != null ? spellId : WorldSeveranceSpell.ID;
        NetworkHandler.sendToPlayer(
                player,
                new CastingPackets.S2CCastStateSyncPacket(
                        castId,
                        safeSpellId,
                        (byte) state.ordinal(),
                        angle.getId(),
                        cooldownTicks,
                        chantDurationTicks,
                        chantProgress
                )
        );
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (player.tickCount % 10 == 0) TomeSlot.autoEquip(player);
        if (player.isCreative()) {
            Map<ResourceLocation, Long> map = SPELL_COOLDOWN_ENDS.get(player.getUUID());
            if (map != null && !map.isEmpty()) {
                map.clear();
                player.getCooldowns().removeCooldown(com.grimoire.registry.ModItems.ANCIENT_GRIMOIRE.get());
            }
        }

        CastingSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session == null) return;

        if (!isPlayerStateValid(player, session)) {
            cancelCasting(player, true);
            return;
        }

        long now = player.serverLevel().getGameTime();
        boolean changed = session.updateState(now);

        if (session.isReadyTimedOut(now)) {
            cancelCasting(player, true);
            player.displayClientMessage(Component.translatable("grimoire.actionbar.cancelled"), true);
            return;
        }

        if (changed) {
            syncState(player, session.getCastId(), session.getSpellId(), session.getState(), session.getAngle(),
                    0, session.getRequiredChantTicks(), session.getChantProgress(now));
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancelCasting(player, true);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TomeSlot.sync(player);
            cancelCasting(player, true);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ACTIVE_SESSIONS.remove(player.getUUID());
            removeSlowdown(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TomeSlot.sync(player);
            ACTIVE_SESSIONS.remove(player.getUUID());
            removeSlowdown(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TomeSlot.sync(player);
            ACTIVE_SESSIONS.remove(player.getUUID());
            removeSlowdown(player);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        Iterator<CastingSession> it = ACTIVE_SESSIONS.values().iterator();
        while (it.hasNext()) {
            it.next().markCancelled();
            it.remove();
        }
        SPELL_COOLDOWN_ENDS.clear();
        PREFERRED_ANGLES.clear();
    }
}
