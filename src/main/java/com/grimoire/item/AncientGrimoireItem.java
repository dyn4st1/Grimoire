package com.grimoire.item;

import com.grimoire.casting.CastingManager;
import com.grimoire.client.ClientItemExtensionsBridge;
import com.grimoire.spell.SeveranceAngle;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * Ancient Grimoire (grimoire:ancient_grimoire) — the physical casting medium for World Severance.
 *
 * Hold right-click to open the tome and chant; release after 4.0 seconds (80 ticks) to cleave space,
 * or release early to cancel safely.
 */
public class AncientGrimoireItem extends Item {
    public static final String TAG_ANGLE = "SeveranceAngle";
    private static final int MAX_USE_DURATION_TICKS = 72000;

    public AncientGrimoireItem(Properties properties) {
        super(properties);
    }

    public static SeveranceAngle getStoredAngle(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_ANGLE)) {
            return SeveranceAngle.byId(tag.getInt(TAG_ANGLE));
        }
        return SeveranceAngle.DEFAULT;
    }

    public static void setStoredAngle(ItemStack stack, SeveranceAngle angle) {
        if (stack.isEmpty() || angle == null) return;
        stack.getOrCreateTag().putInt(TAG_ANGLE, angle.getId());
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSpectator()) {
            return InteractionResultHolder.pass(stack);
        }

        if (player instanceof ServerPlayer server) com.grimoire.casting.TomeSlot.equip(server, stack);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        // Prevent switching cutting angle NBT from triggering an unwanted item re-equip dip
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @Nullable Level level, @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        SeveranceAngle angle = getStoredAngle(stack);
        tooltip.add(Component.translatable("tooltip.grimoire.ancient_grimoire.spell")
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("grimoire.actionbar.angle_changed", angle.getDisplayName())
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.grimoire.ancient_grimoire.controls")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.grimoire.ancient_grimoire.angle_hint", "V")
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.grimoire.ancient_grimoire.lore")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
    }

    @Override
    public void initializeClient(@NotNull Consumer<IClientItemExtensions> consumer) {
        ClientItemExtensionsBridge.initialize(consumer);
    }
}
