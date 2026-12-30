package com.grimoire.network;

import com.grimoire.client.ClientPacketHandlers;
import com.grimoire.dungeon.DungeonManager;
import com.grimoire.equipment.AppearanceMode;
import com.grimoire.equipment.MagicEquipSlot;
import com.grimoire.equipment.MagicEquipmentManager;
import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterProfile;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Network packets for Hunter progression, 4-slot casting bar, independent Magic Equipment,
 * appearance modes, dungeons, Promotion Trial, and pending overflow reward claiming (v0.5.0).
 */
public final class HunterPackets {
    private HunterPackets() {}

    public record S2CHunterProfileSyncPacket(HunterProfile profile) {
        public static void encode(S2CHunterProfileSyncPacket msg, FriendlyByteBuf buf) {
            msg.profile.encode(buf);
        }

        public static S2CHunterProfileSyncPacket decode(FriendlyByteBuf buf) {
            return new S2CHunterProfileSyncPacket(HunterProfile.decode(buf));
        }

        public static void handle(S2CHunterProfileSyncPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> ClientPacketHandlers.handleHunterProfileSync(msg.profile)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record S2CPlayerEquipmentVisualPacket(int entityId, int appearanceOrdinal, boolean phaseShifted, ItemStack[] stacks) {
        public static void encode(S2CPlayerEquipmentVisualPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.entityId);
            buf.writeVarInt(msg.appearanceOrdinal);
            buf.writeBoolean(msg.phaseShifted);
            for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
                buf.writeItem(i < msg.stacks.length && msg.stacks[i] != null ? msg.stacks[i] : ItemStack.EMPTY);
            }
        }

        public static S2CPlayerEquipmentVisualPacket decode(FriendlyByteBuf buf) {
            int entityId = buf.readVarInt();
            int app = buf.readVarInt();
            boolean phase = buf.readBoolean();
            ItemStack[] arr = new ItemStack[MagicEquipSlot.COUNT];
            for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
                arr[i] = buf.readItem();
            }
            return new S2CPlayerEquipmentVisualPacket(entityId, app, phase, arr);
        }

