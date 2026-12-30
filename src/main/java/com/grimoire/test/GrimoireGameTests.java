package com.grimoire.test;

import com.mojang.authlib.GameProfile;
import com.grimoire.GrimoireMod;
import com.grimoire.casting.CastingManager;
import com.grimoire.casting.CastingSession;
import com.grimoire.dungeon.DungeonArenaSavedData;
import com.grimoire.dungeon.DungeonDefinition;
import com.grimoire.dungeon.DungeonInstance;
import com.grimoire.dungeon.DungeonManager;
import com.grimoire.dungeon.DungeonRegistry;
import com.grimoire.dungeon.DungeonStage;
import com.grimoire.hunter.HunterDataManager;
import com.grimoire.hunter.HunterProfile;
import com.grimoire.hunter.HunterRank;
import com.grimoire.quest.QuestId;
import com.grimoire.registry.ModBlockTags;
import com.grimoire.registry.ModDamageTypes;
import com.grimoire.registry.ModItems;
import com.grimoire.spell.ActiveSpellEffectManager;
import com.grimoire.spell.EmberSigilSpell;
import com.grimoire.spell.FlashStepSpell;
import com.grimoire.spell.FrostRingSpell;
import com.grimoire.spell.RiftSlashSpell;
import com.grimoire.spell.SeveranceAngle;
import com.grimoire.spell.StoneAegisSpell;
import com.grimoire.spell.ThunderLanceSpell;
import com.grimoire.spell.VitalBreathSpell;
import com.grimoire.spell.WindGustSpell;
import com.grimoire.spell.WorldSeveranceSpell;
import com.grimoire.world.EntityDamageHandler;
import com.grimoire.world.SeveranceGeometry;
import com.grimoire.world.SeveranceTaskManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * In-engine Minecraft 1.20.1 Forge GameTest integration suite for Project Grimoire v0.4.1.
 *
 * Covers:
 * - All V0.3.0 World Severance tests (vertical/horizontal/diagonal terrain cuts, execution, long-range chunk plane)
 * - All 8 V0.4.1 basic spells, wall occlusion, Flash Step collision + chant interrupt,
 *   Stone Aegis mid-chant concurrency + non-stacking absorption, Alt+1..6 direct slot validation, Creative World Severance
 * - Authentic dungeon combat using REAL lethal damage firing genuine LivingDeathEvent (NEVER discard() fakes!),
 *   regression check proving Boss discard() does NOT falsely clear a dungeon,
 *   full-inventory pending reward overflow + claim + duplicate-claim protection,
 *   3-distinct-dungeon gating rejecting repeat clears of 1 dungeon, and E->D Promotion Trial!
 */
