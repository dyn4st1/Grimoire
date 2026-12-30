package com.grimoire.item;

import com.grimoire.api.MagicAttribute;
import com.grimoire.registry.ModDamageTypes;
import com.grimoire.spell.ActiveSpellEffectManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * D-Rank Magic Weapon: Resonant Spellblade (共鸣法刃) (v0.5.0).
 *
 * - Tagged `#grimoire:magic_weapons`: completely immune to Fallen Realm 25% vanilla weapon suppression,
 *   maintaining 100% effectiveness in both Overworld and Dungeons!
 * - Melee strikes release a bonus Arcane Resonance magic damage pulse (+3.5 base magic damage, scaled by
 *   active magic amplification buffs).
 */
public class ResonantSpellbladeItem extends SwordItem {
    public static final float BONUS_MAGIC_DAMAGE = 3.5F;

    public ResonantSpellbladeItem() {
        super(Tiers.DIAMOND, 3, -2.2F, new Item.Properties().durability(1280).rarity(Rarity.RARE).fireResistant());
    }

    @Override
    public boolean hurtEnemy(@NotNull ItemStack stack, @NotNull LivingEntity target, @NotNull LivingEntity attacker) {
        boolean hit = super.hurtEnemy(stack, target, attacker);
        if (hit && attacker instanceof ServerPlayer player && target.isAlive()
                && attacker.level() instanceof ServerLevel level) {
            float mult = ActiveSpellEffectManager.getMagicDamageMultiplier(player, MagicAttribute.SPACE);
            float bonus = BONUS_MAGIC_DAMAGE * mult;
            int prevInv = target.invulnerableTime;
            target.invulnerableTime = 0;
            target.hurt(ModDamageTypes.createRiftSlashSource(level, player), bonus);
            target.invulnerableTime = Math.max(prevInv, 8);
            level.playSound(null, target.getX(), target.getY() + 0.8, target.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75F, 1.35F);
        }
        return hit;
    }

    @Override
    public void appendHoverText(
            @NotNull ItemStack stack,
            @Nullable Level level,
            @NotNull List<Component> tooltip,
            @NotNull TooltipFlag flag
    ) {
        tooltip.add(Component.translatable("tooltip.grimoire.resonant_spellblade.tier").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.grimoire.resonant_spellblade.effect",
                String.format("%.1f", BONUS_MAGIC_DAMAGE)).withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tooltip.grimoire.resonant_spellblade.unsuppressed").withStyle(ChatFormatting.GOLD));
    }
}
