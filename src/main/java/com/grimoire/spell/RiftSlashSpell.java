package com.grimoire.spell;

import com.grimoire.GrimoireMod;
import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterRank;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.quest.QuestId;
import com.grimoire.registry.ModBlockTags;
import com.grimoire.registry.ModDamageTypes;
import com.grimoire.registry.ModSounds;
import com.grimoire.world.EntityDamageHandler;
import com.grimoire.world.SeveranceGeometry;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Starter Spell 2: Rift Slash (裂空) — Compact piercing 12-block spatial blade.
 *
 * - Attribute: SPACE | Type: CHANTED | Default: 24t (1.2s) chant, 10 damage, 80t (4.0s) cooldown, 12-block range
 * - Uses SeveranceGeometry so cutting angle (V key) matches 1:1 with the visual rift blade
 * - Pierces and hits multiple eligible living entities along the 12-block path
 * - Cleanly slices fragile foliage/webs (leaves, vines, cobwebs, grass) without EVER damaging
 *   ordinary structures, stone, wood, or dungeon architecture
 * - Deliberately lighter & distinct from the high-tier forbidden spell World Severance (断界)
 */
public final class RiftSlashSpell implements Spell {
    public static final ResourceLocation ID = GrimoireMod.id("rift_slash");
    private static final double SLASH_SPAN = 4.6;
    private static final double SLASH_THICKNESS = 1.45;
    private static final int MAX_FRAGILE_BLOCKS_PER_CAST = 160;

    private static final SpellIncantation INCANTATION = new SpellIncantation(
            new String[]{"空间为纸，", "裂隙为刃。"},
            new String[]{"空間を紙とし、", "裂隙を刃と成す。"},
            new String[]{"Space as parchment,", "the rift as blade."}
    );

