package com.grimoire.world;

import com.grimoire.GrimoireMod;
import com.grimoire.config.ServerConfig;
import com.grimoire.registry.ModDamageTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.Tags;
import net.minecraftforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Authoritative server-side spatial execution and damage handler for World Severance (v0.3.0).
 *
 * Uses the exact same 3D SeveranceGeometry OBB-vs-AABB model as terrain severing and 3D visuals.
 *
 * Execution rules:
 * - Kills eligible entities intersecting the cutting plane in a single strike, bypassing armor,
 *   armor toughness, Protection enchantments, Resistance effects, Absorption hearts, shields,
 *   and hurt invulnerability frames.
 * - Preserves vanilla death animations, LivingDeathEvent, loot drops, XP orbs, and death messages
 *   (never deletes entities via discard()).
 * - Strictly exempts Creative players, Spectator players, and the caster themselves.
 * - Respects multiplayer player-damage config, PvP rules, scoreboard friendly fire, and Forge events.
 * - Deduplicates multi-part entities (e.g., Ender Dragon parts) by root UUID so damage settles once.
 * - Gracefully handles modded entities with damage caps or special invulnerability and logs anomalies.
 */
public final class EntityDamageHandler {
    private static final float MAX_SAFE_EXECUTION_DAMAGE = 1.0e9F;

    private EntityDamageHandler() {}

    /**
     * Scans and executes/damages entities intersecting the active cutting plane up to maxWaveForward.
     * Uses alreadyHitIds (keyed by root LivingEntity UUID) to guarantee at-most-once settlement per cast.
     *
     * @return number of unique entities newly affected in this sweep
     */
    public static int damageEntitiesUpToForward(
            ServerLevel level,
            @Nullable ServerPlayer caster,
            UUID casterId,
            SeveranceGeometry geometry,
            double maxWaveForward,
            Set<UUID> alreadyHitIds
    ) {
        boolean executionMode = ServerConfig.executionMode();
        float configuredDamage = ServerConfig.damage();
        if (!executionMode && configuredDamage <= 0.0F) {
            return 0;
        }

        AABB broadBox = geometry.getBroadPhaseAABB();
        List<Entity> candidates = level.getEntities((Entity) null, broadBox, e -> e.isAlive() && !e.isSpectator());
        if (candidates.isEmpty()) {
            return 0;
        }

        DamageSource source = executionMode
                ? ModDamageTypes.createExecutionSource(level, caster)
                : ModDamageTypes.createSeveranceSource(level, caster, ServerConfig.armorBypass());

        int hitCount = 0;

        for (Entity candidate : candidates) {
            Entity root = resolveRootTarget(candidate);
            if (!(root instanceof LivingEntity living) || isEffectivelyDead(living)) {
                continue;
            }

            UUID targetId = living.getUUID();
            // Strictly never harm the caster and never settle the same root entity twice in one cast
            if (targetId.equals(casterId) || alreadyHitIds.contains(targetId)) {
                continue;
            }

            if (!isTargetEligible(living, caster)) {
                continue;
            }

            // Test actual entity (or multi-part hitbox) bounding box against exact cutting OBB
            AABB box = candidate.getBoundingBox();
            if (!geometry.intersectsAABB(box)) {
                continue;
            }

            // Ensure the advancing severance wavefront has reached this entity
            double entityForward = geometry.projectForward(
                    (box.minX + box.maxX) * 0.5,
                    (box.minY + box.maxY) * 0.5,
                    (box.minZ + box.maxZ) * 0.5
            );
            double entityHalfExtent = Math.max(box.getXsize(), Math.max(box.getYsize(), box.getZsize())) * 0.5;
            if (entityForward - entityHalfExtent > maxWaveForward) {
                continue;
            }

            // Mark root UUID before applying damage so multi-part hitboxes or re-entrant events cannot double-hit
            alreadyHitIds.add(targetId);

            if (executionMode) {
                if (executeTarget(living, candidate, source)) {
                    hitCount++;
                }
            } else {
                if (applyNumericDamage(living, candidate, source, configuredDamage)) {
                    hitCount++;
                }
            }
        }

        return hitCount;
    }

