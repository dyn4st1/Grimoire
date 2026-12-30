package com.grimoire.client.gui;

import com.grimoire.client.ClientCastingManager;
import com.grimoire.client.ClientHunterData;
import com.grimoire.client.GrimoireConfigScreen;
import com.grimoire.client.GrimoireKeybinds;
import com.grimoire.config.ClientConfig;
import com.grimoire.dungeon.DungeonDefinition;
import com.grimoire.dungeon.DungeonRegistry;
import com.grimoire.dungeon.DungeonRewardProfile;
import com.grimoire.economy.ExchangeRegistry;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.hunter.HunterRank;
import com.grimoire.network.HunterPackets;
import com.grimoire.network.NetworkHandler;
import com.grimoire.quest.QuestId;
import com.grimoire.registry.ModItems;
import com.grimoire.registry.ModSounds;
import com.grimoire.spell.CastType;
import com.grimoire.spell.Spell;
import com.grimoire.spell.SpellDefinition;
import com.grimoire.spell.SpellEvolutionRegistry;
import com.grimoire.spell.SpellMasteryData;
import com.grimoire.spell.SpellMasteryRules;
import com.grimoire.spell.SpellRegistry;
import com.grimoire.spell.WorldSeveranceSpell;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Responsive classical twin-page Ancient Grimoire Hub (v0.5.0, Key: B).
 *
 * Clean, uncluttered 6-tab organization covering every v0.5.0 feature:
 * 1. HUNTER  — Hunter Crest, Chapter 1 quests, 3-distinct-dungeon & E->D Trial / Promotion
 * 2. SPELLS  — Spell List, Mastery Lv.1..5 upgrade via XP Crystals, & Evolution Roadmap Codex
 * 3. LOADOUT — 4-Slot Mouse Casting Bar (LMB / RMB / M4 / M5 or custom keys)
 * 4. DUNGEONS— E-Rank Dungeons, Promotion Trial, & D-Rank Abyssal Vein with reward previews
 * 5. EXCHANGE— Grimoire Material Exchange Store (Fallen Realm Crystals -> XP Crystals & Potions)
 * 6. EQUIP   — Opens the real container-backed independent 4-slot Magic Equipment screen
 */
public final class GrimoireBookScreen extends Screen {
    public enum Page {
        HUNTER("grimoire.book.tab.hunter"),
        SPELLS("grimoire.book.tab.spells"),
        LOADOUT("grimoire.book.tab.loadout"),
        DUNGEONS("grimoire.book.tab.dungeons"),
        EXCHANGE("grimoire.book.tab.exchange");

        private final String key;
        Page(String key) { this.key = key; }
        public Component getLabel() { return Component.translatable(key); }
    }

    private static final int SPELLS_PER_PAGE = 5;
    private static final int LOADOUT_SPELLS_PER_PAGE = 4;
    private static final int OFFERS_PER_PAGE = 5;

    private Page currentPage;
    private int selectedLoadoutSlot = 0;
    private int selectedSpellIndex = 0;
    private int spellListPage = 0;
    private int loadoutSpellPage = 0;
    private int selectedDungeonIndex = 0;
    private int selectedOfferIndex = 0;
    private int offerPage = 0;
    private boolean showCodexRoadmap = false;

    public GrimoireBookScreen() { this(Page.HUNTER); }

    public GrimoireBookScreen(Page initialPage) {
        super(Component.translatable("grimoire.book.title"));
        this.currentPage = initialPage != null ? initialPage : Page.HUNTER;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private int bookW() { return Math.max(304, Math.min(380, this.width - 18)); }
    private int bookH() { return Math.max(192, Math.min(230, this.height - 52)); }
    private int leftX() { return (this.width - bookW()) / 2; }
    private int topY() { return Math.max(26, (this.height - bookH()) / 2); }
    private int halfW() { return bookW() / 2; }

    @Override
    protected void init() {
        clearWidgets();
        int bw = bookW(), bh = bookH(), bx = leftX(), by = topY();

        // 5 Book Pages + 6th Top Bookmark Tab directly opening Magic Equipment container
        Page[] pages = Page.values();
        int totalTabs = pages.length + 1;
        int tabGap = 2;
        int tabW = Math.max(46, (bw - 12 - tabGap * (totalTabs - 1)) / totalTabs);
        int tabStartX = bx + 6;

        for (int i = 0; i < pages.length; i++) {
            final Page p = pages[i];
            int tx = tabStartX + i * (tabW + tabGap);
            Button tabBtn = Button.builder(p.getLabel(), b -> {
                if (this.currentPage != p) {
                    this.currentPage = p;
                    playPageTurnSound();
                    rebuildWidgets();
                }
            }).bounds(tx, by - 20, tabW, 18).build();
            tabBtn.active = (p != currentPage);
            addRenderableWidget(tabBtn);
        }

        // 6th Tab: Magic Equipment (opens container screen)
        int eqTabX = tabStartX + pages.length * (tabW + tabGap);
        addRenderableWidget(Button.builder(Component.translatable("grimoire.book.tab.equipment"), b -> {
            playPageTurnSound();
            NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SOpenMagicEquipmentPacket());
        }).bounds(eqTabX, by - 20, tabW, 18).build());

        // Footer controls: Pending Vault + Settings + Done
        int footerY = Math.min(this.height - 20, by + bh + 4);
        addRenderableWidget(Button.builder(Component.translatable("grimoire.book.btn.settings"), b -> {
            if (minecraft != null) minecraft.setScreen(new GrimoireConfigScreen(this));
        }).bounds(bx + bw - 122, footerY, 62, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(bx + bw - 56, footerY, 56, 18).build());

        int pendingN = ClientHunterData.getProfile().getPendingRewardTotalStacks();
        if (pendingN > 0) {
            addRenderableWidget(Button.builder(Component.translatable("grimoire.book.hunter.claim_pending", pendingN), b -> {
                NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SClaimPendingRewardsPacket());
                playPageTurnSound();
            }).bounds(bx, footerY, 130, 18).build());
        }

        switch (currentPage) {
            case HUNTER -> initHunterPage(bx, by, bw, bh);
            case SPELLS -> initSpellsPage(bx, by, bw, bh);
            case LOADOUT -> initLoadoutPage(bx, by, bw, bh);
            case DUNGEONS -> initDungeonsPage(bx, by, bw, bh);
            case EXCHANGE -> initExchangePage(bx, by, bw, bh);
        }
    }

