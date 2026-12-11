package io.github.wayyllon.renewableminerals.gametest;

import io.github.wayyllon.renewableminerals.block.GeocyclerBlock;
import io.github.wayyllon.renewableminerals.block.GeocyclerBlockEntity;
import io.github.wayyllon.renewableminerals.block.GeocyclerStatus;
import io.github.wayyllon.renewableminerals.menu.GeocyclerMenu;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingAdditive;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipe;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipes;
import io.github.wayyllon.renewableminerals.registry.RMContent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * Loader-independent game test bodies. Each loader's gametest source set registers these with its own test
 * framework glue. The machine is ticked synchronously so the tests are fast and deterministic.
 */
public final class GeocyclerTests {
    public static final List<String> WATER_RECIPES = List.of(
            "gravel_to_dirt", "sand_to_clay", "red_sand_to_clay", "calcite_to_dripstone_block", "netherrack_to_soul_soil");

    public static final List<String> SHIPPED_RECIPES = List.of(
            "cobblestone_to_gravel", "cobblestone_to_andesite", "cobblestone_to_diorite", "cobblestone_to_granite",
            "cobblestone_to_cobbled_deepslate", "gravel_to_sand", "gravel_to_dirt", "sand_to_red_sand", "sand_to_clay",
            "red_sand_to_clay", "diorite_to_calcite", "calcite_to_dripstone_block", "cobbled_deepslate_to_tuff",
            "basalt_to_blackstone", "basalt_to_sulfur", "sulfur_to_cinnabar", "blackstone_to_netherrack",
            "blackstone_to_gilded_blackstone", "netherrack_to_soul_soil", "soul_soil_to_soul_sand");

    /** An empty 8x8x8 test structure shipped with the test mods. */
    public static final String ARENA = "renewable_minerals_gametest:arena";
    public static final int SHORT_TEST_TICKS = 20;
    public static final int HOPPER_TEST_TICKS = 100;

    /** A shared test body and its timeout in ticks. */
    public record Spec(Consumer<GameTestHelper> body, int maxTicks) {
    }

    public static final Map<String, Spec> TESTS = new LinkedHashMap<>();

    /** Set by the loader's test glue before tests run. */
    public static SidedItemAccess ACCESS;

    static {
        TESTS.put("recipes_parse", new Spec(GeocyclerTests::recipesParse, SHORT_TEST_TICKS));
        TESTS.put("water_bucket_charge_lasts_64_operations", new Spec(GeocyclerTests::waterBucketChargeLasts64Operations, SHORT_TEST_TICKS));
        TESTS.put("water_bucket_hopper_cycle", new Spec(GeocyclerTests::waterBucketHopperCycle, HOPPER_TEST_TICKS));
        TESTS.put("gilded_blackstone_consumes_four_nuggets", new Spec(GeocyclerTests::gildedBlackstoneConsumesFourNuggets, SHORT_TEST_TICKS));
        TESTS.put("stalls_without_additive", new Spec(GeocyclerTests::stallsWithoutAdditive, SHORT_TEST_TICKS));
        TESTS.put("breaking_loses_charge", new Spec(GeocyclerTests::breakingLosesCharge, SHORT_TEST_TICKS));
        TESTS.put("persists_state_but_not_into_items", new Spec(GeocyclerTests::persistsStateButNotIntoItems, SHORT_TEST_TICKS));
        TESTS.put("hopper_sides_north", new Spec(GeocyclerTests::hopperSidesNorth, HOPPER_TEST_TICKS));
        TESTS.put("hopper_sides_east", new Spec(GeocyclerTests::hopperSidesEast, HOPPER_TEST_TICKS));
        TESTS.put("hopper_sides_south", new Spec(GeocyclerTests::hopperSidesSouth, HOPPER_TEST_TICKS));
        TESTS.put("hopper_sides_west", new Spec(GeocyclerTests::hopperSidesWest, HOPPER_TEST_TICKS));
        TESTS.put("runs_without_fuel_and_lit_state", new Spec(GeocyclerTests::runsWithoutFuelAndLitState, HOPPER_TEST_TICKS));
        TESTS.put("water_bottle_charge_lasts_32_operations", new Spec(GeocyclerTests::waterBottleChargeLasts32Operations, SHORT_TEST_TICKS));
        TESTS.put("back_face_feeds_additive_slot", new Spec(GeocyclerTests::backFaceFeedsAdditiveSlot, HOPPER_TEST_TICKS));
        TESTS.put("legacy_save_is_migrated", new Spec(GeocyclerTests::legacySaveIsMigrated, SHORT_TEST_TICKS));
        TESTS.put("loader_item_api_sides", new Spec(GeocyclerTests::loaderItemApiSides, SHORT_TEST_TICKS));
        TESTS.put("shift_click_routing", new Spec(GeocyclerTests::shiftClickRouting, SHORT_TEST_TICKS));
        TESTS.put("remainder_and_output_stalls", new Spec(GeocyclerTests::remainderAndOutputStalls, SHORT_TEST_TICKS));
        TESTS.put("sand_operation_yields_four_clay_balls", new Spec(GeocyclerTests::sandOperationYieldsFourClayBalls, SHORT_TEST_TICKS));
        TESTS.put("multi_count_result_stalls_when_output_too_full", new Spec(GeocyclerTests::multiCountResultStallsWhenOutputTooFull, SHORT_TEST_TICKS));
    }

