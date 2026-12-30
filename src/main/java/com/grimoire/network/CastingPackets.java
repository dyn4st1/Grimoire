package com.grimoire.network;

import com.grimoire.casting.CastingManager;
import com.grimoire.client.ClientPacketHandlers;
import com.grimoire.spell.SeveranceAngle;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Network packet definitions for universal spell casting, Alt+1..6 direct hotkeys, and 3D spell FX (v0.4.1).
 */
public final class CastingPackets {
    private CastingPackets() {}

    // ---- Client -> Server ----

    public record C2SStartCastingPacket(boolean mainHand, int slotIndex, ResourceLocation spellId, int angleId) {
        public static void encode(C2SStartCastingPacket msg, FriendlyByteBuf buf) {
            buf.writeBoolean(msg.mainHand);
            buf.writeVarInt(msg.slotIndex);
            buf.writeResourceLocation(msg.spellId);
            buf.writeVarInt(msg.angleId);
        }

        public static C2SStartCastingPacket decode(FriendlyByteBuf buf) {
            return new C2SStartCastingPacket(buf.readBoolean(), buf.readVarInt(), buf.readResourceLocation(), buf.readVarInt());
        }

        public static void handle(C2SStartCastingPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    InteractionHand hand = msg.mainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                    CastingManager.tryStartCasting(player, hand, msg.slotIndex, msg.spellId, SeveranceAngle.byId(msg.angleId));
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SCancelCastingPacket(int castId) {
        public static void encode(C2SCancelCastingPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.castId);
        }

        public static C2SCancelCastingPacket decode(FriendlyByteBuf buf) {
            return new C2SCancelCastingPacket(buf.readVarInt());
        }

        public static void handle(C2SCancelCastingPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    CastingManager.cancelCasting(player, true);
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SReleaseCastingPacket(
            int castId,
            float lockedYaw,
            float lockedPitch,
            int angleId,
            int viewDistanceChunks
    ) {
        public static void encode(C2SReleaseCastingPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.castId);
            buf.writeFloat(msg.lockedYaw);
            buf.writeFloat(msg.lockedPitch);
            buf.writeVarInt(msg.angleId);
            buf.writeVarInt(msg.viewDistanceChunks);
        }

        public static C2SReleaseCastingPacket decode(FriendlyByteBuf buf) {
            return new C2SReleaseCastingPacket(
                    buf.readVarInt(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readVarInt()
            );
        }

        public static void handle(C2SReleaseCastingPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    CastingManager.handleReleaseRequest(
                            player,
                            msg.castId,
                            msg.lockedYaw,
                            msg.lockedPitch,
                            SeveranceAngle.byId(msg.angleId),
                            msg.viewDistanceChunks
                    );
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SSetAnglePacket(int angleId) {
        public static void encode(C2SSetAnglePacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.angleId);
        }

        public static C2SSetAnglePacket decode(FriendlyByteBuf buf) {
            return new C2SSetAnglePacket(buf.readVarInt());
        }

        public static void handle(C2SSetAnglePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    CastingManager.setPreferredAngle(player, SeveranceAngle.byId(msg.angleId));
                }
            });
            ctx.setPacketHandled(true);
        }
    }

    // ---- Server -> Client ----

    /** Dedicated instant-cast ack/cooldown packet that NEVER alters an active chant session! */
    public record S2CInstantCastPacket(int castId, ResourceLocation spellId, int cooldownTicks) {
        public static void encode(S2CInstantCastPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.castId);
            buf.writeResourceLocation(msg.spellId);
            buf.writeVarInt(msg.cooldownTicks);
        }

        public static S2CInstantCastPacket decode(FriendlyByteBuf buf) {
            return new S2CInstantCastPacket(buf.readVarInt(), buf.readResourceLocation(), buf.readVarInt());
        }