        public static void handle(S2CPlayerEquipmentVisualPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> ClientPacketHandlers.handlePlayerEquipmentVisual(msg)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record S2CDungeonResultPacket(
            ResourceLocation dungeonId,
            boolean isTrial,
            boolean firstClear,
            int xpGranted,
            @Nullable ResourceLocation unlockedSpellId,
            List<HunterProfile.PendingItemReward> itemsGranted,
            int queuedOverflowCount
    ) {
        public static void encode(S2CDungeonResultPacket msg, FriendlyByteBuf buf) {
            buf.writeResourceLocation(msg.dungeonId);
            buf.writeBoolean(msg.isTrial);
            buf.writeBoolean(msg.firstClear);
            buf.writeVarInt(msg.xpGranted);
            buf.writeBoolean(msg.unlockedSpellId != null);
            if (msg.unlockedSpellId != null) {
                buf.writeResourceLocation(msg.unlockedSpellId);
            }
            buf.writeVarInt(msg.itemsGranted.size());
            for (HunterProfile.PendingItemReward r : msg.itemsGranted) {
                buf.writeResourceLocation(r.itemId());
                buf.writeVarInt(r.count());
            }
            buf.writeVarInt(msg.queuedOverflowCount);
        }

        public static S2CDungeonResultPacket decode(FriendlyByteBuf buf) {
            ResourceLocation did = buf.readResourceLocation();
            boolean trial = buf.readBoolean();
            boolean first = buf.readBoolean();
            int xp = buf.readVarInt();
            ResourceLocation unlocked = buf.readBoolean() ? buf.readResourceLocation() : null;
            int n = Math.min(32, Math.max(0, buf.readVarInt()));
            List<HunterProfile.PendingItemReward> items = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                items.add(new HunterProfile.PendingItemReward(buf.readResourceLocation(), buf.readVarInt()));
            }
            int overflow = buf.readVarInt();
            return new S2CDungeonResultPacket(did, trial, first, xp, unlocked, items, overflow);
        }

        public static void handle(S2CDungeonResultPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                    Dist.CLIENT, () -> () -> ClientPacketHandlers.handleDungeonResult(msg)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record C2SSelectSkillSlotPacket(int slotIndex) {
        public static void encode(C2SSelectSkillSlotPacket msg, FriendlyByteBuf buf) { buf.writeVarInt(msg.slotIndex); }
        public static C2SSelectSkillSlotPacket decode(FriendlyByteBuf buf) { return new C2SSelectSkillSlotPacket(buf.readVarInt()); }
        public static void handle(C2SSelectSkillSlotPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) HunterDataManager.selectSlot(player, msg.slotIndex);
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SAssignSkillSlotPacket(int slotIndex, @Nullable ResourceLocation spellId) {
        public static void encode(C2SAssignSkillSlotPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.slotIndex);
            buf.writeBoolean(msg.spellId != null);
            if (msg.spellId != null) buf.writeResourceLocation(msg.spellId);
        }

        public static C2SAssignSkillSlotPacket decode(FriendlyByteBuf buf) {
            int idx = buf.readVarInt();
            ResourceLocation id = buf.readBoolean() ? buf.readResourceLocation() : null;
            return new C2SAssignSkillSlotPacket(idx, id);
        }

        public static void handle(C2SAssignSkillSlotPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) HunterDataManager.assignSlot(player, msg.slotIndex, msg.spellId);
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SOpenMagicEquipmentPacket() {
        public static void encode(C2SOpenMagicEquipmentPacket msg, FriendlyByteBuf buf) {}
        public static C2SOpenMagicEquipmentPacket decode(FriendlyByteBuf buf) { return new C2SOpenMagicEquipmentPacket(); }
        public static void handle(C2SOpenMagicEquipmentPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) MagicEquipmentManager.openEquipmentScreen(player);
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SSetAppearanceModePacket(int modeOrdinal) {
        public static void encode(C2SSetAppearanceModePacket msg, FriendlyByteBuf buf) { buf.writeVarInt(msg.modeOrdinal); }
        public static C2SSetAppearanceModePacket decode(FriendlyByteBuf buf) { return new C2SSetAppearanceModePacket(buf.readVarInt()); }
        public static void handle(C2SSetAppearanceModePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) MagicEquipmentManager.setAppearanceMode(player, AppearanceMode.byOrdinal(msg.modeOrdinal));
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SEnterDungeonPacket(ResourceLocation dungeonId) {
        public static void encode(C2SEnterDungeonPacket msg, FriendlyByteBuf buf) { buf.writeResourceLocation(msg.dungeonId); }
        public static C2SEnterDungeonPacket decode(FriendlyByteBuf buf) { return new C2SEnterDungeonPacket(buf.readResourceLocation()); }
        public static void handle(C2SEnterDungeonPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) DungeonManager.enterDungeon(player, msg.dungeonId);
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SEnterPromotionTrialPacket() {
        public static void encode(C2SEnterPromotionTrialPacket msg, FriendlyByteBuf buf) {}
        public static C2SEnterPromotionTrialPacket decode(FriendlyByteBuf buf) { return new C2SEnterPromotionTrialPacket(); }
        public static void handle(C2SEnterPromotionTrialPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) DungeonManager.enterPromotionTrial(player);
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SLeaveDungeonPacket() {
        public static void encode(C2SLeaveDungeonPacket msg, FriendlyByteBuf buf) {}
        public static C2SLeaveDungeonPacket decode(FriendlyByteBuf buf) { return new C2SLeaveDungeonPacket(); }
        public static void handle(C2SLeaveDungeonPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) DungeonManager.leaveDungeonVoluntarily(player);
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SPromoteHunterPacket() {
        public static void encode(C2SPromoteHunterPacket msg, FriendlyByteBuf buf) {}
        public static C2SPromoteHunterPacket decode(FriendlyByteBuf buf) { return new C2SPromoteHunterPacket(); }
        public static void handle(C2SPromoteHunterPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) HunterDataManager.attemptPromoteToD(player);
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SClaimPendingRewardsPacket() {
        public static void encode(C2SClaimPendingRewardsPacket msg, FriendlyByteBuf buf) {}
        public static C2SClaimPendingRewardsPacket decode(FriendlyByteBuf buf) { return new C2SClaimPendingRewardsPacket(); }
        public static void handle(C2SClaimPendingRewardsPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) HunterDataManager.claimPendingRewards(player);
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SExchangeItemPacket(String offerId) {
        public static void encode(C2SExchangeItemPacket msg, FriendlyByteBuf buf) { buf.writeUtf(msg.offerId, 64); }
        public static C2SExchangeItemPacket decode(FriendlyByteBuf buf) { return new C2SExchangeItemPacket(buf.readUtf(64)); }
        public static void handle(C2SExchangeItemPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) com.grimoire.economy.ExchangeRegistry.tryExchange(player, msg.offerId);
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SApplySpellXpPacket(ResourceLocation spellId, boolean useIntermediate) {
        public static void encode(C2SApplySpellXpPacket msg, FriendlyByteBuf buf) {
            buf.writeResourceLocation(msg.spellId);
            buf.writeBoolean(msg.useIntermediate);
        }
        public static C2SApplySpellXpPacket decode(FriendlyByteBuf buf) {
            return new C2SApplySpellXpPacket(buf.readResourceLocation(), buf.readBoolean());
        }
        public static void handle(C2SApplySpellXpPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) com.grimoire.spell.SpellMasteryRules.applyXpCrystal(player, msg.spellId, msg.useIntermediate);
            });
            ctx.setPacketHandled(true);
        }
    }

    public record C2SResearchSpellPacket(ResourceLocation spellId) {
        public static void encode(C2SResearchSpellPacket msg, FriendlyByteBuf buf) {
            buf.writeResourceLocation(msg.spellId);
        }
        public static C2SResearchSpellPacket decode(FriendlyByteBuf buf) {
            return new C2SResearchSpellPacket(buf.readResourceLocation());
        }
        public static void handle(C2SResearchSpellPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) com.grimoire.spell.SpellResearchRegistry.tryResearchUnlock(player, msg.spellId);
            });
            ctx.setPacketHandled(true);
        }
    }
}
