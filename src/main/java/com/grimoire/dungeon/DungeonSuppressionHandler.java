package com.grimoire.dungeon;

import com.grimoire.GrimoireMod;
import com.grimoire.config.ServerConfig;
import com.grimoire.equipment.MagicEquipmentManager;
import com.grimoire.registry.ModItemTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/**
 * Fallen Realm Dungeon Vanilla-Equipment Suppression Engine (v0.5.0).
 *
 * World lore: Uninfused mundane materials lose structural integrity under Fallen Realm spatial law.
 * Inside Grimoire dungeon dimensions ONLY:
 * - Vanilla melee & vanilla bow/crossbow projectile damage -> 25% (configurable)
 * - Vanilla armor & armor toughness -> 25% via transient AttributeModifier (NEVER mutates item NBT!)
 * - Vanilla shield block -> weakened to 25% blocked fraction + stagger cooldown
 *
 * Preserved at 100%:
 * - Overworld vanilla gear & weapons (100% restored immediately upon leaving dungeon / death / relog!)
 * - Grimoire Magic Equipment, Magic Weapons (#grimoire:magic_weapons), & Magic Spells (#grimoire:magic_spells)
 * - Third-party items opted-in via #grimoire:unsuppressed_gear
 * - Vanilla mining/chopping tools, environmental damage, and dungeon monster attacks
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DungeonSuppressionHandler {
    public static final UUID VANILLA_ARMOR_SUPPRESS_UUID = UUID.fromString("d50a0001-9f32-4c21-a870-500000000001");
    public static final UUID VANILLA_TOUGH_SUPPRESS_UUID = UUID.fromString("d50a0002-9f32-4c21-a870-500000000002");

    private DungeonSuppressionHandler() {}

    public static boolean isSuppressedDimension(ServerPlayer player) {
        return player != null
                && ServerConfig.enableDungeonVanillaSuppression()
                && DungeonRegistry.isDungeonDimension(player.serverLevel().dimension());
    }

    /**
     * Recomputes transient suppression modifiers for ONLY the player's vanilla armor & toughness,
     * leaving Magic Equipment armor/toughness 100% intact and NEVER mutating any ItemStack NBT!
     */
    public static void refreshArmorSuppression(ServerPlayer player) {
        if (player == null) return;
        AttributeInstance armorAttr = player.getAttribute(Attributes.ARMOR);
        AttributeInstance toughAttr = player.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if (armorAttr != null) armorAttr.removeModifier(VANILLA_ARMOR_SUPPRESS_UUID);
        if (toughAttr != null) toughAttr.removeModifier(VANILLA_TOUGH_SUPPRESS_UUID);

        if (!isSuppressedDimension(player)) {
            return;
        }

        double effectiveness = ServerConfig.dungeonVanillaEffectiveness();
        double suppressFraction = Math.max(0.0, Math.min(0.95, 1.0 - effectiveness));
        if (suppressFraction <= 0.001) return;

        // Sum ONLY vanilla/suppressed worn armor slots (skip any item tagged #grimoire:unsuppressed_gear)
        double vanillaArmor = 0.0;
        double vanillaTough = 0.0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack st = player.getItemBySlot(slot);
            if (st.isEmpty() || st.is(ModItemTags.UNSUPPRESSED_GEAR)) continue;
            var mods = st.getAttributeModifiers(slot);
            for (AttributeModifier m : mods.get(Attributes.ARMOR)) {
                if (m.getOperation() == AttributeModifier.Operation.ADDITION) vanillaArmor += m.getAmount();
            }
            for (AttributeModifier m : mods.get(Attributes.ARMOR_TOUGHNESS)) {
                if (m.getOperation() == AttributeModifier.Operation.ADDITION) vanillaTough += m.getAmount();
            }
        }

        if (armorAttr != null && vanillaArmor > 0.01) {
            armorAttr.addTransientModifier(new AttributeModifier(
                    VANILLA_ARMOR_SUPPRESS_UUID,
                    "grimoire_dungeon_vanilla_armor_suppression",
                    -(vanillaArmor * suppressFraction),
                    AttributeModifier.Operation.ADDITION
            ));
        }
        if (toughAttr != null && vanillaTough > 0.01) {
            toughAttr.addTransientModifier(new AttributeModifier(
                    VANILLA_TOUGH_SUPPRESS_UUID,
                    "grimoire_dungeon_vanilla_toughness_suppression",
                    -(vanillaTough * suppressFraction),
                    AttributeModifier.Operation.ADDITION
            ));
        }
    }

    public static void clearArmorSuppression(ServerPlayer player) {
        if (player == null) return;
        AttributeInstance armorAttr = player.getAttribute(Attributes.ARMOR);
        AttributeInstance toughAttr = player.getAttribute(Attributes.ARMOR_TOUGHNESS);
        if (armorAttr != null) armorAttr.removeModifier(VANILLA_ARMOR_SUPPRESS_UUID);
        if (toughAttr != null) toughAttr.removeModifier(VANILLA_TOUGH_SUPPRESS_UUID);
    }

    /**
     * Suppresses vanilla melee & bow/crossbow projectile damage to 25% inside dungeons,
     * while strictly exempting Grimoire spells (#grimoire:magic_spells), Magic Weapons
     * (#grimoire:magic_weapons), unsuppressed gear, environmental damage, and monster attacks!
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!ServerConfig.enableDungeonVanillaSuppression()) return;
        if (event.getEntity().level().isClientSide()) return;
        if (!DungeonRegistry.isDungeonDimension(event.getEntity().level().dimension())) return;

        DamageSource source = event.getSource();
        // 1. Grimoire magic spells ALWAYS deal 100% full damage!
        if (source.is(ModItemTags.MAGIC_SPELLS)) {
            return;
        }

        // 2. Only suppress attacks originating from a player (never suppress dungeon monster damage or environment!)
        if (!(source.getEntity() instanceof ServerPlayer attacker)) {
            return;
        }

        // 3. Direct melee vs. projectile distinction
        boolean isProjectile = source.getDirectEntity() instanceof Projectile;
        if (isProjectile) {
            // Check if shooter holds an unsuppressed magic ranged weapon (future compatibility)
            ItemStack main = attacker.getMainHandItem();
            ItemStack off = attacker.getOffhandItem();
            if (main.is(ModItemTags.MAGIC_WEAPONS) || main.is(ModItemTags.UNSUPPRESSED_GEAR)
                    || off.is(ModItemTags.MAGIC_WEAPONS) || off.is(ModItemTags.UNSUPPRESSED_GEAR)) {
                return;
            }
            event.setAmount(event.getAmount() * (float) ServerConfig.dungeonVanillaEffectiveness());
            return;
        }

        // Direct player attack (melee): exempt magic weapons & unsuppressed gear!
        if (source.getDirectEntity() == attacker) {
            ItemStack held = attacker.getMainHandItem();
            if (!held.isEmpty() && (held.is(ModItemTags.MAGIC_WEAPONS) || held.is(ModItemTags.UNSUPPRESSED_GEAR))) {
                return;
            }
            event.setAmount(event.getAmount() * (float) ServerConfig.dungeonVanillaEffectiveness());
        }
    }

    /** Weakens vanilla shield blocking inside dungeons so mundane shields cannot block 100% of attacks. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onShieldBlock(ShieldBlockEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!isSuppressedDimension(player)) return;
        ItemStack shieldStack = player.getUseItem();
        if (!shieldStack.isEmpty() && shieldStack.is(ModItemTags.UNSUPPRESSED_GEAR)) {
            return;
        }
        float scale = (float) ServerConfig.dungeonVanillaEffectiveness();
        event.setBlockedDamage(event.getBlockedDamage() * scale);
        event.setShieldTakesDamage(true);
        if (!shieldStack.isEmpty()) {
            player.getCooldowns().addCooldown(shieldStack.getItem(), 40);
            player.stopUsingItem();
        }
    }

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot().isArmor()) {
            refreshArmorSuppression(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (player.tickCount % 10 == 0) {
            refreshArmorSuppression(player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            refreshArmorSuppression(player);
            MagicEquipmentManager.reapplyAttributes(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            refreshArmorSuppression(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            refreshArmorSuppression(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clearArmorSuppression(player);
        }
    }
}
