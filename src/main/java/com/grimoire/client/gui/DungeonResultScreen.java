package com.grimoire.client.gui;

import com.grimoire.dungeon.DungeonDefinition;
import com.grimoire.dungeon.DungeonRegistry;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.network.HunterPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.spell.SpellRegistry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

/**
 * Concise classical settlement screen displayed upon clearing an E-rank dungeon or Promotion Trial (v0.4.1).
 * Lists newly unlocked spells, XP, items received, overflow pending items, and safe return controls.
 */
public final class DungeonResultScreen extends Screen {
    private final HunterPackets.S2CDungeonResultPacket result;

    public DungeonResultScreen(HunterPackets.S2CDungeonResultPacket result) {
        super(Component.translatable("grimoire.result.title"));
        this.result = result;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        clearWidgets();
        int panelW = Math.min(286, this.width - 24);
        int panelH = Math.min(204, this.height - 32);
        int x0 = (this.width - panelW) / 2;
        int y0 = (this.height - panelH) / 2;

        int btnY = y0 + panelH - 28;
        int btnW = (panelW - 30) / 2;

        if (result.queuedOverflowCount() > 0) {
            addRenderableWidget(Button.builder(Component.translatable("grimoire.book.hunter.claim_pending_short"), b -> {
                NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SClaimPendingRewardsPacket());
                b.active = false;
            }).bounds(x0 + 12, btnY - 24, panelW - 24, 20).build());
        }

        addRenderableWidget(Button.builder(Component.translatable("grimoire.result.return_world"), b -> {
            NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SLeaveDungeonPacket());
            onClose();
        }).bounds(x0 + 12, btnY, btnW, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("grimoire.result.stay"), b -> onClose())
                .bounds(x0 + 18 + btnW, btnY, btnW, 20).build());
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0x88070910);

        int panelW = Math.min(286, this.width - 24);
        int panelH = Math.min(204, this.height - 32);
        int x0 = (this.width - panelW) / 2;
        int y0 = (this.height - panelH) / 2;

        // Classical leather & parchment plaque
        g.fill(x0 - 3, y0 - 3, x0 + panelW + 3, y0 + panelH + 3, 0xFF281A13);
        g.fill(x0 - 2, y0 - 2, x0 + panelW + 2, y0 - 1, 0xFFC59B49);
        g.fill(x0 - 2, y0 + panelH + 1, x0 + panelW + 2, y0 + panelH + 2, 0xFFC59B49);
        g.fill(x0, y0, x0 + panelW, y0 + panelH, 0xFFEDE2C8);
        g.fill(x0 + 10, y0 + 28, x0 + panelW - 10, y0 + 29, 0x809C7B41);

        DungeonDefinition def = DungeonRegistry.getById(result.dungeonId()).orElse(null);
        Component dName = def != null ? def.getDisplayName() : Component.literal(result.dungeonId().getPath());
        Component header = result.isTrial()
                ? Component.translatable("grimoire.result.header_trial")
                : Component.translatable(result.firstClear() ? "grimoire.result.header_first" : "grimoire.result.header_repeat", dName);
        g.drawCenteredString(font, header, x0 + panelW / 2, y0 + 12, 0x3A2416);

        int curY = y0 + 36;
        if (result.isTrial()) {
            g.drawString(font, Component.translatable("grimoire.result.trial_passed"), x0 + 14, curY, 0x226840, false);
            curY += 15;
        }
        if (result.unlockedSpellId() != null) {
            Component sName = SpellRegistry.get(result.unlockedSpellId())
                    .map(s -> (Component) Component.translatable(s.getTranslationKey()))
                    .orElse(Component.literal(result.unlockedSpellId().getPath()));
            g.drawString(font, Component.translatable("grimoire.result.new_spell", sName), x0 + 14, curY, 0x1E5A82, false);
            curY += 15;
        }

        g.drawString(font, Component.translatable("grimoire.result.xp", result.xpGranted()), x0 + 14, curY, 0x4E3622, false);
        curY += 14;

        g.drawString(font, Component.translatable("grimoire.result.items_header"), x0 + 14, curY, 0x3A2416, false);
        curY += 12;
        for (HunterProfile.PendingItemReward r : result.itemsGranted()) {
            Item item = ForgeRegistries.ITEMS.getValue(r.itemId());
            Component iName = item != null ? item.getDescription() : Component.literal(r.itemId().getPath());
            g.drawString(font, Component.literal("• ").append(iName).append(" ×" + r.count()), x0 + 20, curY, 0x4A3520, false);
            curY += 11;
            if (curY > y0 + panelH - 58) break;
        }

        if (result.queuedOverflowCount() > 0) {
            g.drawWordWrap(font, Component.translatable("grimoire.result.overflow_note", result.queuedOverflowCount()),
                    x0 + 14, y0 + panelH - 64, panelW - 28, 0x912E2E);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }
}
