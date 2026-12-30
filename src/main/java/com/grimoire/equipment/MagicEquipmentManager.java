package com.grimoire.equipment;

import com.grimoire.GrimoireMod;
import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.network.HunterPackets;
import com.grimoire.network.NetworkHandler;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;

import java.util.UUID;

/**
 * Authoritative server-side manager for independent Magic Equipment slots, attribute bonuses,
 * appearance-mode broadcasting, and keepInventory-safe death drops (v0.5.0).
 *
 * Strictly separates function from visuals: changing AppearanceMode NEVER affects armor,
 * toughness, health, passives, or passive cooldowns!
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MagicEquipmentManager {
    private static final UUID[] SLOT_ARMOR_UUID = {
            UUID.fromString("e41b0001-6a72-4d30-a910-500000000001"),
            UUID.fromString("e41b0001-6a72-4d30-a910-500000000002"),
            UUID.fromString("e41b0001-6a72-4d30-a910-500000000003"),
            UUID.fromString("e41b0001-6a72-4d30-a910-500000000004")
    };
    private static final UUID[] SLOT_TOUGHNESS_UUID = {
            UUID.fromString("e41b0002-6a72-4d30-a910-500000000001"),
            UUID.fromString("e41b0002-6a72-4d30-a910-500000000002"),
            UUID.fromString("e41b0002-6a72-4d30-a910-500000000003"),
            UUID.fromString("e41b0002-6a72-4d30-a910-500000000004")
    };
    private static final UUID[] SLOT_HEALTH_UUID = {
            UUID.fromString("e41b0003-6a72-4d30-a910-500000000001"),
            UUID.fromString("e41b0003-6a72-4d30-a910-500000000002"),
            UUID.fromString("e41b0003-6a72-4d30-a910-500000000003"),
            UUID.fromString("e41b0003-6a72-4d30-a910-500000000004")
    };

    private MagicEquipmentManager() {}

    public static long getOverworldTime(ServerPlayer player) {
        if (player == null || player.getServer() == null) return 0L;
        return player.getServer().overworld().getGameTime();
    }

    public static void openEquipmentScreen(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) return;
        HunterDataManager.sync(player);
        NetworkHooks.openScreen(player, new SimpleMenuProvider(
                (id, inv, p) -> new MagicEquipmentMenu(id, inv, player),
                Component.translatable("grimoire.equip.screen_title")
        ));
    }

    /**
     * Equips an item into its validated slot programmatically (used by tests & server tools).
     * Returns the previously equipped stack (or EMPTY).
     */
    public static ItemStack equipItem(ServerPlayer player, MagicEquipSlot slot, ItemStack stack) {
        if (player == null || slot == null) return ItemStack.EMPTY;
        if (!stack.isEmpty() && !MagicEquipmentItem.isValidForSlot(stack, slot)) {
            return stack;
        }
        HunterProfile profile = HunterDataManager.getProfile(player);
        ItemStack previous = profile.getEquipment().getStack(slot).copy();
        profile.getEquipment().setStack(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        HunterDataManager.saveAndSync(player, profile);
        onEquipmentChanged(player);
        return previous;
    }

    public static void setAppearanceMode(ServerPlayer player, AppearanceMode mode) {
        if (player == null || mode == null) return;
        HunterProfile profile = HunterDataManager.getProfile(player);
        profile.getEquipment().setAppearanceMode(mode);
        HunterDataManager.saveAndSync(player, profile);
        // NOTE: Intentionally does NOT alter attributes or cooldowns — visual-only broadcast!
        broadcastEquipmentVisuals(player);
    }

    public static void onEquipmentChanged(ServerPlayer player) {
        reapplyAttributes(player);
        broadcastEquipmentVisuals(player);
    }

    /**
     * Applies balanced transient attribute modifiers for all 4 independent magic equipment slots.
     * Always identical in Overworld & Dungeons and completely unaffected by AppearanceMode!
     */
    public static void reapplyAttributes(ServerPlayer player) {
        if (player == null) return;
        MagicEquipmentData data = HunterDataManager.getProfile(player).getEquipment();

        AttributeInstance armorAttr = player.getAttribute(Attributes.ARMOR);
        AttributeInstance toughAttr = player.getAttribute(Attributes.ARMOR_TOUGHNESS);
        AttributeInstance hpAttr = player.getAttribute(Attributes.MAX_HEALTH);

        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            if (armorAttr != null) armorAttr.removeModifier(SLOT_ARMOR_UUID[i]);
            if (toughAttr != null) toughAttr.removeModifier(SLOT_TOUGHNESS_UUID[i]);
            if (hpAttr != null) hpAttr.removeModifier(SLOT_HEALTH_UUID[i]);

            ItemStack stack = data.getStack(i);
            if (!stack.isEmpty() && stack.getItem() instanceof MagicEquipmentItem gear
                    && gear.getSlot().getIndex() == i) {
                var spec = gear.getSpec();
                if (armorAttr != null && spec.bonusArmor() > 0.0) {
                    armorAttr.addTransientModifier(new AttributeModifier(
                            SLOT_ARMOR_UUID[i], "grimoire_magic_armor_" + i,
                            spec.bonusArmor(), AttributeModifier.Operation.ADDITION
                    ));
                }
                if (toughAttr != null && spec.bonusToughness() > 0.0) {
                    toughAttr.addTransientModifier(new AttributeModifier(
                            SLOT_TOUGHNESS_UUID[i], "grimoire_magic_toughness_" + i,
                            spec.bonusToughness(), AttributeModifier.Operation.ADDITION
                    ));
                }
                if (hpAttr != null && spec.bonusMaxHealth() > 0.0) {
                    hpAttr.addTransientModifier(new AttributeModifier(
                            SLOT_HEALTH_UUID[i], "grimoire_magic_health_" + i,
                            spec.bonusMaxHealth(), AttributeModifier.Operation.ADDITION
                    ));
                }
            }
        }

        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    public static double getTotalMagicArmor(ServerPlayer player) {
        if (player == null) return 0.0;
        MagicEquipmentData data = HunterDataManager.getProfile(player).getEquipment();
        double total = 0.0;
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            ItemStack st = data.getStack(i);
            if (st.getItem() instanceof MagicEquipmentItem gear && gear.getSlot().getIndex() == i) {
                total += gear.getSpec().bonusArmor();
            }
        }
        return total;
    }

    public static double getTotalMagicToughness(ServerPlayer player) {
        if (player == null) return 0.0;
        MagicEquipmentData data = HunterDataManager.getProfile(player).getEquipment();
        double total = 0.0;
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            ItemStack st = data.getStack(i);
            if (st.getItem() instanceof MagicEquipmentItem gear && gear.getSlot().getIndex() == i) {
                total += gear.getSpec().bonusToughness();
            }
        }
        return total;
    }

    public static void broadcastEquipmentVisuals(ServerPlayer player) {
        if (player == null) return;
        MagicEquipmentData data = HunterDataManager.getProfile(player).getEquipment();
        ItemStack[] stacks = new ItemStack[MagicEquipSlot.COUNT];
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            stacks[i] = data.getStack(i).copy();
        }
        boolean phase = com.grimoire.spell.ActiveSpellEffectManager.isPhaseShifted(player);
        HunterPackets.S2CPlayerEquipmentVisualPacket pkt = new HunterPackets.S2CPlayerEquipmentVisualPacket(
                player.getId(), data.getAppearanceMode().getOrdinalId(), phase, stacks
        );
        NetworkHandler.sendToPlayer(player, pkt);
        NetworkHandler.sendToNearby(player.serverLevel(), player.getX(), player.getY(), player.getZ(), 96.0, pkt);
    }

    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY) || player.isSpectator()) {
            return;
        }
        HunterProfile profile = HunterDataManager.getProfile(player);
        MagicEquipmentData data = profile.getEquipment();
        boolean droppedAny = false;
        for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
            ItemStack st = data.getStack(i);
            if (!st.isEmpty()) {
                ItemEntity drop = new ItemEntity(player.level(), player.getX(), player.getY() + 0.5, player.getZ(), st.copy());
                drop.setPickUpDelay(40);
                event.getDrops().add(drop);
                data.setStack(i, ItemStack.EMPTY);
                droppedAny = true;
            }
        }
        if (droppedAny) {
            HunterDataManager.saveAndSync(player, profile);
            reapplyAttributes(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            onEquipmentChanged(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            onEquipmentChanged(player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            onEquipmentChanged(player);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target) {
            MagicEquipmentData data = HunterDataManager.getProfile(target).getEquipment();
            ItemStack[] stacks = new ItemStack[MagicEquipSlot.COUNT];
            for (int i = 0; i < MagicEquipSlot.COUNT; i++) {
                stacks[i] = data.getStack(i).copy();
            }
            boolean phase = com.grimoire.spell.ActiveSpellEffectManager.isPhaseShifted(target);
            NetworkHandler.sendToPlayer(viewer, new HunterPackets.S2CPlayerEquipmentVisualPacket(
                    target.getId(), data.getAppearanceMode().getOrdinalId(), phase, stacks
            ));
        }
    }
}
