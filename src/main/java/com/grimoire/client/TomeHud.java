package com.grimoire.client;

import com.grimoire.GrimoireMod;
import com.grimoire.casting.CastingState;
import com.grimoire.casting.SpellTimeline;
import com.grimoire.config.ClientConfig;
import com.grimoire.config.IncantationLanguage;
import com.grimoire.dungeon.DungeonDefinition;
import com.grimoire.dungeon.DungeonRegistry;
import com.grimoire.dungeon.DungeonStage;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.spell.Spell;
import com.grimoire.spell.SpellIncantation;
import com.grimoire.spell.SpellRegistry;
import com.grimoire.spell.WorldSeveranceSpell;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Responsive auto-hiding bottom-left Grimoire HUD (v0.5.0).
 *
 * - Dynamically lifts cleanly above the vanilla hotbar on narrow/high-scale screens so zero overlap ever occurs.
 * - Auto-shows for 4.0 seconds upon mode toggle (G), slot edits (R/B), cast start/release, or peek (H),
 *   then smoothly fades to a tiny, unobtrusive Mode Indicator pill ("普通" / "施法").
 * - ALWAYS stays 100% opaque during active chanting & release (incantation verses, progress bar, shield bar).
 * - Displays all 4 mouse casting slots with their exact bound key labels (LMB / RMB / M4 / M5 or custom keys)
 *   and individual live cooldown overlays.
 */
public final class TomeHud {
    private static final ResourceLocation PAPER = GrimoireMod.id("textures/item/ancient_grimoire_atlas.png");
    private static final ResourceLocation RUNES = GrimoireMod.id("textures/item/ancient_grimoire_glow.png");

    private static int rgba(int rgb, float alpha) {
        int a = Math.round(255.0F * Mth.clamp(alpha, 0.0F, 1.0F));
        return (rgb & 0x00FFFFFF) | (a << 24);
    }

    private static void sheet(GuiGraphics g, int x, int w, int u, int v) {
        if (w > 0) g.blit(PAPER, x, -12, w, 24, (float) u, (float) v, 96, 128, 256, 256);
    }

    public static void draw(GuiGraphics g, int w, int h, SpellTimeline.Snapshot s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || !ClientCastingManager.available(mc.player)) return;

        var font = mc.font;
        boolean creative = mc.player.isCreative();
        boolean castMode = ClientCastingManager.isCastingMode();
        HunterProfile profile = ClientHunterData.getProfile();

        boolean isWorldSevChant = ClientCastingManager.isWorldSeveranceActive() && s.state().isActivelyChanting();
        boolean isBasicChant = ClientCastingManager.isCastingBasicChant();
        boolean anyChant = isWorldSevChant || isBasicChant;
        boolean cancelFade = s.state() == CastingState.CANCELLED && s.bookLift() > 0.02F;
        boolean ready = ClientCastingManager.ready();

        float hudAlpha = ClientCastingManager.getHudVisibilityAlpha();
        if (cancelFade) {
            hudAlpha = Math.max(hudAlpha, s.bookLift());
        }

        // Responsive safe bottom-left anchor: NEVER overlaps vanilla hotbar (center +/- 91px) at any GUI scale!
        int hotbarLeft = (w / 2) - 94;
        boolean narrowScreen = hotbarLeft < 186;
        int bottomLift = narrowScreen ? 30 : 0;

        // ---- 1. Always-visible tiny Mode Indicator Pill (prevents forgetting Normal vs Casting mode) ----
        int pillX = 10;
        int pillY = h - 18 - bottomLift;
        int modeAccent = castMode ? 0x5CE0FF : 0x8F96A3;
        Component modeLabel = Component.translatable(castMode ? "grimoire.hud.mode_casting_short" : "grimoire.hud.mode_normal_short");
        String toggleKey = GrimoireKeybinds.TOGGLE_CAST_MODE.getTranslatedKeyMessage().getString();
        String pillText = (castMode ? "✦ " : "○ ") + modeLabel.getString() + " [" + toggleKey + "]";
        int pillW = Math.max(54, Math.round(font.width(pillText) * 0.78F) + 12);

        g.fill(pillX, pillY, pillX + pillW, pillY + 13, castMode ? 0xCC112030 : 0x9912141C);
        g.fill(pillX, pillY, pillX + 2, pillY + 13, 0xFF000000 | modeAccent);
        g.fill(pillX, pillY, pillX + pillW, pillY + 1, rgba(modeAccent, castMode ? 0.65F : 0.30F));
        var pose = g.pose();
        pose.pushPose();
        pose.translate(pillX + 5.0F, pillY + 3.2F, 85.0F);
        pose.scale(0.78F, 0.78F, 1.0F);
        g.drawString(font, pillText, 0, 0, castMode ? 0xDCF8FF : 0xB8C0CE, true);
        pose.popPose();

