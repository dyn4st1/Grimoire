package com.grimoire.registry;

import com.grimoire.GrimoireMod;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Registers Grimoire's mineable Fallen Realm crystal ore blocks for D-rank Abyssal Vein (v0.5.0).
 */
public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, GrimoireMod.MOD_ID);

    public static final RegistryObject<Block> ABYSSAL_CRYSTAL_ORE = BLOCKS.register(
            "abyssal_crystal_ore",
            () -> new DropExperienceBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.DEEPSLATE)
                            .strength(4.0F, 6.0F)
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.AMETHYST)
                            .lightLevel(s -> 7),
                    UniformInt.of(3, 6)
            )
    );

    public static final RegistryObject<Block> GRAVITY_CRYSTAL_ORE = BLOCKS.register(
            "gravity_crystal_ore",
            () -> new DropExperienceBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_PURPLE)
                            .strength(4.5F, 6.0F)
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.AMETHYST_CLUSTER)
                            .lightLevel(s -> 9),
                    UniformInt.of(4, 7)
            )
    );

    private ModBlocks() {}

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }

    public static boolean isMineableDungeonOre(Block block) {
        return block == ABYSSAL_CRYSTAL_ORE.get() || block == GRAVITY_CRYSTAL_ORE.get();
    }
}