    private void initHunterPage(int bx, int by, int bw, int bh) {
        HunterProfile p = ClientHunterData.getProfile();
        int rightX = bx + halfW() + 12;
        int colW = halfW() - 26;
        int bottomBtnY = by + bh - 26;

        if (p.canPromoteToD()) {
            addRenderableWidget(Button.builder(Component.translatable("grimoire.book.hunter.promote_d"), b -> {
                NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SPromoteHunterPacket());
                playPageTurnSound();
            }).bounds(rightX, bottomBtnY, colW, 18).build());
        } else if (p.isPromotionTrialDUnlocked() && !p.isPromotionTrialDCompleted()) {
            addRenderableWidget(Button.builder(Component.translatable("grimoire.book.hunter.start_trial"), b -> {
                NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SEnterPromotionTrialPacket());
                onClose();
            }).bounds(rightX, bottomBtnY, colW, 18).build());
        }

        if (p.getActiveDungeonId() != null) {
            addRenderableWidget(Button.builder(Component.translatable("grimoire.book.dungeon.leave"), b -> {
                NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SLeaveDungeonPacket());
                onClose();
            }).bounds(bx + 14, bottomBtnY, halfW() - 26, 18).build());
        }
    }

    private void initSpellsPage(int bx, int by, int bw, int bh) {
        List<Spell> spells = SpellRegistry.getOrderedList();
        int maxPage = Math.max(0, (spells.size() - 1) / SPELLS_PER_PAGE);
        spellListPage = Math.max(0, Math.min(maxPage, spellListPage));
        int start = spellListPage * SPELLS_PER_PAGE;
        int end = Math.min(spells.size(), start + SPELLS_PER_PAGE);
        int colW = halfW() - 26;
        int rightX = bx + halfW() + 12;
        int rightColW = halfW() - 26;
        int rowStep = Math.min(25, (bh - 66) / SPELLS_PER_PAGE);

        for (int i = start; i < end; i++) {
            final int idx = i;
            Spell spell = spells.get(i);
            HunterProfile prof = ClientHunterData.getProfile();
            boolean unlocked = prof.isSpellUnlocked(spell.getId());
            int lv = prof.getMastery().getLevel(spell.getId());
            String prefix = unlocked ? ("Lv." + lv + " ") : "✖ ";
            Component lbl = Component.literal(prefix).append(Component.translatable(spell.getTranslationKey()));
            Button btn = Button.builder(lbl, b -> {
                selectedSpellIndex = idx;
                playPageTurnSound();
                rebuildWidgets();
            }).bounds(bx + 14, by + 35 + (i - start) * rowStep, colW, Math.min(20, rowStep - 2)).build();
            btn.active = (idx != selectedSpellIndex);
            addRenderableWidget(btn);
        }

        int navY = by + bh - 26;
        Button prev = Button.builder(Component.literal("◀"), b -> {
            spellListPage = Math.max(0, spellListPage - 1);
            playPageTurnSound();
            rebuildWidgets();
        }).bounds(bx + 14, navY, 26, 18).build();
        prev.active = spellListPage > 0;
        addRenderableWidget(prev);

        Button next = Button.builder(Component.literal("▶"), b -> {
            spellListPage = Math.min(maxPage, spellListPage + 1);
            playPageTurnSound();
            rebuildWidgets();
        }).bounds(bx + 14 + colW - 26, navY, 26, 18).build();
        next.active = spellListPage < maxPage;
        addRenderableWidget(next);

        // Right page: toggle between Details/Upgrade vs Evolution Roadmap Codex
        if (!spells.isEmpty()) {
            Spell sel = spells.get(Math.min(selectedSpellIndex, spells.size() - 1));
            addRenderableWidget(Button.builder(
                    Component.translatable(showCodexRoadmap ? "grimoire.book.spells.view_stats" : "grimoire.book.spells.view_roadmap"),
                    b -> {
                        showCodexRoadmap = !showCodexRoadmap;
                        playPageTurnSound();
                        rebuildWidgets();
                    }
            ).bounds(rightX + rightColW - 58, by + 11, 58, 15).build());

            HunterProfile prof = ClientHunterData.getProfile();
            boolean unlocked = prof.isSpellUnlocked(sel.getId());
            boolean canUpgrade = unlocked
                    && !WorldSeveranceSpell.ID.equals(sel.getId())
                    && prof.getMastery().getLevel(sel.getId()) < SpellMasteryData.MAX_LEVEL;

            if (!showCodexRoadmap && canUpgrade) {
                int halfBtn = (rightColW - 4) / 2;
                boolean lesserAllowed = sel.getDefinition().requiredRank() == HunterRank.E;
                Button bLesser = Button.builder(Component.translatable("grimoire.book.spells.use_lesser_xp"), b -> {
                    NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SApplySpellXpPacket(sel.getId(), false));
                    playPageTurnSound();
                }).bounds(rightX, navY, halfBtn, 18).build();
                bLesser.active = lesserAllowed;
                addRenderableWidget(bLesser);

                addRenderableWidget(Button.builder(Component.translatable("grimoire.book.spells.use_mid_xp"), b -> {
                    NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SApplySpellXpPacket(sel.getId(), true));
                    playPageTurnSound();
                }).bounds(rightX + halfBtn + 4, navY, halfBtn, 18).build());
            } else if (!showCodexRoadmap && !unlocked
                    && com.grimoire.spell.SpellResearchRegistry.getRecipe(sel.getId()) != null) {
                addRenderableWidget(Button.builder(Component.translatable("grimoire.book.spells.research_unlock"), b -> {
                    NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SResearchSpellPacket(sel.getId()));
                    playPageTurnSound();
                }).bounds(rightX, navY, rightColW, 18).build());
            }
        }
    }

    private void initLoadoutPage(int bx, int by, int bw, int bh) {
        HunterProfile profile = ClientHunterData.getProfile();
        boolean creative = minecraft != null && minecraft.player != null && minecraft.player.isCreative();
        int leftColW = halfW() - 26;
        int rightX = bx + halfW() + 12;
        int rightColW = halfW() - 26;
        int slotStep = Math.min(30, (bh - 46) / HunterProfile.CAST_SLOT_COUNT);
        selectedLoadoutSlot = Math.max(0, Math.min(HunterProfile.CAST_SLOT_COUNT - 1, selectedLoadoutSlot));

        for (int i = 0; i < HunterProfile.CAST_SLOT_COUNT; i++) {
            final int slotIdx = i;
            ResourceLocation assigned = profile.getCastSlot(i);
            Component spellLabel = assigned != null
                    ? SpellRegistry.get(assigned).map(s -> (Component) Component.translatable(s.getTranslationKey())).orElse(Component.literal(assigned.getPath()))
                    : Component.translatable("grimoire.book.loadout.empty");
            Component label = Component.literal("[" + GrimoireKeybinds.shortSlotKeyLabel(slotIdx) + "] ").append(spellLabel);

            Button slotBtn = Button.builder(label, b -> {
                selectedLoadoutSlot = slotIdx;
                playPageTurnSound();
                rebuildWidgets();
            }).bounds(bx + 14, by + 36 + i * slotStep, leftColW, 22).build();
            slotBtn.active = (slotIdx != selectedLoadoutSlot);
            addRenderableWidget(slotBtn);
        }

        List<Spell> spells = SpellRegistry.getOrderedList();
        int maxPage = Math.max(0, (spells.size() - 1) / LOADOUT_SPELLS_PER_PAGE);
        loadoutSpellPage = Math.max(0, Math.min(maxPage, loadoutSpellPage));
        int start = loadoutSpellPage * LOADOUT_SPELLS_PER_PAGE;
        int end = Math.min(spells.size(), start + LOADOUT_SPELLS_PER_PAGE);
        int rowStep = Math.min(23, (bh - 98) / LOADOUT_SPELLS_PER_PAGE);

        for (int i = start; i < end; i++) {
            Spell spell = spells.get(i);
            boolean allowed = profile.canCastSpell(spell.getId(), creative);
            Component label = Component.translatable("grimoire.book.loadout.equip", Component.translatable(spell.getTranslationKey()));
            Button assignBtn = Button.builder(label, b -> {
                NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SAssignSkillSlotPacket(selectedLoadoutSlot, spell.getId()));
                profile.setCastSlot(selectedLoadoutSlot, spell.getId(), creative);
                ClientCastingManager.triggerHudDisplay();
                playPageTurnSound();
                rebuildWidgets();
            }).bounds(rightX, by + 48 + (i - start) * rowStep, rightColW, Math.min(20, rowStep - 2)).build();
            assignBtn.active = allowed;
            addRenderableWidget(assignBtn);
        }

        int navY = by + bh - 48;
        Button prev = Button.builder(Component.literal("◀"), b -> {
            loadoutSpellPage = Math.max(0, loadoutSpellPage - 1);
            playPageTurnSound();
            rebuildWidgets();
        }).bounds(rightX, navY, 26, 18).build();
        prev.active = loadoutSpellPage > 0;
        addRenderableWidget(prev);

        Button next = Button.builder(Component.literal("▶"), b -> {
            loadoutSpellPage = Math.min(maxPage, loadoutSpellPage + 1);
            playPageTurnSound();
            rebuildWidgets();
        }).bounds(rightX + rightColW - 26, navY, 26, 18).build();
        next.active = loadoutSpellPage < maxPage;
        addRenderableWidget(next);

        addRenderableWidget(Button.builder(Component.translatable("grimoire.book.loadout.clear"), b -> {
            NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SAssignSkillSlotPacket(selectedLoadoutSlot, null));
            profile.setCastSlot(selectedLoadoutSlot, null, creative);
            ClientCastingManager.triggerHudDisplay();
            playPageTurnSound();
            rebuildWidgets();
        }).bounds(rightX, by + bh - 26, rightColW, 18).build());
    }

    private void initDungeonsPage(int bx, int by, int bw, int bh) {
        HunterProfile profile = ClientHunterData.getProfile();
        List<DungeonDefinition> dungeons = DungeonRegistry.getAll();
        if (selectedDungeonIndex >= dungeons.size()) selectedDungeonIndex = 0;

        int leftColW = halfW() - 26;
        int rightX = bx + halfW() + 12;
        int rightColW = halfW() - 26;
        int rowStep = Math.min(22, (bh - 66) / Math.max(1, dungeons.size()));

        for (int i = 0; i < dungeons.size(); i++) {
            final int idx = i;
            DungeonDefinition def = dungeons.get(i);
            boolean firstDone = profile.hasClaimedFirstClear(def.id());
            Component label = Component.literal((firstDone ? "✓ " : "○ ") + "[" + def.rank().getCode() + "] ").append(def.getDisplayName());
            Button btn = Button.builder(label, b -> {
                selectedDungeonIndex = idx;
                playPageTurnSound();
                rebuildWidgets();
            }).bounds(bx + 14, by + 35 + i * rowStep, leftColW, Math.min(19, rowStep - 2)).build();
            btn.active = (idx != selectedDungeonIndex);
            addRenderableWidget(btn);
        }

        boolean creative = minecraft != null && minecraft.player != null && minecraft.player.isCreative();
        boolean trialReady = creative || profile.isPromotionTrialDUnlocked();
        Component trialLabel = profile.isPromotionTrialDCompleted()
                ? Component.translatable("grimoire.book.dungeon.trial_done_btn")
                : Component.translatable("grimoire.book.dungeon.trial_btn",
                profile.getDistinctClearedEDungeonCount(), HunterProfile.REQUIRED_DISTINCT_E_DUNGEONS);
        Button trialBtn = Button.builder(trialLabel, b -> {
            NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SEnterPromotionTrialPacket());
            onClose();
        }).bounds(bx + 14, by + bh - 26, leftColW, 18).build();
        trialBtn.active = trialReady;
        addRenderableWidget(trialBtn);

        if (!dungeons.isEmpty()) {
            DungeonDefinition selected = dungeons.get(selectedDungeonIndex);
            boolean rankMet = creative || profile.getRank().isAtLeast(selected.rank());
            int enterY = profile.getActiveDungeonId() != null ? by + bh - 48 : by + bh - 26;
            Button enterBtn = Button.builder(
                    rankMet ? Component.translatable("grimoire.book.dungeon.enter")
                            : Component.translatable("grimoire.book.dungeon.rank_locked", selected.rank().getCode()),
                    b -> {
                        NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SEnterDungeonPacket(selected.id()));
                        onClose();
                    }).bounds(rightX, enterY, rightColW, 18).build();
            enterBtn.active = rankMet;
            addRenderableWidget(enterBtn);
        }

        if (profile.getActiveDungeonId() != null) {
            addRenderableWidget(Button.builder(Component.translatable("grimoire.book.dungeon.leave"), b -> {
                NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SLeaveDungeonPacket());
                onClose();
            }).bounds(rightX, by + bh - 26, rightColW, 18).build());
        }
    }

    private void initExchangePage(int bx, int by, int bw, int bh) {
        List<ExchangeRegistry.ExchangeOffer> offers = ExchangeRegistry.getAll();
        int maxPage = Math.max(0, (offers.size() - 1) / OFFERS_PER_PAGE);
        offerPage = Math.max(0, Math.min(maxPage, offerPage));
        int start = offerPage * OFFERS_PER_PAGE;
        int end = Math.min(offers.size(), start + OFFERS_PER_PAGE);
        int leftColW = halfW() - 26;
        int rightX = bx + halfW() + 12;
        int rightColW = halfW() - 26;
        int rowStep = Math.min(24, (bh - 66) / OFFERS_PER_PAGE);

        for (int i = start; i < end; i++) {
            final int idx = i;
            ExchangeRegistry.ExchangeOffer offer = offers.get(i);
            Item item = ForgeRegistries.ITEMS.getValue(offer.rewardItemId());
            Component name = item != null ? item.getDescription() : Component.literal(offer.rewardItemId().getPath());
            Component lbl = Component.literal("[" + offer.requiredRank().getCode() + "] ").append(name);
            Button btn = Button.builder(lbl, b -> {
                selectedOfferIndex = idx;
                playPageTurnSound();
                rebuildWidgets();
            }).bounds(bx + 14, by + 35 + (i - start) * rowStep, leftColW, Math.min(20, rowStep - 2)).build();
            btn.active = (idx != selectedOfferIndex);
            addRenderableWidget(btn);
        }

        int navY = by + bh - 26;
        if (maxPage > 0) {
            Button prev = Button.builder(Component.literal("◀"), b -> {
                offerPage = Math.max(0, offerPage - 1);
                playPageTurnSound();
                rebuildWidgets();
            }).bounds(bx + 14, navY, 26, 18).build();
            prev.active = offerPage > 0;
            addRenderableWidget(prev);

            Button next = Button.builder(Component.literal("▶"), b -> {
                offerPage = Math.min(maxPage, offerPage + 1);
                playPageTurnSound();
                rebuildWidgets();
            }).bounds(bx + 14 + leftColW - 26, navY, 26, 18).build();
            next.active = offerPage < maxPage;
            addRenderableWidget(next);
        }

        if (!offers.isEmpty()) {
            ExchangeRegistry.ExchangeOffer sel = offers.get(Math.min(selectedOfferIndex, offers.size() - 1));
            HunterProfile prof = ClientHunterData.getProfile();
            boolean creative = minecraft != null && minecraft.player != null && minecraft.player.isCreative();
            boolean rankOk = creative || prof.getRank().isAtLeast(sel.requiredRank());
            boolean canAfford = creative || countClientCrystals() >= sel.crystalCost();

            Button buyBtn = Button.builder(Component.translatable("grimoire.book.exchange.buy_btn", sel.crystalCost()), b -> {
                NetworkHandler.CHANNEL.sendToServer(new HunterPackets.C2SExchangeItemPacket(sel.id()));
                playPageTurnSound();
            }).bounds(rightX, navY, rightColW, 18).build();
            buyBtn.active = rankOk && canAfford;
            addRenderableWidget(buyBtn);
        }
    }

    private int countClientCrystals() {
        if (minecraft == null || minecraft.player == null) return 0;
        Item c = ModItems.FALLEN_REALM_CRYSTAL.get();
        int total = 0;
        for (ItemStack st : minecraft.player.getInventory().items) {
            if (!st.isEmpty() && st.is(c)) total += st.getCount();
        }
        return total;
    }

    @Override
    public void render(@NotNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0x7A090B12);
        int bw = bookW(), bh = bookH(), bx = leftX(), by = topY();
        drawClassicalCodexFrame(g, bx, by, bw, bh);
        switch (currentPage) {
            case HUNTER -> drawHunterPage(g, bx, by, bw, bh);
            case SPELLS -> drawSpellsPage(g, bx, by, bw, bh);
            case LOADOUT -> drawLoadoutPage(g, bx, by, bw, bh);
            case DUNGEONS -> drawDungeonsPage(g, bx, by, bw, bh);
            case EXCHANGE -> drawExchangePage(g, bx, by, bw, bh);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void drawClassicalCodexFrame(GuiGraphics g, int bx, int by, int bw, int bh) {
        int midX = bx + bw / 2;
        g.fill(bx - 5, by - 4, bx + bw + 5, by + bh + 5, 0x99060509);
        g.fill(bx - 3, by - 3, bx + bw + 3, by + bh + 3, 0xFF2B1C14);
        g.fill(bx - 2, by - 2, bx + bw + 2, by - 1, 0xFFC59B49);
        g.fill(bx - 2, by + bh + 1, bx + bw + 2, by + bh + 2, 0xFFC59B49);
        g.fill(bx - 2, by - 2, bx - 1, by + bh + 2, 0xFFC59B49);
        g.fill(bx + bw + 1, by - 2, bx + bw + 2, by + bh + 2, 0xFFC59B49);

        g.fill(bx + 4, by + 4, midX - 1, by + bh - 4, 0xFFEEE4CC);
        g.fill(midX + 1, by + 4, bx + bw - 4, by + bh - 4, 0xFFE9DEC3);
        g.fill(midX - 4, by + 4, midX + 4, by + bh - 4, 0x26281A10);
        g.fill(midX - 1, by + 2, midX + 1, by + bh - 2, 0xFF473122);

        drawRectOutline(g, bx + 9, by + 9, midX - 7, by + bh - 9, 0x669C7B41);
        drawRectOutline(g, midX + 7, by + 9, bx + bw - 9, by + bh - 9, 0x669C7B41);
        g.fill(bx + 14, by + 28, midX - 12, by + 29, 0x809C7B41);
        g.fill(midX + 12, by + 28, bx + bw - 14, by + 29, 0x809C7B41);
    }

    private void drawHunterPage(GuiGraphics g, int bx, int by, int bw, int bh) {
        HunterProfile p = ClientHunterData.getProfile();
        boolean creative = minecraft != null && minecraft.player != null && minecraft.player.isCreative();
        int rightX = bx + halfW() + 12;
        int colW = halfW() - 24;

        g.drawString(font, Component.translatable("grimoire.book.hunter.title"), bx + 15, by + 15, 0x3A2416, false);

        int medX = bx + 16, medY = by + 35;
        g.fill(medX, medY, medX + 36, medY + 36, 0xFF281C18);
        drawRectOutline(g, medX, medY, medX + 36, medY + 36, 0xFFC59B49);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(medX + 13, medY + 10, 0);
        pose.scale(1.8F, 1.8F, 1.0F);
        g.drawString(font, p.getRank().getCode(), 0, 0, p.getRank().getColorRgb(), true);
        pose.popPose();

        g.drawString(font, p.getRank().getDisplayName(), bx + 58, by + 38, 0x3A2416, false);
        g.drawString(font, Component.translatable("grimoire.book.hunter.distinct_clears", p.getDistinctClearedEDungeonCount(), HunterProfile.REQUIRED_DISTINCT_E_DUNGEONS), bx + 58, by + 50, 0x265E70, false);
        if (creative) {
            g.drawString(font, Component.translatable("grimoire.book.hunter.creative_badge"), bx + 16, by + 76, 0x266B7A, false);
        }

        // Rank Ladder
        HunterRank[] ranks = HunterRank.values();
        int rankGap = Math.min(24, (colW - 6) / ranks.length);
        for (int i = 0; i < ranks.length; i++) {
            HunterRank r = ranks[i];
            int rx = bx + 16 + i * rankGap;
            int ry = by + 89;
            boolean achieved = p.getRank().isAtLeast(r);
            g.fill(rx, ry, rx + 18, ry + 15, achieved ? 0xFF33261E : 0x448A775A);
            drawRectOutline(g, rx, ry, rx + 18, ry + 15, achieved ? 0xFFC59B49 : 0x668A775A);
            g.drawCenteredString(font, r.getCode(), rx + 9, ry + 4, achieved ? r.getColorRgb() : 0x8F8068);
        }

        g.drawString(font, Component.translatable("grimoire.book.hunter.total_clears", p.getTotalClears()), bx + 16, by + 112, 0x3A2416, false);
        g.drawString(font, Component.translatable("grimoire.book.hunter.spells_unlocked", p.getUnlockedSpells().size(), SpellRegistry.getAll().size()), bx + 16, by + 124, 0x3A2416, false);
        g.drawWordWrap(font, Component.translatable("grimoire.book.hunter.keys_summary"), bx + 16, by + 139, colW, 0x5C4630);

        // Right page: Chapter 1 Quests + E -> D Promotion
        g.drawString(font, Component.translatable("grimoire.quest.chapter1.title"), rightX, by + 15, 0x3A2416, false);
        QuestId[] quests = QuestId.values();
        int qStep = 11;
        for (int i = 0; i < quests.length; i++) {
            QuestId q = quests[i];
            boolean done = p.isQuestCompleted(q);
            String mark = done ? "✓ " : "• ";
            pose.pushPose();
            pose.translate(rightX, by + 33 + i * qStep, 0);
            pose.scale(0.84F, 0.84F, 1.0F);
            g.drawString(font, Component.literal(mark).append(q.getTitle()), 0, 0, done ? 0x2F6E42 : 0x4A3520, false);
            pose.popPose();
        }

        int promoY = by + 126;
        g.fill(rightX, promoY - 4, bx + bw - 14, promoY - 3, 0x709C7B41);
        Component promoText;
        int promoCol;
        if (p.getRank().isAtLeast(HunterRank.D)) {
            promoText = Component.translatable("grimoire.book.hunter.promo_done_d");
            promoCol = 0x2F6E42;
        } else if (p.canPromoteToD()) {
            promoText = Component.translatable("grimoire.book.hunter.promo_ready");
            promoCol = 0x8C5810;
        } else if (p.isPromotionTrialDUnlocked()) {
            promoText = Component.translatable("grimoire.book.hunter.promo_need_trial");
            promoCol = 0x1E5A82;
        } else {
            promoText = Component.translatable("grimoire.book.hunter.promo_need_three",
                    p.getDistinctClearedEDungeonCount(), HunterProfile.REQUIRED_DISTINCT_E_DUNGEONS);
            promoCol = 0x6A5038;
        }
        g.drawWordWrap(font, promoText, rightX, promoY, colW, promoCol);
    }

    private void drawSpellsPage(GuiGraphics g, int bx, int by, int bw, int bh) {
        HunterProfile p = ClientHunterData.getProfile();
        boolean creative = minecraft != null && minecraft.player != null && minecraft.player.isCreative();
        List<Spell> spells = SpellRegistry.getOrderedList();
        int rightX = bx + halfW() + 12;
        int colW = halfW() - 24;
        int maxPage = Math.max(0, (spells.size() - 1) / SPELLS_PER_PAGE);

        g.drawString(font, Component.translatable("grimoire.book.spells.list"), bx + 15, by + 15, 0x3A2416, false);
        g.drawCenteredString(font, (spellListPage + 1) + " / " + (maxPage + 1), bx + halfW() / 2, by + bh - 22, 0x5C4630);
        g.drawString(font, Component.translatable("grimoire.book.spells.details"), rightX, by + 15, 0x3A2416, false);

        if (spells.isEmpty()) return;
        Spell spell = spells.get(Math.min(selectedSpellIndex, spells.size() - 1));
        SpellDefinition def = spell.getDefinition();
        boolean unlocked = p.isSpellUnlocked(spell.getId());
        int lv = p.getMastery().getLevel(spell.getId());
        int xp = p.getMastery().getXp(spell.getId());

        g.drawString(font, Component.translatable(def.translationKey()).append(" [" + def.requiredRank().getCode() + "]"), rightX, by + 33, 0x2D1B0E, false);

        if (showCodexRoadmap) {
            g.drawString(font, Component.translatable("grimoire.book.spells.roadmap_hdr"), rightX, by + 47, 0x1E5A82, false);
            List<SpellEvolutionRegistry.EvolutionNode> chain = SpellEvolutionRegistry.getEvolutionChain(spell.getId());
            int curY = by + 62;
            for (SpellEvolutionRegistry.EvolutionNode node : chain) {
                boolean isThis = spell.getId().equals(node.implementedSpellId());
                int col = isThis ? 0x8C4A10 : (node.implemented() ? 0x2F5E3A : 0x7A7060);
                Component line = Component.literal("[" + node.tierLabel() + "] ")
                        .append(Component.translatable(node.nameKey()));
                if (!node.implemented()) {
                    line = line.copy().append(" (").append(Component.translatable("grimoire.codex.not_implemented")).append(")");
                }
                g.drawWordWrap(font, line, rightX + 4, curY, colW - 4, col);
                curY += 20;
            }
            return;
        }

        // Mastery level & XP progress bar
        Component statusLine = unlocked
                ? Component.translatable("grimoire.book.spells.mastery_line", lv, Component.translatable(SpellMasteryRules.getLevelTitleKey(lv)), xp, SpellMasteryData.xpForLevel(Math.min(5, lv + 1)))
                : (creative ? Component.translatable("grimoire.book.spells.creative_test")
                : Component.translatable("grimoire.book.spells.locked"));
        g.drawString(font, statusLine, rightX, by + 45, unlocked ? 0x2F6E42 : (creative ? 0x266B7A : 0x912E2E), false);

        if (unlocked && !WorldSeveranceSpell.ID.equals(spell.getId())) {
            int prevXp = SpellMasteryData.xpForLevel(lv);
            int nextXp = SpellMasteryData.xpForLevel(Math.min(5, lv + 1));
            float frac = lv >= 5 ? 1.0F : Math.max(0.0F, Math.min(1.0F, (float) (xp - prevXp) / Math.max(1, nextXp - prevXp)));
            g.fill(rightX, by + 56, rightX + colW, by + 60, 0xFFBFB092);
            g.fill(rightX, by + 56, rightX + Math.round(colW * frac), by + 60, 0xFF3E8E6E);
        }

        String castKey = def.castType() == CastType.INSTANT ? "grimoire.cast_type.instant" : "grimoire.cast_type.chanted";
        g.drawString(font, Component.translatable("grimoire.book.spells.attr", def.attribute().getDisplayName())
                .append("  |  ").append(Component.translatable(castKey)), rightX, by + 65, 0x4A3520, false);

        int effChant = SpellMasteryRules.resolveScaledChantTicks(spell.getId(), def.resolveChantTicks(), lv);
        int effCd = SpellMasteryRules.resolveScaledCooldownTicks(spell.getId(), def.resolveCooldownTicks(), lv);
        float effPower = SpellMasteryRules.resolveScaledDamage(spell.getId(), def.resolveDamage(), lv);
        double effRange = SpellMasteryRules.resolveScaledRange(spell.getId(), def.resolveRange(), lv);

        g.drawString(font, Component.translatable("grimoire.book.spells.timing",
                String.format("%.1f", effChant / 20.0F), String.format("%.1f", effCd / 20.0F)), rightX, by + 77, 0x4A3520, false);
        g.drawString(font, Component.translatable("grimoire.book.spells.stats",
                String.format("%.1f", effPower), String.format("%.1f", effRange)), rightX, by + 89, 0x4A3520, false);

        g.fill(rightX, by + 101, bx + bw - 14, by + 102, 0x709C7B41);
        g.drawWordWrap(font, Component.translatable(def.descriptionKey()), rightX, by + 106, colW, 0x3A2416);

        g.drawWordWrap(font, Component.translatable(def.unlockConditionKey()), rightX, by + bh - 48, colW, 0x6A5038);
    }

    private void drawLoadoutPage(GuiGraphics g, int bx, int by, int bw, int bh) {
        int rightX = bx + halfW() + 12;
        int rightColW = halfW() - 26;
        int maxPage = Math.max(0, (SpellRegistry.getOrderedList().size() - 1) / LOADOUT_SPELLS_PER_PAGE);
        g.drawString(font, Component.translatable("grimoire.book.loadout.slots_title"), bx + 15, by + 15, 0x3A2416, false);
        g.drawString(font, Component.translatable("grimoire.book.loadout.assign_title", selectedLoadoutSlot + 1), rightX, by + 15, 0x3A2416, false);
        g.drawString(font, Component.translatable("grimoire.book.loadout.hotkey_hint", GrimoireKeybinds.shortSlotKeyLabel(selectedLoadoutSlot)), rightX, by + 35, 0x6A5038, false);
        g.drawCenteredString(font, (loadoutSpellPage + 1) + " / " + (maxPage + 1), rightX + rightColW / 2, by + bh - 44, 0x5C4630);
    }

    private void drawDungeonsPage(GuiGraphics g, int bx, int by, int bw, int bh) {
        HunterProfile p = ClientHunterData.getProfile();
        List<DungeonDefinition> dungeons = DungeonRegistry.getAll();
        int rightX = bx + halfW() + 12;
        int colW = halfW() - 24;

        g.drawString(font, Component.translatable("grimoire.book.dungeon.list_title"), bx + 15, by + 15, 0x3A2416, false);
        g.drawString(font, Component.translatable("grimoire.book.dungeon.detail_title"), rightX, by + 15, 0x3A2416, false);

        if (dungeons.isEmpty()) return;
        DungeonDefinition def = dungeons.get(Math.min(selectedDungeonIndex, dungeons.size() - 1));
        DungeonRewardProfile rp = def.rewards();
        int clears = p.getClearCount(def.id());
        boolean firstClaimed = p.hasClaimedFirstClear(def.id());

        g.drawString(font, Component.literal("[" + def.rank().getCode() + "] ").append(def.getDisplayName()), rightX, by + 34, 0x2D1B0E, false);
        g.drawString(font, Component.translatable("grimoire.book.dungeon.record_status",
                clears, Component.translatable(firstClaimed ? "grimoire.book.dungeon.first_done" : "grimoire.book.dungeon.first_open")),
                rightX, by + 46, firstClaimed ? 0x2F6E42 : 0x8C5810, false);

        if (rp.firstClearSpellId() != null) {
            boolean gotSpell = p.isSpellUnlocked(rp.firstClearSpellId());
            Component spellName = SpellRegistry.get(rp.firstClearSpellId())
                    .map(s -> (Component) Component.translatable(s.getTranslationKey()))
                    .orElse(Component.literal(rp.firstClearSpellId().getPath()));
            Component spellLine = Component.translatable(gotSpell ? "grimoire.book.dungeon.spell_obtained" : "grimoire.book.dungeon.spell_unobtained", spellName);
            g.drawString(font, spellLine, rightX, by + 58, gotSpell ? 0x3E5E3A : 0x1E5A82, false);
        }

        g.drawString(font, Component.translatable("grimoire.book.dungeon.boss_line", def.getBossDisplayName()), rightX, by + 70, 0x8A2828, false);
        g.fill(rightX, by + 82, bx + bw - 14, by + 83, 0x709C7B41);

        g.drawString(font, Component.translatable("grimoire.book.dungeon.first_reward_hdr", rp.resolveFirstClearXp()), rightX, by + 88, 0x3A2416, false);
        g.drawWordWrap(font, Component.literal(formatRewardSummary(rp.firstClearItems())), rightX, by + 99, colW, 0x5C4630);

        g.drawString(font, Component.translatable("grimoire.book.dungeon.repeat_reward_hdr", rp.resolveRepeatClearXp()), rightX, by + 128, 0x3A2416, false);
        g.drawWordWrap(font, Component.literal(formatRewardSummary(rp.repeatClearItems())), rightX, by + 139, colW, 0x6A5038);
    }

    private void drawExchangePage(GuiGraphics g, int bx, int by, int bw, int bh) {
        List<ExchangeRegistry.ExchangeOffer> offers = ExchangeRegistry.getAll();
        int rightX = bx + halfW() + 12;
        int colW = halfW() - 24;

        g.drawString(font, Component.translatable("grimoire.book.exchange.list_title"), bx + 15, by + 15, 0x3A2416, false);
        g.drawString(font, Component.translatable("grimoire.book.exchange.balance", countClientCrystals()), rightX, by + 15, 0x265E70, false);

        if (offers.isEmpty()) return;
        ExchangeRegistry.ExchangeOffer sel = offers.get(Math.min(selectedOfferIndex, offers.size() - 1));
        Item item = ForgeRegistries.ITEMS.getValue(sel.rewardItemId());
        Component name = item != null ? item.getDescription() : Component.literal(sel.rewardItemId().getPath());

        if (item != null) {
            g.renderItem(new ItemStack(item, sel.rewardCount()), rightX, by + 35);
        }
        g.drawString(font, name.copy().append(" ×" + sel.rewardCount()), rightX + 22, by + 39, 0x2D1B0E, false);
        g.drawString(font, Component.translatable("grimoire.book.exchange.cost_line", sel.crystalCost(), sel.requiredRank().getCode()),
                rightX, by + 58, 0x7A4A12, false);
        g.fill(rightX, by + 72, bx + bw - 14, by + 73, 0x709C7B41);
        g.drawWordWrap(font, Component.translatable(sel.descKey()), rightX, by + 80, colW, 0x3A2416);
        g.drawWordWrap(font, Component.translatable("grimoire.book.exchange.overflow_hint"), rightX, by + bh - 56, colW, 0x6A5038);
    }

    private static String formatRewardSummary(List<HunterProfile.PendingItemReward> items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            var r = items.get(i);
            Item item = ForgeRegistries.ITEMS.getValue(r.itemId());
            String name = item != null ? item.getDescription().getString() : r.itemId().getPath();
            if (i > 0) sb.append(" · ");
            sb.append(name).append("×").append(r.count());
        }
        return sb.toString();
    }

    private static void drawRectOutline(GuiGraphics g, int x0, int y0, int x1, int y1, int argb) {
        g.fill(x0, y0, x1, y0 + 1, argb);
        g.fill(x0, y1 - 1, x1, y1, argb);
        g.fill(x0, y0, x0 + 1, y1, argb);
        g.fill(x1 - 1, y0, x1, y1, argb);
    }

    public static void refreshIfOpen() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof GrimoireBookScreen screen) {
            screen.rebuildWidgets();
        }
    }

    private static void playPageTurnSound() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.PAGE_TURN.get(), 1.05F, 0.55F));
        }
    }
}
