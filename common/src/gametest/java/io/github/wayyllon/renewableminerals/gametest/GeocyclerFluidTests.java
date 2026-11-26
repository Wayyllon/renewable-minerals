package io.github.wayyllon.renewableminerals.gametest;

import static io.github.wayyllon.renewableminerals.gametest.GeocyclerTests.check;
import static io.github.wayyllon.renewableminerals.gametest.GeocyclerTests.checkStack;
import static io.github.wayyllon.renewableminerals.gametest.GeocyclerTests.placeFacing;
import static io.github.wayyllon.renewableminerals.gametest.GeocyclerTests.select;
import static io.github.wayyllon.renewableminerals.gametest.GeocyclerTests.tick;

import io.github.wayyllon.renewableminerals.block.GeocyclerBlockEntity;
import io.github.wayyllon.renewableminerals.block.GeocyclerFluidTank;
import io.github.wayyllon.renewableminerals.block.GeocyclerStatus;
import io.github.wayyllon.renewableminerals.registry.RMContent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * Piped-fluid tests, driven only through the loader's real fluid API ({@link SidedFluidAccess}). Machine ticks are
 * run synchronously as in {@link GeocyclerTests}.
 */
public final class GeocyclerFluidTests {
    public static final Map<String, GeocyclerTests.Spec> TESTS = new LinkedHashMap<>();

    /** Set by the loader's test glue before tests run. */
    public static SidedFluidAccess ACCESS;

    static final long BUCKET = GeocyclerFluidTank.BUCKET;
    static final long MB = GeocyclerFluidTank.DROPLETS_PER_MB;
    private static final BlockPos MACHINE = new BlockPos(3, 2, 3);

    static {
        TESTS.put("fluid_faces_all_facings", new GeocyclerTests.Spec(GeocyclerFluidTests::fluidFacesAllFacings, GeocyclerTests.SHORT_TEST_TICKS));
        TESTS.put("fluid_capacity_and_simulation", new GeocyclerTests.Spec(GeocyclerFluidTests::fluidCapacityAndSimulation, GeocyclerTests.SHORT_TEST_TICKS));
        TESTS.put("lava_tank_fuels_before_slot", new GeocyclerTests.Spec(GeocyclerFluidTests::lavaTankFuelsBeforeSlot, GeocyclerTests.SHORT_TEST_TICKS));
        TESTS.put("water_tank_charge_64_operations", new GeocyclerTests.Spec(GeocyclerFluidTests::waterTankCharge64Operations, GeocyclerTests.SHORT_TEST_TICKS));
        TESTS.put("partial_water_makes_no_charge", new GeocyclerTests.Spec(GeocyclerFluidTests::partialWaterMakesNoCharge, GeocyclerTests.SHORT_TEST_TICKS));
        TESTS.put("tanks_persist_but_not_into_items", new GeocyclerTests.Spec(GeocyclerFluidTests::tanksPersistButNotIntoItems, GeocyclerTests.SHORT_TEST_TICKS));
        TESTS.put("nested_transactions_roll_back", new GeocyclerTests.Spec(GeocyclerFluidTests::nestedTransactionsRollBack, GeocyclerTests.SHORT_TEST_TICKS));
        TESTS.put("charge_waits_and_recipe_switch_keeps_tank", new GeocyclerTests.Spec(GeocyclerFluidTests::chargeWaitsAndRecipeSwitchKeepsTank, GeocyclerTests.SHORT_TEST_TICKS));
        TESTS.put("fuel_source_switch_mid_burn", new GeocyclerTests.Spec(GeocyclerFluidTests::fuelSourceSwitchMidBurn, GeocyclerTests.SHORT_TEST_TICKS));
    }

    private GeocyclerFluidTests() {
    }

