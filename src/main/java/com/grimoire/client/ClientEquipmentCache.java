package com.grimoire.client;

import com.grimoire.equipment.AppearanceMode;
import com.grimoire.equipment.MagicEquipSlot;
import com.grimoire.network.HunterPackets;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side visual cache of remote & local players' Magic Equipment stacks and AppearanceMode (v0.5.0).
 */
public final class ClientEquipmentCache {
    public record PlayerVisualState(AppearanceMode appearanceMode, boolean phaseShifted, ItemStack[] stacks) {
        public ItemStack getStack(MagicEquipSlot slot) {
            int i = slot.getIndex();
            return (stacks != null && i >= 0 && i < stacks.length && stacks[i] != null) ? stacks[i] : ItemStack.EMPTY;
        }
    }

    private static final Map<Integer, PlayerVisualState> BY_ENTITY_ID = new ConcurrentHashMap<>();

    private ClientEquipmentCache() {}

    public static void update(HunterPackets.S2CPlayerEquipmentVisualPacket pkt) {
        if (pkt == null) return;
        BY_ENTITY_ID.put(pkt.entityId(), new PlayerVisualState(
                AppearanceMode.byOrdinal(pkt.appearanceOrdinal()),
                pkt.phaseShifted(),
                pkt.stacks()
        ));
    }

    public static PlayerVisualState get(int entityId) {
        return BY_ENTITY_ID.get(entityId);
    }

    public static void clear() {
        BY_ENTITY_ID.clear();
    }
}