        // Compact shield bar above mode pill even when main HUD is faded out (critical combat info!)
        int stackTopY = pillY - 4;
        if (hudAlpha < 0.03F && !anyChant && !cancelFade) {
            if (profile.getActiveShieldHp() > 0.05F && profile.getActiveShieldMaxHp() > 0.05F) {
                float frac = Mth.clamp(profile.getActiveShieldHp() / profile.getActiveShieldMaxHp(), 0.0F, 1.0F);
                g.fill(pillX, stackTopY - 5, pillX + 76, stackTopY - 1, 0xA01C1610);
                g.fill(pillX + 1, stackTopY - 4, pillX + 1 + Math.round(74 * frac), stackTopY - 2, 0xFFE6B668);
            }
            return;
        }

        // ---- 2. Full Auto-Hiding 4-Slot Magic HUD + Animated Articulated Tome ----
        Spell chantingSpell = anyChant
                ? SpellRegistry.get(ClientCastingManager.getActiveSpellId()).orElse(null)
                : null;

        float lift = isBasicChant ? Math.min(0.62F, ClientCastingManager.progress() * 0.9F) : s.bookLift();
        float open = isBasicChant ? Math.min(0.85F, ClientCastingManager.progress() * 1.4F) : s.bookOpen();
        float glow = isBasicChant ? Math.min(0.75F, ClientCastingManager.progress()) : s.runeGlow();
        float time = ClientCastingManager.getContinuousTimeSeconds();

        int panelX = 42;
        int panelW = 132;
        int panelH = 44;
        int panelY = pillY - panelH - 4;

        // Articulated Grimoire icon to the left of the 4-slot plaque
        if (hudAlpha > 0.12F) {
            float expand = lift * (0.72F + 0.28F * open);
            float cx = 22.0F + 4.0F * expand;
            float cy = panelY + panelH * 0.52F - 3.0F * expand + Mth.sin(time * 2.5F) * expand * 1.0F;

            pose.pushPose();
            pose.translate(cx, cy, 60.0F);
            float scale = 0.68F + 0.30F * expand;
            pose.scale(scale, scale, 1.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(-7.0F * (1.0F - open) + Mth.sin(time * 1.5F) * open * 1.2F));

            int left = Math.round(18.0F * open);
            int pivot = (left - 18) / 2;
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, hudAlpha);

            if (glow > 0.03F) {
                int auraColor = ready ? 0xAEE6FF : (chantingSpell != null ? chantingSpell.getAttribute().getColorRgb() : 0xD8C08B);
                g.fill(pivot - left - 4, -15, pivot + 22, 17, rgba(auraColor, glow * 0.24F * hudAlpha));
            }
            g.fill(pivot - left - 2, -12, pivot + 20, 15, rgba(0x0C0B15, 0.60F * hudAlpha));
            g.fill(pivot - left - 1, -13, pivot + 19, 14, rgba(0x624329, hudAlpha));
            g.fill(pivot - left, -12, pivot + 18, 13, rgba(0xD0AC68, hudAlpha));
            sheet(g, pivot, 18, 96, 128);
            sheet(g, pivot - left, left, 0, 128);
            sheet(g, pivot, Math.round(18.0F * (1.0F - open)), 0, 0);