    /**
     * For every facing and every face: only BACK takes lava, only LEFT/RIGHT take water, TOP/BOTTOM/FRONT expose no
     * storage, wrong and flowing fluids are refused, and nothing can be extracted anywhere.
     */
    public static void fluidFacesAllFacings(GameTestHelper helper) {
        check(helper, ACCESS != null, "loader test glue did not install SidedFluidAccess");
        ServerLevel level = helper.getLevel();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            GeocyclerBlockEntity be = placeFacing(helper, MACHINE, facing);
            BlockPos pos = helper.absolutePos(MACHINE);
            Direction back = facing.getOpposite();
            Direction left = facing.getClockWise();
            Direction right = facing.getCounterClockWise();
            String f = "[facing " + facing + "] ";
            for (Direction side : Direction.values()) {
                boolean isBack = side == back;
                boolean isSide = side == left || side == right;
                check(helper, ACCESS.exposes(level, pos, side) == (isBack || isSide), f + "fluid storage exposed via " + side);
                // simulated, so every face starts from empty tanks
                long lava = ACCESS.insert(level, pos, side, Fluids.LAVA, 100 * MB, false);
                long water = ACCESS.insert(level, pos, side, Fluids.WATER, 100 * MB, false);
                check(helper, lava == (isBack ? 100 * MB : 0), f + "lava via " + side + " = " + lava);
                check(helper, water == (isSide ? 100 * MB : 0), f + "water via " + side + " = " + water);
            }
            check(helper, be.getFuelTank().isEmpty() && be.getAdditiveTank().isEmpty(), f + "simulated inserts must not change the tanks");
            // Flowing variants never enter a tank (Fabric's FluidVariant.of already maps them to the source fluid)
            check(helper, !be.getFuelTank().accepts(Fluids.FLOWING_LAVA) && !be.getAdditiveTank().accepts(Fluids.FLOWING_WATER)
                    && !be.getFuelTank().accepts(Fluids.EMPTY), f + "flowing/empty fluids must be refused");

            // Real inserts: half a bucket each, through the back and both sides
            check(helper, ACCESS.insert(level, pos, back, Fluids.LAVA, 500 * MB, true) == 500 * MB, f + "lava into the back");
            check(helper, ACCESS.insert(level, pos, left, Fluids.WATER, 250 * MB, true) == 250 * MB, f + "water into the left");
            check(helper, ACCESS.insert(level, pos, right, Fluids.WATER, 250 * MB, true) == 250 * MB, f + "water into the right");
            checkTank(helper, be.getFuelTank(), Fluids.LAVA, 500 * MB, f + "fuel tank");
            checkTank(helper, be.getAdditiveTank(), Fluids.WATER, 500 * MB, f + "additive tank");

            // No extraction from any face, of either fluid
            for (Direction side : Direction.values()) {
                long out = ACCESS.extract(level, pos, side, Fluids.LAVA, BUCKET) + ACCESS.extract(level, pos, side, Fluids.WATER, BUCKET);
                check(helper, out == 0, f + "extracted " + out + " via " + side);
            }
            checkTank(helper, be.getFuelTank(), Fluids.LAVA, 500 * MB, f + "fuel tank after extract attempts");
            checkTank(helper, be.getAdditiveTank(), Fluids.WATER, 500 * MB, f + "additive tank after extract attempts");
        }
        helper.succeed();
    }

    /** One bucket per tank, one fluid per tank, aborted transactions leave no trace. */
    public static void fluidCapacityAndSimulation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, Direction.NORTH);
        BlockPos pos = helper.absolutePos(MACHINE);
        check(helper, ACCESS.insert(level, pos, Direction.SOUTH, Fluids.LAVA, 2 * BUCKET, false) == BUCKET, "simulated overfill must report one bucket");
        check(helper, be.getFuelTank().isEmpty(), "simulation must not fill");
        check(helper, ACCESS.insert(level, pos, Direction.SOUTH, Fluids.LAVA, 600 * MB, true) == 600 * MB, "first 600 mB");
        check(helper, ACCESS.insert(level, pos, Direction.SOUTH, Fluids.LAVA, 600 * MB, true) == 400 * MB, "only 400 mB more fit");
        check(helper, ACCESS.insert(level, pos, Direction.SOUTH, Fluids.LAVA, MB, true) == 0, "a full tank takes nothing");
        checkTank(helper, be.getFuelTank(), Fluids.LAVA, BUCKET, "full fuel tank");

        check(helper, ACCESS.insert(level, pos, Direction.EAST, Fluids.WATER, 2 * BUCKET, true) == BUCKET, "additive tank holds one bucket");
        checkTank(helper, be.getAdditiveTank(), Fluids.WATER, BUCKET, "full additive tank");
        check(helper, ACCESS.insert(level, pos, Direction.WEST, Fluids.WATER, BUCKET, true) == 0, "full from the other side too");
        checkTank(helper, be.getFuelTank(), Fluids.LAVA, BUCKET, "water must never reach the fuel tank");
        helper.succeed();
    }

    /**
     * Lava in the tank is burnt a tenth of a bucket at a time, each giving a tenth of a lava bucket's burn time (2000
     * ticks), before any fuel item is touched; 1 bucket = 10 steps = 20000 ticks, then the slot takes over. Less than a
     * step in the tank falls back to the slot and stays in the tank.
     */
    public static void lavaTankFuelsBeforeSlot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, Direction.NORTH);
        BlockPos pos = helper.absolutePos(MACHINE);
        int perStep = 20000 / GeocyclerBlockEntity.FUEL_STEPS_PER_BUCKET;
        check(helper, ACCESS.insert(level, pos, Direction.SOUTH, Fluids.LAVA, BUCKET, true) == BUCKET, "fill one bucket of lava");
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL));

        // Nothing burns without work
        tick(helper, be, 40);
        checkTank(helper, be.getFuelTank(), Fluids.LAVA, BUCKET, "no burning without work");

        int ticks = 0;
        for (int step = 1; step <= GeocyclerBlockEntity.FUEL_STEPS_PER_BUCKET; step++) {
            ticks += runWorking(helper, be, step == 1 ? 1 : perStep);
            check(helper, be.getLitTime() == perStep, "step " + step + ": burn time " + be.getLitTime() + " != " + perStep);
            checkTank(helper, be.getFuelTank(), Fluids.LAVA, BUCKET - step * BUCKET / 10, "step " + step);
            checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL), Items.COAL, 1, "step " + step + ": coal untouched");
        }
        check(helper, be.getFuelTank().isEmpty(), "ten steps empty the tank");
        // The tenth step burns out after another 2000 ticks; only then is the coal used
        ticks += runWorking(helper, be, perStep - 1);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL), Items.COAL, 1, "coal untouched until the lava is spent");
        ticks += runWorking(helper, be, 1);
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL).isEmpty(), "coal used after 20000 ticks of lava");
        check(helper, be.getLitTime() == 1600, "coal burn time, was " + be.getLitTime());
        check(helper, ticks == 1 + 10 * perStep, "bookkeeping: " + ticks);

        // Less than a step: the slot is used, the remainder waits in the tank
        GeocyclerBlockEntity fresh = placeFacing(helper, MACHINE, Direction.NORTH);
        check(helper, ACCESS.insert(level, pos, Direction.SOUTH, Fluids.LAVA, 99 * MB, true) == 99 * MB, "fill 99 mB");
        fresh.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL));
        runWorking(helper, fresh, 1);
        check(helper, fresh.getItem(GeocyclerBlockEntity.SLOT_FUEL).isEmpty() && fresh.getLitTime() == 1600, "partial lava must fall back to the coal");
        checkTank(helper, fresh.getFuelTank(), Fluids.LAVA, 99 * MB, "partial lava stays in the tank");
        helper.succeed();
    }

    /** A full bucket of water in the tank becomes a 64-operation charge, before the slot, and leaves no empty bucket. */
    public static void waterTankCharge64Operations(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, Direction.NORTH);
        BlockPos pos = helper.absolutePos(MACHINE);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.GRAVEL, 64));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.WATER_BUCKET));
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL_BLOCK, 2));
        select(helper, be, "gravel_to_dirt");
        check(helper, ACCESS.insert(level, pos, Direction.WEST, Fluids.WATER, BUCKET, true) == BUCKET, "fill one bucket of water");

        tick(helper, be, 1);
        check(helper, be.getChargeUses() == 64 && be.getChargeMax() == 64, "charge from the tank: " + be.getChargeUses() + "/" + be.getChargeMax());
        check(helper, be.getChargeItem().is(Items.WATER_BUCKET), "charge item should be the water bucket, was " + be.getChargeItem());
        check(helper, be.getAdditiveTank().isEmpty(), "one bucket drained");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.WATER_BUCKET, 1, "the slot's bucket must not be used while the tank has water");

        tick(helper, be, 64 * 200 - 1);
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_OUTPUT), Items.DIRT, 64, "64 operations from one tank bucket");
        check(helper, be.getChargeUses() == 0, "charge used up, was " + be.getChargeUses());
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.WATER_BUCKET, 1, "slot bucket still untouched");
        check(helper, countBuckets(be) == 0, "no empty bucket may appear");

        // With the tank empty, the slot is the fallback (and leaves its bucket, as before)
        be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.GRAVEL, 1));
        tick(helper, be, 1);
        check(helper, be.getChargeUses() == 64, "65th op loads the slot's bucket");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.BUCKET, 1, "slot leaves its empty bucket");
        helper.succeed();
    }

    /** Less than a bucket of water never makes a charge; the machine stalls and the water stays. */
    public static void partialWaterMakesNoCharge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, Direction.EAST);
        BlockPos pos = helper.absolutePos(MACHINE);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.NETHERRACK, 4));
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 2));
        // facing east: north and south are the sides
        check(helper, ACCESS.insert(level, pos, Direction.NORTH, Fluids.WATER, 999 * MB, true) == 999 * MB, "fill 999 mB");
        tick(helper, be, 300);
        check(helper, be.getStatus() == GeocyclerStatus.NO_ADDITIVE, "expected NO_ADDITIVE, was " + be.getStatus());
        check(helper, be.getChargeUses() == 0 && be.getChargeItem().isEmpty(), "no charge from a partial bucket");
        checkTank(helper, be.getAdditiveTank(), Fluids.WATER, 999 * MB, "partial water stays");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL), Items.COAL, 2, "no fuel burnt while stalled");

        // The last millibucket completes the bucket
        check(helper, ACCESS.insert(level, pos, Direction.SOUTH, Fluids.WATER, 5 * MB, true) == MB, "only 1 mB more fits");
        tick(helper, be, 1);
        check(helper, be.getChargeUses() == 64 && be.getAdditiveTank().isEmpty(), "a full bucket charges, was " + be.getChargeUses());
        helper.succeed();
    }

    /** Tank contents survive save/load exactly, never travel with items, and are gone after breaking. */
    public static void tanksPersistButNotIntoItems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, Direction.SOUTH);
        BlockPos pos = helper.absolutePos(MACHINE);
        check(helper, ACCESS.insert(level, pos, Direction.NORTH, Fluids.LAVA, 400 * MB, true) == 400 * MB, "lava via the back (facing south)");
        check(helper, ACCESS.insert(level, pos, Direction.EAST, Fluids.WATER, 250 * MB, true) == 250 * MB, "water via a side");

        CompoundTag saved = be.saveWithFullMetadata(level.registryAccess());
        BlockEntity loaded = BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess());
        check(helper, loaded instanceof GeocyclerBlockEntity, "reloaded block entity has the wrong type");
        GeocyclerBlockEntity g = (GeocyclerBlockEntity) loaded;
        checkTank(helper, g.getFuelTank(), Fluids.LAVA, 400 * MB, "fuel tank after reload");
        checkTank(helper, g.getAdditiveTank(), Fluids.WATER, 250 * MB, "additive tank after reload");

        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        be.saveCustomOnly(output);
        be.removeComponentsFromTag(output);
        CompoundTag picked = output.buildResult();
        check(helper, picked.isEmpty(), "pick-block data must not carry tank contents: " + picked);

        List<ItemStack> drops = Block.getDrops(level.getBlockState(pos), level, pos, be);
        check(helper, drops.size() == 1 && drops.getFirst().is(RMContent.GEOCYCLER_ITEM) && !drops.getFirst().has(DataComponents.BLOCK_ENTITY_DATA),
                "drop must be a plain Geocycler: " + drops);

        helper.destroyBlock(MACHINE);
        check(helper, !ACCESS.exposes(level, pos, Direction.NORTH), "no fluid storage once broken");
        GeocyclerBlockEntity replaced = placeFacing(helper, MACHINE, Direction.SOUTH);
        check(helper, replaced != be && replaced.getFuelTank().isEmpty() && replaced.getAdditiveTank().isEmpty(), "re-placed machine has empty tanks");
        helper.succeed();
    }

    /**
     * Nested transactions (Fabric {@code openNested}, NeoForge {@code Transaction.open(parent)}): an insert committed in
     * an inner transaction is still undone when the outer one aborts; an aborted inner one leaves no trace even if the
     * outer one commits; only both committing fills the tank. A different fluid is refused while the tank is non-empty.
     */
    public static void nestedTransactionsRollBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, Direction.WEST);
        BlockPos pos = helper.absolutePos(MACHINE);
        Direction back = Direction.EAST;
        check(helper, ACCESS.insertNested(level, pos, back, Fluids.LAVA, 300 * MB, true, false) == 300 * MB, "inner insert reports 300 mB");
        check(helper, be.getFuelTank().isEmpty(), "outer abort must undo the committed inner insert");
        check(helper, ACCESS.insertNested(level, pos, back, Fluids.LAVA, 300 * MB, false, true) == 300 * MB, "inner insert reports 300 mB (2)");
        check(helper, be.getFuelTank().isEmpty(), "inner abort must leave nothing even when the outer commits");
        check(helper, ACCESS.insertNested(level, pos, back, Fluids.LAVA, 300 * MB, true, true) == 300 * MB, "inner insert reports 300 mB (3)");
        checkTank(helper, be.getFuelTank(), Fluids.LAVA, 300 * MB, "both commit");

        // Abort on top of existing contents restores them exactly (not to empty)
        check(helper, ACCESS.insertNested(level, pos, back, Fluids.LAVA, 900 * MB, true, false) == 700 * MB, "only 700 mB fit");
        checkTank(helper, be.getFuelTank(), Fluids.LAVA, 300 * MB, "abort restores the previous 300 mB");

        // Facing west: north and south are the sides; water only fills while the tank holds water
        check(helper, ACCESS.insert(level, pos, Direction.NORTH, Fluids.WATER, 100 * MB, true) == 100 * MB, "water into a side");
        check(helper, ACCESS.insertNested(level, pos, Direction.SOUTH, Fluids.WATER, BUCKET, true, false) == 900 * MB, "simulated top-up to one bucket");
        checkTank(helper, be.getAdditiveTank(), Fluids.WATER, 100 * MB, "aborted top-up leaves 100 mB");
        helper.succeed();
    }

    /**
     * A usable charge is spent before the tank is touched, even with a full bucket waiting; switching to a recipe with a
     * different additive discards the charge (as before) but never the tank's water, which charges the next water recipe.
     */
    public static void chargeWaitsAndRecipeSwitchKeepsTank(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, Direction.NORTH);
        BlockPos pos = helper.absolutePos(MACHINE);
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.SAND, 64));
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.WATER_BUCKET));
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL_BLOCK, 4));
        select(helper, be, "sand_to_clay");
        tick(helper, be, 1);
        check(helper, be.getChargeUses() == 64, "charge from the slot's bucket, was " + be.getChargeUses());
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_ADDITIVE), Items.BUCKET, 1, "slot leaves its empty bucket");

        check(helper, ACCESS.insert(level, pos, Direction.EAST, Fluids.WATER, BUCKET, true) == BUCKET, "fill one bucket of water");
        tick(helper, be, 10 * 200);
        check(helper, be.getChargeUses() == 54, "ten operations on the stored charge, was " + be.getChargeUses());
        checkTank(helper, be.getAdditiveTank(), Fluids.WATER, BUCKET, "the tank waits while a usable charge is stored");

        // Switch to red dye: the water charge is discarded, the tank is not touched
        be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
        be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.DYE.red()));
        select(helper, be, "sand_to_red_sand");
        tick(helper, be, 1);
        check(helper, be.getChargeItem().is(Items.DYE.red()) && be.getChargeUses() == 4, "red dye charge, was " + be.getChargeItem() + " x" + be.getChargeUses());
        checkTank(helper, be.getAdditiveTank(), Fluids.WATER, BUCKET, "a recipe switch must not waste the tank");

        // Back to water: the dye charge goes, the tank's bucket becomes the new charge
        be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
        select(helper, be, "sand_to_clay");
        tick(helper, be, 1);
        check(helper, be.getChargeItem().is(Items.WATER_BUCKET) && be.getChargeUses() == 64, "tank charge after switching back, was " + be.getChargeUses());
        check(helper, be.getAdditiveTank().isEmpty(), "one bucket drained for it");
        check(helper, countBuckets(be) == 0, "no bucket item from the tank");
        helper.succeed();
    }

    /**
     * Lava piped in while an item fuel burns does not cut that burn short or refund it; the tank is used from the next
     * refuel on, before the remaining slot fuel. A lava bucket in the slot is untouched while the tank has a step.
     */
    public static void fuelSourceSwitchMidBurn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GeocyclerBlockEntity be = placeFacing(helper, MACHINE, Direction.NORTH);
        BlockPos pos = helper.absolutePos(MACHINE);
        int perStep = 20000 / GeocyclerBlockEntity.FUEL_STEPS_PER_BUCKET;
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 2));
        runWorking(helper, be, 1);
        check(helper, be.getLitTime() == 1600, "coal burning, lit " + be.getLitTime());
        runWorking(helper, be, 100);
        check(helper, ACCESS.insert(level, pos, Direction.SOUTH, Fluids.LAVA, 150 * MB, true) == 150 * MB, "pipe in 150 mB mid-burn");
        runWorking(helper, be, 1499);
        checkTank(helper, be.getFuelTank(), Fluids.LAVA, 150 * MB, "tank untouched while the coal burns");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL), Items.COAL, 1, "one coal left");
        runWorking(helper, be, 1);
        check(helper, be.getLitTime() == perStep, "refuel from the tank, lit " + be.getLitTime());
        checkTank(helper, be.getFuelTank(), Fluids.LAVA, 50 * MB, "one step drawn, 50 mB left");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL), Items.COAL, 1, "coal kept while the tank had a step");

        // 50 mB is less than a step: the next refuel takes the coal and the lava waits
        runWorking(helper, be, perStep);
        check(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL).isEmpty() && be.getLitTime() == 1600, "coal after the step, lit " + be.getLitTime());
        checkTank(helper, be.getFuelTank(), Fluids.LAVA, 50 * MB, "partial step stays");

        // A lava bucket in the slot is not touched while the tank has a whole step
        be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.LAVA_BUCKET));
        check(helper, ACCESS.insert(level, pos, Direction.SOUTH, Fluids.LAVA, 50 * MB, true) == 50 * MB, "top up to 100 mB");
        runWorking(helper, be, 1600);
        check(helper, be.getLitTime() == perStep && be.getFuelTank().isEmpty(), "tank step before the slot's lava bucket");
        checkStack(helper, be.getItem(GeocyclerBlockEntity.SLOT_FUEL), Items.LAVA_BUCKET, 1, "lava bucket untouched");
        helper.succeed();
    }

    // ---------------------------------------------------------------- helpers

    /** Ticks a working machine (soul soil → soul sand), keeping input stocked and output clear. Returns {@code ticks}. */
    private static int runWorking(GameTestHelper helper, GeocyclerBlockEntity be, int ticks) {
        for (int i = 0; i < ticks; i++) {
            if (be.getItem(GeocyclerBlockEntity.SLOT_INPUT).getCount() < 2) {
                be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.SOUL_SOIL, 64));
            }
            be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
            tick(helper, be, 1);
        }
        return ticks;
    }

    private static int countBuckets(GeocyclerBlockEntity be) {
        int n = 0;
        for (int slot = 0; slot < GeocyclerBlockEntity.SLOT_COUNT; slot++) {
            if (be.getItem(slot).is(Items.BUCKET)) {
                n += be.getItem(slot).getCount();
            }
        }
        return n;
    }

    static void checkTank(GameTestHelper helper, GeocyclerFluidTank tank, Fluid fluid, long droplets, String what) {
        check(helper, tank.getAmount() == droplets && (droplets == 0 || tank.getFluid() == fluid),
                what + ": expected " + droplets + " of " + fluid + " but was " + tank.getAmount() + " of " + tank.getFluid());
    }
}
