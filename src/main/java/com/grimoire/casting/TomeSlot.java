package com.grimoire.casting;

import com.grimoire.GrimoireMod;
import com.grimoire.item.AncientGrimoireItem;
import com.grimoire.network.NetworkHandler;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;
import java.util.function.Supplier;

/** A single server-owned slot, serialized with the player, independent of both hands. */
public final class TomeSlot {
    private static final String KEY = GrimoireMod.MOD_ID + "_tome";
    private static final String MANUAL = KEY + "_manual";
    private TomeSlot() {}

    private static CompoundTag data(ServerPlayer p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG, 10))
            root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }
    public static boolean equipped(ServerPlayer p) {
        return data(p).contains(KEY, 10) || com.grimoire.hunter.HunterDataManager.getProfile(p).isInitialized();
    }
    public static boolean canCast(ServerPlayer p) {
        return !p.isSpectator() && (p.isCreative() || equipped(p));
    }
    public static void sync(ServerPlayer p) {
        NetworkHandler.sendToPlayer(p, new Status(equipped(p)));
    }
    public static void autoEquip(ServerPlayer p) {
        if (p.isSpectator() || equipped(p) || data(p).getBoolean(MANUAL) || !p.isAlive()
                || p.containerMenu != p.inventoryMenu || !p.inventoryMenu.getCarried().isEmpty()) return;
        for (int i = 0; i < p.getInventory().getContainerSize(); ++i) {
            ItemStack stack = p.getInventory().getItem(i);
            if (stack.getItem() instanceof AncientGrimoireItem) {
                equip(p, stack);
                return;
            }
        }
    }
    public static void equip(ServerPlayer p, ItemStack stack) {
        if (p.isSpectator() || equipped(p) || !(stack.getItem() instanceof AncientGrimoireItem)) return;
        data(p).put(KEY, stack.split(1).save(new CompoundTag()));
        p.getInventory().setChanged();
        p.inventoryMenu.broadcastChanges();
        sync(p);
    }
    private static void retrieve(ServerPlayer p) {
        if (!equipped(p) || p.isSpectator() || !p.isAlive() || CastingManager.isPlayerCasting(p.getUUID())) return;
        ItemStack stored = ItemStack.of(data(p).getCompound(KEY));
        int index = p.getInventory().getFreeSlot();
        if (index < 0 || !(stored.getItem() instanceof AncientGrimoireItem)) {
            p.displayClientMessage(Component.translatable("grimoire.slot.full"), true);
            return;
        }
        data(p).remove(KEY);
        data(p).putBoolean(MANUAL, true);
        p.getInventory().setItem(index, stored);
        p.getInventory().setChanged();
        p.inventoryMenu.broadcastChanges();
        sync(p);
    }
    public record Status(boolean bound) {
        public static void encode(Status s, FriendlyByteBuf b) { b.writeBoolean(s.bound); }
        public static Status decode(FriendlyByteBuf b) { return new Status(b.readBoolean()); }
        public static void handle(Status s, Supplier<NetworkEvent.Context> context) {
            var c = context.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.grimoire.client.ClientCastingManager.setEquipped(s.bound)));
            c.setPacketHandled(true);
        }
    }
    public record Retrieve() {
        public static void encode(Retrieve r, FriendlyByteBuf b) {}
        public static Retrieve decode(FriendlyByteBuf b) { return new Retrieve(); }
        public static void handle(Retrieve r, Supplier<NetworkEvent.Context> context) {
            var c = context.get();
            c.enqueueWork(() -> { if(c.getSender()!=null) retrieve(c.getSender()); });
            c.setPacketHandled(true);
        }
    }
}