            if (open > 0.75F) {
                g.fill(pivot - 1, -12, pivot + 1, 12, rgba(0x432717, 0.38F * hudAlpha));
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, Mth.clamp(glow * ((open - 0.75F) / 0.25F) * hudAlpha, 0.0F, 1.0F));
                g.blit(RUNES, pivot - 18, -12, 36, 24, 0.0F, 128.0F, 192, 128, 256, 256);
            }
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
            pose.popPose();
        }

        // Main 4-Slot Panel Background
        int accentRgb = chantingSpell != null ? chantingSpell.getAttribute().getColorRgb() : modeAccent;
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, rgba(0x10121B, 0.72F * hudAlpha));
        g.fill(panelX, panelY, panelX + 2, panelY + panelH, rgba(accentRgb, hudAlpha));
        g.fill(panelX, panelY, panelX + panelW, panelY + 1, rgba(0xC59B49, 0.55F * hudAlpha));
        g.fill(panelX, panelY + panelH - 1, panelX + panelW, panelY + panelH, rgba(0xC59B49, 0.40F * hudAlpha));

        // Top row: Rank + active status/keys hint
        String rankTag = "[" + profile.getRank().getCode() + "] ";
        pose.pushPose();
        pose.translate(panelX + 5.0F, panelY + 3.0F, 80.0F);
        pose.scale(0.76F, 0.76F, 1.0F);
        int rw = font.width(rankTag);
        g.drawString(font, rankTag, 0, 0, rgba(profile.getRank().getColorRgb(), hudAlpha), true);
        Component topRight;
        int topCol;
        if (ready) {
            int holdSlot = ClientCastingManager.getActiveHoldSlotIndex();
            String releaseKey = holdSlot >= 0 ? GrimoireKeybinds.shortSlotKeyLabel(holdSlot) : "RMB";
            topRight = Component.translatable("grimoire.hud.release_ready", releaseKey);
            topCol = 0xE8F8FF;
        } else if (anyChant && chantingSpell != null) {
            topRight = Component.translatable(chantingSpell.getTranslationKey())
                    .append(" " + Math.round(ClientCastingManager.progress() * 100.0F) + "%");
            topCol = accentRgb;
        } else {
            topRight = Component.translatable("grimoire.hud.keys_hint_v5",
                    GrimoireKeybinds.SKILL_WHEEL.getTranslatedKeyMessage(),
                    GrimoireKeybinds.OPEN_GRIMOIRE.getTranslatedKeyMessage(),
                    GrimoireKeybinds.OPEN_EQUIPMENT.getTranslatedKeyMessage());
            topCol = 0xA8B0BC;
        }
        g.drawString(font, topRight, rw, 0, rgba(topCol, hudAlpha), false);
        pose.popPose();

        // 2x2 Grid for the 4 Mouse Casting Slots (LMB, RMB, M4, M5 or custom binds)
        int cellW = 61;
        int cellH = 14;
        for (int i = 0; i < HunterProfile.CAST_SLOT_COUNT; i++) {
            int col = i % 2;
            int row = i / 2;
            int sx = panelX + 5 + col * (cellW + 2);
            int sy = panelY + 13 + row * (cellH + 2);

            ResourceLocation sid = profile.getCastSlot(i);
            Spell sp = sid != null ? SpellRegistry.get(sid).orElse(null) : null;
            boolean activeHold = anyChant && ClientCastingManager.getActiveHoldSlotIndex() == i;
            float sCd = creative ? 0.0F : ClientHunterData.getCooldownFraction(sid);
            float sCdSec = creative ? 0.0F : ClientHunterData.getCooldownRemainingSeconds(sid);

            int bg = activeHold ? rgba(0x3A2C1E, 0.90F * hudAlpha) : rgba(0x191D29, 0.80F * hudAlpha);
            g.fill(sx, sy, sx + cellW, sy + cellH, bg);

            if (sp != null) {
                int spCol = sp.getAttribute().getColorRgb();
                g.fill(sx, sy, sx + 2, sy + cellH, rgba(spCol, hudAlpha));
                if (sCd > 0.01F) {
                    int fill = Math.round((cellW - 2) * sCd);
                    g.fill(sx + 2, sy, sx + 2 + fill, sy + cellH, rgba(0x0B0E17, 0.65F * hudAlpha));
                }
            }

            String keyLbl = GrimoireKeybinds.shortSlotKeyLabel(i);
            String spellLbl = sp != null
                    ? (sCdSec > 0.05F ? String.format("%.1fs", sCdSec) : Component.translatable(sp.getTranslationKey()).getString())
                    : "-";
            if (spellLbl.length() > 6) spellLbl = spellLbl.substring(0, 6);

            pose.pushPose();
            pose.translate(sx + 4.0F, sy + 3.5F, 85.0F);
            pose.scale(0.68F, 0.68F, 1.0F);
            g.drawString(font, keyLbl, 0, 0, rgba(castMode ? 0x9AD8FF : 0x8A92A0, hudAlpha), false);
            g.drawString(font, spellLbl, 24, 0, rgba(sCdSec > 0.05F ? 0xFF9C84 : (sp != null ? 0xF4EFE2 : 0x666A74), hudAlpha), false);
            pose.popPose();
        }

        // Stackable bars above panel (Shield bar, Dungeon Stage, Incantation verses)
        stackTopY = panelY - 4;
        if (profile.getActiveShieldHp() > 0.05F && profile.getActiveShieldMaxHp() > 0.05F) {
            float frac = Mth.clamp(profile.getActiveShieldHp() / profile.getActiveShieldMaxHp(), 0.0F, 1.0F);
            int sbY = stackTopY - 5;
            g.fill(panelX, sbY, panelX + panelW, sbY + 4, rgba(0x1C1610, 0.72F * hudAlpha));
            g.fill(panelX + 1, sbY + 1, panelX + 1 + Math.round((panelW - 2) * frac), sbY + 3, rgba(0xE6B668, hudAlpha));
            stackTopY = sbY - 4;
        }

        ResourceLocation activeDungeon = profile.getActiveDungeonId();
        if (activeDungeon != null && !isWorldSevChant) {
            DungeonDefinition dDef = DungeonRegistry.getById(activeDungeon).orElse(null);
            if (dDef != null) {
                DungeonStage dStage = DungeonStage.fromOrdinal(profile.getActiveDungeonStageOrdinal());
                Component pill = dDef.getDisplayName().copy().append(" · ").append(dStage.getDisplayName());
                pose.pushPose();
                pose.translate(14.0F, stackTopY - 9.0F, 80.0F);
                pose.scale(0.76F, 0.76F, 1.0F);
                g.drawString(font, pill, 0, 0, rgba(0xE6D3A3, hudAlpha), true);
                pose.popPose();
                stackTopY -= 12;
            }
        }

        if (!anyChant && !cancelFade) return;

        // Precision cast progress hairline
        int barLeft = 14;
        int barWidth = 156;
        int barY = stackTopY - 2;
        float progress = anyChant ? ClientCastingManager.progress() : s.chantProgress();
        float barAlpha = anyChant ? 1.0F : s.bookLift();

        g.fill(barLeft, barY, barLeft + barWidth, barY + 1, rgba(0x5E6470, 0.55F * barAlpha));
        int fillW = Math.round(barWidth * Mth.clamp(progress, 0.0F, 1.0F));
        if (fillW > 0) {
            int barCol = ready ? 0xEBFBFF : accentRgb;
            g.fill(barLeft, barY, barLeft + fillW, barY + 1, rgba(barCol, 0.96F * barAlpha));
            g.fill(barLeft + fillW - 2, barY - 1, barLeft + fillW, barY + 2, rgba(0xFFFFFF, 0.75F * barAlpha));
        }

        if (!ClientConfig.showIncantationSubtitles()) return;

        // 1. V0.3.0 4-line trilingual incantation for World Severance (preserved verbatim!)
        if (WorldSeveranceSpell.ID.equals(ClientCastingManager.getActiveSpellId())) {
            IncantationLanguage language = ClientConfig.incantationLanguage();
            String[] lines = language.getLines();
            float[] reveals = s.lineReveal();
            drawIncantationLines(g, font, barLeft, barY - 14, lines, reveals, barAlpha, ready, 0xCFEAFF);
            return;
        }

        // 2. Universal segmented trilingual incantations for ALL chanted spells!
        if (isBasicChant && chantingSpell != null) {
            SpellIncantation inc = chantingSpell.getDefinition().incantation();
            if (!inc.isEmpty()) {
                String[] lines = inc.getLines(ClientConfig.incantationLanguage());
                float[] reveals = new float[lines.length];
                float segSize = 1.0F / Math.max(1, lines.length);
                for (int i = 0; i < lines.length; i++) {
                    float segStart = i * segSize * 0.85F;
                    reveals[i] = Mth.clamp((progress - segStart) / (segSize * 0.55F), 0.0F, 1.0F);
                }
                drawIncantationLines(g, font, barLeft, barY - 14, lines, reveals, 1.0F, ready, accentRgb);
            }
        }
    }

    private static void drawIncantationLines(
            GuiGraphics g, net.minecraft.client.gui.Font font,
            int leftX, int bottomLineY, String[] lines, float[] reveals,
            float masterAlpha, boolean ready, int ruleColor
    ) {
        int latestActive = -1;
        for (int i = 0; i < Math.min(lines.length, reveals.length); i++) {
            if (reveals[i] > 0.01F) latestActive = i;
        }
        if (latestActive < 0) return;

        int lineSpacing = 11;
        int topVisibleY = bottomLineY - latestActive * lineSpacing;
        float ruleAlpha = Mth.clamp(reveals[0] * 0.75F * masterAlpha, 0.0F, 0.75F);
        g.fill(leftX, topVisibleY - 2, leftX + 1, bottomLineY + 9, rgba(ready ? 0xCFEAFF : ruleColor, ruleAlpha));

        var pose = g.pose();
        for (int i = 0; i <= latestActive; i++) {
            float v = Mth.clamp(reveals[i], 0.0F, 1.0F);
            if (v <= 0.01F) continue;
            boolean isLatest = (i == latestActive);
            float alpha = v * (isLatest ? 0.98F : 0.78F) * masterAlpha;
            float yDrift = (1.0F - v) * 3.0F;
            float drawY = bottomLineY - (latestActive - i) * lineSpacing + yDrift;
            int rgb = (i == lines.length - 1 && ready) ? 0xF5FBFF : (isLatest ? 0xF0F6FF : 0xC5D7EE);

            pose.pushPose();
            pose.translate(leftX + 6.0F, drawY, 80.0F);
            pose.scale(0.86F, 0.86F, 1.0F);
            g.drawString(font, lines[i], 0, 0, rgba(rgb, alpha), true);
            pose.popPose();
        }
    }
}
