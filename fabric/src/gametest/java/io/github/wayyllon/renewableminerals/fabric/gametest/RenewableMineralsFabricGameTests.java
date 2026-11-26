package io.github.wayyllon.renewableminerals.fabric.gametest;

import io.github.wayyllon.renewableminerals.gametest.GeocyclerTests;
import io.github.wayyllon.renewableminerals.gametest.SidedItemAccess;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Fabric glue for the shared {@link GeocyclerTests}. Keep the methods in sync with {@link GeocyclerTests#TESTS}. */
public class RenewableMineralsFabricGameTests {
    static {
        GeocyclerTests.ACCESS = new FabricTransferAccess();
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

    @GameTest(structure = GeocyclerTests.ARENA, maxTicks = GeocyclerTests.FUEL_TEST_TICKS)
    public void lavaBucketFuelAndLitState(GameTestHelper helper) {
        GeocyclerTests.lavaBucketFuelAndLitState(helper);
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
