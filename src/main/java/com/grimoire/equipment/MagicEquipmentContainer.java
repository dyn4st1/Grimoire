package com.grimoire.equipment;

import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterProfile;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Authoritative 4-slot container bridging MagicEquipmentMenu with HunterProfile.MagicEquipmentData (v0.5.0).
 * Validates item slot types strictly on server and persists + broadcasts updates immediately on every change.
 */
public final class MagicEquipmentContainer extends SimpleContainer {
    @Nullable
    private final ServerPlayer serverOwner;
    private boolean loading = false;

    public MagicEquipmentContainer(@Nullable ServerPlayer serverOwner) {
        super(MagicEquipSlot.COUNT);
        this.serverOwner = serverOwner;
        if (serverOwner != null) {
            reloadFromProfile();
        }
    }

    public void reloadFromProfile() {
        if (serverOwner == null) return;
        loading = true;
        try {
            MagicEquipmentData data = HunterDataManager.getProfile(serverOwner).getEquipment();
            for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
                setItem(i, data.getStack(i).copy());
            }
        } finally {
            loading = false;
        }
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean canPlaceItem(int index, @NotNull ItemStack stack) {
        if (index < 0 || index >= MagicEquipSlot.COUNT) return false;
        return MagicEquipmentItem.isValidForSlot(stack, MagicEquipSlot.byIndex(index));
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (loading || serverOwner == null) return;
        HunterProfile profile = HunterDataManager.getProfile(serverOwner);
        MagicEquipmentData data = profile.getEquipment();
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            ItemStack st = getItem(i);
            if (!st.isEmpty() && !canPlaceItem(i, st)) {
                // Reject illegal item cleanly back to player inventory
                setItem(i, ItemStack.EMPTY);
                serverOwner.getInventory().placeItemBackInInventory(st);
                data.setStack(i, ItemStack.EMPTY);
            } else {
                data.setStack(i, st);
            }
        }
        HunterDataManager.saveAndSync(serverOwner, profile);
        MagicEquipmentManager.onEquipmentChanged(serverOwner);
    }
}
