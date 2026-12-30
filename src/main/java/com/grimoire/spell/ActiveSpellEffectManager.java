package com.grimoire.spell;

import com.grimoire.GrimoireMod;
import com.grimoire.api.MagicAttribute;
import com.grimoire.equipment.MagicEquipSlot;
import com.grimoire.equipment.MagicEquipmentData;
import com.grimoire.equipment.MagicEquipmentItem;
import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.registry.ModDamageTypes;
import com.grimoire.world.EntityDamageHandler;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Independent server-side lifecycle manager for persistent active spell & equipment effects (v0.5.0):
 * 1. Temporary Shield (Stone Aegis / Crystal Bastion / Stoneheart Armor / Ward Potion — non-stacking!)
 * 2. Phase Shift Immunity (Rift Cloak 2.5s / Voidphase Cloak 3.0s — preserves /kill & void!)
 * 3. Magic Amplification Buff (Amplification Potion +15% for 60s)
 * 4. Ember Sigil ground DoT zones & Gravity Anchor implosion fields
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ActiveSpellEffectManager {
    private static final int MAX_ACTIVE_SIGILS = 32;
    private static final UUID SHIELD_KB_RES_UUID = UUID.fromString("c91a0001-3b7e-4e11-a210-500000000001");

    private static final Map<UUID, ShieldState> ACTIVE_SHIELDS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> PHASE_SHIFT_ENDS = new ConcurrentHashMap<>();
    private static final Map<UUID, BuffState> AMPLIFICATION_BUFFS = new ConcurrentHashMap<>();
    private static final List<EmberSigilZone> ACTIVE_SIGILS = new ArrayList<>();
    private static final List<GravityAnchorZone> ACTIVE_ANCHORS = new ArrayList<>();

    private ActiveSpellEffectManager() {}

    /** Activates or refreshes a non-stacking temporary shield (keeps the stronger value, never sums!). */
    public static void activateShield(ServerPlayer player, float maxShieldHp, int durationTicks) {
        if (player == null || maxShieldHp <= 0.0F || durationTicks <= 0) return;
        long now = player.serverLevel().getGameTime();
        long expireTick = now + durationTicks;
        ShieldState prev = ACTIVE_SHIELDS.get(player.getUUID());
        float effectiveHp = (prev != null && now < prev.expireGameTick)
                ? Math.max(prev.remainingHp, maxShieldHp)
                : maxShieldHp;
        float effectiveMax = (prev != null && now < prev.expireGameTick)
                ? Math.max(prev.maxHp, maxShieldHp)
                : maxShieldHp;
        long effectiveExp = (prev != null && now < prev.expireGameTick)
                ? Math.max(prev.expireGameTick, expireTick)
                : expireTick;
        ACTIVE_SHIELDS.put(player.getUUID(), new ShieldState(effectiveHp, effectiveMax, effectiveExp));
        updateShieldKnockbackBonus(player, true);
        HunterDataManager.sync(player);
    }

    /** Backwards-compatible alias for Stone Aegis. */
    public static void activateStoneAegis(ServerPlayer player, float maxShieldHp, int durationTicks) {
        activateShield(player, maxShieldHp, durationTicks);
    }

    public static float getActiveShieldHp(UUID playerId) {
        ShieldState state = ACTIVE_SHIELDS.get(playerId);
        return state != null ? state.remainingHp : 0.0F;
    }

    public static void activatePhaseShift(ServerPlayer player, int durationTicks) {
        if (player == null || durationTicks <= 0) return;
        long expire = player.serverLevel().getGameTime() + durationTicks;
        PHASE_SHIFT_ENDS.put(player.getUUID(), expire);
        HunterDataManager.sync(player);
        com.grimoire.equipment.MagicEquipmentManager.broadcastEquipmentVisuals(player);
    }

    public static boolean isPhaseShifted(ServerPlayer player) {
        if (player == null) return false;
        Long end = PHASE_SHIFT_ENDS.get(player.getUUID());
        return end != null && player.serverLevel().getGameTime() < end;
    }

    public static void activateAmplification(ServerPlayer player, float bonusFraction, int durationTicks) {
        if (player == null || bonusFraction <= 0.0F || durationTicks <= 0) return;
        long expire = player.serverLevel().getGameTime() + durationTicks;
        AMPLIFICATION_BUFFS.put(player.getUUID(), new BuffState(bonusFraction, expire));
        HunterDataManager.sync(player);
    }

    /** Computes combined magic damage multiplier from Amplification Potion + equipped Magic Gear (e.g., Ember Crown). */
    public static float getMagicDamageMultiplier(ServerPlayer caster, MagicAttribute spellAttr) {
        if (caster == null) return 1.0F;
        float bonus = 0.0F;

        BuffState amp = AMPLIFICATION_BUFFS.get(caster.getUUID());
        if (amp != null && caster.serverLevel().getGameTime() < amp.expireGameTick) {
            bonus += amp.bonusFraction;
        }

        MagicEquipmentData eq = HunterDataManager.getProfile(caster).getEquipment();
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            ItemStack st = eq.getStack(i);
            if (st.getItem() instanceof MagicEquipmentItem gear && gear.getSlot().getIndex() == i) {
                bonus += gear.getSpec().bonusMagicDamagePct();
                if (spellAttr == MagicAttribute.FIRE) {
                    bonus += gear.getSpec().bonusFireDamagePct();
                }
            }
        }
        return 1.0F + bonus;
    }

    public static void populateShieldState(ServerPlayer player, HunterProfile profile) {
        if (player == null || profile == null) return;
        long now = player.serverLevel().getGameTime();
        ShieldState st = ACTIVE_SHIELDS.get(player.getUUID());
        if (st != null && st.remainingHp > 0.01F && now < st.expireGameTick) {
            profile.setActiveShield(st.remainingHp, st.maxHp);
        } else {
            profile.setActiveShield(0.0F, 0.0F);
        }
        Long phaseEnd = PHASE_SHIFT_ENDS.get(player.getUUID());
        int phaseRem = (phaseEnd != null && phaseEnd > now) ? (int) (phaseEnd - now) : 0;
        BuffState amp = AMPLIFICATION_BUFFS.get(player.getUUID());
        int ampRem = (amp != null && amp.expireGameTick > now) ? (int) (amp.expireGameTick - now) : 0;
        profile.setRuntimeBuffTicks(phaseRem, ampRem);
    }

    public static void spawnEmberSigil(
            ServerLevel level, ServerPlayer caster, Vec3 center,
            float radius, float damagePerPulse, int durationTicks
    ) {
        if (level == null || caster == null) return;
        synchronized (ACTIVE_SIGILS) {
            if (ACTIVE_SIGILS.size() >= MAX_ACTIVE_SIGILS) ACTIVE_SIGILS.remove(0);
            ACTIVE_SIGILS.add(new EmberSigilZone(
                    level.dimension(), caster.getUUID(), center, radius, damagePerPulse, Math.max(20, durationTicks)
            ));
        }
    }

    public static void spawnGravityAnchor(
            ServerLevel level, ServerPlayer caster, Vec3 center,
            float radius, float finalDamage, int durationTicks
    ) {
        if (level == null || caster == null) return;
        synchronized (ACTIVE_ANCHORS) {
            if (ACTIVE_ANCHORS.size() >= 16) ACTIVE_ANCHORS.remove(0);
            ACTIVE_ANCHORS.add(new GravityAnchorZone(
                    level.dimension(), caster.getUUID(), center, radius, finalDamage, Math.max(20, durationTicks)
            ));
        }
    }

    public static int getActiveSigilCount() {
        synchronized (ACTIVE_SIGILS) {
            return ACTIVE_SIGILS.size();
        }
    }

    private static void updateShieldKnockbackBonus(ServerPlayer player, boolean active) {
        AttributeInstance kb = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kb == null) return;
        kb.removeModifier(SHIELD_KB_RES_UUID);
        if (!active) return;

        float totalKb = 0.0F;
        MagicEquipmentData eq = HunterDataManager.getProfile(player).getEquipment();
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            ItemStack st = eq.getStack(i);
            if (st.getItem() instanceof MagicEquipmentItem gear && gear.getSlot().getIndex() == i) {
                totalKb += gear.getSpec().shieldKnockbackRes();
            }
        }
        if (totalKb > 0.01F) {
            kb.addTransientModifier(new AttributeModifier(
                    SHIELD_KB_RES_UUID, "grimoire_shield_kb_res",
                    Math.min(0.95, totalKb), AttributeModifier.Operation.ADDITION
            ));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        DamageSource source = event.getSource();
        // Always preserve /kill, outOfWorld/void, and execution damage!
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }

        // 1. Active Phase Shift (Rift Cloak / Voidphase Cloak): full immunity to normal combat & environmental hits!
        if (isPhaseShifted(player)) {
            event.setAmount(0.0F);
            event.setCanceled(true);
            return;
        }

        // 2. Active Temporary Shield (Stone Aegis / Crystal Bastion / Stoneheart Armor / Ward Potion)
        ShieldState shield = ACTIVE_SHIELDS.get(player.getUUID());
        if (shield == null || shield.remainingHp <= 0.0F) return;

        long now = player.serverLevel().getGameTime();
        if (now >= shield.expireGameTick) {
            ACTIVE_SHIELDS.remove(player.getUUID());
            updateShieldKnockbackBonus(player, false);
            HunterDataManager.sync(player);
            return;
        }

        float incoming = event.getAmount();
        if (incoming <= 0.0F) return;

        float absorbed = Math.min(shield.remainingHp, incoming);
        shield.remainingHp -= absorbed;
        float leftover = incoming - absorbed;

        player.serverLevel().playSound(
                null,
                player.getX(), player.getY() + 1.0, player.getZ(),
                SoundEvents.DEEPSLATE_HIT,
                SoundSource.PLAYERS,
                0.85F,
                shield.remainingHp <= 0.01F ? 0.72F : 1.18F
        );

        if (shield.remainingHp <= 0.01F) {
            ACTIVE_SHIELDS.remove(player.getUUID());
            updateShieldKnockbackBonus(player, false);
        }
        HunterDataManager.sync(player);

        if (leftover <= 0.001F) {
            event.setAmount(0.0F);
            event.setCanceled(true);
        } else {
            event.setAmount(leftover);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        if (server == null) return;

        // 1. Expire shields
        if (!ACTIVE_SHIELDS.isEmpty()) {
            Iterator<Map.Entry<UUID, ShieldState>> it = ACTIVE_SHIELDS.entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                ServerPlayer player = findPlayer(server, e.getKey());
                if (player == null || !player.isAlive()) {
                    it.remove();
                    continue;
                }
                if (player.serverLevel().getGameTime() >= e.getValue().expireGameTick) {
                    it.remove();
                    updateShieldKnockbackBonus(player, false);
                    HunterDataManager.sync(player);
                }
            }
        }

        // 2. Expire Phase Shift
        if (!PHASE_SHIFT_ENDS.isEmpty()) {
            Iterator<Map.Entry<UUID, Long>> it = PHASE_SHIFT_ENDS.entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                ServerPlayer player = findPlayer(server, e.getKey());
                if (player == null || !player.isAlive() || player.serverLevel().getGameTime() >= e.getValue()) {
                    it.remove();
                    if (player != null && player.isAlive()) {
                        HunterDataManager.sync(player);
                        com.grimoire.equipment.MagicEquipmentManager.broadcastEquipmentVisuals(player);
                    }
                }
            }
        }

        // 3. Expire Amplification
        if (!AMPLIFICATION_BUFFS.isEmpty()) {
            Iterator<Map.Entry<UUID, BuffState>> it = AMPLIFICATION_BUFFS.entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                ServerPlayer player = findPlayer(server, e.getKey());
                if (player == null || !player.isAlive() || player.serverLevel().getGameTime() >= e.getValue().expireGameTick) {
                    it.remove();
                    if (player != null && player.isAlive()) HunterDataManager.sync(player);
                }
            }
        }

        // 4. Tick Ember Sigil zones
        synchronized (ACTIVE_SIGILS) {
            Iterator<EmberSigilZone> it = ACTIVE_SIGILS.iterator();
            while (it.hasNext()) {
                EmberSigilZone zone = it.next();
                ServerLevel level = server.getLevel(zone.dimension);
                if (level == null || zone.ticksRemaining <= 0) {
                    it.remove();
                    continue;
                }
                if (zone.ticksElapsed % 20 == 0) {
                    pulseEmberSigil(level, server, zone);
                }
                zone.ticksElapsed++;
                zone.ticksRemaining--;
                if (zone.ticksRemaining <= 0) it.remove();
            }
        }

        // 5. Tick Gravity Anchor implosion zones (Stage D D-rank spell!)
        synchronized (ACTIVE_ANCHORS) {
            Iterator<GravityAnchorZone> it = ACTIVE_ANCHORS.iterator();
            while (it.hasNext()) {
                GravityAnchorZone zone = it.next();
                ServerLevel level = server.getLevel(zone.dimension);
                if (level == null || zone.ticksRemaining <= 0) {
                    it.remove();
                    continue;
                }
                tickGravityAnchor(level, server, zone, zone.ticksRemaining == 1);
                zone.ticksRemaining--;
                if (zone.ticksRemaining <= 0) it.remove();
            }
        }
    }

    private static void pulseEmberSigil(ServerLevel level, MinecraftServer server, EmberSigilZone zone) {
        ServerPlayer caster = findPlayer(server, zone.casterId);
        DamageSource source = ModDamageTypes.createEmberSigilSource(level, caster);
        AABB box = new AABB(
                zone.center.x - zone.radius, zone.center.y - 1.2, zone.center.z - zone.radius,
                zone.center.x + zone.radius, zone.center.y + 2.8, zone.center.z + zone.radius
        );
        double rSq = zone.radius * zone.radius;
        for (Entity e : level.getEntities((Entity) null, box, ent -> ent.isAlive() && !ent.isSpectator())) {
            if (!(e instanceof LivingEntity living)) continue;
            if (living.getUUID().equals(zone.casterId)) continue;
            if (!EntityDamageHandler.isTargetEligible(living, caster)) continue;
            double dx = living.getX() - zone.center.x;
            double dz = living.getZ() - zone.center.z;
            if (dx * dx + dz * dz <= rSq) {
                living.hurt(source, zone.damagePerPulse);
            }
        }
    }

    private static void tickGravityAnchor(ServerLevel level, MinecraftServer server, GravityAnchorZone zone, boolean implodeNow) {
        ServerPlayer caster = findPlayer(server, zone.casterId);
        AABB box = new AABB(
                zone.center.x - zone.radius, zone.center.y - 2.0, zone.center.z - zone.radius,
                zone.center.x + zone.radius, zone.center.y + 3.5, zone.center.z + zone.radius
        );
        double rSq = zone.radius * zone.radius;
        DamageSource implosionSrc = implodeNow ? ModDamageTypes.createRiftSlashSource(level, caster) : null;

        for (Entity e : level.getEntities((Entity) null, box, ent -> ent.isAlive() && !ent.isSpectator())) {
            if (!(e instanceof LivingEntity living)) continue;
            if (living.getUUID().equals(zone.casterId)) continue;
            if (!EntityDamageHandler.isTargetEligible(living, caster)) continue;
            Vec3 toCenter = zone.center.subtract(living.position());
            double hDistSq = toCenter.x * toCenter.x + toCenter.z * toCenter.z;
            if (hDistSq > rSq) continue;

            if (implodeNow && implosionSrc != null) {
                living.hurt(implosionSrc, zone.finalDamage);
            } else {
                // Smooth centripetal pull + brief slowness
                Vec3 horiz = new Vec3(toCenter.x, 0.0, toCenter.z);
                if (horiz.lengthSqr() > 0.16) {
                    Vec3 pull = horiz.normalize().scale(0.11);
                    living.setDeltaMovement(living.getDeltaMovement().scale(0.72).add(pull.x, -0.05, pull.z));
                    living.hurtMarked = true;
                }
                if (zone.ticksRemaining % 10 == 0) {
                    living.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 25, 1, false, false));
                }
            }
        }
        if (implodeNow) {
            level.playSound(null, zone.center.x, zone.center.y + 0.5, zone.center.z,
                    SoundEvents.RESPAWN_ANCHOR_DEPLETE.get(), SoundSource.PLAYERS, 1.0F, 0.65F);
        }
    }

    private static ServerPlayer findPlayer(MinecraftServer server, UUID playerId) {
        ServerPlayer listed = server.getPlayerList().getPlayer(playerId);
        if (listed != null) return listed;
        for (ServerLevel lvl : server.getAllLevels()) {
            var p = lvl.getPlayerByUUID(playerId);
            if (p instanceof ServerPlayer sp) return sp;
        }
        return null;
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ACTIVE_SHIELDS.remove(player.getUUID());
            PHASE_SHIFT_ENDS.remove(player.getUUID());
            AMPLIFICATION_BUFFS.remove(player.getUUID());
            updateShieldKnockbackBonus(player, false);
        }
    }

    public static void clearPlayer(UUID playerId) {
        if (playerId == null) return;
        ACTIVE_SHIELDS.remove(playerId);
        PHASE_SHIFT_ENDS.remove(playerId);
        AMPLIFICATION_BUFFS.remove(playerId);
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ACTIVE_SHIELDS.remove(player.getUUID());
            PHASE_SHIFT_ENDS.remove(player.getUUID());
            AMPLIFICATION_BUFFS.remove(player.getUUID());
            updateShieldKnockbackBonus(player, false);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        ACTIVE_SHIELDS.clear();
        PHASE_SHIFT_ENDS.clear();
        AMPLIFICATION_BUFFS.clear();
        synchronized (ACTIVE_SIGILS) { ACTIVE_SIGILS.clear(); }
        synchronized (ACTIVE_ANCHORS) { ACTIVE_ANCHORS.clear(); }
    }

    private static final class ShieldState {
        float remainingHp;
        final float maxHp;
        final long expireGameTick;

        ShieldState(float remainingHp, float maxHp, long expireGameTick) {
            this.remainingHp = remainingHp;
            this.maxHp = maxHp;
            this.expireGameTick = expireGameTick;
        }
    }

    private static final class BuffState {
        final float bonusFraction;
        final long expireGameTick;

        BuffState(float bonusFraction, long expireGameTick) {
            this.bonusFraction = bonusFraction;
            this.expireGameTick = expireGameTick;
        }
    }

    private static final class EmberSigilZone {
        final ResourceKey<Level> dimension;
        final UUID casterId;
        final Vec3 center;
        final float radius;
        final float damagePerPulse;
        int ticksRemaining;
        int ticksElapsed = 0;

        EmberSigilZone(ResourceKey<Level> dimension, UUID casterId, Vec3 center,
                       float radius, float damagePerPulse, int ticksRemaining) {
            this.dimension = dimension;
            this.casterId = casterId;
            this.center = center;
            this.radius = radius;
            this.damagePerPulse = damagePerPulse;
            this.ticksRemaining = ticksRemaining;
        }
    }

    private static final class GravityAnchorZone {
        final ResourceKey<Level> dimension;
        final UUID casterId;
        final Vec3 center;
        final float radius;
        final float finalDamage;
        int ticksRemaining;

        GravityAnchorZone(ResourceKey<Level> dimension, UUID casterId, Vec3 center,
                          float radius, float finalDamage, int ticksRemaining) {
            this.dimension = dimension;
            this.casterId = casterId;
            this.center = center;
            this.radius = radius;
            this.finalDamage = finalDamage;
            this.ticksRemaining = ticksRemaining;
        }
    }
}
