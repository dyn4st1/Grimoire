package com.grimoire.client.gui;

import com.grimoire.client.ClientHunterData;
import com.grimoire.equipment.AppearanceMode;
import com.grimoire.equipment.MagicEquipSlot;
import com.grimoire.equipment.MagicEquipmentData;
import com.grimoire.equipment.MagicEquipmentItem;
import com.grimoire.equipment.MagicEquipmentMenu;
import com.grimoire.network.HunterPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * Real container-backed Magic Equipment Screen (v0.5.0).
 * Displays the 4 independent magic equipment slots (separate from vanilla armor),
 * live 3D player preview, stat & passive cooldown overview, and AppearanceMode toggle
 * (VANILLA / MAGIC / HIDDEN — strictly visual, never affects stats!).
 */
public final class MagicEquipmentScreen extends AbstractContainerScreen<MagicEquipmentMenu> {
    public MagicEquipmentScreen(MagicEquipmentMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 248;
        this.imageHeight = 216;
    }

    @Override
    protected void init() {
        super.init();
        int x0 = this.leftPos;
        int y0 = this.topPos;

        addRenderableWidget(Button.builder(appearanceLabel(), b -> {
            MagicEquipmentData data = ClientHunterData.getProfile().getEquipment();
            AppearanceMode next = data.getAppearanceMode().next();
            data.setAppearanceMode(next);
            NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SSetAppearanceModePacket(next.getOrdinalId()));
            b.setMessage(appearanceLabel());
            playClick();
        }).bounds(x0 + 114, y0 + 102, 122, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("grimoire.equip.back_book"), b -> {
            onClose();
            if (minecraft != null) {
                minecraft.setScreen(new GrimoireBookScreen(GrimoireBookScreen.Page.HUNTER));
            }
        }).bounds(x0 + 186, y0 + 188, 52, 18).build());
    }

    private Component appearanceLabel() {
        AppearanceMode mode = ClientHunterData.getProfile().getEquipment().getAppearanceMode();
        return Component.translatable("grimoire.equip.appearance_btn", mode.getDisplayName());
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x0 = this.leftPos;
        int y0 = this.topPos;

        // Classical codex frame
        g.fill(x0 - 3, y0 - 3, x0 + imageWidth + 3, y0 + imageHeight + 3, 0xFF281A13);
        g.fill(x0 - 2, y0 - 2, x0 + imageWidth + 2, y0 - 1, 0xFFC59B49);
        g.fill(x0 - 2, y0 + imageHeight + 1, x0 + imageWidth + 2, y0 + imageHeight + 2, 0xFFC59B49);
        g.fill(x0, y0, x0 + imageWidth, y0 + imageHeight, 0xFFEDE2C8);

        // Header divider
        g.fill(x0 + 10, y0 + 20, x0 + imageWidth - 10, y0 + 21, 0x809C7B41);
        g.drawString(font, Component.translatable("grimoire.equip.screen_title"), x0 + 12, y0 + 8, 0x3A2416, false);

        // 4 independent Magic Equipment slot boxes + labels
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            int sx = x0 + 22;
            int sy = y0 + 28 + i * 24;
            g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF3A2A1E);
            g.fill(sx, sy, sx + 16, sy + 16, 0xFFD2C4A5);
            g.drawString(font, MagicEquipSlot.byIndex(i).getDisplayName(), sx + 22, sy + 4, 0x4A3520, false);
        }

        // Player live 3D model preview box (middle)
        int previewX = x0 + 62;
        int previewY = y0 + 28;
        int previewW = 46;
        int previewH = 92;
        g.fill(previewX, previewY, previewX + previewW, previewY + previewH, 0xFF1A1D29);
        drawOutline(g, previewX, previewY, previewX + previewW, previewY + previewH, 0xAAC59B49);
        if (minecraft != null && minecraft.player != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    g, previewX + previewW / 2, previewY + previewH - 10, 32,
                    (float) (previewX + previewW / 2) - mouseX,
                    (float) (previewY + 34) - mouseY,
                    minecraft.player
            );
        }

        // Right stats & passives summary card
        int cardX = x0 + 114;
        int cardY = y0 + 28;
        int cardW = 122;
        int cardH = 70;
        g.fill(cardX, cardY, cardX + cardW, cardY + cardH, 0xFFE3D6B8);
        drawOutline(g, cardX, cardY, cardX + cardW, cardY + cardH, 0x809C7B41);

        MagicEquipmentData data = ClientHunterData.getProfile().getEquipment();
        double armor = 0, tough = 0, hp = 0;
        int curY = cardY + 5;
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            ItemStack st = menu.getSlot(i).getItem();
            if (st.getItem() instanceof MagicEquipmentItem gear) {
                armor += gear.getSpec().bonusArmor();
                tough += gear.getSpec().bonusToughness();
                hp += gear.getSpec().bonusMaxHealth();
            }
        }
        g.drawString(font, Component.translatable("grimoire.equip.stats_line",
                String.format("%.1f", armor), String.format("%.1f", tough), String.format("%.0f", hp)),
                cardX + 4, curY, 0x3A2416, false);
        curY += 12;

        // Active passives & server-synced cooldown timers
        for (int i = 0; i < MagicEquipSlot.COUNT && curY < cardY + cardH - 10; i++) {
            ItemStack st = menu.getSlot(i).getItem();
            if (st.getItem() instanceof MagicEquipmentItem gear && gear.getSpec().passiveNameKey() != null) {
                String pName = Component.translatable(gear.getSpec().passiveNameKey()).getString();
                int cdTicks = data.getSyncedRemainingTicks(gear.getSpec().cooldownGroupId());
                String line = cdTicks > 0
                        ? ("• " + pName + " (" + String.format("%.0fs", cdTicks / 20.0F) + ")")
                        : ("✦ " + pName);
                g.drawString(font, line, cardX + 4, curY, cdTicks > 0 ? 0x912E2E : 0x265E40, false);
                curY += 11;
            }
        }

        // Player Inventory 27+9 slot backgrounds
        g.fill(x0 + 14, y0 + 125, x0 + 184, y0 + 126, 0x809C7B41);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBg(g, x0 + 18 + col * 18, y0 + 132 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlotBg(g, x0 + 18 + col * 18, y0 + 190);
        }
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics g, int mouseX, int mouseY) {
        // Rendered cleanly inside renderBg
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    private static void drawSlotBg(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF8C7A5B);
        g.fill(x, y, x + 16, y + 16, 0xFFD9CCA8);
    }

    private static void drawOutline(GuiGraphics g, int x0, int y0, int x1, int y1, int argb) {
        g.fill(x0, y0, x1, y0 + 1, argb);
        g.fill(x0, y1 - 1, x1, y1, argb);
        g.fill(x0, y0, x0 + 1, y1, argb);
        g.fill(x1 - 1, y0, x1, y1, argb);
    }

    private static void playClick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PAGE_TURN.get(), 1.1F, 0.5F));
        }
    }
}
