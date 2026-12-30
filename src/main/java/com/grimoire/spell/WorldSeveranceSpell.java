package com.grimoire.spell;

import com.grimoire.GrimoireMod;
import com.grimoire.api.MagicAttribute;
import com.grimoire.api.ResourceCost;
import com.grimoire.config.ServerConfig;
import com.grimoire.hunter.HunterRank;
import com.grimoire.network.CastingPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModSounds;
import com.grimoire.world.SeveranceGeometry;
import com.grimoire.world.SeveranceTaskManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

/**
 * World Severance (断界) — flagship high-tier spatial magic of Project Grimoire v0.3.0.
 *
 * Constructs a true full-view-distance, scene-spanning 3D cutting plane locked at the exact
 * release frame. Terrain severing, execution damage, 3D world-space slash visuals, and screen-space
 * fissure alignment all derive from this single SeveranceGeometry model.
 */
public final class WorldSeveranceSpell implements Spell {
    public static final ResourceLocation ID = GrimoireMod.id("world_severance");

    private static final SpellDefinition DEFINITION = new SpellDefinition(
            ID,
            "spell.grimoire.world_severance",
            "spell.grimoire.world_severance.desc",
            "spell.grimoire.unlock.forbidden",
            MagicAttribute.SPACE,
            CastType.CHANTED,
            InstantBehavior.BLOCK_DURING_CHANT,
            ServerConfig::chantDurationTicks,
            ServerConfig::maxReadyHoldTicks,
            ServerConfig::cooldownTicks,
            ServerConfig::damage,
            ServerConfig::maxDistance,
            true,
            true,
            1.0,
            ResourceCost.ZERO,
            HunterRank.S,
            0xE2F0FF,
            SpellIncantation.NONE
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

        double startDist = ServerConfig.startDistance();
        double maxDist = computeEffectiveDistance(level, clientViewDistanceChunks);

        // Cancel the old fixed 48-block width cap: expand the plane across the entire visible scene
        // and full world build height (sky peak to deep underground) so cuts never terminate mid-mountain!
        double worldHeight = Math.max(256.0, level.getMaxBuildHeight() - level.getMinBuildHeight());
        double totalSpan = Math.max(
                ServerConfig.totalSpan(),
                Math.max(maxDist * 2.4, worldHeight * 1.45)
        );
        double thickness = ServerConfig.thickness();
        float propagationSeconds = (float) ServerConfig.targetPropagationSeconds();

        SeveranceGeometry geometry = new SeveranceGeometry(
                origin,
                lockedYaw,
                lockedPitch,
                angle,
                startDist,
                maxDist,
                totalSpan,
                thickness
        );

        GrimoireMod.LOGGER.info(
                "World Severance #{} geometry locked: angle={}, dist={}..{}m, span={}m, thickness={}m (serverView={}ch, clientView={}ch)",
                castId, angle, String.format("%.1f", startDist), String.format("%.1f", maxDist),
                String.format("%.1f", totalSpan), String.format("%.1f", thickness),
                level.getServer().getPlayerList().getViewDistance(), clientViewDistanceChunks
        );

        // Broadcast 3D world-space slash visuals to caster and all nearby observers in this dimension
        Vec3 center = geometry.getObbCenter();
        double broadcastRadius = Math.max(256.0, maxDist * 1.5);
        NetworkHandler.sendToNearby(
                level,
                center.x, center.y, center.z,
                broadcastRadius,
                new CastingPackets.S2CSeveranceVisualPacket(
                        castId,
                        caster.getUUID(),
                        origin.x, origin.y, origin.z,
                        lockedYaw,
                        lockedPitch,
                        angle.getId(),
                        (float) startDist,
                        (float) maxDist,
                        (float) totalSpan,
                        (float) thickness,
                        propagationSeconds
                )
        );

        // Broadcast spatial audio for other players nearby
        level.playSound(
                caster,
                origin.x, origin.y, origin.z,
                ModSounds.DIMENSIONAL_CUT.get(),
                SoundSource.PLAYERS,
                2.4F,
                1.0F
        );
        level.playSound(
                caster,
                center.x, center.y, center.z,
                ModSounds.SPATIAL_RUPTURE.get(),
                SoundSource.PLAYERS,
                3.0F,
                0.95F
        );

        // Enqueue progressive, chunk-section plane-voxelized terrain severing & spatial execution task
        SeveranceTaskManager.enqueue(castId, level, caster.getUUID(), geometry, true);
    }

    /**
     * Dynamically computes effective cutting distance from player & server view distance,
     * clamped safely by ServerConfig.maxDistance() and never forcing unloaded chunks.
     */
    public static double computeEffectiveDistance(ServerLevel level, int clientViewDistanceChunks) {
        double configMax = ServerConfig.maxDistance();
        if (!ServerConfig.adaptDistanceToViewDistance()) {
            return configMax;
        }
        int serverChunks = Math.max(2, level.getServer().getPlayerList().getViewDistance());
        int clampedClientChunks = clientViewDistanceChunks > 0
                ? Math.max(2, Math.min(32, clientViewDistanceChunks))
                : serverChunks;
        int effectiveChunks = Math.min(serverChunks, clampedClientChunks);
        // Extend cleanly through the edge of the player's loaded view radius
        double viewBlocks = effectiveChunks * 16.0;
        return Math.max(16.0, Math.min(configMax, viewBlocks));
    }
}
