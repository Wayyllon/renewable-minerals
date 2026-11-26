package io.github.wayyllon.renewableminerals.gametest;

import io.github.wayyllon.renewableminerals.block.GeocyclerBlock;
import io.github.wayyllon.renewableminerals.block.GeocyclerBlockEntity;
import io.github.wayyllon.renewableminerals.block.GeocyclerStatus;
import io.github.wayyllon.renewableminerals.menu.GeocyclerMenu;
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
    public static final int FUEL_TEST_TICKS = 300;

    /** A shared test body and its timeout in ticks. */
    public record Spec(Consumer<GameTestHelper> body, int maxTicks) {
    }

    public static final Map<String, Spec> TESTS = new LinkedHashMap<>();

    /** Set by the loader's test glue before tests run. */
    public static SidedItemAccess ACCESS;

    static {
        TESTS.put("recipes_parse", new Spec(GeocyclerTests::recipesParse, SHORT_TEST_TICKS));
        TESTS.put("water_charge_lasts_four_operations", new Spec(GeocyclerTests::waterChargeLastsFourOperations, SHORT_TEST_TICKS));
        TESTS.put("gilded_blackstone_consumes_four_nuggets", new Spec(GeocyclerTests::gildedBlackstoneConsumesFourNuggets, SHORT_TEST_TICKS));
        TESTS.put("stalls_without_additive", new Spec(GeocyclerTests::stallsWithoutAdditive, SHORT_TEST_TICKS));
        TESTS.put("breaking_loses_charge", new Spec(GeocyclerTests::breakingLosesCharge, SHORT_TEST_TICKS));
        TESTS.put("persists_state_but_not_into_items", new Spec(GeocyclerTests::persistsStateButNotIntoItems, SHORT_TEST_TICKS));
        TESTS.put("hopper_sides_north", new Spec(GeocyclerTests::hopperSidesNorth, HOPPER_TEST_TICKS));
        TESTS.put("hopper_sides_east", new Spec(GeocyclerTests::hopperSidesEast, HOPPER_TEST_TICKS));
        TESTS.put("hopper_sides_south", new Spec(GeocyclerTests::hopperSidesSouth, HOPPER_TEST_TICKS));
        TESTS.put("hopper_sides_west", new Spec(GeocyclerTests::hopperSidesWest, HOPPER_TEST_TICKS));
        TESTS.put("lava_bucket_fuel_and_lit_state", new Spec(GeocyclerTests::lavaBucketFuelAndLitState, FUEL_TEST_TICKS));
        TESTS.put("loader_item_api_sides", new Spec(GeocyclerTests::loaderItemApiSides, SHORT_TEST_TICKS));
        TESTS.put("shift_click_routing", new Spec(GeocyclerTests::shiftClickRouting, SHORT_TEST_TICKS));
        TESTS.put("byproduct_full_keeps_charge_and_additive", new Spec(GeocyclerTests::byproductFullKeepsChargeAndAdditive, SHORT_TEST_TICKS));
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
            check(helper, recipe.resultStack().getCount() == 1, name + ": result count != 1");
        }
        check(helper, GeocyclingRecipes.all(level).size() == SHIPPED_RECIPES.size(),
                "expected " + SHIPPED_RECIPES.size() + " geocycling recipes, found " + GeocyclingRecipes.all(level).size());
        ResourceKey<Recipe<?>> crafting = ResourceKey.create(Registries.RECIPE, RMContent.id("geocycler"));
        check(helper, level.recipeAccess().byKey(crafting).isPresent(), "geocycler crafting recipe did not load");

        // Water-bottle additive matches only potions whose contents are water
        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        ItemStack awkward = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD);
        check(helper, GeocyclingRecipes.isAdditive(level, water), "water bottle is not accepted as additive");
        check(helper, !GeocyclingRecipes.isAdditive(level, awkward), "awkward potion must not be accepted as additive");
        helper.succeed();
    }

    public static void waterChargeLastsFourOperations(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.GRAVEL, 6));
        // Potions don't stack, so one bottle at a time
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL_BLOCK));
        select(helper, be, "gravel_to_dirt");

        tick(helper, be, 1);
        check(helper, be.getChargeUses() == 4 && be.getChargeMax() == 4, "charge should be 4/4 after first op starts, was " + be.getChargeUses());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).isEmpty(), "the water bottle should be consumed");
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_BYPRODUCT), Items.GLASS_BOTTLE, 1, "byproduct after load");

        tick(helper, be, 4 * 200 - 1);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.DIRT, 4, "output after 4 ops");
        check(helper, be.getChargeUses() == 0, "charge should be used up after 4 ops, was " + be.getChargeUses());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).getCount() == 1, "second bottle must not be touched during the first 4 ops");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_BYPRODUCT), Items.GLASS_BOTTLE, 1, "byproduct after 4 ops");

        tick(helper, be, 1);
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).isEmpty(), "5th op should load the second bottle");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_BYPRODUCT), Items.GLASS_BOTTLE, 2, "byproduct after 5th op starts");
        check(helper, be.getChargeUses() == 4, "fresh charge expected");
        helper.succeed();
    }

    public static void gildedBlackstoneConsumesFourNuggets(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.BLACKSTONE, 3));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.GOLD_NUGGET, 10));
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL_BLOCK));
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
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 3));

        // Two recipes accept gravel and none is selected: idle
        tick(helper, be, 50);
        check(helper, be.getStatus() == GeocyclerStatus.SELECT_RECIPE, "expected SELECT_RECIPE, was " + be.getStatus());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL).getCount() == 3, "fuel must not burn without work");

        // Select the water recipe without any water: must stall, not switch to gravel -> sand
        select(helper, be, "gravel_to_dirt");
        tick(helper, be, 400);
        check(helper, be.getStatus() == GeocyclerStatus.NO_ADDITIVE, "expected NO_ADDITIVE, was " + be.getStatus());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT).isEmpty(), "nothing may be produced while stalled");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT).getCount() == 4, "input must not be consumed");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL).getCount() == 3, "fuel must not burn while stalled");
        check(helper, be.getLitTime() == 0, "machine must not light while stalled");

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
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL_BLOCK));
        tick(helper, be, 200);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.SOUL_SOIL, 1, "first op");
        check(helper, be.getChargeUses() == 3, "charge should be 3/4, was " + be.getChargeUses());

        // Persists through save/load (chunk unload / restart)
        CompoundTag saved = be.saveWithFullMetadata(level.registryAccess());
        BlockPos abs = helper.absolutePos(POS);
        BlockEntity reloaded = BlockEntity.loadStatic(abs, level.getBlockState(abs), saved, level.registryAccess());
        check(helper, reloaded instanceof GeocyclerBlockEntity g && g.getChargeUses() == 3 && g.getLitTime() > 0,
                "charge and burn time must persist in block entity data");

        // Creative pick-block (data copy) must not carry charge or burn time
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        be.saveCustomOnly(output);
        be.removeComponentsFromTag(output);
        CompoundTag picked = output.buildResult();
        check(helper, !picked.contains("charge_uses") && !picked.contains("charge_item") && !picked.contains("lit_time_remaining"),
                "pick-block data must not contain charge/burn state: " + picked);

        // Drops: the block item carries no block entity data
        BlockState state = level.getBlockState(abs);
        List<ItemStack> drops = Block.getDrops(state, level, abs, be);
        check(helper, drops.size() == 1 && drops.getFirst().is(RMContent.GEOCYCLER_ITEM), "block should drop itself: " + drops);
        check(helper, !drops.getFirst().has(DataComponents.BLOCK_ENTITY_DATA), "dropped item must not carry block entity data");

        // Break and re-place: fresh machine, no charge
        helper.destroyBlock(POS);
        GeocyclerBlockEntity replaced = place(helper);
        check(helper, replaced != be, "expected a new block entity");
        check(helper, replaced.getChargeUses() == 0 && replaced.getChargeItem().isEmpty() && replaced.getLitTime() == 0,
                "re-placed machine must have no charge or burn time");
        helper.succeed();
    }

    public static void persistsStateButNotIntoItems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.GRAVEL, 4));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 2));
        select(helper, be, "gravel_to_dirt");
        tick(helper, be, 50);
        check(helper, be.getProgress() == 50, "progress should be 50, was " + be.getProgress());

        CompoundTag saved = be.saveWithFullMetadata(level.registryAccess());
        BlockPos abs = helper.absolutePos(POS);
        BlockEntity loaded = BlockEntity.loadStatic(abs, level.getBlockState(abs), saved, level.registryAccess());
        check(helper, loaded instanceof GeocyclerBlockEntity, "reloaded block entity has the wrong type");
        GeocyclerBlockEntity g = (GeocyclerBlockEntity) loaded;
        check(helper, g.getProgress() == 50, "progress must persist, was " + g.getProgress());
        check(helper, g.getLitTime() == be.getLitTime() && g.getLitTime() > 0, "burn time must persist");
        check(helper, g.getChargeUses() == 4 && g.getChargeMax() == 4, "charge must persist");
        check(helper, be.getSelectedRecipe() != null && be.getSelectedRecipe().equals(g.getSelectedRecipe()), "selected recipe must persist");
        checkStack(helper, g.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.GRAVEL, 4, "input after reload");
        checkStack(helper, g.getItem(GeocyclerBlockEntity.SLOT_BYPRODUCT), Items.GLASS_BOTTLE, 1, "byproduct after reload");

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
        be.setItem(GeocyclerBlockEntity.SLOT_BYPRODUCT, new ItemStack(Items.GLASS_BOTTLE, 1));

        Direction left = facing.getClockWise();
        Direction right = facing.getCounterClockWise();
        BlockPos top = hopper(helper, MACHINE.above(), Direction.DOWN, new ItemStack(Items.DIRT, 4), new ItemStack(Items.COBBLESTONE, 2));
        BlockPos back = hopper(helper, MACHINE.relative(facing.getOpposite()), facing,
                new ItemStack(Items.COBBLESTONE, 2), new ItemStack(Items.COAL, 2));
        BlockPos leftHopper = hopper(helper, MACHINE.relative(left), left.getOpposite(),
                new ItemStack(Items.COAL, 2), new ItemStack(RED_DYE, 1));
        BlockPos rightHopper = hopper(helper, MACHINE.relative(right), right.getOpposite(), new ItemStack(RED_DYE, 1));
        BlockPos front = hopper(helper, MACHINE.relative(facing), facing.getOpposite(),
                new ItemStack(Items.COAL, 2), new ItemStack(Items.COBBLESTONE, 2), new ItemStack(RED_DYE, 2));
        BlockPos bottom = hopper(helper, MACHINE.below(), Direction.DOWN);

        helper.runAtTickTime(60, () -> {
            String f = "[facing " + facing + "] ";
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.COBBLESTONE, 2, f + "input (top hopper only)");
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL), Items.COAL, 2, f + "fuel (back hopper only)");
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), RED_DYE, 2, f + "additive (both side hoppers)");
            check(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT).isEmpty(), f + "output should have been pulled out by the bottom hopper");
            check(helper, be.getItem(GeocyclerBlockEntity.SLOT_BYPRODUCT).isEmpty(), f + "byproduct should have been pulled out by the bottom hopper");

            check(helper, countIn(helper, top, Items.DIRT) == 4, f + "top must refuse non-input items");
            check(helper, countIn(helper, back, Items.COBBLESTONE) == 2, f + "back must refuse non-fuel items");
            check(helper, countIn(helper, leftHopper, Items.COAL) == 2, f + "side must refuse non-additive items");
            check(helper, countIn(helper, rightHopper, RED_DYE) == 0, f + "right side should have inserted its dye");
            check(helper, countIn(helper, front, Items.COAL) == 2 && countIn(helper, front, Items.COBBLESTONE) == 2
                    && countIn(helper, front, RED_DYE) == 2, f + "front must accept nothing");
            check(helper, countIn(helper, bottom, Items.ANDESITE) == 2 && countIn(helper, bottom, Items.GLASS_BOTTLE) == 1,
                    f + "bottom hopper should hold output and byproduct");
            check(helper, countIn(helper, bottom, Items.COBBLESTONE) == 0 && countIn(helper, bottom, Items.COAL) == 0
                    && countIn(helper, bottom, RED_DYE) == 0, f + "bottom must not extract input, fuel or additive");
            helper.succeed();
        });
    }

    /** Lava bucket burns only when there is work, leaves a bucket that the bottom hopper takes, and lights the block. */
    public static void lavaBucketFuelAndLitState(GameTestHelper helper) {
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, Direction.NORTH);
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.LAVA_BUCKET));
        BlockPos bottom = hopper(helper, MACHINE.below(), Direction.DOWN);
        BlockPos abs = helper.absolutePos(MACHINE);

        helper.runAtTickTime(10, () -> {
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL), Items.LAVA_BUCKET, 1, "fuel must not burn without input");
            check(helper, !helper.getBlockState(MACHINE).getValue(GeocyclerBlock.LIT), "must not be lit without work");
            check(helper, comparator(helper) == 0, "comparator should be 0 with empty input");
            be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.SOUL_SOIL, 32));
        });
        helper.runAtTickTime(20, () -> {
            check(helper, helper.getBlockState(MACHINE).getValue(GeocyclerBlock.LIT), "should be lit while working");
            check(helper, be.getLitTime() > 19000, "lava should give ~20000 ticks of burn time, was " + be.getLitTime());
            check(helper, countIn(helper, bottom, Items.BUCKET) == 1, "bottom hopper should pull the empty bucket out of the fuel slot");
            check(helper, comparator(helper) == 1 + (int) Math.floor(32 / 64.0F * 14.0F), "comparator should track input fullness");
            check(helper, helper.getLevel().getBlockState(abs).getLightEmission() > 0, "lit machine should emit light");
        });
        helper.succeedWhen(() -> check(helper, countIn(helper, bottom, Items.SOUL_SAND) == 1, "expected one soul sand in the bottom hopper"));
    }

    /** The loader's item API (pipes from other mods) must follow the same side rules as hoppers. */
    public static void loaderItemApiSides(GameTestHelper helper) {
        check(helper, ACCESS != null, "loader test glue did not install SidedItemAccess");
        ServerLevel level = helper.getLevel();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            GeocyclerBlockEntity be = placeFacing(helper, MACHINE, facing);
            BlockPos pos = helper.absolutePos(MACHINE);
            Direction back = facing.getOpposite();
            String f = "[facing " + facing + "] ";
            for (Direction side : Direction.values()) {
                int input = ACCESS.insert(level, pos, side, new ItemStack(Items.COBBLESTONE, 1));
                int fuel = ACCESS.insert(level, pos, side, new ItemStack(Items.COAL, 1));
                int additive = ACCESS.insert(level, pos, side, new ItemStack(RED_DYE, 1));
                int junk = ACCESS.insert(level, pos, side, new ItemStack(Items.DIAMOND, 1));
                boolean isSide = side.getAxis() != Direction.Axis.Y && side.getAxis() != facing.getAxis();
                check(helper, input == (side == Direction.UP ? 1 : 0), f + "input insert via " + side + " = " + input);
                check(helper, fuel == (side == back ? 1 : 0), f + "fuel insert via " + side + " = " + fuel);
                check(helper, additive == (isSide ? 1 : 0), f + "additive insert via " + side + " = " + additive);
                check(helper, junk == 0, f + "invalid item accepted via " + side);
            }
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.COBBLESTONE, 1, f + "input");
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL), Items.COAL, 1, f + "fuel");
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), RED_DYE, 2, f + "additive");

            be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, new ItemStack(Items.ANDESITE, 3));
            for (Direction side : Direction.values()) {
                int out = ACCESS.extract(level, pos, side, Items.ANDESITE, 64);
                int in = ACCESS.extract(level, pos, side, Items.COBBLESTONE, 64);
                int coal = ACCESS.extract(level, pos, side, Items.COAL, 64);
                int dye = ACCESS.extract(level, pos, side, RED_DYE, 64);
                check(helper, out == (side == Direction.DOWN ? 3 : 0), f + "output extract via " + side + " = " + out);
                check(helper, in + coal + dye == 0, f + "input/fuel/additive must not be extractable via " + side);
            }
            be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.BUCKET));
            check(helper, ACCESS.extract(level, pos, Direction.DOWN, Items.BUCKET, 64) == 1, f + "empty bucket must leave the fuel slot downwards");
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
        inv.setItem(4, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        int hotbar = GeocyclerBlockEntity.SLOT_COUNT + 27;
        for (int i = 0; i < 5; i++) {
            menu.clicked(hotbar + i, 0, ContainerInput.QUICK_MOVE, player);
        }
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL), Items.LAVA_BUCKET, 1, "lava bucket -> fuel");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT), Items.GRAVEL, 10, "gravel -> input");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), RED_DYE, 3, "red dye -> additive");
        check(helper, inv.countItem(Items.COAL) == 5, "coal must stay in the inventory when the fuel slot is taken");
        check(helper, inv.countItem(Items.POTION) == 1, "water bottle must stay in the inventory when the additive slot is taken");
        check(helper, inv.getItem(3).isEmpty(), "coal should move from the hotbar to the main inventory");

        be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, new ItemStack(Items.SAND, 5));
        be.setItem(GeocyclerBlockEntity.SLOT_BYPRODUCT, new ItemStack(Items.GLASS_BOTTLE, 2));
        menu.clicked(GeocyclerBlockEntity.SLOT_OUTPUT, 0, ContainerInput.QUICK_MOVE, player);
        menu.clicked(GeocyclerBlockEntity.SLOT_BYPRODUCT, 0, ContainerInput.QUICK_MOVE, player);
        menu.clicked(GeocyclerBlockEntity.SLOT_FUEL, 0, ContainerInput.QUICK_MOVE, player);
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT).isEmpty() && inv.countItem(Items.SAND) == 5, "output -> inventory");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_BYPRODUCT).isEmpty() && inv.countItem(Items.GLASS_BOTTLE) == 2, "byproduct -> inventory");
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL).isEmpty() && inv.countItem(Items.LAVA_BUCKET) == 1, "fuel -> inventory");

        // Output slots refuse manual insertion
        check(helper, !menu.getSlot(GeocyclerBlockEntity.SLOT_OUTPUT).mayPlace(new ItemStack(Items.SAND)), "output slot must refuse items");
        check(helper, !menu.getSlot(GeocyclerBlockEntity.SLOT_FUEL).mayPlace(new ItemStack(Items.GRAVEL)), "fuel slot must refuse non-fuel");

        player.setPos(abs.getX() + 20.5, abs.getY(), abs.getZ() + 0.5);
        check(helper, !menu.stillValid(player), "menu must close when the player walks away");
        player.setPos(abs.getX() + 0.5, abs.getY() + 1, abs.getZ() + 0.5);
        helper.destroyBlock(POS);
        check(helper, !menu.stillValid(player), "menu must close when the block is broken");
        helper.succeed();
    }

    /** A full byproduct slot must stall before a new charge is loaded: no additive or charge may be lost. */
    public static void byproductFullKeepsChargeAndAdditive(GameTestHelper helper) {
        GeocyclerBlockEntity be = place(helper);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.NETHERRACK, 2));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 1));
        be.setItem(GeocyclerBlockEntity.SLOT_BYPRODUCT, new ItemStack(Items.DIRT, 1));
        tick(helper, be, 50);
        check(helper, be.getStatus() == GeocyclerStatus.BYPRODUCT_BLOCKED, "expected BYPRODUCT_BLOCKED, was " + be.getStatus());
        check(helper, be.getChargeUses() == 0 && be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).is(Items.POTION), "additive must not be consumed");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL), Items.COAL, 1, "fuel must not burn while blocked");

        // Output overflow: a full output slot also stalls without consuming anything
        be.setItem(GeocyclerBlockEntity.SLOT_BYPRODUCT, ItemStack.EMPTY);
        be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, new ItemStack(Items.SOUL_SOIL, 64));
        tick(helper, be, 50);
        check(helper, be.getStatus() == GeocyclerStatus.OUTPUT_BLOCKED, "expected OUTPUT_BLOCKED, was " + be.getStatus());
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_INPUT).getCount() == 2 && be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE).is(Items.POTION),
                "nothing may be consumed while the output is full");
        helper.succeed();
    }

    // ---------------------------------------------------------------- helpers

    private static GeocyclerBlockEntity placeFacing(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, Blocks.AIR); // a fresh block entity, even if a Geocycler was here before
        helper.setBlock(pos, RMContent.GEOCYCLER.defaultBlockState().setValue(GeocyclerBlock.FACING, facing));
        return helper.getBlockEntity(pos, GeocyclerBlockEntity.class);
    }

    private static BlockPos hopper(GameTestHelper helper, BlockPos pos, Direction facing, ItemStack... contents) {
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

    private static GeocyclerBlockEntity place(GameTestHelper helper) {
        helper.setBlock(POS, RMContent.GEOCYCLER);
        return helper.getBlockEntity(POS, GeocyclerBlockEntity.class);
    }

    private static void select(GameTestHelper helper, GeocyclerBlockEntity be, String name) {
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

    private static void tick(GameTestHelper helper, GeocyclerBlockEntity be, int ticks) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = be.getBlockPos();
        for (int i = 0; i < ticks; i++) {
            GeocyclerBlockEntity.serverTick(level, pos, level.getBlockState(pos), be);
        }
    }

    private static void checkStack(GameTestHelper helper, ItemStack stack, net.minecraft.world.item.Item item, int count, String what) {
        check(helper, stack.is(item) && stack.getCount() == count, what + ": expected " + count + "x " + item + " but was " + stack);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        helper.assertTrue(condition, Component.literal(message));
    }
}
