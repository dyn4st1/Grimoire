package com.grimoire.item;

import com.grimoire.hunter.HunterRank;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Tier-scoped Magic Experience Crystal used inside the Grimoire Spell Codex to level spells (v0.5.0).
 * Enforces explicit tier ceilings so E-rank Lesser Crystals cannot level D-rank+ advanced spells.
 */
public final class MagicXpCrystalItem extends Item {
    private final int xpAmount;
    private final HunterRank maxApplicableRank;

    public MagicXpCrystalItem(int xpAmount, HunterRank maxApplicableRank, Rarity rarity) {
        super(new Properties().stacksTo(64).rarity(rarity));
        this.xpAmount = xpAmount;
        this.maxApplicableRank = maxApplicableRank;
    }

    public int getXpAmount() {
        return xpAmount;
    }

    public HunterRank getMaxApplicableRank() {
        return maxApplicableRank;
    }

    public boolean canApplyToSpellRank(HunterRank spellRank) {
        if (spellRank == null) return false;
        return spellRank.ordinal() <= maxApplicableRank.ordinal();
    }

    @Override
    public void appendHoverText(
            @NotNull ItemStack stack,
            @Nullable Level level,
            @NotNull List<Component> tooltip,
            @NotNull TooltipFlag flag
    ) {
        tooltip.add(Component.translatable("tooltip.grimoire.xp_crystal.value", xpAmount)
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.grimoire.xp_crystal.scope", maxApplicableRank.getCode())
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.grimoire.xp_crystal.usage")
                .withStyle(ChatFormatting.GRAY));
    }
}
