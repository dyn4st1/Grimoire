package com.grimoire.equipment;

import com.grimoire.GrimoireMod;
import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.registry.ModItems;
import com.grimoire.registry.ModSounds;
import com.grimoire.spell.ActiveSpellEffectManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Authoritative server-side passive trigger engine for all Magic Equipment (v0.5.0).
 *
 * - Cooldowns are strictly persisted in HunterProfile.MagicEquipmentData against Overworld gameTime:
 *   unequipping, re-equipping, switching AppearanceMode, or relogging can NEVER reset cooldowns!
 * - Rift Cloak (2.5s / 45s CD) and D-rank Voidphase Cloak (3.0s / 35s CD) share the `"phase_shift"`
 *   cooldown group so swapping cloaks NEVER bypasses cooldown!
 * - Preserves /kill, void, and BYPASSES_INVULNERABILITY system deaths.
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EquipmentPassiveHandler {
    private static final Map<UUID, RegenTask> VITAL_BOOTS_REGEN = new ConcurrentHashMap<>();

    private static final class RegenTask {
        int remainingPulses;
        int tickCounter = 0;
        RegenTask(int pulses) { this.remainingPulses = pulses; }
    }

    private EquipmentPassiveHandler() {}

    /**
     * Triggered when a player casts a mobility spell (Flash Step):
     * Thunderstride Boots (雷行靴) passive「疾驰」grants Speed II for 2.5s (50t)!
     */
    public static void onMobilitySpellCast(ServerPlayer player) {
        if (player == null || !player.isAlive()) return;
        ItemStack feet = HunterDataManager.getProfile(player).getEquipment().getStack(MagicEquipSlot.FEET);
        if (!feet.isEmpty() && feet.is(ModItems.THUNDERSTRIDE_BOOTS.get())) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 50, 1, false, false));
            player.serverLevel().playSound(null, player.getX(), player.getY() + 0.5, player.getZ(),
                    ModSounds.FLASH_STEP.get(), SoundSource.PLAYERS, 0.65F, 1.35F);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLivingAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) return;
        DamageSource source = event.getSource();
        // Preserve /kill, void, and system execution deaths!
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        float amount = event.getAmount();
        if (amount <= 0.01F) return;

        // Already phase-shifted -> cancel attack cleanly with zero knockback or red flash!
        if (ActiveSpellEffectManager.isPhaseShifted(player)) {
            event.setCanceled(true);
            return;
        }

        HunterProfile profile = HunterDataManager.getProfile(player);
        MagicEquipmentData eq = profile.getEquipment();
        long now = MagicEquipmentManager.getOverworldTime(player);

        // 1. Rift Cloak / Voidphase Cloak — Passive「虚化」: nullifies triggering hit + 2.5s/3.0s Phase Shift!
        ItemStack chest = eq.getStack(MagicEquipSlot.CHEST);
        if (!chest.isEmpty() && chest.getItem() instanceof MagicEquipmentItem gear
                && "phase_shift".equals(gear.getSpec().cooldownGroupId())) {
            if (!eq.isPassiveOnCooldown("phase_shift", now)) {
                boolean isVoidphase = gear.getSpec().modelStyle() == MagicEquipmentItem.ModelStyle.CLOAK_D;
                int phaseTicks = isVoidphase ? 60 : 50;   // 3.0s (D-rank) vs 2.5s (E-rank)
                int cdTicks = gear.getSpec().passiveCooldownTicks(); // 700t (35s) vs 900t (45s)

                eq.startPassiveCooldown("phase_shift", now, cdTicks);
                HunterDataManager.saveAndSync(player, profile);
                ActiveSpellEffectManager.activatePhaseShift(player, phaseTicks);

                player.serverLevel().playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.FLASH_STEP.get(), SoundSource.PLAYERS, 0.95F, 0.78F);

                // Triggering attack itself is completely nullified (no damage, no knockback, no red flash)!
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) return;
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        float amount = event.getAmount();
        if (amount <= 0.01F || ActiveSpellEffectManager.isPhaseShifted(player)) {
            return;
        }

        HunterProfile profile = HunterDataManager.getProfile(player);
        MagicEquipmentData eq = profile.getEquipment();
        long now = MagicEquipmentManager.getOverworldTime(player);

        // 2. Stoneheart Armor — Passive「岩化」: taking a heavy hit (>= 4.0) grants 6 HP shield for 5s (30s CD)
        ItemStack chest = eq.getStack(MagicEquipSlot.CHEST);
        if (!chest.isEmpty() && chest.is(ModItems.STONEHEART_ARMOR.get()) && amount >= 4.0F) {
            if (!eq.isPassiveOnCooldown("stoneheart_guard", now)) {
                eq.startPassiveCooldown("stoneheart_guard", now, 600);
                HunterDataManager.saveAndSync(player, profile);
                ActiveSpellEffectManager.activateShield(player, 6.0F, 100);
                player.serverLevel().playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                        ModSounds.STONE_AEGIS.get(), SoundSource.PLAYERS, 0.85F, 1.05F);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (!player.isAlive() || player.isSpectator()) return;

        // 3. Vital Boots — Passive「复苏」: HP < 40% triggers gradual 6 HP regen over 3s (60s CD)
        RegenTask active = VITAL_BOOTS_REGEN.get(player.getUUID());
        if (active != null) {
            if (++active.tickCounter >= 10) {
                active.tickCounter = 0;
                player.heal(1.0F);
                if (--active.remainingPulses <= 0) {
                    VITAL_BOOTS_REGEN.remove(player.getUUID());
                }
            }
        } else if (player.getHealth() < player.getMaxHealth() * 0.40F) {
            HunterProfile profile = HunterDataManager.getProfile(player);
            MagicEquipmentData eq = profile.getEquipment();
            ItemStack feet = eq.getStack(MagicEquipSlot.FEET);
            if (!feet.isEmpty() && feet.is(ModItems.VITAL_BOOTS.get())) {
                long now = MagicEquipmentManager.getOverworldTime(player);
                if (!eq.isPassiveOnCooldown("vital_revive", now)) {
                    eq.startPassiveCooldown("vital_revive", now, 1200);
                    HunterDataManager.saveAndSync(player, profile);
                    VITAL_BOOTS_REGEN.put(player.getUUID(), new RegenTask(6));
                    player.serverLevel().playSound(null, player.getX(), player.getY() + 1.0, player.getZ(),
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.15F);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        VITAL_BOOTS_REGEN.remove(event.getEntity().getUUID());
    }
}
