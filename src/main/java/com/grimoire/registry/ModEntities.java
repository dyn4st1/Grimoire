package com.grimoire.registry;

import com.grimoire.GrimoireMod;
import com.grimoire.entity.ArcaniteShardcasterEntity;
import com.grimoire.entity.CrystalStalkerEntity;
import com.grimoire.entity.EmberSentinelEntity;
import com.grimoire.entity.FrostCrystalHoundEntity;
import com.grimoire.entity.GravityWardenEntity;
import com.grimoire.entity.HeartOfTheVeinEntity;
import com.grimoire.entity.ResonancePillarEntity;
import com.grimoire.entity.RockCrystalConstructEntity;
import com.grimoire.entity.ThunderWraithEntity;
import com.grimoire.entity.WitheredTreantEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Registers original Grimoire Fallen Realm dungeon entities (v0.5.0).
 */
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, GrimoireMod.MOD_ID);

    // 5 Original E-Rank Dungeon Monsters
    public static final RegistryObject<EntityType<WitheredTreantEntity>> WITHERED_TREANT = ENTITIES.register(
            "withered_treant",
            () -> EntityType.Builder.of(WitheredTreantEntity::new, MobCategory.MONSTER)
                    .sized(0.85F, 2.35F).clientTrackingRange(10).build("withered_treant")
    );
    public static final RegistryObject<EntityType<RockCrystalConstructEntity>> ROCK_CRYSTAL_CONSTRUCT = ENTITIES.register(
            "rock_crystal_construct",
            () -> EntityType.Builder.of(RockCrystalConstructEntity::new, MobCategory.MONSTER)
                    .sized(1.0F, 2.0F).clientTrackingRange(10).build("rock_crystal_construct")
    );
    public static final RegistryObject<EntityType<FrostCrystalHoundEntity>> FROST_CRYSTAL_HOUND = ENTITIES.register(
            "frost_crystal_hound",
            () -> EntityType.Builder.of(FrostCrystalHoundEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 0.85F).clientTrackingRange(10).build("frost_crystal_hound")
    );
    public static final RegistryObject<EntityType<EmberSentinelEntity>> EMBER_SENTINEL = ENTITIES.register(
            "ember_sentinel",
            () -> EntityType.Builder.of(EmberSentinelEntity::new, MobCategory.MONSTER)
                    .sized(0.8F, 2.0F).fireImmune().clientTrackingRange(10).build("ember_sentinel")
    );
    public static final RegistryObject<EntityType<ThunderWraithEntity>> THUNDER_WRAITH = ENTITIES.register(
            "thunder_wraith",
            () -> EntityType.Builder.of(ThunderWraithEntity::new, MobCategory.MONSTER)
                    .sized(0.75F, 1.95F).clientTrackingRange(10).build("thunder_wraith")
    );

    // 5 Original D-Rank Abyssal Vein Entities (3 Monsters + Resonance Pillar + D+ Boss)
    public static final RegistryObject<EntityType<CrystalStalkerEntity>> CRYSTAL_STALKER = ENTITIES.register(
            "crystal_stalker",
            () -> EntityType.Builder.of(CrystalStalkerEntity::new, MobCategory.MONSTER)
                    .sized(0.85F, 1.75F).clientTrackingRange(10).build("crystal_stalker")
    );
    public static final RegistryObject<EntityType<ArcaniteShardcasterEntity>> ARCANITE_SHARDCASTER = ENTITIES.register(
            "arcanite_shardcaster",
            () -> EntityType.Builder.of(ArcaniteShardcasterEntity::new, MobCategory.MONSTER)
                    .sized(0.75F, 1.95F).clientTrackingRange(12).build("arcanite_shardcaster")
    );
    public static final RegistryObject<EntityType<GravityWardenEntity>> GRAVITY_WARDEN = ENTITIES.register(
            "gravity_warden",
            () -> EntityType.Builder.of(GravityWardenEntity::new, MobCategory.MONSTER)
                    .sized(1.15F, 2.35F).clientTrackingRange(12).build("gravity_warden")
    );
    public static final RegistryObject<EntityType<ResonancePillarEntity>> RESONANCE_PILLAR = ENTITIES.register(
            "resonance_pillar",
            () -> EntityType.Builder.of(ResonancePillarEntity::new, MobCategory.MONSTER)
                    .sized(1.0F, 3.2F).fireImmune().clientTrackingRange(16).build("resonance_pillar")
    );
    public static final RegistryObject<EntityType<HeartOfTheVeinEntity>> HEART_OF_THE_VEIN = ENTITIES.register(
            "heart_of_the_vein",
            () -> EntityType.Builder.of(HeartOfTheVeinEntity::new, MobCategory.MONSTER)
                    .sized(1.5F, 3.2F).fireImmune().clientTrackingRange(16).build("heart_of_the_vein")
    );

    private ModEntities() {}

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
    }

    @SubscribeEvent
    public static void onRegisterAttributes(EntityAttributeCreationEvent event) {
        event.put(WITHERED_TREANT.get(), WitheredTreantEntity.createAttributes().build());
        event.put(ROCK_CRYSTAL_CONSTRUCT.get(), RockCrystalConstructEntity.createAttributes().build());
        event.put(FROST_CRYSTAL_HOUND.get(), FrostCrystalHoundEntity.createAttributes().build());
        event.put(EMBER_SENTINEL.get(), EmberSentinelEntity.createAttributes().build());
        event.put(THUNDER_WRAITH.get(), ThunderWraithEntity.createAttributes().build());
        event.put(CRYSTAL_STALKER.get(), CrystalStalkerEntity.createAttributes().build());
        event.put(ARCANITE_SHARDCASTER.get(), ArcaniteShardcasterEntity.createAttributes().build());
        event.put(GRAVITY_WARDEN.get(), GravityWardenEntity.createAttributes().build());
        event.put(RESONANCE_PILLAR.get(), ResonancePillarEntity.createAttributes().build());
        event.put(HEART_OF_THE_VEIN.get(), HeartOfTheVeinEntity.createAttributes().build());
    }
}