    private static final Item RED_DYE = Items.DYE.pick(DyeColor.RED);
    private static final BlockPos POS = new BlockPos(1, 1, 1);
    private static final BlockPos MACHINE = new BlockPos(3, 2, 3);

    private GeocyclerTests() {
    }

    // ---------------------------------------------------------------- tests

    public static void recipesParse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (String name : SHIPPED_RECIPES) {
            ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, RMContent.id("geocycling/" + name));
            RecipeHolder<?> holder = level.recipeAccess().byKey(key).orElse(null);
            check(helper, holder != null, "recipe " + key.identifier() + " did not load");
            check(helper, holder.value() instanceof GeocyclingRecipe, "recipe " + key.identifier() + " has wrong type");
            GeocyclingRecipe recipe = (GeocyclingRecipe) holder.value();
            check(helper, recipe.processingTime() == 200, name + ": processing_time != 200");
            int expected = name.endsWith("_to_clay") ? 4 : 1;
            check(helper, recipe.resultStack().getCount() == expected, name + ": result count != " + expected);
            if (expected == 4) {
                check(helper, recipe.resultStack().is(Items.CLAY_BALL), name + ": result must be clay balls");
            }
        }
        long shipped = GeocyclingRecipes.all(level).stream()
                .filter(h -> h.id().identifier().getNamespace().equals(RMContent.GEOCYCLER_ID.getNamespace())).count();
        check(helper, shipped == SHIPPED_RECIPES.size(), "expected " + SHIPPED_RECIPES.size() + " geocycling recipes, found " + shipped);
        ResourceKey<Recipe<?>> crafting = ResourceKey.create(Registries.RECIPE, RMContent.id("geocycler"));
        check(helper, level.recipeAccess().byKey(crafting).isPresent(), "geocycler crafting recipe did not load");

        // Water recipes: one water bucket = 64 operations, the empty bucket stays behind
        for (String name : WATER_RECIPES) {
            RecipeHolder<?> holder = level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, RMContent.id("geocycling/" + name))).orElseThrow();
            GeocyclingRecipe recipe = (GeocyclingRecipe) holder.value();
            GeocyclingAdditive additive = recipe.additiveFor(new ItemStack(Items.WATER_BUCKET)).orElse(null);
            check(helper, additive != null && additive.count() == 1 && additive.uses() == 64
                    && additive.remainder().map(r -> r.create().is(Items.BUCKET)).orElse(false), name + ": wrong water bucket additive");
            GeocyclingAdditive bottle = recipe.additiveFor(waterBottle()).orElse(null);
            check(helper, bottle != null && bottle.count() == 1 && bottle.uses() == 32 && bottle.remainder().isEmpty(), name + ": wrong water bottle additive");
            check(helper, recipe.additiveFor(new ItemStack(Items.POTION)).isEmpty(), name + ": a plain potion must not be an additive");
        }
        check(helper, GeocyclingRecipes.isAdditive(level, new ItemStack(Items.WATER_BUCKET)), "water bucket is not accepted as additive");
        check(helper, !GeocyclingRecipes.isAdditive(level, new ItemStack(Items.BUCKET)), "empty bucket must not be an additive");
        check(helper, GeocyclingRecipes.isAdditive(level, waterBottle()), "water bottle is not accepted as additive");
        check(helper, !GeocyclingRecipes.isAdditive(level, new ItemStack(Items.POTION)), "other potions are not additives");
        helper.succeed();
    }

    public static void waterBucketChargeLasts64Operations(GameTestHelper helper) {
        check(helper, ACCESS != null, "loader test glue did not install SidedItemAccess");
        ServerLevel level = helper.getLevel();
        BlockPos abs = helper.absolutePos(POS);
        GeocyclerBlockEntity be = place(helper); // faces north: east is a side
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.GRAVEL, 64));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.WATER_BUCKET));
        select(helper, be, "gravel_to_dirt");

        tick(helper, be, 1);
        check(helper, be.getChargeUses() == 64 && be.getChargeMax() == 64, "charge should be 64/64 after first op starts, was " + be.getChargeUses());
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.BUCKET, 1, "empty bucket stays in the additive slot");

        // The empty bucket blocks side insertion until it is taken out through the bottom
        check(helper, ACCESS.insert(level, abs, Direction.EAST, new ItemStack(Items.WATER_BUCKET)) == 0, "side insert must wait for the empty bucket to leave");
        check(helper, ACCESS.extract(level, abs, Direction.DOWN, Items.BUCKET, 1) == 1, "bottom must extract the empty bucket");
        check(helper, ACCESS.insert(level, abs, Direction.EAST, new ItemStack(Items.WATER_BUCKET)) == 1, "side insert of the next water bucket");
        check(helper, ACCESS.extract(level, abs, Direction.DOWN, Items.WATER_BUCKET, 1) == 0, "bottom must not extract a usable additive");

        tick(helper, be, 64 * 200 - 1);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.DIRT, 64, "output after 64 ops");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT).isEmpty(), "all 64 gravel processed");
        check(helper, be.getChargeUses() == 0 && be.getChargeMax() == 0, "charge should be used up after 64 ops, was " + be.getChargeUses());
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.WATER_BUCKET, 1, "second bucket must not be touched during the first 64 ops");

        be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.GRAVEL, 1));
        tick(helper, be, 1);
        check(helper, be.getChargeUses() == 64, "65th op should load the second bucket, charge was " + be.getChargeUses());
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.BUCKET, 1, "second empty bucket left behind");
        helper.succeed();
    }

    /** Real hoppers: the side hopper's bucket is used, the bottom hopper takes the empty one, the next bucket follows. */
    public static void waterBucketHopperCycle(GameTestHelper helper) {
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, Direction.NORTH);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.NETHERRACK, 4));
        BlockPos side = hopper(helper, MACHINE.east(), Direction.WEST, new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.WATER_BUCKET));
        BlockPos bottom = hopper(helper, MACHINE.below(), Direction.DOWN);
        helper.succeedWhen(() -> {
            check(helper, countIn(helper, bottom, Items.BUCKET) == 1, "bottom hopper should hold the first empty bucket");
            check(helper, countIn(helper, side, Items.WATER_BUCKET) == 0, "side hopper should have inserted both buckets");
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.WATER_BUCKET, 1, "second bucket waits in the additive slot");
            check(helper, be.getChargeMax() == 64 && be.getChargeUses() == 64, "only one charge may be loaded, was " + be.getChargeUses());
        });
    }

    public static void gildedBlackstoneConsumesFourNuggets(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.BLACKSTONE, 3));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.GOLD_NUGGET, 10));
        select(helper, be, "blackstone_to_gilded_blackstone");

        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.GILDED_BLACKSTONE, 1, "after op 1");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).getCount() == 6, "4 nuggets per op (op 1)");
        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.GILDED_BLACKSTONE, 2, "after op 2");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).getCount() == 2, "4 nuggets per op (op 2)");
        // Only 2 nuggets left: must stall, not fall back to blackstone -> netherrack
        tick(helper, be, 300);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.GILDED_BLACKSTONE, 2, "after stall");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT).getCount() == 1, "input must not be consumed while stalled");
        check(helper, be.getStatus() == GeocyclerStatus.NO_ADDITIVE, "status should be NO_ADDITIVE, was " + be.getStatus());
        helper.succeed();
    }

    public static void stallsWithoutAdditive(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.GRAVEL, 4));

        // Two recipes accept gravel and none is selected: idle
        tick(helper, be, 50);
        check(helper, be.getStatus() == GeocyclerStatus.SELECT_RECIPE, "expected SELECT_RECIPE, was " + be.getStatus());

        // Select the water recipe without any water: must stall, not switch to gravel -> sand
        select(helper, be, "gravel_to_dirt");
        tick(helper, be, 400);
        check(helper, be.getStatus() == GeocyclerStatus.NO_ADDITIVE, "expected NO_ADDITIVE, was " + be.getStatus());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT).isEmpty(), "nothing may be produced while stalled");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT).getCount() == 4, "input must not be consumed");
        check(helper, !helper.getBlockState(POS).getValue(GeocyclerBlock.LIT), "machine must not light while stalled");

        // A single-recipe input runs automatically
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.SOUL_SOIL, 1));
        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.SOUL_SAND, 1, "auto-selected single recipe");
        helper.succeed();
    }

    public static void breakingLosesCharge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.NETHERRACK, 4));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.WATER_BUCKET));
        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.SOUL_SOIL, 1, "first op");
        check(helper, be.getChargeUses() == 63, "charge should be 63/64, was " + be.getChargeUses());

        // Persists through save/load (chunk unload / restart)
        CompoundTag saved = be.saveWithFullMetadata(level.registryAccess());
        BlockPos abs = helper.absolutePos(POS);
        BlockEntity reloaded = BlockEntity.loadStatic(abs, level.getBlockState(abs), saved, level.registryAccess());
        check(helper, reloaded instanceof GeocyclerBlockEntity g && g.getChargeUses() == 63,
                "charge must persist in block entity data");

        // Creative pick-block (data copy) must not carry charge or burn time
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        be.saveCustomOnly(output);
        be.removeComponentsFromTag(output);
        CompoundTag picked = output.buildResult();
        check(helper, !picked.contains("charge_uses") && !picked.contains("charge_item") && !picked.contains("lit_time_remaining"),
                "pick-block data must not contain charge state: " + picked);

        // Drops: the block item carries no block entity data
        BlockState state = level.getBlockState(abs);
        List<ItemStack> drops = Block.getDrops(state, level, abs, be);
        check(helper, drops.size() == 1 && drops.getFirst().is(RMContent.GEOCYCLER_ITEM), "block should drop itself: " + drops);
        check(helper, !drops.getFirst().has(DataComponents.BLOCK_ENTITY_DATA), "dropped item must not carry block entity data");

        // Break and re-place: fresh machine, no charge
        helper.destroyBlock(POS);
        GeocyclerBlockEntity replaced = place(helper);
        check(helper, replaced != be, "expected a new block entity");
        check(helper, replaced.getChargeUses() == 0 && replaced.getChargeItem().isEmpty(),
                "re-placed machine must have no charge");
        helper.succeed();
    }

    public static void persistsStateButNotIntoItems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.GRAVEL, 4));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.WATER_BUCKET));
        select(helper, be, "gravel_to_dirt");
        tick(helper, be, 50);
        check(helper, be.getProgress() == 50, "progress should be 50, was " + be.getProgress());

        CompoundTag saved = be.saveWithFullMetadata(level.registryAccess());
        BlockPos abs = helper.absolutePos(POS);
        BlockEntity loaded = BlockEntity.loadStatic(abs, level.getBlockState(abs), saved, level.registryAccess());
        check(helper, loaded instanceof GeocyclerBlockEntity, "reloaded block entity has the wrong type");
        GeocyclerBlockEntity g = (GeocyclerBlockEntity) loaded;
        check(helper, g.getProgress() == 50, "progress must persist, was " + g.getProgress());
        check(helper, g.getChargeUses() == 64 && g.getChargeMax() == 64, "charge must persist");
        check(helper, be.getSelectedRecipe() != null && be.getSelectedRecipe().equals(g.getSelectedRecipe()), "selected recipe must persist");
        checkStack(helper, g.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.GRAVEL, 4, "input after reload");
        checkStack(helper, g.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.BUCKET, 1, "empty bucket after reload");

        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        be.saveCustomOnly(output);
        be.removeComponentsFromTag(output);
        CompoundTag picked = output.buildResult();
        check(helper, picked.isEmpty(), "pick-block data must not carry any machine state: " + picked);
        helper.succeed();
    }

    public static void hopperSidesNorth(GameTestHelper helper) {
        hopperSides(helper, Direction.NORTH);
    }

    public static void hopperSidesEast(GameTestHelper helper) {
        hopperSides(helper, Direction.EAST);
    }

    public static void hopperSidesSouth(GameTestHelper helper) {
        hopperSides(helper, Direction.SOUTH);
    }

    public static void hopperSidesWest(GameTestHelper helper) {
        hopperSides(helper, Direction.WEST);
    }

    /**
     * Real hoppers on every face. Each feeding hopper holds one item the face must refuse first, so the test also
     * checks slot validation. Cobblestone has several recipes and none is selected, so the machine stays idle.
     */
    private static void hopperSides(GameTestHelper helper, Direction facing) {
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, facing);
        be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, new ItemStack(Items.ANDESITE, 2));

        Direction left = facing.getClockWise();
        Direction right = facing.getCounterClockWise();
        BlockPos top = hopper(helper, MACHINE.above(), Direction.DOWN, new ItemStack(Items.DIRT, 4), new ItemStack(Items.COBBLESTONE, 2));
        BlockPos back = hopper(helper, MACHINE.relative(facing.getOpposite()), facing,
                new ItemStack(Items.COBBLESTONE, 2), new ItemStack(RED_DYE, 1));
        BlockPos leftHopper = hopper(helper, MACHINE.relative(left), left.getOpposite(),
                new ItemStack(Items.COAL, 2), new ItemStack(RED_DYE, 1));
        BlockPos rightHopper = hopper(helper, MACHINE.relative(right), right.getOpposite(), new ItemStack(RED_DYE, 1));
        BlockPos front = hopper(helper, MACHINE.relative(facing), facing.getOpposite(),
                new ItemStack(Items.COAL, 2), new ItemStack(Items.COBBLESTONE, 2), new ItemStack(RED_DYE, 2));
        BlockPos bottom = hopper(helper, MACHINE.below(), Direction.DOWN);

        helper.runAtTickTime(60, () -> {
            String f = "[facing " + facing + "] ";
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.COBBLESTONE, 2, f + "input (top hopper only)");
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), RED_DYE, 3, f + "additive (back and both side hoppers)");
            check(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT).isEmpty(), f + "output should have been pulled out by the bottom hopper");

            check(helper, countIn(helper, top, Items.DIRT) == 4, f + "top must refuse non-input items");
            check(helper, countIn(helper, back, Items.COBBLESTONE) == 2, f + "back must refuse non-additive items");
            check(helper, countIn(helper, leftHopper, Items.COAL) == 2, f + "side must refuse non-additive items");
            check(helper, countIn(helper, back, RED_DYE) == 0, f + "back should have inserted its dye");
            check(helper, countIn(helper, rightHopper, RED_DYE) == 0, f + "right side should have inserted its dye");
            check(helper, countIn(helper, front, Items.COAL) == 2 && countIn(helper, front, Items.COBBLESTONE) == 2
                    && countIn(helper, front, RED_DYE) == 2, f + "front must accept nothing");
            check(helper, countIn(helper, bottom, Items.ANDESITE) == 2, f + "bottom hopper should hold the output");
            check(helper, countIn(helper, bottom, Items.COBBLESTONE) == 0 && countIn(helper, bottom, RED_DYE) == 0, f + "bottom must not extract input or additive");
            helper.succeed();
        });
    }

    /** No fuel at all: the machine runs by itself and is lit exactly while running. */
    public static void runsWithoutFuelAndLitState(GameTestHelper helper) {
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, Direction.NORTH);
        BlockPos abs = helper.absolutePos(MACHINE);

        helper.runAtTickTime(10, () -> {
            check(helper, !helper.getBlockState(MACHINE).getValue(GeocyclerBlock.LIT), "must not be lit without work");
            check(helper, comparator(helper) == 0, "comparator should be 0 with empty input");
            be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.COBBLESTONE, 32));
            select(helper, be, "cobblestone_to_gravel");
        });
        helper.runAtTickTime(20, () -> {
            check(helper, be.getStatus() == GeocyclerStatus.RUNNING, "should be running without any fuel, was " + be.getStatus());
            check(helper, helper.getBlockState(MACHINE).getValue(GeocyclerBlock.LIT), "should be lit while working");
            check(helper, comparator(helper) == 1 + (int) Math.floor(32 / 64.0F * 14.0F), "comparator should track input fullness");
            check(helper, helper.getLevel().getBlockState(abs).getLightEmission() > 0, "lit machine should emit light");
            be.setItem(GeocyclerBlockEntity.SLOT_INPUT, ItemStack.EMPTY);
        });
        helper.runAtTickTime(25, () -> {
            check(helper, !helper.getBlockState(MACHINE).getValue(GeocyclerBlock.LIT), "must go dark once idle");
            be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
            be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.COBBLESTONE, 1));
            tick(helper, be, 199);
            check(helper, helper.getBlockState(MACHINE).getValue(GeocyclerBlock.LIT), "lit until the last tick of the operation");
            tick(helper, be, 1);
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.GRAVEL, 1, "gravel without any fuel");
            tick(helper, be, 1);
            check(helper, !helper.getBlockState(MACHINE).getValue(GeocyclerBlock.LIT), "must be dark when finished");
            helper.succeed();
        });
    }

    /** A water bottle is a 32-use additive that is consumed completely (no glass bottle is left behind). */
    public static void waterBottleChargeLasts32Operations(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.GRAVEL, 33));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, waterBottle());
        select(helper, be, "gravel_to_dirt");

        tick(helper, be, 1);
        check(helper, be.getChargeUses() == 32 && be.getChargeMax() == 32, "bottle charge should be 32/32, was " + be.getChargeUses() + "/" + be.getChargeMax());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).isEmpty(), "the bottle is consumed, no glass bottle: " + be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE));

        tick(helper, be, 32 * 200 - 1);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.DIRT, 32, "output after 32 ops");
        check(helper, be.getChargeUses() == 0, "charge used up after 32 ops, was " + be.getChargeUses());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT).getCount() == 1, "one gravel left");

        tick(helper, be, 100);
        check(helper, be.getStatus() == GeocyclerStatus.NO_ADDITIVE, "33rd op needs another additive, was " + be.getStatus());
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.DIRT, 32, "no 33rd operation without additive");

        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, waterBottle());
        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.DIRT, 33, "33rd op with a new bottle");
        helper.succeed();
    }

    /** The back face feeds the additive slot, like the left and right faces. */
    public static void backFaceFeedsAdditiveSlot(GameTestHelper helper) {
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, Direction.NORTH);
        BlockPos back = hopper(helper, MACHINE.south(), Direction.NORTH, new ItemStack(Items.WATER_BUCKET));
        helper.succeedWhen(() -> {
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.WATER_BUCKET, 1, "back hopper fills the additive slot");
            check(helper, countIn(helper, back, Items.WATER_BUCKET) == 0, "back hopper should be empty");
        });
    }

    /** A save from before the fuel slot was removed (four slots, output at index 3) keeps its items in the new layout. */
    public static void legacySaveIsMigrated(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = place(helper);
        CompoundTag saved = be.saveWithFullMetadata(level.registryAccess());
        NonNullList<ItemStack> legacy = NonNullList.withSize(4, ItemStack.EMPTY);
        legacy.set(0, new ItemStack(Items.GRAVEL, 5));
        legacy.set(1, new ItemStack(Items.WATER_BUCKET));
        legacy.set(2, new ItemStack(Items.COAL, 7));
        legacy.set(3, new ItemStack(Items.DIRT, 9));
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        ContainerHelper.saveAllItems(output, legacy);
        saved.put("Items", output.buildResult().get("Items"));
        saved.putInt("lit_time_remaining", 1234);
        saved.putInt("lit_total_time", 1600);

        BlockPos abs = helper.absolutePos(POS);
        BlockEntity loaded = BlockEntity.loadStatic(abs, level.getBlockState(abs), saved, level.registryAccess());
        check(helper, loaded instanceof GeocyclerBlockEntity, "reloaded block entity has the wrong type");
        GeocyclerBlockEntity g = (GeocyclerBlockEntity) loaded;
        checkStack(helper, g.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.GRAVEL, 5, "legacy input");
        checkStack(helper, g.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.WATER_BUCKET, 1, "legacy additive");
        checkStack(helper, g.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.DIRT, 9, "legacy output moves from slot 3 to 2");
        check(helper, g.getContainerSize() == 3, "container size must be 3");
        helper.succeed();
    }

    private static ItemStack waterBottle() {
        ItemStack bottle = new ItemStack(Items.POTION);
        bottle.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER));
        return bottle;
    }

    /** The loader's item API (pipes from other mods) must follow the same side rules as hoppers. */
    public static void loaderItemApiSides(GameTestHelper helper) {
        check(helper, ACCESS != null, "loader test glue did not install SidedItemAccess");
        ServerLevel level = helper.getLevel();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            GeocyclerBlockEntity be = placeFacing(helper, MACHINE, facing);
            BlockPos pos = helper.absolutePos(MACHINE);
            String f = "[facing " + facing + "] ";
            for (Direction side : Direction.values()) {
                int input = ACCESS.insert(level, pos, side, new ItemStack(Items.COBBLESTONE, 1));
                int coal = ACCESS.insert(level, pos, side, new ItemStack(Items.COAL, 1));
                int additive = ACCESS.insert(level, pos, side, new ItemStack(RED_DYE, 1));
                int junk = ACCESS.insert(level, pos, side, new ItemStack(Items.DIAMOND, 1));
                boolean isSide = side.getAxis() != Direction.Axis.Y && side != facing; // back, left and right
                check(helper, input == (side == Direction.UP ? 1 : 0), f + "input insert via " + side + " = " + input);
                check(helper, coal == 0, f + "coal (no longer fuel) accepted via " + side);
                check(helper, additive == (isSide ? 1 : 0), f + "additive insert via " + side + " = " + additive);
                check(helper, junk == 0, f + "invalid item accepted via " + side);
            }
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.COBBLESTONE, 1, f + "input");
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), RED_DYE, 3, f + "additive (back, left, right)");

            be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, new ItemStack(Items.ANDESITE, 3));
            for (Direction side : Direction.values()) {
                int out = ACCESS.extract(level, pos, side, Items.ANDESITE, 64);
                int in = ACCESS.extract(level, pos, side, Items.COBBLESTONE, 64);
                int dye = ACCESS.extract(level, pos, side, RED_DYE, 64);
                check(helper, out == (side == Direction.DOWN ? 3 : 0), f + "output extract via " + side + " = " + out);
                check(helper, in + dye == 0, f + "input/additive must not be extractable via " + side);
            }
            be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.BUCKET));
            check(helper, ACCESS.extract(level, pos, Direction.DOWN, Items.BUCKET, 64) == 1, f + "empty bucket must leave the additive slot downwards");
        }
        helper.succeed();
    }

    /** Shift-click routing and stillValid of the menu, with a mock player. */
    public static void shiftClickRouting(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos abs = helper.absolutePos(POS);
        player.setPos(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 0.5);
        GeocyclerMenu menu = new GeocyclerMenu(1, player.getInventory(), be, new SimpleContainerData(GeocyclerBlockEntity.DATA_COUNT));
        check(helper, menu.stillValid(player), "menu should be valid next to the machine");

        Inventory inv = player.getInventory();
        inv.setItem(0, new ItemStack(Items.LAVA_BUCKET));
        inv.setItem(1, new ItemStack(Items.GRAVEL, 10));
        inv.setItem(2, new ItemStack(RED_DYE, 3));
        inv.setItem(3, new ItemStack(Items.COAL, 5));
        inv.setItem(4, new ItemStack(Items.WATER_BUCKET));
        int hotbar = GeocyclerBlockEntity.SLOT_COUNT + 27;
        for (int i = 0; i < 5; i++) {
            menu.clicked(hotbar + i, 0, ContainerInput.QUICK_MOVE, player);
        }
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.GRAVEL, 10, "gravel -> input");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), RED_DYE, 3, "red dye -> additive");
        check(helper, inv.countItem(Items.LAVA_BUCKET) == 1 && inv.countItem(Items.COAL) == 5, "lava and coal are no fuel here and must stay in the inventory");
        check(helper, inv.countItem(Items.WATER_BUCKET) == 1, "water bucket must stay in the inventory when the additive slot is taken");

        be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, new ItemStack(Items.SAND, 5));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.BUCKET));
        menu.clicked(GeocyclerBlockEntity.SLOT_OUTPUT, 0, ContainerInput.QUICK_MOVE, player);
        menu.clicked(GeocyclerBlockEntity.SLOT_ADDITIVE, 0, ContainerInput.QUICK_MOVE, player);
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT).isEmpty() && inv.countItem(Items.SAND) == 5, "output -> inventory");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).isEmpty() && inv.countItem(Items.BUCKET) == 1, "empty bucket -> inventory");
        int bucketSlot = -1;
        for (int i = 9; i < 36; i++) {
            if (inv.getItem(i).is(Items.WATER_BUCKET)) {
                bucketSlot = GeocyclerBlockEntity.SLOT_COUNT + i - 9;
            }
        }
        check(helper, bucketSlot >= 0, "water bucket should be in the main inventory");
        menu.clicked(bucketSlot, 0, ContainerInput.QUICK_MOVE, player);
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).is(Items.WATER_BUCKET) && inv.countItem(Items.WATER_BUCKET) == 0,
                "water bucket -> additive once the slot is free");

        // Output slots refuse manual insertion
        check(helper, !menu.getSlot(GeocyclerBlockEntity.SLOT_OUTPUT).mayPlace(new ItemStack(Items.SAND)), "output slot must refuse items");
        check(helper, !menu.getSlot(GeocyclerBlockEntity.SLOT_ADDITIVE).mayPlace(new ItemStack(Items.GRAVEL)), "additive slot must refuse non-additives");

        player.setPos(abs.getX() + 20.5, abs.getY(), abs.getZ() + 0.5);
        check(helper, !menu.stillValid(player), "menu must close when the player walks away");
        player.setPos(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 0.5);
        helper.destroyBlock(POS);
        check(helper, !menu.stillValid(player), "menu must close when the block is broken");
        helper.succeed();
    }

    /**
     * A remainder replaces the consumed additive in its slot, so a stacked additive with a remainder must stall instead
     * of losing items (uses the test-only recipe renewable_minerals_gametest:stacked_remainder). Also: a full output stalls.
     */
    public static void remainderAndOutputStalls(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.END_STONE, 2));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.HONEY_BOTTLE, 2));
        tick(helper, be, 50);
        check(helper, be.getStatus() == GeocyclerStatus.ADDITIVE_BLOCKED, "expected ADDITIVE_BLOCKED, was " + be.getStatus());
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.HONEY_BOTTLE, 2, "additive must not be consumed");
        check(helper, be.getChargeUses() == 0, "no charge may be loaded");

        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.HONEY_BOTTLE, 1));
        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.SAND, 1, "one op with a single additive");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.GLASS_BOTTLE, 1, "remainder replaces the additive");

        // Output overflow: a full output slot stalls without consuming anything
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.NETHERRACK, 2));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.WATER_BUCKET));
        be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, new ItemStack(Items.SOUL_SOIL, 64));
        tick(helper, be, 50);
        check(helper, be.getStatus() == GeocyclerStatus.OUTPUT_BLOCKED, "expected OUTPUT_BLOCKED, was " + be.getStatus());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT).getCount() == 2 && be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).is(Items.WATER_BUCKET),
                "nothing may be consumed while the output is full");
        helper.succeed();
    }

    public static void sandOperationYieldsFourClayBalls(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.SAND, 2));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.WATER_BUCKET));
        select(helper, be, "sand_to_clay");
        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.CLAY_BALL, 4, "one operation");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.SAND, 1, "one sand consumed");
        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.CLAY_BALL, 8, "two operations");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT).isEmpty(), "all sand consumed");
        helper.succeed();
    }

    public static void multiCountResultStallsWhenOutputTooFull(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.RED_SAND, 2));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.WATER_BUCKET));
        be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, new ItemStack(Items.CLAY_BALL, 61));
        select(helper, be, "red_sand_to_clay");
        tick(helper, be, 400);
        check(helper, be.getStatus() == GeocyclerStatus.OUTPUT_BLOCKED, "expected OUTPUT_BLOCKED, was " + be.getStatus());
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.CLAY_BALL, 61, "nothing inserted, nothing voided");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.RED_SAND, 2, "input untouched");
        check(helper, be.getChargeUses() == 0, "no charge may be used while blocked");

        // Exactly 4 free slots' worth of room resumes it and fills the stack exactly
        be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, new ItemStack(Items.CLAY_BALL, 60));
        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.CLAY_BALL, 64, "resumed with room for exactly 4");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.RED_SAND, 1, "one input consumed");
        // Full again: stalls
        tick(helper, be, 300);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.CLAY_BALL, 64, "full output unchanged");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.RED_SAND, 1, "second input waits");
        helper.succeed();
    }

    // ---------------------------------------------------------------- helpers

    static GeocyclerBlockEntity placeFacing(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, Blocks.AIR); // a fresh block entity, even if a Geocycler was here before
        helper.setBlock(pos, RMContent.GEOCYCLER.defaultBlockState().setValue(GeocyclerBlock.FACING, facing));
        return helper.getBlockEntity(pos, GeocyclerBlockEntity.class);
    }

    static BlockPos hopper(GameTestHelper helper, BlockPos pos, Direction facing, ItemStack... contents) {
        helper.setBlock(pos, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing));
        HopperBlockEntity hopper = helper.getBlockEntity(pos, HopperBlockEntity.class);
        for (int i = 0; i < contents.length; i++) {
            hopper.setItem(i, contents[i]);
        }
        return pos;
    }

    private static int countIn(GameTestHelper helper, BlockPos pos, net.minecraft.world.item.Item item) {
        return helper.getBlockEntity(pos, HopperBlockEntity.class).countItem(item);
    }

    private static int comparator(GameTestHelper helper) {
        BlockPos abs = helper.absolutePos(MACHINE);
        return helper.getLevel().getBlockState(abs).getAnalogOutputSignal(helper.getLevel(), abs, Direction.NORTH);
    }

    static GeocyclerBlockEntity place(GameTestHelper helper) {
        helper.setBlock(POS, RMContent.GEOCYCLER);
        return helper.getBlockEntity(POS, GeocyclerBlockEntity.class);
    }

    static void select(GameTestHelper helper, GeocyclerBlockEntity be, String name) {
        ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, RMContent.id("geocycling/" + name));
        List<RecipeHolder<GeocyclingRecipe>> all = GeocyclingRecipes.all(helper.getLevel());
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id().equals(key)) {
                check(helper, be.selectRecipe(i), "could not select " + name);
                return;
            }
        }
        throw helper.assertionException(Component.literal("recipe " + name + " not found"));
    }

    static void tick(GameTestHelper helper, GeocyclerBlockEntity be, int ticks) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = be.getBlockPos();
        for (int i = 0; i < ticks; i++) {
            GeocyclerBlockEntity.serverTick(level, pos, level.getBlockState(pos), be);
        }
    }

    static void checkStack(GameTestHelper helper, ItemStack stack, net.minecraft.world.item.Item item, int count, String what) {
        check(helper, stack.is(item) && stack.getCount() == count, what + ": expected " + count + "x " + item + " but was " + stack);
    }

    static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, Component.literal(message));
    }
}