@GameTestHolder(GrimoireMod.MOD_ID)
@PrefixGameTestTemplate(false)
@Mod.EventBusSubscriber(modid = GrimoireMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GrimoireGameTests {
    private GrimoireGameTests() {}

    @SubscribeEvent
    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        event.register(GrimoireGameTests.class);
    }

    @GameTest(templateNamespace = GrimoireMod.MOD_ID, template = "empty", batch = "grimoire_registry", timeoutTicks = 60)
    public static void registryAndDatapackVerification(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(GrimoireMod.id("ancient_grimoire").equals(ForgeRegistries.ITEMS.getKey(ModItems.ANCIENT_GRIMOIRE.get())),
                "Ancient Grimoire must be registered as grimoire:ancient_grimoire");
        helper.assertTrue(GrimoireMod.id("fallen_realm_crystal").equals(ForgeRegistries.ITEMS.getKey(ModItems.FALLEN_REALM_CRYSTAL.get())),
                "Fallen Realm Crystal must be registered as grimoire:fallen_realm_crystal");

        var dmgReg = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        helper.assertTrue(dmgReg.containsKey(ModDamageTypes.WORLD_SEVERANCE), "grimoire:world_severance missing");
        helper.assertTrue(dmgReg.containsKey(ModDamageTypes.WORLD_SEVERANCE_PIERCING), "grimoire:world_severance_piercing missing");
        helper.assertTrue(dmgReg.containsKey(ModDamageTypes.WORLD_SEVERANCE_EXECUTION), "grimoire:world_severance_execution missing");
        helper.assertTrue(dmgReg.containsKey(ModDamageTypes.WIND_GUST), "grimoire:wind_gust missing");
        helper.assertTrue(dmgReg.containsKey(ModDamageTypes.RIFT_SLASH), "grimoire:rift_slash missing");
        helper.assertTrue(dmgReg.containsKey(ModDamageTypes.FROST_RING), "grimoire:frost_ring missing");
        helper.assertTrue(dmgReg.containsKey(ModDamageTypes.EMBER_SIGIL), "grimoire:ember_sigil missing");
        helper.assertTrue(dmgReg.containsKey(ModDamageTypes.THUNDER_LANCE), "grimoire:thunder_lance missing");

        helper.assertTrue(Blocks.BEDROCK.defaultBlockState().is(ModBlockTags.SEVERANCE_PROTECTED),
                "Bedrock must belong to #grimoire:severance_protected");
        helper.assertTrue(Blocks.END_PORTAL_FRAME.defaultBlockState().is(ModBlockTags.SEVERANCE_PROTECTED),
                "End Portal Frame must belong to #grimoire:severance_protected");
        helper.succeed();
    }

    @GameTest(templateNamespace = GrimoireMod.MOD_ID, template = "empty", batch = "grimoire_vertical", timeoutTicks = 80)
    public static void verticalMountainCutAndProtection(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(0, 2, 0));

        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = 0; dy <= 10; dy++) {
                for (int dz = 6; dz <= 11; dz++) {
                    level.setBlock(base.offset(dx, dy, dz), Blocks.STONE.defaultBlockState(), 2);
                }
            }
        }

        BlockPos logPos = base.offset(0, 2, 13);
        BlockPos leafPos = base.offset(0, 4, 13);
        BlockPos plankPos = base.offset(0, 2, 14);
        level.setBlock(logPos, Blocks.OAK_LOG.defaultBlockState(), 2);
        level.setBlock(leafPos, Blocks.OAK_LEAVES.defaultBlockState(), 2);
        level.setBlock(plankPos, Blocks.OAK_PLANKS.defaultBlockState(), 2);

        BlockPos waterloggedPos = base.offset(0, 1, 15);
        BlockPos pureWaterPos = base.offset(0, 1, 16);
        level.setBlock(waterloggedPos, Blocks.STONE_STAIRS.defaultBlockState().setValue(StairBlock.WATERLOGGED, true), 2);
        level.setBlock(pureWaterPos, Blocks.WATER.defaultBlockState(), 2);

        BlockPos bedrockPos = base.offset(0, 1, 7);
        BlockPos barrierPos = base.offset(0, 2, 7);
        BlockPos chestPos = base.offset(0, 3, 7);
        BlockPos cmdPos = base.offset(0, 4, 7);
        level.setBlock(bedrockPos, Blocks.BEDROCK.defaultBlockState(), 2);
        level.setBlock(barrierPos, Blocks.BARRIER.defaultBlockState(), 2);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 2);
        level.setBlock(cmdPos, Blocks.COMMAND_BLOCK.defaultBlockState(), 2);

        Vec3 origin = new Vec3(base.getX() + 0.5, base.getY() + 3.5, base.getZ() + 0.5);
        SeveranceGeometry geom = new SeveranceGeometry(
                origin, 0.0F, 0.0F, SeveranceAngle.VERTICAL, 3.0, 24.0, 400.0, 3.0
        );
        helper.assertTrue(SeveranceTaskManager.enqueue(9001, level, UUID.randomUUID(), geom, false),
                "SeveranceTask must enqueue successfully");

        helper.runAfterDelay(35, () -> {
            helper.assertTrue(level.getBlockState(base.offset(0, 2, 9)).isAir(), "Center stone must be severed");
            helper.assertTrue(level.getBlockState(base.offset(0, 10, 9)).isAir(), "Summit stone must be severed");
            helper.assertTrue(level.getBlockState(base.offset(-4, 3, 9)).is(Blocks.STONE), "Outer left mountain wall must survive");
            helper.assertTrue(level.getBlockState(base.offset(4, 3, 9)).is(Blocks.STONE), "Outer right mountain wall must survive");
            helper.assertTrue(level.getBlockState(logPos).isAir(), "Oak log must be severed");
            helper.assertTrue(level.getBlockState(leafPos).isAir(), "Oak leaves must be severed");
            helper.assertTrue(level.getBlockState(plankPos).isAir(), "Building planks must be severed");

            BlockState wlAfter = level.getBlockState(waterloggedPos);
            helper.assertTrue(wlAfter.is(Blocks.WATER), "Waterlogged block must restore water, got: " + wlAfter);
            helper.assertTrue(level.getBlockState(pureWaterPos).is(Blocks.WATER), "Pure water source must be preserved");
            helper.assertTrue(level.getBlockState(bedrockPos).is(Blocks.BEDROCK), "Bedrock MUST be protected");
            helper.assertTrue(level.getBlockState(barrierPos).is(Blocks.BARRIER), "Barrier MUST be protected");
            helper.assertTrue(level.getBlockState(chestPos).is(Blocks.CHEST) && level.getBlockEntity(chestPos) != null,
                    "Chest BlockEntity MUST be protected");
            helper.assertTrue(level.getBlockState(cmdPos).is(Blocks.COMMAND_BLOCK), "Command block MUST be protected");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = GrimoireMod.MOD_ID, template = "empty", batch = "grimoire_diagonal", timeoutTicks = 80)
    public static void horizontalAndDiagonalTerrainCuts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(0, 14, 0));

        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -5; dy <= 5; dy++) {
                level.setBlock(base.offset(dx, dy, 10), Blocks.DEEPSLATE.defaultBlockState(), 2);
            }
        }
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -4; dy <= 4; dy++) {
                level.setBlock(base.offset(dx, dy, -10), Blocks.SANDSTONE.defaultBlockState(), 2);
            }
        }

        Vec3 origin = new Vec3(base.getX() + 0.5, base.getY() + 0.5, base.getZ() + 0.5);
        SeveranceGeometry diag = new SeveranceGeometry(
                origin, 0.0F, 0.0F, SeveranceAngle.RIGHT_DIAGONAL, 3.0, 18.0, 64.0, 3.0
        );
        SeveranceGeometry horiz = new SeveranceGeometry(
                origin, 180.0F, 0.0F, SeveranceAngle.HORIZONTAL, 3.0, 18.0, 64.0, 3.0
        );
        SeveranceTaskManager.enqueue(9002, level, UUID.randomUUID(), diag, false);
        SeveranceTaskManager.enqueue(9004, level, UUID.randomUUID(), horiz, false);

        helper.runAfterDelay(35, () -> {
            helper.assertTrue(level.getBlockState(base.offset(-3, -3, 10)).isAir(), "Diagonal (-3,-3) must be severed");
            helper.assertTrue(level.getBlockState(base.offset(0, 0, 10)).isAir(), "Diagonal (0,0) must be severed");
            helper.assertTrue(level.getBlockState(base.offset(3, 3, 10)).isAir(), "Diagonal (+3,+3) must be severed");
            helper.assertTrue(level.getBlockState(base.offset(-4, 4, 10)).is(Blocks.DEEPSLATE), "Off-diagonal (-4,+4) must survive");
            helper.assertTrue(level.getBlockState(base.offset(4, -4, 10)).is(Blocks.DEEPSLATE), "Off-diagonal (+4,-4) must survive");
            helper.assertTrue(level.getBlockState(base.offset(-3, 0, -10)).isAir(), "Horizontal (-3,0) must be severed");
            helper.assertTrue(level.getBlockState(base.offset(0, 0, -10)).isAir(), "Horizontal (0,0) must be severed");
            helper.assertTrue(level.getBlockState(base.offset(3, 0, -10)).isAir(), "Horizontal (+3,0) must be severed");
            helper.assertTrue(level.getBlockState(base.offset(0, 4, -10)).is(Blocks.SANDSTONE), "Horizontal roof must survive");
            helper.assertTrue(level.getBlockState(base.offset(0, -4, -10)).is(Blocks.SANDSTONE), "Horizontal floor must survive");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = GrimoireMod.MOD_ID, template = "empty", batch = "grimoire_execution", timeoutTicks = 90)
    public static void executionKillsArmoredHighHpMobAndWitherWhileProtectingCreative(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(0, 6, 0));

        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = 4; dz <= 16; dz++) {
                level.setBlock(base.offset(dx, -1, dz), Blocks.BEDROCK.defaultBlockState(), 2);
                for (int dy = 0; dy <= 5; dy++) {
                    level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }

        Zombie tankMob = EntityType.HUSK.create(level);
        helper.assertTrue(tankMob != null, "Failed to create tank husk");
        tankMob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20000.0);
        tankMob.setHealth(20000.0F);
        tankMob.setAbsorptionAmount(40.0F);
        tankMob.invulnerableTime = 20;
        tankMob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 3));
        ItemStack chestplate = new ItemStack(Items.NETHERITE_CHESTPLATE);
        chestplate.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 4);
        tankMob.setItemSlot(EquipmentSlot.CHEST, chestplate);
        tankMob.setNoAi(true);
        tankMob.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 8.5);
        level.addFreshEntity(tankMob);

        WitherBoss wither = EntityType.WITHER.create(level);
        helper.assertTrue(wither != null, "Failed to create Wither boss");
        wither.setInvulnerableTicks(200);
        wither.setNoAi(true);
        wither.setPos(base.getX() + 0.5, base.getY() + 0.5, base.getZ() + 12.5);
        level.addFreshEntity(wither);

        Zombie outsideMob = EntityType.HUSK.create(level);
        helper.assertTrue(outsideMob != null, "Failed to create control husk");
        outsideMob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        outsideMob.setHealth(200.0F);
        outsideMob.setNoAi(true);
        outsideMob.setPos(base.getX() + 6.5, base.getY(), base.getZ() + 9.5);
        level.addFreshEntity(outsideMob);

        ServerPlayer creativePlayer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "creative_tester")) {
            @Override public boolean isCreative() { return true; }
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
        };
        creativePlayer.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 6.5);
        level.addNewPlayer(creativePlayer);
        float creativeStartHp = creativePlayer.getHealth();

        ServerPlayer survivalPlayer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "survival_tester")) {
            @Override public boolean isCreative() { return false; }
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
        };
        survivalPlayer.setItemSlot(EquipmentSlot.CHEST, chestplate.copy());
        survivalPlayer.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 3));
        survivalPlayer.setAbsorptionAmount(20.0F);
        survivalPlayer.invulnerableTime = 20;
        survivalPlayer.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 10.5);
        level.addNewPlayer(survivalPlayer);

        EnderDragon dragon = EntityType.ENDER_DRAGON.create(level);
        helper.assertTrue(dragon != null, "Failed to create Ender Dragon");
        dragon.setPos(base.getX() + 0.5, base.getY() + 2.0, base.getZ() + 14.5);
        dragon.setNoAi(true);
        level.addFreshEntity(dragon);

        Vec3 origin = new Vec3(base.getX() + 0.5, base.getY() + 1.5, base.getZ() + 0.5);
        SeveranceGeometry geom = new SeveranceGeometry(
                origin, 0.0F, 0.0F, SeveranceAngle.VERTICAL, 3.0, 24.0, 32.0, 3.0
        );
        SeveranceTaskManager.enqueue(9003, level, UUID.randomUUID(), geom, false);

        helper.runAfterDelay(30, () -> {
            helper.assertTrue(tankMob.isDeadOrDying() || !tankMob.isAlive(), "Tank husk must be executed");
            helper.assertTrue(wither.isDeadOrDying() || !wither.isAlive(), "Wither must be executed");
            helper.assertTrue(EntityDamageHandler.isEffectivelyDead(dragon), "Ender Dragon must enter DYING/dead");
            helper.assertTrue(dragon.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.DYING
                    || dragon.isDeadOrDying() || !dragon.isAlive(), "Ender Dragon must die through vanilla DYING phase");
            helper.assertTrue(survivalPlayer.isDeadOrDying() || survivalPlayer.getHealth() <= 0.0F, "Armored Survival player must be executed");
            helper.assertTrue(outsideMob.isAlive() && Math.abs(outsideMob.getHealth() - 200.0F) < 0.5F, "Control mob untouched");
            helper.assertTrue(creativePlayer.isAlive() && Math.abs(creativePlayer.getHealth() - creativeStartHp) < 0.5F, "Creative player immune");

            outsideMob.discard();
            dragon.discard();
            level.removePlayerImmediately(creativePlayer, Entity.RemovalReason.DISCARDED);
            level.removePlayerImmediately(survivalPlayer, Entity.RemovalReason.DISCARDED);
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = GrimoireMod.MOD_ID, template = "empty", batch = "grimoire_longrange", timeoutTicks = 100)
    public static void longDistanceChunkPlaneCutCompletesSafely(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(0, 8, 0));

        BlockPos nearMarker = base.offset(0, 0, 8);
        BlockPos farMarker = base.offset(0, 0, 48);
        level.setBlock(nearMarker, Blocks.OBSIDIAN.defaultBlockState(), 2);
        level.setBlock(farMarker, Blocks.OBSIDIAN.defaultBlockState(), 2);

        Vec3 origin = new Vec3(base.getX() + 0.5, base.getY() + 0.5, base.getZ() + 0.5);
        SeveranceGeometry giantPlane = new SeveranceGeometry(
                origin, 0.0F, 0.0F, SeveranceAngle.VERTICAL, 3.0, 192.0, 512.0, 3.0
        );
        helper.assertTrue(SeveranceTaskManager.enqueue(9005, level, UUID.randomUUID(), giantPlane, false),
                "Long-range giant plane SeveranceTask must enqueue");

        helper.runAfterDelay(50, () -> {
            helper.assertTrue(level.getBlockState(nearMarker).isAir(), "Near obsidian marker must be severed");
            helper.assertTrue(level.getBlockState(farMarker).isAir(), "Far 48-block obsidian marker must be severed");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = GrimoireMod.MOD_ID, template = "empty", batch = "grimoire_v41_spells", timeoutTicks = 220)
    public static void allEightBasicSpellsConcurrencyAndWallOcclusion(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(0, 8, 0));

        // Build clean 24-block testing range along +Z (yaw = 0, pitch = 0)
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -3; dz <= 24; dz++) {
                level.setBlock(base.offset(dx, -1, dz), Blocks.STONE_BRICKS.defaultBlockState(), 2);
                for (int dy = 0; dy <= 4; dy++) {
                    level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }

        // Solid stone brick occlusion wall at dz = 8 spanning dx = -2..2, dy = 0..3
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 0; dy <= 3; dy++) {
                level.setBlock(base.offset(dx, dy, 8), Blocks.STONE_BRICKS.defaultBlockState(), 2);
            }
        }
        // Fragile leaves + cobweb in front of wall (dz = 5, 6) + fire at dz = 3
        BlockPos firePos = base.offset(0, 0, 3);
        level.setBlock(base.offset(0, -1, 3), Blocks.NETHERRACK.defaultBlockState(), 2);
        level.setBlock(firePos, Blocks.FIRE.defaultBlockState(), 2);
        BlockPos leafPos = base.offset(0, 1, 5);
        BlockPos webPos = base.offset(0, 1, 6);
        level.setBlock(leafPos, Blocks.OAK_LEAVES.defaultBlockState(), 2);
        level.setBlock(webPos, Blocks.COBWEB.defaultBlockState(), 2);

        // Targets:
        // 1. frontHusk at dz = 3.6 (exposed to Wind Gust, Rift Slash, Frost Ring, Thunder Lance)
        // 2. behindWallHusk at dz = 10.0 (protected behind solid stone wall at dz = 8!)
        // 3. nearSideHusk at dx = 2.5, dz = 0.5 (within 4m Frost Ring radius, unoccluded)
        // 4. emberTargetHusk at dx = -3.0, dz = 6.0 (for Ember Sigil ground DoT)
        Zombie frontHusk = spawnDummyHusk(level, base.getX() + 0.5, base.getY(), base.getZ() + 3.6, 80.0F);
        Zombie behindWallHusk = spawnDummyHusk(level, base.getX() + 0.5, base.getY(), base.getZ() + 10.0, 80.0F);
        Zombie nearSideHusk = spawnDummyHusk(level, base.getX() + 2.5, base.getY(), base.getZ() + 0.5, 80.0F);

        ItemEntity droppedItem = new ItemEntity(level, base.getX() + 0.5, base.getY() + 0.4, base.getZ() + 2.8, new ItemStack(Items.FEATHER));
        droppedItem.setDeltaMovement(0.0, 0.0, 0.0);
        level.addFreshEntity(droppedItem);

        // Survival Hunter facing +Z
        ServerPlayer hunter = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "v41_spell_hunter")) {
            @Override public boolean isCreative() { return false; }
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isInvulnerableTo(DamageSource s) { return false; }
        };
        hunter.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        hunter.setYRot(0.0F);
        hunter.setXRot(0.0F);
        clearSpawnInvulnerability(hunter);
        level.addNewPlayer(hunter);

        // Also build a tiny wall at dz = 4 for Wind Gust wall-occlusion check on a side target at dx = -4
        Zombie behindWindWall = spawnDummyHusk(level, base.getX() - 4.0, base.getY(), base.getZ() + 3.6, 80.0F);
        for (int dy = 0; dy <= 2; dy++) {
            level.setBlock(base.offset(-2, dy, 2), Blocks.STONE_BRICKS.defaultBlockState(), 2);
            level.setBlock(base.offset(-3, dy, 2), Blocks.STONE_BRICKS.defaultBlockState(), 2);
            level.setBlock(base.offset(-3, dy, 3), Blocks.STONE_BRICKS.defaultBlockState(), 2);
        }

        // --- 1. Security & Wind Gust (Slot 0 = Alt+1) ---
        helper.assertFalse(CastingManager.tryStartCasting(hunter, InteractionHand.MAIN_HAND, 0, WorldSeveranceSpell.ID, SeveranceAngle.VERTICAL),
                "Forged slot spell mismatch / locked World Severance MUST be rejected in Survival");
        float frontHp0 = frontHusk.getHealth();
        float behindWindHp0 = behindWindWall.getHealth();
        helper.assertTrue(CastingManager.tryStartCasting(hunter, InteractionHand.MAIN_HAND, 0, WindGustSpell.ID, SeveranceAngle.HORIZONTAL),
                "Direct slot 0 Wind Gust cast must succeed");
        helper.assertTrue(frontHusk.getHealth() < frontHp0, "Wind Gust must hit exposed front husk");
        helper.assertTrue(Math.abs(behindWindWall.getHealth() - behindWindHp0) < 0.01F, "Wind Gust MUST NOT hit husk behind solid wall");
        helper.assertTrue(droppedItem.getDeltaMovement().z > 0.08, "Wind Gust must push dropped item");
        helper.assertTrue(level.getBlockState(firePos).isAir(), "Wind Gust must extinguish fire");

        // --- 2. Rift Slash (Slot 1 = Alt+2): wall occlusion + fragile foliage cut + Flash Step auto-unlock ---
        helper.assertTrue(CastingManager.tryStartCasting(hunter, InteractionHand.MAIN_HAND, 1, RiftSlashSpell.ID, SeveranceAngle.VERTICAL),
                "Direct slot 1 Rift Slash chant start must succeed");
        float frontHpBeforeRift = frontHusk.getHealth();
        float behindWallHpBeforeRift = behindWallHusk.getHealth();

        helper.runAfterDelay(26, () -> {
            CastingManager.handleReleaseRequest(hunter, 0, 0.0F, 0.0F, SeveranceAngle.VERTICAL, 8);
            helper.assertTrue(frontHusk.getHealth() < frontHpBeforeRift, "Rift Slash must damage exposed front husk");
            helper.assertTrue(Math.abs(behindWallHusk.getHealth() - behindWallHpBeforeRift) < 0.01F,
                    "Rift Slash MUST stop at solid wall and NOT harm behindWallHusk!");
            helper.assertTrue(level.getBlockState(leafPos).isAir(), "Rift Slash must cut oak leaves");
            helper.assertTrue(level.getBlockState(webPos).isAir(), "Rift Slash must cut cobweb");
            helper.assertTrue(level.getBlockState(base.offset(0, 1, 8)).is(Blocks.STONE_BRICKS), "Stone brick wall must stay intact");

            // Flash Step MUST now be auto-unlocked & auto-slotted after both starter tutorials!
            HunterProfile prof = HunterDataManager.getProfile(hunter);
            helper.assertTrue(prof.isSpellUnlocked(FlashStepSpell.ID),
                    "Flash Step MUST auto-unlock after completing Wind Gust & Rift Slash tutorials!");

            // Unlock remaining 5 dungeon spells on this spell-tester hunter to test all 6 new spells + 4-slot concurrency
            HunterDataManager.update(hunter, p -> {
                p.unlockSpell(VitalBreathSpell.ID);
                p.unlockSpell(StoneAegisSpell.ID);
                p.unlockSpell(FrostRingSpell.ID);
                p.unlockSpell(EmberSigilSpell.ID);
                p.unlockSpell(ThunderLanceSpell.ID);
                p.setCastSlot(0, VitalBreathSpell.ID, false);
                p.setCastSlot(1, FrostRingSpell.ID, false);
                p.setCastSlot(2, FlashStepSpell.ID, false);
                p.setCastSlot(3, StoneAegisSpell.ID, false);
                helper.assertFalse(p.setCastSlot(4, EmberSigilSpell.ID, false), "v0.5.0 must strictly enforce 4 cast slots (0..3)");
            });

            // --- 3. Flash Step collision check + Chant Interruption check ---
            // Position hunter facing the solid wall at dz=8 from dz=5.5 (2.5m away) -> MUST stop BEFORE dz=8!
            hunter.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 5.5);
            hunter.setYRot(0.0F);
            hunter.setXRot(0.0F);
            // Start a Vital Breath chant (slot 0), then immediately cast Flash Step (slot 2) -> MUST cancel chant & stop before wall!
            helper.assertTrue(CastingManager.tryStartCasting(hunter, InteractionHand.MAIN_HAND, 0, VitalBreathSpell.ID, SeveranceAngle.VERTICAL),
                    "Vital Breath chant must start");
            helper.assertTrue(CastingManager.isPlayerCasting(hunter.getUUID()), "Chant session must be active");
            helper.assertTrue(CastingManager.tryStartCasting(hunter, InteractionHand.MAIN_HAND, 2, FlashStepSpell.ID, SeveranceAngle.VERTICAL),
                    "Flash Step direct slot 2 must cast and interrupt chant");
            helper.assertFalse(CastingManager.isPlayerCasting(hunter.getUUID()),
                    "Flash Step (INTERRUPT_CHANT) MUST cancel the active Vital Breath chant!");
            helper.assertTrue(hunter.getZ() > base.getZ() + 5.8 && hunter.getZ() < base.getZ() + 7.95,
                    "Flash Step must dash forward yet STOP cleanly before solid stone wall at dz=8! z=" + (hunter.getZ() - base.getZ()));

            // --- 4. Stone Aegis MID-CHANT CONCURRENCY + Non-Stacking + LivingHurtEvent Absorption + Vital Breath Heal ---
            hunter.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
            hunter.setHealth(10.0F);
            helper.assertTrue(CastingManager.tryStartCasting(hunter, InteractionHand.MAIN_HAND, 0, VitalBreathSpell.ID, SeveranceAngle.VERTICAL),
                    "Vital Breath chant must start for concurrency check");
            CastingSession sessionBefore = CastingManager.getActiveSession(hunter.getUUID());
            helper.assertTrue(sessionBefore != null, "Vital Breath session must exist");
            int castIdBefore = sessionBefore.getCastId();

            // Cast Stone Aegis (slot 3) WHILE chanting Vital Breath!
            helper.assertTrue(CastingManager.tryStartCasting(hunter, InteractionHand.MAIN_HAND, 3, StoneAegisSpell.ID, SeveranceAngle.VERTICAL),
                    "Stone Aegis (ALLOW_DURING_CHANT) MUST cast during active chant!");
            CastingSession sessionAfter = CastingManager.getActiveSession(hunter.getUUID());
            helper.assertTrue(sessionAfter != null && sessionAfter.getCastId() == castIdBefore,
                    "Stone Aegis MUST NOT cancel or reset the ongoing Vital Breath chant!");
            helper.assertTrue(Math.abs(ActiveSpellEffectManager.getActiveShieldHp(hunter.getUUID()) - 6.0F) < 0.05F,
                    "Stone Aegis shield must be 6.0 HP");

            // Non-stacking check: calling activateStoneAegis again must stay capped at 6.0 HP (never 12.0!)
            ActiveSpellEffectManager.activateStoneAegis(hunter, 6.0F, 100);
            helper.assertTrue(Math.abs(ActiveSpellEffectManager.getActiveShieldHp(hunter.getUUID()) - 6.0F) < 0.05F,
                    "Stone Aegis MUST NOT stack above 6.0 HP");

            // Hurt hunter with 8.0 magic damage -> 6.0 absorbed by Stone Aegis, only 2.0 reaches health (10 -> 8 HP)
            hunter.hurt(level.damageSources().magic(), 8.0F);
            helper.assertTrue(ActiveSpellEffectManager.getActiveShieldHp(hunter.getUUID()) <= 0.01F,
                    "Stone Aegis shield must deplete after absorbing 6 of 8 damage");
            helper.assertTrue(Math.abs(hunter.getHealth() - 8.0F) < 0.25F,
                    "Stone Aegis must absorb 6.0 of 8.0 damage leaving ~8.0 HP, got: " + hunter.getHealth());

            // Wait 32 ticks for the uninterrupted Vital Breath chant to finish & heal +6 HP (8 -> 14 HP)!
            helper.runAfterDelay(32, () -> {
                CastingManager.handleReleaseRequest(hunter, castIdBefore, 0.0F, 0.0F, SeveranceAngle.VERTICAL, 8);
                helper.assertTrue(Math.abs(hunter.getHealth() - 14.0F) < 0.25F,
                        "Vital Breath must heal 6.0 HP (8 -> 14), got: " + hunter.getHealth());

                // --- 5. Frost Ring (20t chant): 4 dmg + Slowness II in 4m ---
                float sideHpBefore = nearSideHusk.getHealth();
                helper.assertTrue(CastingManager.tryStartCasting(hunter, InteractionHand.MAIN_HAND, 1, FrostRingSpell.ID, SeveranceAngle.HORIZONTAL),
                        "Frost Ring direct slot 1 chant start must succeed");

                helper.runAfterDelay(22, () -> {
                    CastingManager.handleReleaseRequest(hunter, 0, 0.0F, 0.0F, SeveranceAngle.HORIZONTAL, 8);
                    helper.assertTrue(nearSideHusk.getHealth() < sideHpBefore - 3.5F,
                            "Frost Ring must deal ~4 damage to nearby husk");
                    helper.assertTrue(nearSideHusk.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                            "Frost Ring must apply Slowness to nearby husk");

                    // --- 6. Ember Sigil (20t chant): independent DoT zone with ZERO fire block spread ---
                    // Stand right near frontHusk (dz=3.6) looking down slightly so sigil spawns under frontHusk!
                    hunter.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 1.0);
                    hunter.setYRot(0.0F);
                    hunter.setXRot(28.0F);
                    float frontHpBeforeEmber = frontHusk.getHealth();
                    helper.assertTrue(CastingManager.tryStartCasting(hunter, InteractionHand.MAIN_HAND, -1, EmberSigilSpell.ID, SeveranceAngle.HORIZONTAL),
                            "Ember Sigil chant start must succeed");

                    helper.runAfterDelay(22, () -> {
                        CastingManager.handleReleaseRequest(hunter, 0, 0.0F, 28.0F, SeveranceAngle.HORIZONTAL, 8);
                        helper.assertTrue(ActiveSpellEffectManager.getActiveSigilCount() >= 1,
                                "Ember Sigil must spawn an active DoT zone");

                        // Wait 25 ticks so Ember Sigil pulses at least twice, AND test Thunder Lance (16t) concurrently!
                        hunter.setXRot(0.0F);
                        Zombie lineTarget2 = spawnDummyHusk(level, base.getX() + 0.5, base.getY(), base.getZ() + 6.0, 80.0F);
                        float line2Before = lineTarget2.getHealth();
                        float behindBeforeThunder = behindWallHusk.getHealth();

                        helper.assertTrue(CastingManager.tryStartCasting(hunter, InteractionHand.MAIN_HAND, -1, ThunderLanceSpell.ID, SeveranceAngle.VERTICAL),
                                "Thunder Lance chant start must succeed while Ember Sigil is ticking!");

                        helper.runAfterDelay(18, () -> {
                            CastingManager.handleReleaseRequest(hunter, 0, 0.0F, 0.0F, SeveranceAngle.VERTICAL, 8);
                            helper.assertTrue(frontHusk.getHealth() < frontHpBeforeEmber - 5.0F,
                                    "Front husk must take Ember Sigil DoT + Thunder Lance pierce damage");
                            helper.assertTrue(lineTarget2.getHealth() < line2Before - 7.0F,
                                    "Thunder Lance must pierce through front husk and deal 8 dmg to 2nd lined-up husk!");
                            helper.assertTrue(Math.abs(behindWallHusk.getHealth() - behindBeforeThunder) < 0.01F,
                                    "Thunder Lance MUST STOP at solid stone wall and NEVER harm husk behind wall!");

                            // Verify ZERO fire blocks spawned around Ember Sigil
                            boolean anyFire = false;
                            for (int dx = -3; dx <= 3; dx++) {
                                for (int dz = 1; dz <= 6; dz++) {
                                    if (level.getBlockState(base.offset(dx, 0, dz)).is(Blocks.FIRE)) anyFire = true;
                                }
                            }
                            helper.assertFalse(anyFire, "Ember Sigil MUST NOT spawn spreading fire blocks!");

                            // --- 7. Creative World Severance zero-cooldown verification ---
                            ServerPlayer creative = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "v41_creative")) {
                                @Override public boolean isCreative() { return true; }
                                @Override public boolean isSpectator() { return false; }
                            };
                            creative.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
                            level.addNewPlayer(creative);
                            helper.assertTrue(CastingManager.tryStartCasting(creative, InteractionHand.MAIN_HAND, -1, WorldSeveranceSpell.ID, SeveranceAngle.VERTICAL),
                                    "Creative mode MUST still cast World Severance");
                            CastingManager.cancelCasting(creative, false);

                            // Cleanup
                            frontHusk.discard();
                            behindWallHusk.discard();
                            nearSideHusk.discard();
                            behindWindWall.discard();
                            lineTarget2.discard();
                            droppedItem.discard();
                            level.removePlayerImmediately(hunter, Entity.RemovalReason.DISCARDED);
                            level.removePlayerImmediately(creative, Entity.RemovalReason.DISCARDED);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    @GameTest(templateNamespace = GrimoireMod.MOD_ID, template = "empty", batch = "grimoire_v41_dungeons", timeoutTicks = 160)
    public static void authenticDungeonCombatRewardsOverflowThreeDistinctAndPromotionTrial(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        var server = overworld.getServer();
        BlockPos startPos = helper.absolutePos(new BlockPos(2, 10, 2));

        // 1. Verify all 5 E-rank dimensions exist independently
        List<DungeonDefinition> allDungeons = DungeonRegistry.getByRank(HunterRank.E);
        helper.assertTrue(allDungeons.size() == 5, "Must register 5 E-rank dungeons");
        // Force E-dungeon arena chunks for headless FakePlayer and wait until async EntityStorage finishes loading!
        List<ServerLevel> eLevels = new ArrayList<>();
        for (DungeonDefinition def : allDungeons) {
            ServerLevel dLvl = server.getLevel(def.dimensionKey());
            helper.assertTrue(dLvl != null && dLvl != overworld,
                    "Independent dimension missing: " + def.dimensionKey().location());
            eLevels.add(dLvl);
        }

        ServerPlayer hunter = new FakePlayer(overworld, new GameProfile(UUID.randomUUID(), "v41_real_combat_hunter")) {
            @Override public boolean isCreative() { return false; }
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isInvulnerableTo(DamageSource s) { return false; }
        };
        hunter.setPos(startPos.getX() + 0.5, startPos.getY(), startPos.getZ() + 0.5);
        overworld.addNewPlayer(hunter);

        whenArenaEntitiesLoaded(helper, eLevels, 7, () -> {
            // =====================================================================
            // RUN 1: WITHERED FOREST + BUG FIX 1 REGRESSION (discard != victory!)
            // =====================================================================
            ServerLevel forestLvl = server.getLevel(DungeonRegistry.WITHERED_FOREST_DIM);
            helper.assertTrue(forestLvl != null, "Forest dimension must exist");
            helper.assertTrue(DungeonManager.enterDungeon(hunter, DungeonRegistry.WITHERED_FOREST_ID),
                    "Must enter Withered Forest");
        DungeonInstance forestInst = DungeonManager.getActiveInstance(DungeonRegistry.WITHERED_FOREST_DIM);
        helper.assertTrue(forestInst != null, "Forest instance must be active");

        // Clear Stage 1 & Stage 2 via REAL LETHAL COMBAT firing authentic LivingDeathEvent
        clearStageViaRealCombat(helper, forestLvl, forestInst, hunter, 20.0, DungeonStage.STAGE_2);
        clearStageViaRealCombat(helper, forestLvl, forestInst, hunter, 48.0, DungeonStage.BOSS);

        // Trigger Boss spawn
        hunter.setPos(0.5, DungeonDefinition.FLOOR_Y + 1.1, 78.0);
        forestInst.tick(forestLvl, hunter);
        helper.assertTrue(forestInst.getBossEntityId() != null, "Withered Warden must spawn");
        Entity vanishedBoss = forestLvl.getEntity(forestInst.getBossEntityId());
        helper.assertTrue(vanishedBoss instanceof LivingEntity, "Boss must be LivingEntity");

        // REGRESSION CHECK (Bug Fix 1): Abnormal boss.discard() MUST NOT falsely complete the dungeon!
        vanishedBoss.discard();
        forestInst.tick(forestLvl, hunter);
        helper.assertTrue(forestInst.getStage() == DungeonStage.BOSS,
                "REGRESSION: Discarding/unloading Boss MUST NOT complete the dungeon!");
        helper.assertTrue(HunterDataManager.getProfile(hunter).getClearCount(DungeonRegistry.WITHERED_FOREST_ID) == 0,
                "Clear count must still be 0 after abnormal Boss discard!");

        // Advance ticks so instance safely detects missing Boss & restores Boss encounter!
        for (int t = 0; t < 44; t++) {
            forestInst.tick(forestLvl, hunter);
        }
        helper.assertTrue(forestInst.getBossEntityId() != null, "Missing Boss must be cleanly restored");
        Entity restoredBoss = forestLvl.getEntity(forestInst.getBossEntityId());
        helper.assertTrue(restoredBoss instanceof LivingEntity, "Restored Boss must exist");

        // NOW defeat Boss via REAL LETHAL DAMAGE firing genuine LivingDeathEvent!
        killAuthentically(helper, forestLvl, (LivingEntity) restoredBoss, hunter);
        helper.assertTrue(forestInst.getStage() == DungeonStage.COMPLETED,
                "Authentic Boss LivingDeathEvent MUST complete Withered Forest!");
        HunterProfile afterForest = HunterDataManager.getProfile(hunter);
        helper.assertTrue(afterForest.getClearCount(DungeonRegistry.WITHERED_FOREST_ID) == 1, "Forest clear count == 1");
        helper.assertTrue(afterForest.hasClaimedFirstClear(DungeonRegistry.WITHERED_FOREST_ID), "Forest first-clear claimed");
        helper.assertTrue(afterForest.isSpellUnlocked(VitalBreathSpell.ID), "Withered Forest first clear MUST unlock Vital Breath (生息)");
        helper.assertTrue(countItem(hunter, ModItems.FALLEN_REALM_CRYSTAL.get()) == 5,
                "Withered Forest v0.5.0 first clear must grant 5 Fallen Realm Crystals");
        helper.assertTrue(countItem(hunter, ModItems.LIFE_CORE.get()) >= 1,
                "Withered Forest first clear must grant Life Core exclusive material");
        helper.assertTrue(DungeonManager.returnCompletedPlayer(hunter) && hunter.serverLevel() == overworld,
                "Safe return to Overworld after Withered Forest");

        // =====================================================================
        // RUN 2: SILENT MINE WITH 100% FULL INVENTORY (OVERFLOW PENDING QUEUE!)
        // =====================================================================
        for (int slot = 0; slot < hunter.getInventory().items.size(); slot++) {
            hunter.getInventory().items.set(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        runFullAuthenticDungeonClear(helper, server, hunter, DungeonRegistry.SILENT_MINE_ID, DungeonRegistry.SILENT_MINE_DIM);
        HunterProfile afterMine = HunterDataManager.getProfile(hunter);
        helper.assertTrue(afterMine.isSpellUnlocked(StoneAegisSpell.ID), "Silent Mine first clear MUST unlock Stone Aegis (岩障)");
        helper.assertTrue(afterMine.getPendingRewardTotalStacks() > 0,
                "Full inventory MUST safely store overflow rewards in pendingRewards instead of losing them!");

        // Free inventory, claim pending rewards, and verify duplicate claim grants 0!
        hunter.getInventory().clearContent();
        int claimed1 = HunterDataManager.claimPendingRewards(hunter);
        helper.assertTrue(claimed1 > 0, "claimPendingRewards must deliver queued overflow items");
        helper.assertTrue(countItem(hunter, ModItems.FALLEN_REALM_CRYSTAL.get()) == 5,
                "Claimed Silent Mine pending rewards must include 5 Fallen Realm Crystals");
        helper.assertTrue(countItem(hunter, ModItems.EARTH_CORE.get()) >= 1,
                "Claimed Silent Mine pending rewards must include Earth Core");
        helper.assertTrue(HunterDataManager.getProfile(hunter).getPendingRewardTotalStacks() == 0,
                "Pending queue must be empty after full claim");
        int claimed2 = HunterDataManager.claimPendingRewards(hunter);
        helper.assertTrue(claimed2 == 0, "Duplicate claimPendingRewards MUST grant 0 items (no duplication!)");

        // =====================================================================
        // RUN 3 & 4: REPEAT WITHERED FOREST (FAST RESET + REJECTS 3-OF-SAME!)
        // =====================================================================
        helper.assertTrue(DungeonArenaSavedData.get(forestLvl).isInitialArenaBuilt(),
                "Withered Forest arena cache flag must be true for fast incremental local reset");
        int crystalsBeforeRepeat = countItem(hunter, ModItems.FALLEN_REALM_CRYSTAL.get());
        runFullAuthenticDungeonClear(helper, server, hunter, DungeonRegistry.WITHERED_FOREST_ID, DungeonRegistry.WITHERED_FOREST_DIM);
        int crystalsAfterRepeat = countItem(hunter, ModItems.FALLEN_REALM_CRYSTAL.get());
        helper.assertTrue(crystalsAfterRepeat - crystalsBeforeRepeat == 2,
                "Repeat clear must grant repeat reward (2 crystals) and NEVER duplicate first-clear reward (5 crystals)!");

        runFullAuthenticDungeonClear(helper, server, hunter, DungeonRegistry.WITHERED_FOREST_ID, DungeonRegistry.WITHERED_FOREST_DIM);
        HunterProfile afterRepeats = HunterDataManager.getProfile(hunter);
        helper.assertTrue(afterRepeats.getTotalClears() == 4, "Total clears must be 4");
        helper.assertTrue(afterRepeats.getDistinctClearedEDungeonCount() == 2,
                "Repeating Withered Forest MUST NOT count as 3 distinct dungeons! distinct=" + afterRepeats.getDistinctClearedEDungeonCount());
        helper.assertFalse(DungeonManager.enterPromotionTrial(hunter),
                "Promotion Trial MUST be rejected with only 2 distinct E-rank dungeons!");
        helper.assertFalse(HunterDataManager.attemptPromoteToD(hunter),
                "Rank D promotion MUST be rejected with only 2 distinct E-rank dungeons!");

        // =====================================================================
        // RUN 5: 3RD DISTINCT DUNGEON (PERMAFROST WASTES) -> UNLOCKS TRIAL!
        // =====================================================================
        runFullAuthenticDungeonClear(helper, server, hunter, DungeonRegistry.PERMAFROST_WASTES_ID, DungeonRegistry.PERMAFROST_WASTES_DIM);
        HunterProfile afterThree = HunterDataManager.getProfile(hunter);
        helper.assertTrue(afterThree.isSpellUnlocked(FrostRingSpell.ID), "Permafrost Wastes first clear MUST unlock Frost Ring (霜环)");
        helper.assertTrue(afterThree.getDistinctClearedEDungeonCount() == 3, "Must now have 3 distinct E-rank dungeons");
        helper.assertTrue(afterThree.isQuestCompleted(QuestId.CLEAR_THREE_E_DUNGEONS), "Quest 6 must complete");
        helper.assertTrue(afterThree.isPromotionTrialDUnlocked(), "Promotion Trial must now be unlocked");
        helper.assertFalse(HunterDataManager.attemptPromoteToD(hunter),
                "Rank D promotion MUST still be rejected BEFORE completing Promotion Trial!");

        // =====================================================================
        // RUN 6: E -> D PROMOTION TRIAL (REAL COMBAT) -> IDEMPOTENT RANK D!
        // =====================================================================
        helper.assertTrue(DungeonManager.enterPromotionTrial(hunter), "Must enter E->D Promotion Trial after 3 distinct dungeons");
        ServerLevel skyLvl = server.getLevel(DungeonRegistry.SHATTERED_SKY_DIM);
        DungeonInstance trialInst = DungeonManager.getActiveInstance(DungeonRegistry.SHATTERED_SKY_DIM);
        helper.assertTrue(skyLvl != null && trialInst != null && trialInst.isPromotionTrial(),
                "Active Promotion Trial instance must run in Shattered Sky");

        clearStageViaRealCombat(helper, skyLvl, trialInst, hunter, 20.0, DungeonStage.STAGE_2);
        clearStageViaRealCombat(helper, skyLvl, trialInst, hunter, 48.0, DungeonStage.BOSS);

        hunter.setPos(0.5, DungeonDefinition.FLOOR_Y + 1.1, 78.0);
        trialInst.tick(skyLvl, hunter);
        helper.assertTrue(trialInst.getBossEntityId() != null, "Trial Arbiter Boss must spawn");
        Entity arbiter = skyLvl.getEntity(trialInst.getBossEntityId());
        helper.assertTrue(arbiter instanceof LivingEntity, "Trial Arbiter must exist");
        killAuthentically(helper, skyLvl, (LivingEntity) arbiter, hunter);

        helper.assertTrue(trialInst.getStage() == DungeonStage.COMPLETED, "Authentic Trial Arbiter death must complete Trial");
        helper.assertTrue(DungeonManager.returnCompletedPlayer(hunter) && hunter.serverLevel() == overworld,
                "Safe return to Overworld after Promotion Trial");

        HunterProfile afterTrial = HunterDataManager.getProfile(hunter);
        helper.assertTrue(afterTrial.isPromotionTrialDCompleted(), "Promotion Trial completion must persist");
        helper.assertTrue(afterTrial.isQuestCompleted(QuestId.COMPLETE_PROMOTION_TRIAL), "Quest 7 must complete");
        helper.assertTrue(HunterDataManager.attemptPromoteToD(hunter), "Formal E -> D promotion must now succeed!");
        helper.assertTrue(HunterDataManager.getProfile(hunter).getRank() == HunterRank.D, "Hunter must now be Rank D");
        helper.assertTrue(HunterDataManager.getProfile(hunter).isQuestCompleted(QuestId.CLEAR_AND_PROMOTE_D), "Quest 8 must complete");
        helper.assertFalse(HunterDataManager.attemptPromoteToD(hunter), "Duplicate Rank D promotion must be rejected");

        // Verify voluntary exit also resets cleanly and returns to Overworld
        helper.assertTrue(DungeonManager.enterDungeon(hunter, DungeonRegistry.AMBER_RUINS_ID), "Rank D can still enter E dungeons");
        helper.assertTrue(DungeonManager.leaveDungeonVoluntarily(hunter) && hunter.serverLevel() == overworld,
                "Voluntary exit must return cleanly to Overworld");

        hunter.serverLevel().removePlayerImmediately(hunter, Entity.RemovalReason.DISCARDED);
        helper.succeed();
        });
    }

    @GameTest(templateNamespace = GrimoireMod.MOD_ID, template = "empty", batch = "grimoire_v5_stage_a", timeoutTicks = 120)
    public static void stageABugFixesPartialOverflowWaveRecoveryAndSafeLanding(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        var server = overworld.getServer();
        BlockPos base = helper.absolutePos(new BlockPos(4, 12, 4));

        ServerPlayer tester = new FakePlayer(overworld, new GameProfile(UUID.randomUUID(), "v5_stage_a_tester")) {
            @Override public boolean isCreative() { return false; }
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isInvulnerableTo(DamageSource s) { return false; }
        };
        tester.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        overworld.addNewPlayer(tester);

        var crystalId = GrimoireMod.id("fallen_realm_crystal");
        var crystalItem = ModItems.FALLEN_REALM_CRYSTAL.get();

        // --- Bug Fix 1A: Completely empty inventory ---
        tester.getInventory().clearContent();
        int qEmpty = HunterDataManager.grantOrQueueItems(tester, List.of(new HunterProfile.PendingItemReward(crystalId, 5)));
        helper.assertTrue(qEmpty == 0 && countItem(tester, crystalItem) == 5, "Empty inventory must take all 5 crystals");

        // --- Bug Fix 1B: PARTIAL STACK INSERTION (35 full stone slots + 62 crystals -> room for ONLY 2!) ---
        for (int i = 0; i < 35; i++) {
            tester.getInventory().items.set(i, new ItemStack(Items.COBBLESTONE, 64));
        }
        tester.getInventory().items.set(35, new ItemStack(crystalItem, 62));
        int qPartial = HunterDataManager.grantOrQueueItems(tester, List.of(new HunterProfile.PendingItemReward(crystalId, 5)));
        helper.assertTrue(countItem(tester, crystalItem) == 64, "Partial insert must top stack up to 64");
        helper.assertTrue(qPartial == 3, "Partial insert MUST queue exact 3 leftover crystals (not lose them!), got: " + qPartial);
        helper.assertTrue(HunterDataManager.getProfile(tester).getPendingRewards().get(0).count() == 3,
                "Pending queue must hold exact 3 leftover crystals");

        // --- Bug Fix 1C: Completely full inventory adds cleanly to pending queue ---
        int qFull = HunterDataManager.grantOrQueueItems(tester, List.of(new HunterProfile.PendingItemReward(crystalId, 4)));
        helper.assertTrue(qFull == 4, "Full inventory must queue all 4 crystals");
        helper.assertTrue(HunterDataManager.getProfile(tester).getPendingRewards().get(0).count() == 7,
                "Pending queue must hold 3 + 4 = 7 crystals");

        // --- Bug Fix 1D: Consecutive partial claim + final claim + duplicate guard ---
        tester.getInventory().items.set(35, new ItemStack(crystalItem, 61)); // space for exactly 3!
        int c1 = HunterDataManager.claimPendingRewards(tester);
        helper.assertTrue(c1 == 3 && countItem(tester, crystalItem) == 64, "First partial claim must take exactly 3");
        helper.assertTrue(HunterDataManager.getProfile(tester).getPendingRewards().get(0).count() == 4,
                "Exactly 4 must remain pending after partial claim");

        tester.getInventory().clearContent();
        int c2 = HunterDataManager.claimPendingRewards(tester);
        helper.assertTrue(c2 == 4 && countItem(tester, crystalItem) == 4, "Second claim must take remaining 4");
        helper.assertTrue(HunterDataManager.getProfile(tester).getPendingRewards().isEmpty(), "Queue empty after full claim");
        helper.assertTrue(HunterDataManager.claimPendingRewards(tester) == 0, "Third claim must grant 0");

        // --- Bug Fix 4: Safe Landing check avoids lava pit and finds neighboring solid ground ---
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                overworld.setBlock(base.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 2);
                overworld.setBlock(base.offset(dx, 0, dz), Blocks.AIR.defaultBlockState(), 2);
                overworld.setBlock(base.offset(dx, 1, dz), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        overworld.setBlock(base.offset(0, 0, 0), Blocks.LAVA.defaultBlockState(), 2);
        Vec3 safe = DungeonManager.findSafeLanding(overworld, base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        helper.assertTrue(safe != null, "findSafeLanding must locate safe neighbor near lava");
        helper.assertFalse(overworld.getBlockState(BlockPos.containing(safe)).is(Blocks.LAVA),
                "findSafeLanding MUST NEVER land player in lava!");

        // --- Bug Fix 2: Abnormal Wave Mob Discard does NOT count as kill AND respawns cleanly ---
        ServerLevel forestLvl = server.getLevel(DungeonRegistry.WITHERED_FOREST_DIM);
        helper.assertTrue(forestLvl != null, "Withered Forest dimension must exist");
        whenArenaEntitiesLoaded(helper, List.of(forestLvl), 4, () -> {
            helper.assertTrue(DungeonManager.enterDungeon(tester, DungeonRegistry.WITHERED_FOREST_ID),
                    "Must enter Withered Forest for wave recovery check");
            DungeonInstance inst = DungeonManager.getActiveInstance(DungeonRegistry.WITHERED_FOREST_DIM);
            helper.assertTrue(inst != null, "Active instance required");
            tester.setPos(0.5, DungeonDefinition.FLOOR_Y + 1.1, 20.0);
            inst.tick(forestLvl, tester);
            int waveCount = inst.getActiveWaveEntities().size();
            helper.assertTrue(waveCount >= 2, "Stage 1 must spawn wave mobs");
            UUID vanishedId = inst.getActiveWaveEntities().iterator().next();
            Entity vanishedMob = forestLvl.getEntity(vanishedId);
            helper.assertTrue(vanishedMob != null, "Wave mob must exist before discard");
            vanishedMob.discard(); // Simulate abnormal removal without LivingDeathEvent!

            inst.tick(forestLvl, tester);
            helper.assertTrue(inst.getStage() == DungeonStage.STAGE_1 && inst.getActiveWaveEntities().size() == waveCount,
                    "Abnormal wave mob discard MUST NOT count as kill!");
            for (int t = 0; t < 42; t++) {
                inst.tick(forestLvl, tester);
            }
            helper.assertTrue(inst.getStage() == DungeonStage.STAGE_1 && inst.getActiveWaveEntities().size() == waveCount,
                    "Abnormal vanished wave mob MUST cleanly respawn after 40 ticks (no deadlock!)");
            helper.assertFalse(inst.getActiveWaveEntities().contains(vanishedId),
                    "Old vanished UUID must be replaced by fresh respawned mob UUID");

            DungeonManager.leaveDungeonVoluntarily(tester);
            tester.serverLevel().removePlayerImmediately(tester, Entity.RemovalReason.DISCARDED);
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = GrimoireMod.MOD_ID, template = "empty", batch = "grimoire_v5_stage_b", timeoutTicks = 140)
    public static void stageBEconomyMasteryAndDungeonSuppression(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        var server = overworld.getServer();
        BlockPos base = helper.absolutePos(new BlockPos(4, 12, 4));

        ServerPlayer hunter = new FakePlayer(overworld, new GameProfile(UUID.randomUUID(), "v5_stage_b_hunter")) {
            @Override public boolean isCreative() { return false; }
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isInvulnerableTo(DamageSource s) { return false; }
        };
        hunter.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        clearSpawnInvulnerability(hunter);
        overworld.addNewPlayer(hunter);

        // --- 1. Grimoire Exchange Store: currency deduction, rank gating, & full-inventory overflow ---
        hunter.getInventory().add(new ItemStack(ModItems.FALLEN_REALM_CRYSTAL.get(), 10));
        helper.assertTrue(com.grimoire.economy.ExchangeRegistry.tryExchange(hunter, "lesser_xp_crystal"),
                "Exchange Lesser XP Crystal (2c) must succeed");
        helper.assertTrue(com.grimoire.economy.ExchangeRegistry.tryExchange(hunter, "recovery_potion"),
                "Exchange Recovery Potion (2c) must succeed");
        helper.assertTrue(com.grimoire.economy.ExchangeRegistry.countCrystals(hunter) == 6,
                "Crystals must drop from 10 to 6");
        helper.assertTrue(countItem(hunter, ModItems.LESSER_MAGIC_XP_CRYSTAL.get()) == 1, "Received 1 Lesser XP Crystal");
        helper.assertTrue(countItem(hunter, ModItems.RECOVERY_POTION.get()) == 1, "Received 1 Recovery Potion");

        // D-rank offer MUST be rejected for Rank E Hunter!
        helper.assertFalse(com.grimoire.economy.ExchangeRegistry.tryExchange(hunter, "intermediate_xp_crystal"),
                "Rank D exchange offer MUST be rejected for Rank E Hunter");
        helper.assertTrue(com.grimoire.economy.ExchangeRegistry.countCrystals(hunter) == 6,
                "Rejected exchange must NOT deduct crystals");

        // Full-inventory exchange must route purchased item safely to pendingRewards without loss!
        for (int i = 0; i < 35; i++) hunter.getInventory().items.set(i, new ItemStack(Items.COBBLESTONE, 64));
        hunter.getInventory().items.set(35, new ItemStack(ModItems.FALLEN_REALM_CRYSTAL.get(), 6));
        helper.assertTrue(com.grimoire.economy.ExchangeRegistry.tryExchange(hunter, "ward_potion"),
                "Exchange with full inventory must succeed and queue into pendingRewards");
        helper.assertTrue(com.grimoire.economy.ExchangeRegistry.countCrystals(hunter) == 3, "3 crystals deducted");
        helper.assertFalse(HunterDataManager.getProfile(hunter).getPendingRewards().isEmpty(),
                "Overflow purchased Ward Potion must be preserved in pendingRewards!");
        helper.assertFalse(com.grimoire.economy.ExchangeRegistry.tryExchange(hunter, "amplification_potion"),
                "Insufficient crystals (3 < 4) MUST reject Amplification Potion");

        // --- 2. Spell Mastery XP Infusion & Tier Scope Enforcement ---
        hunter.getInventory().clearContent();
        hunter.getInventory().add(new ItemStack(ModItems.LESSER_MAGIC_XP_CRYSTAL.get(), 4));
        for (int k = 0; k < 4; k++) {
            helper.assertTrue(com.grimoire.spell.SpellMasteryRules.applyXpCrystal(hunter, RiftSlashSpell.ID, false),
                    "Infusing Lesser XP Crystal #" + (k + 1) + " into Rift Slash must succeed");
        }
        helper.assertTrue(countItem(hunter, ModItems.LESSER_MAGIC_XP_CRYSTAL.get()) == 0, "4 XP crystals consumed");
        helper.assertTrue(HunterDataManager.getProfile(hunter).getMastery().getXp(RiftSlashSpell.ID) == 100,
                "Rift Slash mastery must reach 100 XP");
        helper.assertTrue(HunterDataManager.getProfile(hunter).getMastery().getLevel(RiftSlashSpell.ID) == 2,
                "Rift Slash must level up to Lv.2");
        helper.assertFalse(com.grimoire.spell.SpellMasteryRules.applyXpCrystal(hunter, WorldSeveranceSpell.ID, false),
                "Cannot infuse XP into forbidden World Severance");

        // --- 3. Dungeon Vanilla-Equipment 25% Suppression & 100% Overworld Restoration ---
        hunter.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        hunter.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        hunter.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        hunter.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        hunter.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        hunter.tick(); // ensure attribute modifiers from equipped diamond armor apply cleanly
        // Explicitly apply vanilla equipment attribute maps (FakePlayer.tick() is empty)
        for (EquipmentSlot es : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
            hunter.getAttributes().addTransientAttributeModifiers(hunter.getItemBySlot(es).getAttributeModifiers(es));
        }
        com.grimoire.dungeon.DungeonSuppressionHandler.refreshArmorSuppression(hunter);
        double overworldArmor = hunter.getAttributeValue(Attributes.ARMOR);
        double overworldTough = hunter.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        helper.assertTrue(Math.abs(overworldArmor - 20.0) < 0.1 && Math.abs(overworldTough - 8.0) < 0.1,
                "Overworld Diamond Armor must be 100% (20 armor, 8 toughness), got: " + overworldArmor + "/" + overworldTough);

        // Enter Withered Forest dungeon -> vanilla armor & toughness MUST drop to 25% (5.0 & 2.0) WITHOUT touching item NBT!
        ServerLevel forestDim = server.getLevel(DungeonRegistry.WITHERED_FOREST_DIM);
        helper.assertTrue(forestDim != null, "Withered Forest dimension must exist");
        String chestNbtBefore = hunter.getItemBySlot(EquipmentSlot.CHEST).save(new net.minecraft.nbt.CompoundTag()).toString();
        whenArenaEntitiesLoaded(helper, List.of(forestDim), 3, () -> {
            helper.assertTrue(DungeonManager.enterDungeon(hunter, DungeonRegistry.WITHERED_FOREST_ID), "Must enter Withered Forest");
            com.grimoire.dungeon.DungeonSuppressionHandler.refreshArmorSuppression(hunter);
            double dungeonArmor = hunter.getAttributeValue(Attributes.ARMOR);
            double dungeonTough = hunter.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
            helper.assertTrue(Math.abs(dungeonArmor - 5.0) < 0.15 && Math.abs(dungeonTough - 2.0) < 0.15,
                    "Dungeon vanilla armor/toughness MUST be suppressed to 25% (5.0 / 2.0), got: " + dungeonArmor + "/" + dungeonTough);
            String chestNbtAfter = hunter.getItemBySlot(EquipmentSlot.CHEST).save(new net.minecraft.nbt.CompoundTag()).toString();
            helper.assertTrue(chestNbtBefore.equals(chestNbtAfter),
                    "Suppression MUST NEVER permanently mutate vanilla armor NBT!");

            // Compare vanilla melee damage (suppressed to 25%) vs Wind Gust magic spell damage (100% unsuppressed!)
            ServerLevel dLvl = hunter.serverLevel();
            Zombie meleeDummy = spawnDummyHusk(dLvl, 0.5, DungeonDefinition.FLOOR_Y + 1.0, 9.0, 100.0F);
            float hp0 = meleeDummy.getHealth();
            meleeDummy.hurt(dLvl.damageSources().playerAttack(hunter), 8.0F);
            float meleeDealt = hp0 - meleeDummy.getHealth();
            helper.assertTrue(meleeDealt <= 2.25F, "Vanilla melee damage inside dungeon MUST be suppressed to 25% (<=2.0), dealt=" + meleeDealt);

            hunter.setPos(0.5, DungeonDefinition.FLOOR_Y + 1.0, 6.5);
            hunter.setYRot(0.0F);
            hunter.setXRot(0.0F);
            float hpBeforeSpell = meleeDummy.getHealth();
            meleeDummy.invulnerableTime = 0;
            CastingManager.tryStartCasting(hunter, InteractionHand.MAIN_HAND, 0, WindGustSpell.ID, SeveranceAngle.HORIZONTAL);
            float spellDealt = hpBeforeSpell - meleeDummy.getHealth();
            helper.assertTrue(spellDealt >= 3.5F, "Grimoire Wind Gust spell inside dungeon MUST deal 100% full damage (~4.0), dealt=" + spellDealt);
            meleeDummy.discard();

            // Leave dungeon -> Overworld vanilla armor MUST immediately restore to 100% (20.0 / 8.0)!
            helper.assertTrue(DungeonManager.leaveDungeonVoluntarily(hunter), "Must leave dungeon cleanly");
            com.grimoire.dungeon.DungeonSuppressionHandler.refreshArmorSuppression(hunter);
            double restoredArmor = hunter.getAttributeValue(Attributes.ARMOR);
            double restoredTough = hunter.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
            helper.assertTrue(Math.abs(restoredArmor - 20.0) < 0.1 && Math.abs(restoredTough - 8.0) < 0.1,
                    "Overworld Diamond Armor MUST restore to 100% (20.0 / 8.0) upon exit, got: " + restoredArmor + "/" + restoredTough);

            hunter.serverLevel().removePlayerImmediately(hunter, Entity.RemovalReason.DISCARDED);
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = GrimoireMod.MOD_ID, template = "empty", batch = "grimoire_v50_stage_c", timeoutTicks = 100)
    public static void stageCCustomEntitiesMagicGearPassivesAndAppearance(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 10, 2));

        // 1. Verify all 5 original E-rank custom entities instantiate, tick, and die authentically
        List<EntityType<? extends LivingEntity>> customMobs = List.of(
                com.grimoire.registry.ModEntities.WITHERED_TREANT.get(),
                com.grimoire.registry.ModEntities.ROCK_CRYSTAL_CONSTRUCT.get(),
                com.grimoire.registry.ModEntities.FROST_CRYSTAL_HOUND.get(),
                com.grimoire.registry.ModEntities.EMBER_SENTINEL.get(),
                com.grimoire.registry.ModEntities.THUNDER_WRAITH.get()
        );
        ServerPlayer tester = new FakePlayer(overworld, new GameProfile(UUID.randomUUID(), "v50_stage_c_tester")) {
            @Override public boolean isCreative() { return false; }
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isInvulnerableTo(DamageSource s) { return false; }
        };
        tester.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        overworld.addNewPlayer(tester);
        clearSpawnInvulnerability(tester);

        for (EntityType<? extends LivingEntity> type : customMobs) {
            LivingEntity mob = type.create(overworld);
            helper.assertTrue(mob != null && mob instanceof com.grimoire.entity.GrimoireDungeonMob,
                    "Custom entity must instantiate as GrimoireDungeonMob: " + type.getDescriptionId());
            mob.setPos(base.getX() + 4.5, base.getY(), base.getZ() + 4.5);
            overworld.addFreshEntity(mob);
            killAuthentically(helper, overworld, mob, tester);
        }

        // 2. Simultaneous Vanilla Diamond Armor + Independent Magic Equipment (NO slot collision!)
        ItemStack diaChest = new ItemStack(Items.DIAMOND_CHESTPLATE);
        tester.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, diaChest);
        tester.getAttributes().addTransientAttributeModifiers(diaChest.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.CHEST));

        double armorVanillaOnly = tester.getAttributeValue(Attributes.ARMOR);
        helper.assertTrue(armorVanillaOnly >= 8.0, "Vanilla diamond chestplate must contribute +8 armor");

        com.grimoire.equipment.MagicEquipmentManager.equipItem(tester, com.grimoire.equipment.MagicEquipSlot.HEAD,
                new ItemStack(ModItems.EMBER_CROWN.get()));
        com.grimoire.equipment.MagicEquipmentManager.equipItem(tester, com.grimoire.equipment.MagicEquipSlot.CHEST,
                new ItemStack(ModItems.RIFT_CLOAK.get()));
        com.grimoire.equipment.MagicEquipmentManager.equipItem(tester, com.grimoire.equipment.MagicEquipSlot.FEET,
                new ItemStack(ModItems.VITAL_BOOTS.get()));

        // Vanilla chestplate MUST still be intact!
        helper.assertTrue(tester.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE),
                "Equipping Rift Cloak MUST NOT overwrite vanilla chestplate slot!");

        double armorCombined = tester.getAttributeValue(Attributes.ARMOR);
        double maxHpCombined = tester.getAttributeValue(Attributes.MAX_HEALTH);
        helper.assertTrue(armorCombined >= armorVanillaOnly + 4.4,
                "Magic gear (Ember Crown 1.5 + Rift Cloak 2.0 + Vital Boots 1.0 = +4.5) must stack with vanilla armor! got " + armorCombined);
        helper.assertTrue(maxHpCombined >= 21.9, "Vital Boots must add +2 max health!");

        // 3. AppearanceMode toggling (VANILLA / MAGIC / HIDDEN) MUST NOT alter stats!
        for (com.grimoire.equipment.AppearanceMode mode : com.grimoire.equipment.AppearanceMode.values()) {
            com.grimoire.equipment.MagicEquipmentManager.setAppearanceMode(tester, mode);
            helper.assertTrue(Math.abs(tester.getAttributeValue(Attributes.ARMOR) - armorCombined) < 0.001,
                    "AppearanceMode " + mode + " MUST NOT change armor!");
            helper.assertTrue(Math.abs(tester.getAttributeValue(Attributes.MAX_HEALTH) - maxHpCombined) < 0.001,
                    "AppearanceMode " + mode + " MUST NOT change max health!");
        }

        // 4. Ember Crown passive (+15% Fire magic damage ONLY)
        float fireMult = ActiveSpellEffectManager.getMagicDamageMultiplier(tester, com.grimoire.api.MagicAttribute.FIRE);
        float spaceMult = ActiveSpellEffectManager.getMagicDamageMultiplier(tester, com.grimoire.api.MagicAttribute.SPACE);
        helper.assertTrue(Math.abs(fireMult - 1.15F) < 0.01F, "Ember Crown must boost Fire magic by +15%, got " + fireMult);
        helper.assertTrue(Math.abs(spaceMult - 1.00F) < 0.01F, "Ember Crown must NOT boost non-Fire magic, got " + spaceMult);

        // 5. Rift Cloak passive「虚化」: nullifies triggering attack + 2.5s Phase Shift + unequip cannot reset 45s CD!
        tester.setHealth(20.0F);
        tester.invulnerableTime = 0;
        boolean damagedOnTrigger = tester.hurt(overworld.damageSources().generic(), 6.0F);
        helper.assertFalse(damagedOnTrigger, "Rift Cloak MUST nullify the triggering hit itself!");
        helper.assertTrue(Math.abs(tester.getHealth() - 20.0F) < 0.01F, "HP must remain untouched on Rift Cloak trigger");
        helper.assertTrue(ActiveSpellEffectManager.isPhaseShifted(tester), "Player must enter Phase Shift!");

        // Subsequent normal damage during Phase Shift is also nullified
        tester.invulnerableTime = 0;
        boolean damagedDuringPhase = tester.hurt(overworld.damageSources().generic(), 8.0F);
        helper.assertFalse(damagedDuringPhase, "Normal damage during Phase Shift must be nullified!");

        // Unequipping & re-equipping Rift Cloak MUST NOT reset its 45s cooldown!
        com.grimoire.equipment.MagicEquipmentManager.equipItem(tester, com.grimoire.equipment.MagicEquipSlot.CHEST, ItemStack.EMPTY);
        com.grimoire.equipment.MagicEquipmentManager.equipItem(tester, com.grimoire.equipment.MagicEquipSlot.CHEST,
                new ItemStack(ModItems.RIFT_CLOAK.get()));
        long now = com.grimoire.equipment.MagicEquipmentManager.getOverworldTime(tester);
        helper.assertTrue(HunterDataManager.getProfile(tester).getEquipment().isPassiveOnCooldown("phase_shift", now),
                "Unequipping & re-equipping Rift Cloak MUST NOT reset 45s phase_shift cooldown!");

        // System/admin kill (BYPASSES_INVULNERABILITY) must NOT be blocked by Phase Shift!
        helper.assertTrue(overworld.damageSources().genericKill().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY),
                "genericKill must carry BYPASSES_INVULNERABILITY");

        // 6. Stoneheart Armor passive「岩化」: heavy hit >= 4.0 grants 6 HP shield
        ActiveSpellEffectManager.clearPlayer(tester.getUUID());
        com.grimoire.equipment.MagicEquipmentManager.equipItem(tester, com.grimoire.equipment.MagicEquipSlot.CHEST,
                new ItemStack(ModItems.STONEHEART_ARMOR.get()));
        tester.invulnerableTime = 0;
        tester.hurt(overworld.damageSources().generic(), 5.0F);
        helper.assertTrue(ActiveSpellEffectManager.getActiveShieldHp(tester.getUUID()) >= 5.5F,
                "Stoneheart Armor must trigger 6 HP shield on heavy hit >= 4.0!");

        // 7. Thunderstride Boots passive「疾驰」: Flash Step triggers Speed II
        com.grimoire.equipment.MagicEquipmentManager.equipItem(tester, com.grimoire.equipment.MagicEquipSlot.FEET,
                new ItemStack(ModItems.THUNDERSTRIDE_BOOTS.get()));
        com.grimoire.equipment.EquipmentPassiveHandler.onMobilitySpellCast(tester);
        helper.assertTrue(tester.hasEffect(MobEffects.MOVEMENT_SPEED)
                        && tester.getEffect(MobEffects.MOVEMENT_SPEED).getAmplifier() >= 1,
                "Thunderstride Boots must grant Speed II upon mobility spell cast!");

        // 8. Vital Boots passive「复苏」: HP < 40% triggers cooldown & regen
        com.grimoire.equipment.MagicEquipmentManager.equipItem(tester, com.grimoire.equipment.MagicEquipSlot.FEET,
                new ItemStack(ModItems.VITAL_BOOTS.get()));
        tester.setHealth(5.0F); // < 40% of 22 HP
        com.grimoire.equipment.EquipmentPassiveHandler.onPlayerTick(
                new net.minecraftforge.event.TickEvent.PlayerTickEvent(net.minecraftforge.event.TickEvent.Phase.END, tester));
        helper.assertTrue(HunterDataManager.getProfile(tester).getEquipment().isPassiveOnCooldown("vital_revive", now),
                "Vital Boots must trigger passive cooldown when HP < 40%!");

        // Cleanup
        ActiveSpellEffectManager.clearPlayer(tester.getUUID());
        overworld.removePlayerImmediately(tester, Entity.RemovalReason.DISCARDED);
        helper.succeed();
    }

    @GameTest(templateNamespace = GrimoireMod.MOD_ID, template = "empty", batch = "grimoire_v50_stage_d", timeoutTicks = 160)
    public static void stageDAbyssalVeinBossSpellsAndGear(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        var server = overworld.getServer();
        ServerLevel abyssalLvl = server.getLevel(DungeonRegistry.ABYSSAL_VEIN_DIM);
        helper.assertTrue(abyssalLvl != null && abyssalLvl != overworld,
                "Independent D-rank dimension grimoire:abyssal_vein must be loaded!");

        BlockPos base = helper.absolutePos(new BlockPos(2, 10, 2));
        ServerPlayer hunter = new FakePlayer(overworld, new GameProfile(UUID.randomUUID(), "v50_stage_d_hunter")) {
            @Override public boolean isCreative() { return false; }
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isInvulnerableTo(DamageSource s) { return false; }
        };
        hunter.setPos(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
        overworld.addNewPlayer(hunter);
        clearSpawnInvulnerability(hunter);

        // 1. Rank D Gate: Survival Rank E MUST be blocked from Abyssal Vein!
        helper.assertFalse(DungeonManager.enterDungeon(hunter, DungeonRegistry.ABYSSAL_VEIN_ID),
                "Survival Rank E player MUST NOT be allowed to enter D-rank Abyssal Vein!");

        // Promote hunter legitimately to Rank D
        HunterDataManager.update(hunter, p -> {
            p.recordDungeonClear(DungeonRegistry.WITHERED_FOREST_ID);
            p.recordDungeonClear(DungeonRegistry.SILENT_MINE_ID);
            p.recordDungeonClear(DungeonRegistry.PERMAFROST_WASTES_ID);
            p.markPromotionTrialDCompleted();
            p.tryPromoteToD();
        });
        helper.assertTrue(HunterDataManager.getProfile(hunter).getRank() == HunterRank.D, "Hunter must now be Rank D");

        // 2. Enter Abyssal Vein & verify PHASED MULTI-TICK generation (NOT all 448 blocks built synchronously!)
        // Invalidate any persisted build state from prior GameTestServer runs so phased test is 100% deterministic!
        com.grimoire.dungeon.DungeonArenaSavedData.get(abyssalLvl).invalidateStructure();
        helper.assertTrue(DungeonManager.enterDungeon(hunter, DungeonRegistry.ABYSSAL_VEIN_ID),
                "Rank D hunter must be able to enter Abyssal Vein");
        helper.assertTrue(!abyssalLvl.getBlockState(new BlockPos(0, com.grimoire.dungeon.AbyssalVeinBuilder.FLOOR_Y, 8)).isAir(),
                "Entry Camp floor must be immediately ready for safe landing!");
        helper.assertFalse(com.grimoire.dungeon.AbyssalVeinBuilder.isFullyBuilt(abyssalLvl),
                "Full 448-block Abyssal Vein MUST build across multiple ticks, NOT synchronously in 1 tick!");

        // Step phased multi-tick builder until complete (verifies incremental slices complete cleanly)
        int buildSteps = 0;
        while (!com.grimoire.dungeon.AbyssalVeinBuilder.isFullyBuilt(abyssalLvl) && buildSteps < 200) {
            com.grimoire.dungeon.AbyssalVeinBuilder.stepBuild(abyssalLvl, 50_000_000L, 12);
            buildSteps++;
        }
        helper.assertTrue(buildSteps >= 10 && com.grimoire.dungeon.AbyssalVeinBuilder.isFullyBuilt(abyssalLvl),
                "Phased multi-tick Abyssal Vein build must finish across multiple ticks! steps=" + buildSteps);

        // Verify mineable Gravity Crystal Ore exists & anti-reset-exploit tracks mined ore!
        BlockPos orePos = new BlockPos(-33, com.grimoire.dungeon.AbyssalVeinBuilder.FLOOR_Y + 1, 88);
        helper.assertTrue(abyssalLvl.getBlockState(orePos).is(com.grimoire.registry.ModBlocks.GRAVITY_CRYSTAL_ORE.get()),
                "Gravity Crystal Ore must exist in Mining Deck side branch!");
        var breakEv = new net.minecraftforge.event.level.BlockEvent.BreakEvent(
                abyssalLvl, orePos, abyssalLvl.getBlockState(orePos), hunter);
        DungeonManager.onBlockBreak(breakEv);
        helper.assertFalse(breakEv.isCanceled(), "Mining Gravity Crystal Ore inside Abyssal Vein MUST be allowed!");
        helper.assertTrue(com.grimoire.dungeon.DungeonArenaSavedData.get(abyssalLvl).isOreMined(orePos.asLong()),
                "Mined ore position must be persisted to prevent reset-farming exploits!");
        abyssalLvl.setBlock(orePos, Blocks.AIR.defaultBlockState(), 3);
        // Re-running prepareForEntry on the same day must NOT respawn the mined ore!
        com.grimoire.dungeon.AbyssalVeinBuilder.prepareForEntry(abyssalLvl);
        helper.assertTrue(abyssalLvl.getBlockState(orePos).isAir(),
                "Same-day dungeon reset MUST NOT respawn already-mined crystal ore!");

        // 3. Full Abyssal Vein Combat Flow: Zone 2 -> Zone 3 -> Zone 4 Gravity Elite -> Zone 6 2-Phase D+ Boss!
        DungeonInstance inst = DungeonManager.getActiveInstance(DungeonRegistry.ABYSSAL_VEIN_DIM);
        helper.assertTrue(inst != null, "Abyssal Vein instance must be active");

        // Zone 2 Mining Deck (Stage 1)
        clearStageViaRealCombat(helper, abyssalLvl, inst, hunter, 50.0, DungeonStage.STAGE_2);
        // Zone 3 Crystalbone Gorge (Stage 2)
        clearStageViaRealCombat(helper, abyssalLvl, inst, hunter, 136.0, DungeonStage.BOSS);
        // Zone 4 Gravity Anomaly Zone (Elite Wave)
        hunter.setPos(0.5, com.grimoire.dungeon.AbyssalVeinBuilder.FLOOR_Y + 1.1, 242.0);
        inst.tick(abyssalLvl, hunter);
        helper.assertTrue(!inst.getActiveWaveEntities().isEmpty(), "Gravity Anomaly Elite wave must spawn!");
        for (UUID mobId : new ArrayList<>(inst.getActiveWaveEntities())) {
            Entity mob = abyssalLvl.getEntity(mobId);
            helper.assertTrue(mob instanceof LivingEntity, "Elite mob must exist");
            killAuthentically(helper, abyssalLvl, (LivingEntity) mob, hunter);
        }
        helper.assertTrue(inst.isGravityEliteCleared(), "Clearing Gravity Elite wave must unlock Ancient Forge!");

        // 4. Test Resonant Spellblade unsuppressed melee + bonus magic damage INSIDE Abyssal Vein!
        com.grimoire.entity.CrystalStalkerEntity dummyTarget = com.grimoire.registry.ModEntities.CRYSTAL_STALKER.get().create(abyssalLvl);
        helper.assertTrue(dummyTarget != null, "CrystalStalker dummy must create");
        dummyTarget.setNoAi(true);
        dummyTarget.setPos(0.5, 65.1, 350.0);
        abyssalLvl.addFreshEntity(dummyTarget);

        ItemStack spellblade = new ItemStack(ModItems.RESONANT_SPELLBLADE.get());
        helper.assertTrue(spellblade.is(com.grimoire.registry.ModItemTags.MAGIC_WEAPONS),
                "Resonant Spellblade MUST carry #grimoire:magic_weapons tag!");
        hunter.setItemInHand(InteractionHand.MAIN_HAND, spellblade);
        float hpBeforeBlade = dummyTarget.getHealth();
        // Fire LivingHurtEvent via melee + hurtEnemy bonus resonance
        dummyTarget.invulnerableTime = 0;
        dummyTarget.hurt(abyssalLvl.damageSources().playerAttack(hunter), 7.0F);
        spellblade.getItem().hurtEnemy(spellblade, dummyTarget, hunter);
        float bladeDealt = hpBeforeBlade - dummyTarget.getHealth();
        helper.assertTrue(bladeDealt >= 7.5F,
                "Resonant Spellblade MUST deal full unsuppressed melee + bonus magic damage inside dungeon! dealt=" + bladeDealt);
        dummyTarget.discard();

        // 5. Zone 6 Heart of the Vein [D+ Boss]: Phase 1 (3 Resonance Pillars -> 80% DR) -> Phase 2 -> Authentic Kill!
        hunter.setPos(0.5, com.grimoire.dungeon.AbyssalVeinBuilder.FLOOR_Y + 1.1, 378.0);
        inst.tick(abyssalLvl, hunter);
        helper.assertTrue(inst.getBossEntityId() != null, "Heart of the Vein must spawn!");
        Entity bossEnt = abyssalLvl.getEntity(inst.getBossEntityId());
        helper.assertTrue(bossEnt instanceof com.grimoire.entity.HeartOfTheVeinEntity,
                "Boss must be HeartOfTheVeinEntity!");
        com.grimoire.entity.HeartOfTheVeinEntity heartBoss = (com.grimoire.entity.HeartOfTheVeinEntity) bossEnt;

        helper.assertTrue(heartBoss.getBossPhase() == com.grimoire.entity.HeartOfTheVeinEntity.PHASE_1_SHIELDED,
                "Heart of the Vein must start in Phase 1 (Crystal Shielded)!");
        helper.assertTrue(heartBoss.getActivePillarCount() == 3 && heartBoss.getPillarIds().size() == 3,
                "Heart of the Vein must spawn exactly 3 Resonance Crystal Pillars!");

        // Verify Phase 1 80% Damage Reduction!
        float bossHp0 = heartBoss.getHealth();
        heartBoss.invulnerableTime = 0;
        heartBoss.hurt(abyssalLvl.damageSources().generic(), 20.0F);
        float phase1Dmg = bossHp0 - heartBoss.getHealth();
        helper.assertTrue(phase1Dmg > 0.1F && phase1Dmg <= 5.5F,
                "Phase 1 Crystal Shield must reduce 20 raw dmg by 80% (~4 dmg)! got=" + phase1Dmg);

        // Authentically destroy all 3 Resonance Pillars!
        for (UUID pid : new ArrayList<>(heartBoss.getPillarIds())) {
            Entity pEnt = abyssalLvl.getEntity(pid);
            helper.assertTrue(pEnt instanceof com.grimoire.entity.ResonancePillarEntity, "Resonance Pillar must exist");
            killAuthentically(helper, abyssalLvl, (LivingEntity) pEnt, hunter);
        }
        heartBoss.aiStep(); // ticks pillar check -> enters Phase 2!
        helper.assertTrue(heartBoss.getBossPhase() == com.grimoire.entity.HeartOfTheVeinEntity.PHASE_2_UNLEASHED,
                "Shattering all 3 Resonance Pillars MUST transition Boss to Phase 2!");

        // Verify Phase 2 takes full 100% damage (no 80% DR!)
        float bossHpP2 = heartBoss.getHealth();
        heartBoss.invulnerableTime = 0;
        heartBoss.hurt(abyssalLvl.damageSources().generic(), 20.0F);
        float phase2Dmg = bossHpP2 - heartBoss.getHealth();
        helper.assertTrue(phase2Dmg >= 12.0F,
                "Phase 2 Unleashed must take full normal damage without 80% DR! got=" + phase2Dmg);

        // Authentic Boss death completes Abyssal Vein & grants D-rank first-clear rewards!
        killAuthentically(helper, abyssalLvl, heartBoss, hunter);
        helper.assertTrue(inst.getStage() == DungeonStage.COMPLETED,
                "Authentic death of Heart of the Vein must complete Abyssal Vein!");
        helper.assertTrue(countItem(hunter, ModItems.HEAVY_ANCHOR_BLUEPRINT.get()) >= 1,
                "Abyssal Vein first clear must grant Heavy Anchor Blueprint!");
        helper.assertTrue(countItem(hunter, ModItems.FALLEN_REALM_CRYSTAL.get()) >= 12,
                "Abyssal Vein first clear must grant 12 Fallen Realm Crystals!");
        helper.assertTrue(countItem(hunter, ModItems.VEIN_CORE.get()) >= 2,
                "Abyssal Vein first clear must grant 2 Vein Cores!");
        helper.assertTrue(DungeonManager.returnCompletedPlayer(hunter), "Must return cleanly from Abyssal Vein!");

        // 6. D-Rank Spell Research + XP Tier Scope + Casting Verification!
        helper.assertTrue(com.grimoire.spell.SpellResearchRegistry.tryResearchUnlock(hunter, HunterProfile.GRAVITY_ANCHOR_ID),
                "Rank D hunter with Heavy Anchor Blueprint + 2 Gravity Crystals must research & unlock Gravity Anchor!");
        helper.assertTrue(HunterDataManager.getProfile(hunter).isSpellUnlocked(HunterProfile.GRAVITY_ANCHOR_ID),
                "Gravity Anchor must now be unlocked!");

        // E-rank Lesser XP Crystal MUST be rejected for D-rank Gravity Anchor, while Intermediate XP Crystal succeeds!
        hunter.getInventory().add(new ItemStack(ModItems.LESSER_MAGIC_XP_CRYSTAL.get(), 1));
        helper.assertFalse(com.grimoire.spell.SpellMasteryRules.applyXpCrystal(hunter, HunterProfile.GRAVITY_ANCHOR_ID, false),
                "E-rank Lesser XP Crystal MUST NOT level D-rank Gravity Anchor!");
        helper.assertTrue(com.grimoire.spell.SpellMasteryRules.applyXpCrystal(hunter, HunterProfile.GRAVITY_ANCHOR_ID, true),
                "D-rank Intermediate XP Crystal MUST level D-rank Gravity Anchor (+100 XP -> Lv.2)!");
        helper.assertTrue(HunterDataManager.getProfile(hunter).getMastery().getLevel(HunterProfile.GRAVITY_ANCHOR_ID) == 2,
                "Gravity Anchor must reach Mastery Lv.2 after 100 XP!");

        // Unlock Crystal Bastion & Rift Fault via mastery + research or verify Crystal Bastion shield + knockback!
        HunterDataManager.update(hunter, p -> {
            p.unlockSpell(HunterProfile.CRYSTAL_BASTION_ID);
            p.unlockSpell(HunterProfile.RIFT_FAULT_ID);
        });
        // Cast Crystal Bastion + verify Heavy Crystal Chestplate knockback resistance bonus!
        com.grimoire.equipment.MagicEquipmentManager.equipItem(hunter, com.grimoire.equipment.MagicEquipSlot.CHEST,
                new ItemStack(ModItems.HEAVY_CRYSTAL_CHESTPLATE.get()));
        double kbBefore = hunter.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        helper.assertTrue(CastingManager.tryStartCasting(hunter, InteractionHand.MAIN_HAND, -1,
                HunterProfile.CRYSTAL_BASTION_ID, SeveranceAngle.HORIZONTAL),
                "Crystal Bastion instant cast must succeed!");
        helper.assertTrue(ActiveSpellEffectManager.getActiveShieldHp(hunter.getUUID()) >= 11.5F,
                "Crystal Bastion must grant 12 HP shield!");
        helper.assertTrue(hunter.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= kbBefore + 0.75,
                "Heavy Crystal Chestplate must grant +0.80 knockback resistance while shielded!");

        // 7. Voidphase Cloak shared `"phase_shift"` cooldown with Rift Cloak!
        ActiveSpellEffectManager.clearPlayer(hunter.getUUID());
        com.grimoire.equipment.MagicEquipmentManager.equipItem(hunter, com.grimoire.equipment.MagicEquipSlot.CHEST,
                new ItemStack(ModItems.RIFT_CLOAK.get()));
        hunter.invulnerableTime = 0;
        hunter.hurt(overworld.damageSources().generic(), 5.0F);
        // Swap to Voidphase Cloak -> MUST still share the active `"phase_shift"` cooldown!
        com.grimoire.equipment.MagicEquipmentManager.equipItem(hunter, com.grimoire.equipment.MagicEquipSlot.CHEST,
                new ItemStack(ModItems.VOIDPHASE_CLOAK.get()));
        long now = com.grimoire.equipment.MagicEquipmentManager.getOverworldTime(hunter);
        helper.assertTrue(HunterDataManager.getProfile(hunter).getEquipment().isPassiveOnCooldown("phase_shift", now),
                "Voidphase Cloak MUST share the phase_shift cooldown group with Rift Cloak (zero swap bypass)!");

        ActiveSpellEffectManager.clearPlayer(hunter.getUUID());
        overworld.removePlayerImmediately(hunter, Entity.RemovalReason.DISCARDED);
        helper.succeed();
    }

    private static Zombie spawnDummyHusk(ServerLevel level, double x, double y, double z, float hp) {
        Zombie zmb = EntityType.HUSK.create(level);
        if (zmb == null) throw new IllegalStateException("Failed to create dummy husk");
        zmb.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
        zmb.setHealth(hp);
        zmb.setNoAi(true);
        zmb.setPos(x, y, z);
        level.addFreshEntity(zmb);
        return zmb;
    }

    private static void runFullAuthenticDungeonClear(
            GameTestHelper helper,
            net.minecraft.server.MinecraftServer server,
            ServerPlayer hunter,
            net.minecraft.resources.ResourceLocation dungeonId,
            net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimKey
    ) {
        ServerLevel dLvl = server.getLevel(dimKey);
        helper.assertTrue(dLvl != null, "Dimension must exist for " + dungeonId);
        for (int cx = -1; cx <= 1; cx++) for (int cz = 0; cz <= 7; cz++) dLvl.setChunkForced(cx, cz, true);
        helper.assertTrue(DungeonManager.enterDungeon(hunter, dungeonId), "Must enter " + dungeonId);
        DungeonInstance inst = DungeonManager.getActiveInstance(dimKey);
        helper.assertTrue(inst != null, "Instance must exist for " + dungeonId);

        // Verify Gate 1 is sealed on entry (including repeat fast-reset entries!)
        helper.assertTrue(!dLvl.getBlockState(new BlockPos(0, DungeonDefinition.FLOOR_Y + 2, DungeonDefinition.GATE_1_Z)).isAir(),
                "Gate 1 must be sealed at start of " + dungeonId);

        clearStageViaRealCombat(helper, dLvl, inst, hunter, 20.0, DungeonStage.STAGE_2);
        clearStageViaRealCombat(helper, dLvl, inst, hunter, 48.0, DungeonStage.BOSS);

        hunter.setPos(0.5, DungeonDefinition.FLOOR_Y + 1.1, 78.0);
        inst.tick(dLvl, hunter);
        helper.assertTrue(inst.getBossEntityId() != null, "Boss must spawn in " + dungeonId);
        Entity boss = dLvl.getEntity(inst.getBossEntityId());
        helper.assertTrue(boss instanceof LivingEntity, "Boss LivingEntity must exist in " + dungeonId);
        killAuthentically(helper, dLvl, (LivingEntity) boss, hunter);
        helper.assertTrue(inst.getStage() == DungeonStage.COMPLETED, "Authentic Boss death must complete " + dungeonId);
        helper.assertTrue(DungeonManager.returnCompletedPlayer(hunter), "Must return safely after " + dungeonId);
    }

    private static void clearStageViaRealCombat(
            GameTestHelper helper,
            ServerLevel dLvl,
            DungeonInstance inst,
            ServerPlayer hunter,
            double triggerZ,
            DungeonStage expectedNextStage
    ) {
        hunter.setPos(0.5, DungeonDefinition.FLOOR_Y + 1.1, triggerZ);
        inst.tick(dLvl, hunter);
        helper.assertTrue(!inst.getActiveWaveEntities().isEmpty(), "Wave must spawn at z=" + triggerZ);
        for (UUID mobId : new ArrayList<>(inst.getActiveWaveEntities())) {
            Entity mob = dLvl.getEntity(mobId);
            helper.assertTrue(mob instanceof LivingEntity, "Wave mob must exist");
            killAuthentically(helper, dLvl, (LivingEntity) mob, hunter);
        }
        helper.assertTrue(inst.getStage() == expectedNextStage,
                "Authentic wave kills must advance stage to " + expectedNextStage + ", got " + inst.getStage());
    }

    /** Kills an entity through genuine Forge hurt() -> LivingDeathEvent combat (NEVER discard()!). */
    private static void killAuthentically(GameTestHelper helper, ServerLevel level, LivingEntity target, ServerPlayer attacker) {
        target.invulnerableTime = 0;
        target.hurt(level.damageSources().playerAttack(attacker), 1000.0F);
        helper.assertTrue(target.isDeadOrDying() || !target.isAlive(),
                "Entity " + target.getName().getString() + " must die authentically via LivingDeathEvent");
    }

    private static void clearSpawnInvulnerability(ServerPlayer player) {
        player.invulnerableTime = 0;
        for (String name : new String[]{"spawnInvulnerableTime", "f_8921_"}) {
            try {
                java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField(name);
                f.setAccessible(true);
                f.setInt(player, 0);
                return;
            } catch (Exception ignored) {
            }
        }
    }

    private static void whenArenaEntitiesLoaded(GameTestHelper helper, List<ServerLevel> levels, int maxCz, Runnable action) {
        for (ServerLevel lvl : levels) {
            for (int cx = -1; cx <= 1; cx++) {
                for (int cz = 0; cz <= maxCz; cz++) {
                    lvl.setChunkForced(cx, cz, true);
                    lvl.getChunk(cx, cz);
                }
            }
        }
        pollArenaEntitiesLoaded(helper, levels, maxCz, 40, action);
    }

    private static void pollArenaEntitiesLoaded(GameTestHelper helper, List<ServerLevel> levels, int maxCz, int retries, Runnable action) {
        boolean allLoaded = true;
        for (ServerLevel lvl : levels) {
            for (int cx = -1; cx <= 1 && allLoaded; cx++) {
                for (int cz = 0; cz <= maxCz; cz++) {
                    if (!lvl.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(cx, cz))) {
                        allLoaded = false;
                        break;
                    }
                }
            }
        }
        if (allLoaded || retries <= 0) {
            action.run();
        } else {
            helper.runAfterDelay(2, () -> pollArenaEntitiesLoaded(helper, levels, maxCz, retries - 1, action));
        }
    }

    private static int countItem(ServerPlayer player, net.minecraft.world.item.Item item) {
        int total = 0;
        for (ItemStack s : player.getInventory().items) {
            if (!s.isEmpty() && s.is(item)) total += s.getCount();
        }
        return total;
    }
}