    /**
     * Executes an eligible target through legal Minecraft/Forge damage and death pipelines
     * while bypassing armor, protection, resistance, absorption, shields, and hurt i-frames.
     */
    private static boolean executeTarget(LivingEntity living, Entity hitBoxEntity, DamageSource executionSource) {
        // Compute dynamic lethal damage scaled above any high-HP modded entity's health + absorption pool
        float prevAbsorption = Math.max(0.0F, living.getAbsorptionAmount());
        float healthPool = Math.max(living.getMaxHealth(), living.getHealth()) + prevAbsorption;
        float lethalDamage = Math.min(MAX_SAFE_EXECUTION_DAMAGE, Math.max(ServerConfig.damage(), healthPool * 4.0F + 4096.0F));
        if (!Float.isFinite(lethalDamage) || lethalDamage <= 0.0F) {
            lethalDamage = 100000.0F;
        }

        // Clear hurt invulnerability cooldown and absorption hearts prior to execution strike
        int prevInvulnTime = living.invulnerableTime;
        living.invulnerableTime = 0;
        living.hurtTime = 0;
        if (prevAbsorption > 0.0F) {
            living.setAbsorptionAmount(0.0F);
        }

        boolean hurtAccepted;
        try {
            if (living instanceof EnderDragon dragon) {
                hurtAccepted = hurtEnderDragon(dragon, hitBoxEntity, executionSource, lethalDamage);
            } else if (hitBoxEntity instanceof PartEntity<?> partEntity) {
                hurtAccepted = partEntity.hurt(executionSource, lethalDamage);
            } else {
                hurtAccepted = living.hurt(executionSource, lethalDamage);
            }
        } catch (Throwable ex) {
            GrimoireMod.LOGGER.warn("Exception while executing target {} ({}): {}",
                    living.getName().getString(), living.getType().getDescriptionId(), ex.toString());
            return false;
        }

        // Already killed cleanly via standard hurt() -> death animation, LivingDeathEvent, loot, and XP all intact!
        // (Includes EnderDragon transitioning into vanilla EnderDragonPhase.DYING with health=1.0F.)
        if (isEffectivelyDead(living)) {
            return true;
        }

        // If target is a Player and hurt() returned false (e.g., cancelled by a claim/PvP plugin), respect protection
        if (living instanceof Player) {
            if (!hurtAccepted) {
                living.invulnerableTime = prevInvulnTime;
                if (prevAbsorption > 0.0F) {
                    living.setAbsorptionAmount(prevAbsorption);
                }
                return false;
            }
            // If hurt() was accepted on a survival/adventure player but survived due to a modded damage cap, complete legally
            return completeLegalExecution(living, executionSource, lethalDamage, "damage-capped player");
        }

        // For non-player entities (e.g. modded bosses with hard per-hit damage caps or custom invulnerability shields):
        // Check ForgeHooks.onLivingAttack if initial hurt returned false to still respect external protection hooks.
        if (!hurtAccepted) {
            if (!ForgeHooks.onLivingAttack(living, executionSource, lethalDamage)) {
                living.invulnerableTime = prevInvulnTime;
                if (prevAbsorption > 0.0F) {
                    living.setAbsorptionAmount(prevAbsorption);
                }
                return false;
            }
        }

        return completeLegalExecution(living, executionSource, lethalDamage,
                hurtAccepted ? "per-hit damage cap or custom mitigation" : "custom invulnerability mechanic");
    }

    private static boolean hurtEnderDragon(EnderDragon dragon, Entity hitBoxEntity, DamageSource source, float lethalDamage) {
        // Route through EnderDragon.hurt(EnderDragonPart, DamageSource, float) so vanilla dragon death
        // sequence (beam disintegration, exit portal, dragon egg, 12000 XP) executes normally.
        EnderDragonPart targetPart = (hitBoxEntity instanceof EnderDragonPart part) ? part : dragon.head;
        if (targetPart == null) {
            EnderDragonPart[] sub = dragon.getSubEntities();
            if (sub != null && sub.length > 0) {
                targetPart = sub[0];
            }
        }
        boolean accepted = targetPart != null
                ? dragon.hurt(targetPart, source, lethalDamage)
                : dragon.hurt(source, lethalDamage);

        // If dragon was in a phase that damped damage below max health (e.g. non-head wing/tail hit),
        // re-invoke through head part unless it already transitioned into vanilla DYING phase.
        if (!isEffectivelyDead(dragon) && targetPart != null) {
            dragon.invulnerableTime = 0;
            accepted |= dragon.hurt(dragon.head != null ? dragon.head : targetPart, source, lethalDamage * 4.0F);
        }
        return accepted;
    }

