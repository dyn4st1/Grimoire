package com.grimoire.equipment;

import com.grimoire.api.MagicAttribute;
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
 * Base class for all Grimoire Magic Equipment items equipped into the 4 independent magic slots (v0.5.0).
 * Never occupies vanilla armor slots; stats remain 100% effective in both Overworld and Dungeons.
 */
public class MagicEquipmentItem extends Item {
    public enum ModelStyle {
        NONE,            // e.g. Magic Boots (icon + FX only, no bulky 3D foot geometry)
        CROWN,           // Head: sculpted floating circlet / crown
        CLOAK_E,         // Chest: flowing spatial Rift Cloak
        CLOAK_D,         // Chest: ornate abyssal Voidphase Cloak
        FULL_ARMOR_E,    // Chest: full-silhouette Stoneheart Armor
        FULL_ARMOR_D     // Chest: full-silhouette Heavy Crystal Chestplate
    }

    public record EquipmentSpec(
            MagicEquipSlot slot,
            HunterRank tierRank,
            MagicAttribute attribute,
            ModelStyle modelStyle,
            double bonusArmor,
            double bonusToughness,
            double bonusMaxHealth,
            float bonusFireDamagePct,
            float bonusMagicDamagePct,
            float shieldKnockbackRes,
            String passiveNameKey,
            String passiveDescKey,
            @Nullable String cooldownGroupId,
            int passiveCooldownTicks
    ) {}

    private final EquipmentSpec spec;

    public MagicEquipmentItem(EquipmentSpec spec, Rarity rarity) {
        super(new Item.Properties().stacksTo(1).rarity(rarity).fireResistant());
        this.spec = spec;
    }

    public EquipmentSpec getSpec() {
        return spec;
    }

    public MagicEquipSlot getSlot() {
        return spec.slot();
    }

    public HunterRank getTierRank() {
        return spec.tierRank();
    }

    public MagicAttribute getAttribute() {
        return spec.attribute();
    }

    public ModelStyle getModelStyle() {
        return spec.modelStyle();
    }

    public static boolean isValidForSlot(ItemStack stack, MagicEquipSlot slot) {
        return !stack.isEmpty()
                && stack.getItem() instanceof MagicEquipmentItem gear
                && gear.getSlot() == slot;
    }

    @Override
    public void appendHoverText(
            @NotNull ItemStack stack,
            @Nullable Level level,
            @NotNull List<Component> tooltip,
            @NotNull TooltipFlag flag
    ) {
        tooltip.add(Component.translatable("tooltip.grimoire.magic_gear.slot_rank",
                        spec.slot().getDisplayName(), spec.tierRank().getCode(), spec.attribute().getDisplayName())
                .withStyle(ChatFormatting.AQUA));
        if (spec.bonusArmor() > 0.0) {
            tooltip.add(Component.translatable("tooltip.grimoire.magic_gear.armor",
                            String.format("%.1f", spec.bonusArmor()))
                    .withStyle(ChatFormatting.BLUE));
        }
        if (spec.bonusToughness() > 0.0) {
            tooltip.add(Component.translatable("tooltip.grimoire.magic_gear.toughness",
                            String.format("%.1f", spec.bonusToughness()))
                    .withStyle(ChatFormatting.BLUE));
        }
        if (spec.bonusMaxHealth() > 0.0) {
            tooltip.add(Component.translatable("tooltip.grimoire.magic_gear.health",
                            String.format("%.0f", spec.bonusMaxHealth()))
                    .withStyle(ChatFormatting.GREEN));
        }
        if (spec.passiveNameKey() != null && !spec.passiveNameKey().isEmpty()) {
            tooltip.add(Component.translatable("tooltip.grimoire.magic_gear.passive_hdr",
                            Component.translatable(spec.passiveNameKey()))
                    .withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable(spec.passiveDescKey()).withStyle(ChatFormatting.GRAY));
        }
        if (spec.passiveCooldownTicks() > 0) {
            tooltip.add(Component.translatable("tooltip.grimoire.magic_gear.cooldown",
                            String.format("%.0f", spec.passiveCooldownTicks() / 20.0F))
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        tooltip.add(Component.translatable("tooltip.grimoire.magic_gear.independent_hint")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