    private static final SpellDefinition DEFINITION = new SpellDefinition(
            ID,
            "spell.grimoire.rift_slash",
            "spell.grimoire.rift_slash.desc",
            "spell.grimoire.unlock.starter",
            MagicAttribute.SPACE,
            CastType.CHANTED,
            InstantBehavior.BLOCK_DURING_CHANT,
            ServerConfig::riftSlashChantTicks,
            () -> 120,
            ServerConfig::riftSlashCooldownTicks,
            ServerConfig::riftSlashDamage,
            ServerConfig::riftSlashRange,
            true,
            false,
            0.30,
            ResourceCost.ZERO,
            HunterRank.E,
            0xB8D4FF,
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
        Vec3 origin = caster.getEyePosition();
        int lv = SpellMasteryRules.getLevel(caster, ID);
        double range = SpellMasteryRules.resolveScaledRange(ID, DEFINITION.resolveRange(), lv);
        float damage = SpellMasteryRules.resolveScaledDamage(ID, DEFINITION.resolveDamage(), lv)
                * ActiveSpellEffectManager.getMagicDamageMultiplier(caster, MagicAttribute.SPACE);

        SeveranceGeometry geometry = new SeveranceGeometry(
                origin,
                lockedYaw,
                lockedPitch,
                angle != null ? angle : SeveranceAngle.DEFAULT,
                1.0,
                range,
                SLASH_SPAN,
                SLASH_THICKNESS
        );

        // 1. Piercing multi-target spatial damage along exact 12-block cutting geometry
        AABB broadBox = geometry.getBroadPhaseAABB();
        List<Entity> candidates = level.getEntities((Entity) null, broadBox, e -> e.isAlive() && !e.isSpectator());
        DamageSource source = ModDamageTypes.createRiftSlashSource(level, caster);
        Set<UUID> hitRoots = new HashSet<>();

        for (Entity candidate : candidates) {
            Entity root = (candidate instanceof PartEntity<?> part && part.getParent() != null) ? part.getParent() : candidate;
            if (!(root instanceof LivingEntity living) || !living.isAlive() || living.isDeadOrDying()) {
                continue;
            }
            if (living.getUUID().equals(caster.getUUID()) || hitRoots.contains(living.getUUID())) {
                continue;
            }
            if (!EntityDamageHandler.isTargetEligible(living, caster)) {
                continue;
            }
            if (!geometry.intersectsAABB(candidate.getBoundingBox())) {
                continue;
            }
            // v0.4.1 solid-wall occlusion fix: Rift Slash passes through fragile leaves/webs, NEVER through solid walls!
            if (!SpellOcclusionHelper.hasRiftLineOfSight(level, origin, candidate.getBoundingBox().getCenter(), caster)) {
                continue;
            }

            hitRoots.add(living.getUUID());
            if (damage > 0.0F) {
                living.hurt(source, damage);
            }
        }

        // 2. Cut ONLY fragile foliage, vines, and cobwebs (never ordinary buildings or dungeon architecture)
        int minCx = Math.floorDiv((int) Math.floor(broadBox.minX), 16);
        int maxCx = Math.floorDiv((int) Math.floor(broadBox.maxX), 16);
        int minCz = Math.floorDiv((int) Math.floor(broadBox.minZ), 16);
        int maxCz = Math.floorDiv((int) Math.floor(broadBox.maxZ), 16);
        int minSy = Math.floorDiv(Math.max(level.getMinBuildHeight(), (int) Math.floor(broadBox.minY)), 16);
        int maxSy = Math.floorDiv(Math.min(level.getMaxBuildHeight() - 1, (int) Math.floor(broadBox.maxY)), 16);

        LongArrayList candidatesPos = new LongArrayList(64);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int broken = 0;
        outer:
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) continue;
                if (!geometry.intersectsChunkColumn(cx, cz, level.getMinBuildHeight(), level.getMaxBuildHeight())) continue;
                for (int sy = minSy; sy <= maxSy; sy++) {
                    int sMinY = sy * 16;
                    if (!geometry.intersectsChunkSection(cx, cz, sMinY)) continue;
                    candidatesPos.clear();
                    geometry.voxelizeChunkSection(cx, cz, sMinY, candidatesPos);
                    for (int i = 0; i < candidatesPos.size(); i++) {
                        if (broken >= MAX_FRAGILE_BLOCKS_PER_CAST) break outer;
                        cursor.set(candidatesPos.getLong(i));
                        BlockState state = level.getBlockState(cursor);
                        if (isFragileSeverable(state)) {
                            level.destroyBlock(cursor.immutable(), false, caster);
                            broken++;
                        }
                    }
                }
            }
        }

        // 3. Broadcast compact 12-block spatial rift blade visual & crisp slice audio
        Vec3 visualEnd = origin.add(geometry.getForward().scale(range));
        NetworkHandler.sendToNearby(
                level, origin.x, origin.y, origin.z, 64.0,
                new CastingPackets.S2CSpellEffectPacket(
                        CastingPackets.S2CSpellEffectPacket.TYPE_RIFT_SLASH,
                        castId,
                        origin.x, origin.y, origin.z,
                        lockedYaw, lockedPitch,
                        geometry.getAngle().getId(),
                        (float) range,
                        visualEnd.x, visualEnd.y, visualEnd.z
                )
        );
        level.playSound(
                null,
                origin.x, origin.y, origin.z,
                ModSounds.RIFT_SLASH.get(),
                SoundSource.PLAYERS,
                0.95F,
                1.04F
        );

        // 4. Advance Chapter 1 Quest 3
        HunterDataManager.completeQuest(caster, QuestId.CAST_RIFT_SLASH);
    }

    /**
     * Strictly restricts Rift Slash terrain cutting to fragile organic / web obstacles.
     * Ordinary stone, wood, glass, ores, chests, and dungeon walls are NEVER broken.
     */
    public static boolean isFragileSeverable(BlockState state) {
        if (state == null || state.isAir()) return false;
        if (state.is(ModBlockTags.SEVERANCE_PROTECTED)) return false;
        if (state.is(ModBlockTags.RIFT_SLASH_BREAKABLE)) return true;
        return state.is(BlockTags.LEAVES)
                || state.is(BlockTags.REPLACEABLE_BY_TREES)
                || state.is(BlockTags.FLOWERS)
                || state.is(Blocks.COBWEB)
                || state.is(Blocks.VINE)
                || state.is(Blocks.GLOW_LICHEN)
                || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.GRASS)
                || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.DEAD_BUSH);
    }
}
