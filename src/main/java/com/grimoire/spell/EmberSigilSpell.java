package com.grimoire.spell;

import com.grimoire.GrimoireMod;
import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterRank;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Basic Spell: Ember Sigil (烬印) — Ground fire-magic DoT circle (v0.4.1).
 *
 * - Attribute: FIRE | Type: CHANTED (1.0s = 20t)
 * - Default: places a 3.2m rune sigil up to 14m ahead lasting 4.0s (80t), dealing 2.0 dmg/s, 8.0s CD.
 * - Strictly non-destructive: NEVER ignites blocks, NEVER spreads flames, NEVER damages structures.
 * - Persists independently so multiple spells/zones can coexist!
 * - Unlocks on first clear of Amber Ruins (黄沙古城).
 */
public final class EmberSigilSpell implements Spell {
    public static final ResourceLocation ID = GrimoireMod.id("ember_sigil");

    private static final SpellIncantation INCANTATION = new SpellIncantation(
            new String[]{"余烬为种，", "烈焰苏醒。"},
            new String[]{"残り火を種とし、", "烈焔よ目覚めよ。"},
            new String[]{"Ember as seed,", "let flame awaken."}
    );

    private static final SpellDefinition DEFINITION = new SpellDefinition(
            ID,
            "spell.grimoire.ember_sigil",
            "spell.grimoire.ember_sigil.desc",
            "spell.grimoire.unlock.amber_ruins",
            MagicAttribute.FIRE,
            CastType.CHANTED,
            InstantBehavior.BLOCK_DURING_CHANT,
            ServerConfig::emberSigilChantTicks,
            () -> 120,
            ServerConfig::emberSigilCooldownTicks,
            ServerConfig::emberSigilDamagePerSec,
            ServerConfig::emberSigilRange,
            false,
            false,
            0.30,
            ResourceCost.ZERO,
            HunterRank.E,
            0xFF7B47,
            INCANTATION
    );

    @Override
    public SpellDefinition getDefinition() {
        return DEFINITION;
    }

    @Override
    public void executeServer(
            ServerPlayer caster,
            int castId,
            float lockedYaw,
            float lockedPitch,
            SeveranceAngle angle,
            int clientViewDistanceChunks
    ) {
        ServerLevel level = caster.serverLevel();
        Vec3 eye = caster.getEyePosition();
        Vec3 dir = SpellOcclusionHelper.lookVector(lockedYaw, lockedPitch);
        int lv = SpellMasteryRules.getLevel(caster, ID);
        double maxRange = ServerConfig.emberSigilRange();
        float radius = (float) ServerConfig.emberSigilRadius();
        float dmgPerSec = SpellMasteryRules.resolveScaledDamage(ID, ServerConfig.emberSigilDamagePerSec(), lv)
                * ActiveSpellEffectManager.getMagicDamageMultiplier(caster, MagicAttribute.FIRE);
        int durationTicks = SpellMasteryRules.resolveScaledDurationTicks(ID, ServerConfig.emberSigilDurationTicks(), lv);

        // Raycast to find target surface; if aimed into open air, drop cleanly onto floor below ray midpoint
        Vec3 end = eye.add(dir.scale(maxRange));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 sigilPos;
        if (hit.getType() == HitResult.Type.BLOCK) {
            sigilPos = hit.getLocation();
            // Step slightly off vertical wall onto ground if aiming at wall side
            if (hit.getDirection().getAxis().isHorizontal()) {
                sigilPos = sigilPos.add(hit.getDirection().getStepX() * 0.6, 0.0, hit.getDirection().getStepZ() * 0.6);
                sigilPos = snapDownToGround(level, sigilPos, 5);
            }
        } else {
            sigilPos = snapDownToGround(level, eye.add(dir.scale(Math.min(8.0, maxRange))), 6);
        }

        ActiveSpellEffectManager.spawnEmberSigil(level, caster, sigilPos, radius, dmgPerSec, durationTicks);

        NetworkHandler.sendToNearby(
                level, sigilPos.x, sigilPos.y, sigilPos.z, 56.0,
                new CastingPackets.S2CSpellEffectPacket(
                        CastingPackets.S2CSpellEffectPacket.TYPE_EMBER_SIGIL,
                        castId,
                        sigilPos.x, sigilPos.y + 0.06, sigilPos.z,
                        lockedYaw, lockedPitch,
                        durationTicks,
                        radius,
                        sigilPos.x, sigilPos.y + 0.06, sigilPos.z
                )
        );
        level.playSound(null, sigilPos.x, sigilPos.y + 0.5, sigilPos.z,
                ModSounds.EMBER_SIGIL.get(), SoundSource.PLAYERS, 0.95F, 1.0F);
    }

    private static Vec3 snapDownToGround(ServerLevel level, Vec3 pos, int maxDrop) {
        BlockPos p = BlockPos.containing(pos.x, pos.y, pos.z);
        for (int dy = 0; dy <= maxDrop; dy++) {
            BlockPos below = p.below(dy);
            if (level.isLoaded(below) && !level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                return new Vec3(pos.x, below.getY() + 1.0, pos.z);
            }
        }
        return pos;
    }
}
