package com.grimoire.client.gui;

import com.grimoire.client.ClientCastingManager;
import com.grimoire.client.ClientHunterData;
import com.grimoire.client.GrimoireKeybinds;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.network.HunterPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.registry.ModSounds;
import com.grimoire.spell.Spell;
import com.grimoire.spell.SpellRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Responsive 4-Slot Quick Magic Wheel (v0.5.0, Key: R).
 * Allows selecting any of the 4 mouse casting slots (LMB / RMB / M4 / M5 or custom keys)
 * and replacing its equipped spell directly on the fly!
 */
public final class SkillWheelScreen extends Screen {
    private int selectedSlot = 0;

    public SkillWheelScreen() {
        super(Component.translatable("grimoire.wheel.title"));
        this.selectedSlot = Math.max(0, Math.min(HunterProfile.CAST_SLOT_COUNT - 1, ClientHunterData.getProfile().getSelectedSlot()));
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        clearWidgets();
        HunterProfile profile = ClientHunterData.getProfile();
        boolean creative = minecraft != null && minecraft.player != null && minecraft.player.isCreative();

        int cx = this.width / 2;
        int cy = this.height / 2;
        int boxW = Math.max(82, Math.min(104, (this.width - 40) / 4));
        int boxH = 26;
        int rx = Math.max(66, Math.min(92, (this.width - boxW) / 4));
        int ry = Math.max(46, Math.min(62, this.height / 4));

        // 4 Quadrant Cast Slots: Top(0=LMB), Right(1=RMB), Bottom(2=M4), Left(3=M5)
        int[][] coords = {
                { cx - boxW / 2, cy - ry - boxH / 2 },
                { cx + rx - boxW / 2, cy - boxH / 2 },
                { cx - boxW / 2, cy + ry - boxH / 2 },
                { cx - rx - boxW / 2, cy - boxH / 2 }
        };

        for (int i = 0; i < HunterProfile.CAST_SLOT_COUNT; i++) {
            final int slotIdx = i;
            ResourceLocation sid = profile.getCastSlot(i);
            Component sName = sid != null
                    ? SpellRegistry.get(sid).map(s -> (Component) Component.translatable(s.getTranslationKey())).orElse(Component.literal(sid.getPath()))
                    : Component.translatable("grimoire.book.loadout.empty");
            Component btnLabel = Component.literal("[" + GrimoireKeybinds.shortSlotKeyLabel(i) + "] ").append(sName);

            int bx = Math.max(6, Math.min(this.width - boxW - 6, coords[i][0]));
            int by = Math.max(22, Math.min(this.height - boxH - 56, coords[i][1]));

            Button btn = Button.builder(btnLabel, b -> {
                selectedSlot = slotIdx;
                profile.setSelectedSlot(slotIdx);
                NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SSelectSkillSlotPacket(slotIdx));
                ClientCastingManager.triggerHudDisplay();
                playClick();
                rebuildWidgets();
            }).bounds(bx, by, boxW, boxH).build();
            btn.active = (slotIdx != selectedSlot);
            addRenderableWidget(btn);
        }

        // Bottom quick-assign strip of unlocked / creative-testable spells for instant slot replacement!
        List<Spell> availableSpells = new ArrayList<>();
        for (Spell sp : SpellRegistry.getOrderedList()) {
            if (profile.canCastSpell(sp.getId(), creative)) {
                availableSpells.add(sp);
            }
        }

        int stripY = Math.min(this.height - 46, cy + ry + 26);
        int perRow = Math.min(6, Math.max(3, (this.width - 24) / 70));
        int btnW = Math.min(72, Math.max(52, (this.width - 24 - (perRow - 1) * 4) / perRow));
        int rows = Math.max(1, (availableSpells.size() + perRow - 1) / perRow);
        if (stripY + rows * 20 > this.height - 6) {
            stripY = Math.max(20, this.height - rows * 20 - 8);
        }

        for (int i = 0; i < availableSpells.size(); i++) {
            Spell sp = availableSpells.get(i);
            int r = i / perRow;
            int c = i % perRow;
            int rowCount = Math.min(perRow, availableSpells.size() - r * perRow);
            int rowTotalW = rowCount * btnW + (rowCount - 1) * 4;
            int bx = (this.width - rowTotalW) / 2 + c * (btnW + 4);
            int by = stripY + r * 20;

            addRenderableWidget(Button.builder(Component.translatable(sp.getTranslationKey()), b -> {
                profile.setCastSlot(selectedSlot, sp.getId(), creative);
                NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SAssignSkillSlotPacket(selectedSlot, sp.getId()));
                ClientCastingManager.triggerHudDisplay();
                playClick();
                rebuildWidgets();
            }).bounds(bx, by, btnW, 18).build());
        }

        // Center Clear & Done buttons
        addRenderableWidget(Button.builder(Component.translatable("grimoire.book.loadout.clear"), b -> {
            profile.setCastSlot(selectedSlot, null, creative);
            NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SAssignSkillSlotPacket(selectedSlot, null));
            ClientCastingManager.triggerHudDisplay();
            playClick();
            rebuildWidgets();
        }).bounds(cx - 28, cy + 4, 56, 16).build());
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (GrimoireKeybinds.SKILL_WHEEL.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0x66080A12);

        int cx = this.width / 2;
        int cy = this.height / 2;
        g.drawCenteredString(font, Component.translatable("grimoire.wheel.title"), cx, 10, 0xF0DFB6);
        g.fill(cx - 42, cy - 22, cx + 42, cy + 24, 0xCC131622);
        g.fill(cx - 42, cy - 22, cx + 42, cy - 21, 0xAAC59B49);
        g.fill(cx - 42, cy + 23, cx + 42, cy + 24, 0xAAC59B49);

        g.drawCenteredString(font,
                Component.translatable("grimoire.wheel.editing_slot", GrimoireKeybinds.shortSlotKeyLabel(selectedSlot)),
                cx, cy - 14, 0x9AD8FF);

        super.render(g, mouseX, mouseY, partialTick);
    }

    private static void playClick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PAGE_TURN.get(), 1.2F, 0.45F));
        }
    }
}