    /**
     * Checks whether an entity has already been killed or (for EnderDragon) transitioned into
     * its vanilla DYING phase (where Minecraft resets health to 1.0F while playing the disintegration sequence).
     */
    public static boolean isEffectivelyDead(LivingEntity living) {
        if (!living.isAlive() || living.isDeadOrDying()) {
            return true;
        }
        if (living instanceof EnderDragon dragon) {
            var currentPhase = dragon.getPhaseManager().getCurrentPhase();
            return currentPhase != null && currentPhase.getPhase() == EnderDragonPhase.DYING;
        }
        return false;
    }

    /**
     * Completes legal entity death when a modded entity intercepts or caps damage inside hurt()/actuallyHurt().
     * Never calls discard(); always invokes Minecraft's combat tracker + setHealth(0) + die(source) so
     * LivingDeathEvent, death animations, loot tables, and XP drops execute normally.
     */
    private static boolean completeLegalExecution(
            LivingEntity living,
            DamageSource executionSource,
            float lethalDamage,
            String reason
    ) {
        try {
            living.invulnerableTime = 0;
            living.setAbsorptionAmount(0.0F);
            float remaining = Math.max(1.0F, living.getHealth());
            living.getCombatTracker().recordDamage(executionSource, remaining);
            living.setHealth(0.0F);
            living.die(executionSource);

            if (isEffectivelyDead(living)) {
                GrimoireMod.LOGGER.info(
                        "World Severance legally executed resilient target {} ({}) after overcoming {}.",
                        living.getName().getString(), living.getType().getDescriptionId(), reason
                );
                return true;
            }

            // Modded entity explicitly overrides setHealth/die to refuse death; log cleanly and do not discard()
            GrimoireMod.LOGGER.warn(
                    "World Severance compatibility notice: modded entity {} ({}) resisted legal execution (remaining HP={}, reason={}).",
                    living.getName().getString(), living.getType().getDescriptionId(), living.getHealth(), reason
            );
            return false;
        } catch (Throwable ex) {
            GrimoireMod.LOGGER.warn(
                    "World Severance encountered exception completing execution for {} ({}): {}",
                    living.getName().getString(), living.getType().getDescriptionId(), ex.toString()
            );
            return false;
        }
    }

    private static boolean applyNumericDamage(LivingEntity living, Entity hitBoxEntity, DamageSource source, float amount) {
        if (living instanceof EnderDragon dragon) {
            return hurtEnderDragon(dragon, hitBoxEntity, source, amount);
        }
        if (hitBoxEntity instanceof PartEntity<?> partEntity) {
            return partEntity.hurt(source, amount);
        }
        return living.hurt(source, amount);
    }

    private static Entity resolveRootTarget(Entity entity) {
        if (entity instanceof PartEntity<?> part) {
            Entity parent = part.getParent();
            if (parent != null) {
                return parent;
            }
        }
        return entity;
    }

    public static boolean isTargetEligible(LivingEntity living, @Nullable ServerPlayer caster) {
        if (living instanceof Player player) {
            // Creative and Spectator players are unconditionally immune
            if (player.isCreative() || player.isSpectator()) {
                return false;
            }
            if (!ServerConfig.affectPlayers()) {
                return false;
            }
            // Respect server pvp=false and scoreboard team friendly-fire permissions
            if (caster != null && !caster.canHarmPlayer(player)) {
                return false;
            }
            return true;
        }

        boolean isBoss = living instanceof WitherBoss
                || living instanceof EnderDragon
                || living.getType().is(Tags.EntityTypes.BOSSES)
                || !living.canChangeDimensions();
        if (isBoss) {
            return ServerConfig.affectBosses();
        }

        if (living instanceof Enemy) {
            return ServerConfig.affectHostileMobs();
        }

        if (living instanceof Animal
                || living instanceof WaterAnimal
                || living instanceof AmbientCreature
                || living instanceof AbstractVillager) {
            return ServerConfig.affectAnimals();
        }

        return ServerConfig.affectAnimals();
    }
}
