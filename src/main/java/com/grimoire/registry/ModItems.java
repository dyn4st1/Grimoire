package com.grimoire.registry;

import com.grimoire.GrimoireMod;
import com.grimoire.api.MagicAttribute;
import com.grimoire.equipment.MagicEquipSlot;
import com.grimoire.equipment.MagicEquipmentItem;
import com.grimoire.hunter.HunterRank;
import com.grimoire.item.AncientGrimoireItem;
import com.grimoire.item.GrimoirePotionItem;
import com.grimoire.item.MagicXpCrystalItem;
import com.grimoire.item.ResonantSpellbladeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, GrimoireMod.MOD_ID);

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GrimoireMod.MOD_ID);

    // ---- Core Grimoire & Universal Currency ----
    public static final RegistryObject<Item> ANCIENT_GRIMOIRE = ITEMS.register(
            "ancient_grimoire",
            () -> new AncientGrimoireItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant())
    );
    public static final RegistryObject<Item> FALLEN_REALM_CRYSTAL = material("fallen_realm_crystal", Rarity.RARE);

    // ---- E-Rank Dungeon Exclusive Materials (15 items across 5 dungeons) ----
    // 1. Withered Forest
    public static final RegistryObject<Item> VITAL_BRANCH = material("vital_branch", Rarity.COMMON);
    public static final RegistryObject<Item> SPIRIT_FIBER = material("spirit_fiber", Rarity.UNCOMMON);
    public static final RegistryObject<Item> LIFE_CORE = material("life_core", Rarity.RARE);

    // 2. Silent Mine
    public static final RegistryObject<Item> ENCHANTED_ROCK_CRYSTAL = material("enchanted_rock_crystal", Rarity.COMMON);
    public static final RegistryObject<Item> EARTH_SPIRIT_SHARD = material("earth_spirit_shard", Rarity.UNCOMMON);
    public static final RegistryObject<Item> EARTH_CORE = material("earth_core", Rarity.RARE);

    // 3. Permafrost Wastes
    public static final RegistryObject<Item> FROST_CRYSTAL = material("frost_crystal", Rarity.COMMON);
    public static final RegistryObject<Item> FROST_SPIRIT_FRAGMENT = material("frost_spirit_fragment", Rarity.UNCOMMON);
    public static final RegistryObject<Item> PERMAFROST_CORE = material("permafrost_core", Rarity.RARE);

    // 4. Amber Ruins
    public static final RegistryObject<Item> MOLTEN_ASH_SAND = material("molten_ash_sand", Rarity.COMMON);
    public static final RegistryObject<Item> EMBER_CRYSTAL = material("ember_crystal", Rarity.UNCOMMON);
    public static final RegistryObject<Item> BLAZING_CORE = material("blazing_core", Rarity.RARE);

    // 5. Shattered Sky
    public static final RegistryObject<Item> THUNDER_CRYSTAL_SHARD = material("thunder_crystal_shard", Rarity.COMMON);
    public static final RegistryObject<Item> SPATIAL_FRAGMENT = material("spatial_fragment", Rarity.UNCOMMON);
    public static final RegistryObject<Item> VOID_CORE = material("void_core", Rarity.RARE);

    // ---- D-Rank Abyssal Vein Materials & Research Blueprint ----
    public static final RegistryObject<Item> VEIN_CORE = material("vein_core", Rarity.EPIC);
    public static final RegistryObject<Item> GRAVITY_CRYSTAL = material("gravity_crystal", Rarity.RARE);
    public static final RegistryObject<Item> HEAVY_ANCHOR_BLUEPRINT = ITEMS.register(
            "heavy_anchor_blueprint",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant())
    );

    // ---- Exchangeable XP Crystals & Tactical Potions ----
    public static final RegistryObject<Item> LESSER_MAGIC_XP_CRYSTAL = ITEMS.register(
            "lesser_magic_xp_crystal",
            () -> new MagicXpCrystalItem(25, HunterRank.E, Rarity.UNCOMMON)
    );
    public static final RegistryObject<Item> INTERMEDIATE_MAGIC_XP_CRYSTAL = ITEMS.register(
            "intermediate_magic_xp_crystal",
            () -> new MagicXpCrystalItem(100, HunterRank.D, Rarity.RARE)
    );
    public static final RegistryObject<Item> RECOVERY_POTION = ITEMS.register(
            "recovery_potion",
            () -> new GrimoirePotionItem(GrimoirePotionItem.Kind.RECOVERY, Rarity.COMMON)
    );
    public static final RegistryObject<Item> WARD_POTION = ITEMS.register(
            "ward_potion",
            () -> new GrimoirePotionItem(GrimoirePotionItem.Kind.WARD, Rarity.UNCOMMON)
    );
    public static final RegistryObject<Item> AMPLIFICATION_POTION = ITEMS.register(
            "amplification_potion",
            () -> new GrimoirePotionItem(GrimoirePotionItem.Kind.AMPLIFICATION, Rarity.RARE)
    );

    // ---- 5 E-Rank Independent Magic Equipment Items (v0.5.0) ----
    public static final RegistryObject<Item> RIFT_CLOAK = ITEMS.register(
            "rift_cloak",
            () -> new MagicEquipmentItem(new MagicEquipmentItem.EquipmentSpec(
                    MagicEquipSlot.CHEST, HunterRank.E, MagicAttribute.SPACE, MagicEquipmentItem.ModelStyle.CLOAK_E,
                    2.0, 0.5, 0.0, 0.0F, 0.0F, 0.0F,
                    "grimoire.passive.phase_shift.name", "grimoire.passive.phase_shift.desc",
                    "phase_shift", 900 // 45s shared cooldown
            ), Rarity.RARE)
    );
    public static final RegistryObject<Item> STONEHEART_ARMOR = ITEMS.register(
            "stoneheart_armor",
            () -> new MagicEquipmentItem(new MagicEquipmentItem.EquipmentSpec(
                    MagicEquipSlot.CHEST, HunterRank.E, MagicAttribute.EARTH, MagicEquipmentItem.ModelStyle.FULL_ARMOR_E,
                    3.5, 1.0, 0.0, 0.0F, 0.0F, 0.0F,
                    "grimoire.passive.stoneheart_guard.name", "grimoire.passive.stoneheart_guard.desc",
                    "stoneheart_guard", 600 // 30s cooldown
            ), Rarity.RARE)
    );
    public static final RegistryObject<Item> VITAL_BOOTS = ITEMS.register(
            "vital_boots",
            () -> new MagicEquipmentItem(new MagicEquipmentItem.EquipmentSpec(
                    MagicEquipSlot.FEET, HunterRank.E, MagicAttribute.LIFE, MagicEquipmentItem.ModelStyle.NONE,
                    1.0, 0.0, 2.0, 0.0F, 0.0F, 0.0F,
                    "grimoire.passive.vital_revive.name", "grimoire.passive.vital_revive.desc",
                    "vital_revive", 1200 // 60s cooldown
            ), Rarity.UNCOMMON)
    );
    public static final RegistryObject<Item> THUNDERSTRIDE_BOOTS = ITEMS.register(
            "thunderstride_boots",
            () -> new MagicEquipmentItem(new MagicEquipmentItem.EquipmentSpec(
                    MagicEquipSlot.FEET, HunterRank.E, MagicAttribute.LIGHTNING, MagicEquipmentItem.ModelStyle.NONE,
                    1.0, 0.0, 0.0, 0.0F, 0.0F, 0.0F,
                    "grimoire.passive.thunderstride.name", "grimoire.passive.thunderstride.desc",
                    null, 0
            ), Rarity.UNCOMMON)
    );
    public static final RegistryObject<Item> EMBER_CROWN = ITEMS.register(
            "ember_crown",
            () -> new MagicEquipmentItem(new MagicEquipmentItem.EquipmentSpec(
                    MagicEquipSlot.HEAD, HunterRank.E, MagicAttribute.FIRE, MagicEquipmentItem.ModelStyle.CROWN,
                    1.5, 0.0, 0.0, 0.15F, 0.0F, 0.0F,
                    "grimoire.passive.ember_focus.name", "grimoire.passive.ember_focus.desc",
                    null, 0
            ), Rarity.RARE)
    );

    // ---- D-Rank Magic Equipment, Magic Weapon & Mineable Ore BlockItems (v0.5.0 Stage D) ----
    public static final RegistryObject<Item> HEAVY_CRYSTAL_CHESTPLATE = ITEMS.register(
            "heavy_crystal_chestplate",
            () -> new MagicEquipmentItem(new MagicEquipmentItem.EquipmentSpec(
                    MagicEquipSlot.CHEST, HunterRank.D, MagicAttribute.EARTH, MagicEquipmentItem.ModelStyle.FULL_ARMOR_D,
                    5.0, 2.0, 2.0, 0.0F, 0.0F, 0.80F,
                    "grimoire.passive.crystal_anchor_guard.name", "grimoire.passive.crystal_anchor_guard.desc",
                    null, 0
            ), Rarity.EPIC)
    );
    public static final RegistryObject<Item> VOIDPHASE_CLOAK = ITEMS.register(
            "voidphase_cloak",
            () -> new MagicEquipmentItem(new MagicEquipmentItem.EquipmentSpec(
                    MagicEquipSlot.CHEST, HunterRank.D, MagicAttribute.SPACE, MagicEquipmentItem.ModelStyle.CLOAK_D,
                    3.0, 1.0, 0.0, 0.0F, 0.05F, 0.0F,
                    "grimoire.passive.voidphase_shift.name", "grimoire.passive.voidphase_shift.desc",
                    "phase_shift", 700 // 35s cooldown, SHARED with Rift Cloak!
            ), Rarity.EPIC)
    );
    public static final RegistryObject<Item> RESONANT_SPELLBLADE = ITEMS.register(
            "resonant_spellblade",
            ResonantSpellbladeItem::new
    );
    public static final RegistryObject<Item> ABYSSAL_CRYSTAL_ORE_ITEM = ITEMS.register(
            "abyssal_crystal_ore",
            () -> new BlockItem(ModBlocks.ABYSSAL_CRYSTAL_ORE.get(), new Item.Properties().rarity(Rarity.UNCOMMON))
    );
    public static final RegistryObject<Item> GRAVITY_CRYSTAL_ORE_ITEM = ITEMS.register(
            "gravity_crystal_ore",
            () -> new BlockItem(ModBlocks.GRAVITY_CRYSTAL_ORE.get(), new Item.Properties().rarity(Rarity.RARE))
    );

    public static final RegistryObject<CreativeModeTab> GRIMOIRE_TAB = CREATIVE_MODE_TABS.register(
            "grimoire_tab",
            () -> CreativeModeTab.builder()
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    .title(Component.translatable("itemGroup.grimoire"))
                    .icon(() -> ANCIENT_GRIMOIRE.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        for (RegistryObject<Item> entry : ITEMS.getEntries()) {
                            output.accept(entry.get());
                        }
                    })
                    .build()
    );

    private ModItems() {}

    private static RegistryObject<Item> material(String name, Rarity rarity) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().stacksTo(64).rarity(rarity)));
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
    }
}
