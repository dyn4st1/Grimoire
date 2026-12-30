package com.grimoire.equipment;

import com.grimoire.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Real Forge AbstractContainerMenu for the 4 independent Magic Equipment slots + player inventory (v0.5.0).
 * Supports drag-and-drop, Shift-Click equip/unequip, and strict server-authoritative item type validation.
 */
public final class MagicEquipmentMenu extends AbstractContainerMenu {
    private final MagicEquipmentContainer gearContainer;

    /** Client constructor invoked by Forge IForgeMenuType.create */
    public MagicEquipmentMenu(int containerId, Inventory playerInv, FriendlyByteBuf ignored) {
        this(containerId, playerInv, new MagicEquipmentContainer(null));
    }

    /** Server constructor */
    public MagicEquipmentMenu(int containerId, Inventory playerInv, ServerPlayer serverPlayer) {
        this(containerId, playerInv, new MagicEquipmentContainer(serverPlayer));
    }

    private MagicEquipmentMenu(int containerId, Inventory playerInv, MagicEquipmentContainer gearContainer) {
        super(ModMenus.MAGIC_EQUIPMENT_MENU.get(), containerId);
        this.gearContainer = gearContainer;

        // 4 independent Magic Equipment slots arranged vertically on left card (x=22, y=28 + i*24)
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            final MagicEquipSlot equipSlot = MagicEquipSlot.byIndex(i);
            addSlot(new MagicGearSlot(gearContainer, i, 22, 28 + i * 24, equipSlot));
        }

        // Standard 27-slot player inventory (x=18, y=132)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, 18 + col * 18, 132 + row * 18));
            }
        }
        // Standard 9-slot player hotbar (x=18, y=190)
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, 18 + col * 18, 190));
        }
    }

    public MagicEquipmentContainer getGearContainer() {
        return gearContainer;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return player.isAlive() && !player.isSpectator();
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int slotIndex) {
        Slot slot = this.slots.get(slotIndex);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack source = slot.getItem();
        ItemStack copy = source.copy();

        if (slotIndex < MagicEquipSlot.COUNT) {
            // Move from magic gear slot -> player inventory
            if (!moveItemStackTo(source, MagicEquipSlot.COUNT, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Move from player inventory -> matching magic gear slot
            if (source.getItem() instanceof MagicEquipmentItem gear) {
                int targetSlot = gear.getSlot().getIndex();
                if (!moveItemStackTo(source, targetSlot, targetSlot + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // Swap between main inventory and hotbar
                int hotbarStart = MagicEquipSlot.COUNT + 27;
                if (slotIndex < hotbarStart) {
                    if (!moveItemStackTo(source, hotbarStart, this.slots.size(), false)) return ItemStack.EMPTY;
                } else {
                    if (!moveItemStackTo(source, MagicEquipSlot.COUNT, hotbarStart, false)) return ItemStack.EMPTY;
                }
            }
        }

        if (source.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, source);
        return copy;
    }

    private static final class MagicGearSlot extends Slot {
        private final MagicEquipSlot targetSlot;

        MagicGearSlot(Container container, int index, int x, int y, MagicEquipSlot targetSlot) {
            super(container, index, x, y);
            this.targetSlot = targetSlot;
        }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            return MagicEquipmentItem.isValidForSlot(stack, targetSlot);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
