package com.grimoire.item;

import com.grimoire.registry.ModSounds;
import com.grimoire.spell.ActiveSpellEffectManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Exchangeable Hunter tactical potions (Recovery / Ward / Amplification) for v0.5.0.
 */
public final class GrimoirePotionItem extends Item {
    public enum Kind {
        RECOVERY("tooltip.grimoire.potion.recovery"),
        WARD("tooltip.grimoire.potion.ward"),
        AMPLIFICATION("tooltip.grimoire.potion.amplification");

        final String tooltipKey;
        Kind(String tooltipKey) { this.tooltipKey = tooltipKey; }
    }

    private final Kind kind;

    public GrimoirePotionItem(Kind kind, Rarity rarity) {
        super(new Properties().stacksTo(16).rarity(rarity));
        this.kind = kind;
    }

    public Kind getKind() {
        return kind;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            switch (kind) {
                case RECOVERY -> {
                    if (sp.getHealth() >= sp.getMaxHealth()) {
                        return InteractionResultHolder.pass(stack);
                    }
                    sp.heal(6.0F);
                    level.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                            ModSounds.VITAL_BREATH.get(), SoundSource.PLAYERS, 0.75F, 1.15F);
                }
                case WARD -> {
                    ActiveSpellEffectManager.activateShield(sp, 6.0F, 200); // 6 HP temporary shield for 10s
                    level.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                            ModSounds.STONE_AEGIS.get(), SoundSource.PLAYERS, 0.75F, 1.2F);
                }
                case AMPLIFICATION -> {
                    ActiveSpellEffectManager.activateAmplification(sp, 0.15F, 1200); // +15% magic damage for 60s
                    level.playSound(null, sp.getX(), sp.getY() + 1.0, sp.getZ(),
                            SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.9F, 1.35F);
                }
            }
            if (!sp.isCreative()) {
                stack.shrink(1);
            }
            sp.getCooldowns().addCooldown(this, 30);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(
            @NotNull ItemStack stack,
            @Nullable Level level,
            @NotNull List<Component> tooltip,
            @NotNull TooltipFlag flag
    ) {
        tooltip.add(Component.translatable(kind.tooltipKey).withStyle(ChatFormatting.AQUA));
    }
}