        public static void handle(S2CInstantCastPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> ClientPacketHandlers.handleInstantCast(msg)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record S2CCastStateSyncPacket(
            int castId,
            ResourceLocation spellId,
            byte stateOrdinal,
            int angleId,
            int cooldownTicks,
            int chantDurationTicks,
            float chantProgress
    ) {
        public static void encode(S2CCastStateSyncPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.castId);
            buf.writeResourceLocation(msg.spellId);
            buf.writeByte(msg.stateOrdinal);
            buf.writeVarInt(msg.angleId);
            buf.writeVarInt(msg.cooldownTicks);
            buf.writeVarInt(msg.chantDurationTicks);
            buf.writeFloat(msg.chantProgress);
        }

        public static S2CCastStateSyncPacket decode(FriendlyByteBuf buf) {
            return new S2CCastStateSyncPacket(
                    buf.readVarInt(),
                    buf.readResourceLocation(),
                    buf.readByte(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readFloat()
            );
        }

        public static void handle(S2CCastStateSyncPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> ClientPacketHandlers.handleCastStateSync(msg)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record S2CSpellEffectPacket(
            byte effectType,
            int castId,
            double originX,
            double originY,
            double originZ,
            float yaw,
            float pitch,
            int extraInt,
            float primaryParam,
            double targetX,
            double targetY,
            double targetZ
    ) {
        public static final byte TYPE_WIND_GUST = 1;
        public static final byte TYPE_RIFT_SLASH = 2;
        public static final byte TYPE_FLASH_STEP = 3;
        public static final byte TYPE_VITAL_BREATH = 4;
        public static final byte TYPE_STONE_AEGIS = 5;
        public static final byte TYPE_FROST_RING = 6;
        public static final byte TYPE_EMBER_SIGIL = 7;
        public static final byte TYPE_THUNDER_LANCE = 8;
        public static final byte TYPE_RIFT_FAULT = 9;
        public static final byte TYPE_GRAVITY_ANCHOR = 10;
        public static final byte TYPE_CRYSTAL_BASTION = 11;

        public static void encode(S2CSpellEffectPacket msg, FriendlyByteBuf buf) {
            buf.writeByte(msg.effectType);
            buf.writeVarInt(msg.castId);
            buf.writeDouble(msg.originX);
            buf.writeDouble(msg.originY);
            buf.writeDouble(msg.originZ);
            buf.writeFloat(msg.yaw);
            buf.writeFloat(msg.pitch);
            buf.writeVarInt(msg.extraInt);
            buf.writeFloat(msg.primaryParam);
            buf.writeDouble(msg.targetX);
            buf.writeDouble(msg.targetY);
            buf.writeDouble(msg.targetZ);
        }

        public static S2CSpellEffectPacket decode(FriendlyByteBuf buf) {
            return new S2CSpellEffectPacket(
                    buf.readByte(),
                    buf.readVarInt(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readFloat(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble()
            );
        }

        public static void handle(S2CSpellEffectPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> ClientPacketHandlers.handleSpellEffect(msg)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record S2CSeveranceVisualPacket(
            int castId,
            UUID casterId,
            double originX,
            double originY,
            double originZ,
            float lockedYaw,
            float lockedPitch,
            int angleId,
            float startDistance,
            float maxDistance,
            float totalSpan,
            float thickness,
            float propagationSeconds
    ) {
        public static void encode(S2CSeveranceVisualPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.castId);
            buf.writeUUID(msg.casterId);
            buf.writeDouble(msg.originX);
            buf.writeDouble(msg.originY);
            buf.writeDouble(msg.originZ);
            buf.writeFloat(msg.lockedYaw);
            buf.writeFloat(msg.lockedPitch);
            buf.writeVarInt(msg.angleId);
            buf.writeFloat(msg.startDistance);
            buf.writeFloat(msg.maxDistance);
            buf.writeFloat(msg.totalSpan);
            buf.writeFloat(msg.thickness);
            buf.writeFloat(msg.propagationSeconds);
        }

        public static S2CSeveranceVisualPacket decode(FriendlyByteBuf buf) {
            return new S2CSeveranceVisualPacket(
                    buf.readVarInt(),
                    buf.readUUID(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readDouble(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat()
            );
        }

        public static void handle(S2CSeveranceVisualPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> ClientPacketHandlers.handleSeveranceVisual(msg)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record S2CSeveranceProgressPacket(int castId, float currentForward, int[] sampleXYZ) {
        private static final int MAX_INTS = 24 * 3;

        public static void encode(S2CSeveranceProgressPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.castId);
            buf.writeFloat(msg.currentForward);
            int len = Math.min(msg.sampleXYZ.length, MAX_INTS);
            buf.writeVarInt(len);
            for (int i = 0; i < len; i++) {
                buf.writeVarInt(msg.sampleXYZ[i]);
            }
        }

        public static S2CSeveranceProgressPacket decode(FriendlyByteBuf buf) {
            int castId = buf.readVarInt();
            float fwd = buf.readFloat();
            int len = Math.min(Math.max(0, buf.readVarInt()), MAX_INTS);
            int[] arr = new int[len];
            for (int i = 0; i < len; i++) {
                arr[i] = buf.readVarInt();
            }
            return new S2CSeveranceProgressPacket(castId, fwd, arr);
        }

        public static void handle(S2CSeveranceProgressPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> ClientPacketHandlers.handleSeveranceProgress(msg)
            ));
            ctx.setPacketHandled(true);
        }
    }
}
