package com.grimoire.network;

import com.grimoire.GrimoireMod;
import com.grimoire.casting.TomeSlot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/**
 * Forge SimpleChannel networking layer for Project Grimoire (v0.5.0, protocol v6).
 */
public final class NetworkHandler {
    private static final String PROTOCOL_VERSION = "6";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            GrimoireMod.id("main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int nextId = 0;

    private NetworkHandler() {}

    public static void register() {
        CHANNEL.registerMessage(nextId++, TomeSlot.Status.class, TomeSlot.Status::encode, TomeSlot.Status::decode, TomeSlot.Status::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, TomeSlot.Retrieve.class, TomeSlot.Retrieve::encode, TomeSlot.Retrieve::decode, TomeSlot.Retrieve::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, CastingPackets.C2SStartCastingPacket.class, CastingPackets.C2SStartCastingPacket::encode, CastingPackets.C2SStartCastingPacket::decode, CastingPackets.C2SStartCastingPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, CastingPackets.C2SCancelCastingPacket.class, CastingPackets.C2SCancelCastingPacket::encode, CastingPackets.C2SCancelCastingPacket::decode, CastingPackets.C2SCancelCastingPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, CastingPackets.C2SReleaseCastingPacket.class, CastingPackets.C2SReleaseCastingPacket::encode, CastingPackets.C2SReleaseCastingPacket::decode, CastingPackets.C2SReleaseCastingPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, CastingPackets.C2SSetAnglePacket.class, CastingPackets.C2SSetAnglePacket::encode, CastingPackets.C2SSetAnglePacket::decode, CastingPackets.C2SSetAnglePacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, CastingPackets.S2CInstantCastPacket.class, CastingPackets.S2CInstantCastPacket::encode, CastingPackets.S2CInstantCastPacket::decode, CastingPackets.S2CInstantCastPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, CastingPackets.S2CCastStateSyncPacket.class, CastingPackets.S2CCastStateSyncPacket::encode, CastingPackets.S2CCastStateSyncPacket::decode, CastingPackets.S2CCastStateSyncPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, CastingPackets.S2CSpellEffectPacket.class, CastingPackets.S2CSpellEffectPacket::encode, CastingPackets.S2CSpellEffectPacket::decode, CastingPackets.S2CSpellEffectPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, CastingPackets.S2CSeveranceVisualPacket.class, CastingPackets.S2CSeveranceVisualPacket::encode, CastingPackets.S2CSeveranceVisualPacket::decode, CastingPackets.S2CSeveranceVisualPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, CastingPackets.S2CSeveranceProgressPacket.class, CastingPackets.S2CSeveranceProgressPacket::encode, CastingPackets.S2CSeveranceProgressPacket::decode, CastingPackets.S2CSeveranceProgressPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        CHANNEL.registerMessage(nextId++, HunterPackets.S2CHunterProfileSyncPacket.class, HunterPackets.S2CHunterProfileSyncPacket::encode, HunterPackets.S2CHunterProfileSyncPacket::decode, HunterPackets.S2CHunterProfileSyncPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, HunterPackets.S2CPlayerEquipmentVisualPacket.class, HunterPackets.S2CPlayerEquipmentVisualPacket::encode, HunterPackets.S2CPlayerEquipmentVisualPacket::decode, HunterPackets.S2CPlayerEquipmentVisualPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, HunterPackets.S2CDungeonResultPacket.class, HunterPackets.S2CDungeonResultPacket::encode, HunterPackets.S2CDungeonResultPacket::decode, HunterPackets.S2CDungeonResultPacket::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, HunterPackets.C2SSelectSkillSlotPacket.class, HunterPackets.C2SSelectSkillSlotPacket::encode, HunterPackets.C2SSelectSkillSlotPacket::decode, HunterPackets.C2SSelectSkillSlotPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, HunterPackets.C2SAssignSkillSlotPacket.class, HunterPackets.C2SAssignSkillSlotPacket::encode, HunterPackets.C2SAssignSkillSlotPacket::decode, HunterPackets.C2SAssignSkillSlotPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, HunterPackets.C2SOpenMagicEquipmentPacket.class, HunterPackets.C2SOpenMagicEquipmentPacket::encode, HunterPackets.C2SOpenMagicEquipmentPacket::decode, HunterPackets.C2SOpenMagicEquipmentPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, HunterPackets.C2SSetAppearanceModePacket.class, HunterPackets.C2SSetAppearanceModePacket::encode, HunterPackets.C2SSetAppearanceModePacket::decode, HunterPackets.C2SSetAppearanceModePacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, HunterPackets.C2SEnterDungeonPacket.class, HunterPackets.C2SEnterDungeonPacket::encode, HunterPackets.C2SEnterDungeonPacket::decode, HunterPackets.C2SEnterDungeonPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, HunterPackets.C2SEnterPromotionTrialPacket.class, HunterPackets.C2SEnterPromotionTrialPacket::encode, HunterPackets.C2SEnterPromotionTrialPacket::decode, HunterPackets.C2SEnterPromotionTrialPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, HunterPackets.C2SLeaveDungeonPacket.class, HunterPackets.C2SLeaveDungeonPacket::encode, HunterPackets.C2SLeaveDungeonPacket::decode, HunterPackets.C2SLeaveDungeonPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, HunterPackets.C2SPromoteHunterPacket.class, HunterPackets.C2SPromoteHunterPacket::encode, HunterPackets.C2SPromoteHunterPacket::decode, HunterPackets.C2SPromoteHunterPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, HunterPackets.C2SClaimPendingRewardsPacket.class, HunterPackets.C2SClaimPendingRewardsPacket::encode, HunterPackets.C2SClaimPendingRewardsPacket::decode, HunterPackets.C2SClaimPendingRewardsPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, HunterPackets.C2SExchangeItemPacket.class, HunterPackets.C2SExchangeItemPacket::encode, HunterPackets.C2SExchangeItemPacket::decode, HunterPackets.C2SExchangeItemPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, HunterPackets.C2SApplySpellXpPacket.class, HunterPackets.C2SApplySpellXpPacket::encode, HunterPackets.C2SApplySpellXpPacket::decode, HunterPackets.C2SApplySpellXpPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(nextId++, HunterPackets.C2SResearchSpellPacket.class, HunterPackets.C2SResearchSpellPacket::encode, HunterPackets.C2SResearchSpellPacket::decode, HunterPackets.C2SResearchSpellPacket::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static boolean hasLiveConnection(ServerPlayer player) {
        return player != null
                && player.connection != null
                && player.connection.connection != null
                && player.connection.connection.channel() != null;
    }

    public static void sendToPlayer(ServerPlayer player, Object packet) {
        if (!hasLiveConnection(player)) return;
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendToNearby(ServerLevel level, double x, double y, double z, double radius, Object packet) {
        if (level == null) return;
        double r2 = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (!hasLiveConnection(player)) continue;
            double dx = player.getX() - x;
            double dy = player.getY() - y;
            double dz = player.getZ() - z;
            if (dx * dx + dy * dy + dz * dz <= r2) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
            }
        }
    }
}
