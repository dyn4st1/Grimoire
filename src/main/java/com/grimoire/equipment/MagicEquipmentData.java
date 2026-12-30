package com.grimoire.equipment;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persistent NBT-backed storage for a player's 4 independent Magic Equipment slots,
 * visual AppearanceMode, and server-authoritative passive cooldowns (v0.5.0).
 *
 * Passive cooldowns are keyed by ability/group ID against Overworld gameTime so they
 * NEVER reset on unequip/re-equip, appearance switching, dimension travel, or relogging!
 */
public final class MagicEquipmentData {
    private final ItemStack[] slots = new ItemStack[MagicEquipSlot.COUNT];
    private AppearanceMode appearanceMode = AppearanceMode.MAGIC;

    // Server-authoritative cooldown end tick (relative to Overworld gameTime, monotonic across saves)
    private final Map<String, Long> cooldownEndTicks = new LinkedHashMap<>();
    // Client display mirror of remaining cooldown ticks at sync time
    private final Map<String, Integer> syncedRemainingTicks = new LinkedHashMap<>();

    public MagicEquipmentData() {
        // Keep slots null when empty so pure JUnit unit tests never trigger ItemStack.<clinit> Bootstrap!
    }

    public ItemStack getStack(MagicEquipSlot slot) {
        return getStack(slot.getIndex());
    }

    public ItemStack getStack(int index) {
        if (index < 0 || index >= MagicEquipSlot.COUNT) return ItemStack.EMPTY;
        return slots[index] != null ? slots[index] : ItemStack.EMPTY;
    }

    public boolean isSlotEmpty(int index) {
        if (index < 0 || index >= MagicEquipSlot.COUNT) return true;
        return slots[index] == null || slots[index].isEmpty();
    }

    public void setStack(MagicEquipSlot slot, ItemStack stack) {
        setStack(slot.getIndex(), stack);
    }

    public void setStack(int index, ItemStack stack) {
        if (index < 0 || index >= MagicEquipSlot.COUNT) return;
        slots[index] = (stack == null || stack.isEmpty()) ? null : stack.copy();
    }

    public void clearAllSlots() {
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            slots[i] = null;
        }
    }

    public AppearanceMode getAppearanceMode() {
        return appearanceMode;
    }

    public void setAppearanceMode(AppearanceMode mode) {
        this.appearanceMode = mode != null ? mode : AppearanceMode.MAGIC;
    }

    // ---- Server-authoritative passive cooldowns (immune to unequip/re-equip/relog!) ----

    public boolean isPassiveOnCooldown(String groupId, long overworldGameTime) {
        return getRemainingCooldownTicks(groupId, overworldGameTime) > 0;
    }

    public int getRemainingCooldownTicks(String groupId, long overworldGameTime) {
        if (groupId == null || groupId.isEmpty()) return 0;
        Long end = cooldownEndTicks.get(groupId);
        if (end == null) return 0;
        long rem = end - overworldGameTime;
        if (rem <= 0L) {
            cooldownEndTicks.remove(groupId);
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, rem);
    }

    public void startPassiveCooldown(String groupId, long overworldGameTime, int durationTicks) {
        if (groupId == null || groupId.isEmpty() || durationTicks <= 0) return;
        cooldownEndTicks.put(groupId, overworldGameTime + durationTicks);
    }

    public Map<String, Long> getCooldownEndTicks() {
        return Collections.unmodifiableMap(cooldownEndTicks);
    }

    public int getSyncedRemainingTicks(String groupId) {
        return groupId != null ? syncedRemainingTicks.getOrDefault(groupId, 0) : 0;
    }

    public Map<String, Integer> getSyncedRemainingMap() {
        return Collections.unmodifiableMap(syncedRemainingTicks);
    }

    public void populateSyncedCooldowns(long overworldGameTime) {
        syncedRemainingTicks.clear();
        cooldownEndTicks.entrySet().removeIf(e -> e.getValue() <= overworldGameTime);
        for (var e : cooldownEndTicks.entrySet()) {
            long rem = e.getValue() - overworldGameTime;
            if (rem > 0L) {
                syncedRemainingTicks.put(e.getKey(), (int) Math.min(Integer.MAX_VALUE, rem));
            }
        }
    }

    public MagicEquipmentData copy() {
        MagicEquipmentData c = new MagicEquipmentData();
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            c.slots[i] = (slots[i] != null && !slots[i].isEmpty()) ? slots[i].copy() : null;
        }
        c.appearanceMode = this.appearanceMode;
        c.cooldownEndTicks.putAll(this.cooldownEndTicks);
        c.syncedRemainingTicks.putAll(this.syncedRemainingTicks);
        return c;
    }

    // ---- NBT Serialization ----

    public CompoundTag toNbt() {
        CompoundTag tag = new CompoundTag();
        tag.putString("AppearanceMode", appearanceMode.getId());

        ListTag itemsTag = new ListTag();
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            CompoundTag slotTag = new CompoundTag();
            slotTag.putInt("Slot", i);
            if (slots[i] != null && !slots[i].isEmpty()) {
                slots[i].save(slotTag);
            }
            itemsTag.add(slotTag);
        }
        tag.put("Items", itemsTag);

        CompoundTag cdTag = new CompoundTag();
        for (var e : cooldownEndTicks.entrySet()) {
            cdTag.putLong(e.getKey(), e.getValue());
        }
        tag.put("PassiveCooldownEnds", cdTag);
        return tag;
    }

    public static MagicEquipmentData fromNbt(CompoundTag tag) {
        MagicEquipmentData data = new MagicEquipmentData();
        if (tag == null || tag.isEmpty()) return data;

        data.appearanceMode = AppearanceMode.byId(tag.getString("AppearanceMode"));

        ListTag itemsTag = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < itemsTag.size(); i++) {
            CompoundTag slotTag = itemsTag.getCompound(i);
            int idx = slotTag.getInt("Slot");
            if (idx >= 0 && idx < MagicEquipSlot.COUNT && slotTag.contains("id", Tag.TAG_STRING)) {
                ItemStack loaded = ItemStack.of(slotTag);
                data.slots[idx] = (loaded != null && !loaded.isEmpty()) ? loaded : null;
            }
        }

        CompoundTag cdTag = tag.getCompound("PassiveCooldownEnds");
        for (String key : cdTag.getAllKeys()) {
            long end = cdTag.getLong(key);
            if (end > 0L) {
                data.cooldownEndTicks.put(key, end);
            }
        }
        return data;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(appearanceMode.getOrdinalId());
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            buf.writeItem(getStack(i));
        }
        buf.writeVarInt(syncedRemainingTicks.size());
        for (var e : syncedRemainingTicks.entrySet()) {
            buf.writeUtf(e.getKey(), 64);
            buf.writeVarInt(e.getValue());
        }
    }

    public static MagicEquipmentData decode(FriendlyByteBuf buf) {
        MagicEquipmentData data = new MagicEquipmentData();
        data.appearanceMode = AppearanceMode.byOrdinal(buf.readVarInt());
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            ItemStack st = buf.readItem();
            data.slots[i] = (st != null && !st.isEmpty()) ? st : null;
        }
        int cdCount = Math.min(32, Math.max(0, buf.readVarInt()));
        for (int i = 0; i < cdCount; i++) {
            String key = buf.readUtf(64);
            int rem = buf.readVarInt();
            if (rem > 0) data.syncedRemainingTicks.put(key, rem);
        }
        return data;
    }
}
