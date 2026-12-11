package io.github.wayyllon.renewableminerals.fabric.gametest;

import io.github.wayyllon.renewableminerals.gametest.GeocyclerFluidTests;
import io.github.wayyllon.renewableminerals.gametest.GeocyclerTests;
import io.github.wayyllon.renewableminerals.gametest.PipsterIntegrationTests;
import io.github.wayyllon.renewableminerals.gametest.SidedFluidAccess;
import io.github.wayyllon.renewableminerals.gametest.SidedItemAccess;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/** Fabric glue for the shared {@link GeocyclerTests}. Keep the methods in sync with {@link GeocyclerTests#TESTS} {@link GeocyclerFluidTests#TESTS} and
 * {@link PipsterIntegrationTests#TESTS}. */
public class RenewableMineralsFabricGameTests {
    static {
        GeocyclerTests.ACCESS = new FabricTransferAccess();
        GeocyclerFluidTests.ACCESS = new FabricFluidAccess();
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void recipesParse(GameTestHelper helper) {
        GeocyclerTests.recipesParse(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void waterBucketChargeLasts64Operations(GameTestHelper helper) {
        GeocyclerTests.waterBucketChargeLasts64Operations(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.HOPPER_TEST_TICKS)
    public void waterBucketHopperCycle(GameTestHelper helper) {
        GeocyclerTests.waterBucketHopperCycle(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void gildedBlackstoneConsumesFourNuggets(GameTestHelper helper) {
        GeocyclerTests.gildedBlackstoneConsumesFourNuggets(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void stallsWithoutAdditive(GameTestHelper helper) {
        GeocyclerTests.stallsWithoutAdditive(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void breakingLosesCharge(GameTestHelper helper) {
        GeocyclerTests.breakingLosesCharge(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void persistsStateButNotIntoItems(GameTestHelper helper) {
        GeocyclerTests.persistsStateButNotIntoItems(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.HOPPER_TEST_TICKS)
    public void hopperSidesNorth(GameTestHelper helper) {
        GeocyclerTests.hopperSidesNorth(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.HOPPER_TEST_TICKS)
    public void hopperSidesEast(GameTestHelper helper) {
        GeocyclerTests.hopperSidesEast(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.HOPPER_TEST_TICKS)
    public void hopperSidesSouth(GameTestHelper helper) {
        GeocyclerTests.hopperSidesSouth(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.HOPPER_TEST_TICKS)
    public void hopperSidesWest(GameTestHelper helper) {
        GeocyclerTests.hopperSidesWest(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.HOPPER_TEST_TICKS)
    public void runsWithoutFuelAndLitState(GameTestHelper helper) {
        GeocyclerTests.runsWithoutFuelAndLitState(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void waterBottleChargeLasts32Operations(GameTestHelper helper) {
        GeocyclerTests.waterBottleChargeLasts32Operations(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.HOPPER_TEST_TICKS)
    public void backFaceFeedsAdditiveSlot(GameTestHelper helper) {
        GeocyclerTests.backFaceFeedsAdditiveSlot(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void legacySaveIsMigrated(GameTestHelper helper) {
        GeocyclerTests.legacySaveIsMigrated(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void loaderItemApiSides(GameTestHelper helper) {
        GeocyclerTests.loaderItemApiSides(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void shiftClickRouting(GameTestHelper helper) {
        GeocyclerTests.shiftClickRouting(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void remainderAndOutputStalls(GameTestHelper helper) {
        GeocyclerTests.remainderAndOutputStalls(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void sandOperationYieldsFourClayBalls(GameTestHelper helper) {
        GeocyclerTests.sandOperationYieldsFourClayBalls(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void multiCountResultStallsWhenOutputTooFull(GameTestHelper helper) {
        GeocyclerTests.multiCountResultStallsWhenOutputTooFull(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void fluidFacesAllFacings(GameTestHelper helper) {
        GeocyclerFluidTests.fluidFacesAllFacings(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void fluidCapacityAndSimulation(GameTestHelper helper) {
        GeocyclerFluidTests.fluidCapacityAndSimulation(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void waterTankCharge64Operations(GameTestHelper helper) {
        GeocyclerFluidTests.waterTankCharge64Operations(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void partialWaterMakesNoCharge(GameTestHelper helper) {
        GeocyclerFluidTests.partialWaterMakesNoCharge(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void tanksPersistButNotIntoItems(GameTestHelper helper) {
        GeocyclerFluidTests.tanksPersistButNotIntoItems(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void nestedTransactionsRollBack(GameTestHelper helper) {
        GeocyclerFluidTests.nestedTransactionsRollBack(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.SHORT_TEST_TICKS)
    public void chargeWaitsAndRecipeSwitchKeepsTank(GameTestHelper helper) {
        GeocyclerFluidTests.chargeWaitsAndRecipeSwitchKeepsTank(helper);
    }

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = PipsterIntegrationTests.PIPE_TEST_TICKS)
    public void pipsterPipesFeedAWorkingMachine(GameTestHelper helper) {
        PipsterIntegrationTests.pipsterPipesFeedAWorkingMachine(helper);
    }

    /** Fabric fluid Transfer API view of the block (droplets, the API's own unit). */
    private static final class FabricFluidAccess implements SidedFluidAccess {
        @Override
        public boolean exposes(ServerLevel level, BlockPos pos, Direction side) {
            return FluidStorage.SIDED.find(level, pos, side) != null;
        }

        @Override
        public long insert(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long droplets, boolean commit) {
            Storage<FluidVariant> storage = FluidStorage.SIDED.find(level, pos, side);
            if (storage == null) {
                return 0;
            }
            try (Transaction transaction = Transaction.openOuter()) {
                long inserted = storage.insert(FluidVariant.of(fluid), droplets, transaction);
                if (commit) {
                    transaction.commit();
                }
                return inserted;
            }
        }

        @Override
        public long insertNested(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long droplets, boolean commitInner, boolean commitOuter) {
            Storage<FluidVariant> storage = FluidStorage.SIDED.find(level, pos, side);
            if (storage == null) {
                return 0;
            }
            long inserted;
            try (Transaction outer = Transaction.openOuter()) {
                try (Transaction inner = outer.openNested()) {
                    inserted = storage.insert(FluidVariant.of(fluid), droplets, inner);
                    if (commitInner) {
                        inner.commit();
                    }
                }
                if (commitOuter) {
                    outer.commit();
                }
            }
            return inserted;
        }

        @Override
        public long extract(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long droplets) {
            Storage<FluidVariant> storage = FluidStorage.SIDED.find(level, pos, side);
            if (storage == null) {
                return 0;
            }
            long extracted;
            try (Transaction transaction = Transaction.openOuter()) {
                extracted = storage.extract(FluidVariant.of(fluid), droplets, transaction);
                // Also try every view the storage exposes
                for (StorageView<FluidVariant> view : storage) {
                    if (!view.isResourceBlank()) {
                        extracted += view.extract(view.getResource(), droplets, transaction);
                    }
                }
                transaction.commit();
            }
            return extracted;
        }
    }

    /** Fabric Transfer API view of the block, as pipes from other mods see it. */
    private static final class FabricTransferAccess implements SidedItemAccess {
        @Override
        public int insert(ServerLevel level, BlockPos pos, Direction side, ItemStack stack) {
            Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, pos, side);
            if (storage == null) {
                return 0;
            }
            try (Transaction transaction = Transaction.openOuter()) {
                long inserted = storage.insert(ItemVariant.of(stack), stack.getCount(), transaction);
                transaction.commit();
                return (int) inserted;
            }
        }

        @Override
        public int extract(ServerLevel level, BlockPos pos, Direction side, Item item, int max) {
            Storage<ItemVariant> storage = ItemStorage.SIDED.find(level, pos, side);
            if (storage == null) {
                return 0;
            }
            try (Transaction transaction = Transaction.openOuter()) {
                long extracted = storage.extract(ItemVariant.of(item), max, transaction);
                transaction.commit();
                return (int) extracted;
            }
        }
    }
}
