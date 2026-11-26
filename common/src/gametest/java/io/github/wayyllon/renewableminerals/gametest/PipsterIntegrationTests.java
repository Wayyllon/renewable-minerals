package io.github.wayyllon.renewableminerals.gametest;

import static io.github.wayyllon.renewableminerals.gametest.GeocyclerTests.check;
import static io.github.wayyllon.renewableminerals.gametest.GeocyclerTests.placeFacing;
import static io.github.wayyllon.renewableminerals.gametest.GeocyclerTests.select;

import dev.cptgummiball.pipster.api.PortMode;
import dev.cptgummiball.pipster.api.ResourceKind;
import dev.cptgummiball.pipster.block.ConduitBlock;
import dev.cptgummiball.pipster.block.Joint;
import dev.cptgummiball.pipster.blockentity.ConduitBlockEntity;
import dev.cptgummiball.pipster.core.tier.Tier;
import dev.cptgummiball.pipster.registry.PipsterBlocks;
import io.github.wayyllon.renewableminerals.block.GeocyclerBlockEntity;
import io.github.wayyllon.renewableminerals.block.GeocyclerFluidTank;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;

/**
 * Real pipe-mod integration: Pipster's fluid and item pipes (a test-only runtime dependency of the game-test source
 * sets, never shipped) move lava into the back, water into a side, gravel into the top and the product out of the
 * bottom of a working Geocycler. Pipster talks to the machine only through the loader's standard transfer APIs.
 */
public final class PipsterIntegrationTests {
    public static final Map<String, GeocyclerTests.Spec> TESTS = new LinkedHashMap<>();
    public static final int PIPE_TEST_TICKS = 2000;

    static {
        TESTS.put("pipster_pipes_feed_a_working_machine", new GeocyclerTests.Spec(PipsterIntegrationTests::pipsterPipesFeedAWorkingMachine, PIPE_TEST_TICKS));
    }

    private PipsterIntegrationTests() {
    }

    /**
     * Machine facing north at M. Lines of two pipes each, the far pipe's port extracting from its source:
     * <ul>
     *   <li>back (south): lava cauldron → fuel tank;</li>
     *   <li>left (east): water cauldron → additive tank;</li>
     *   <li>right (west): lava cauldron → must be refused by the additive tank;</li>
     *   <li>front (north): water cauldron → the front exposes no fluid storage;</li>
     *   <li>top: chest with 3 more gravel → input; bottom: item pipe extracting the output into a chest.</li>
     * </ul>
     * Four gravel → dirt operations (800 ticks) burn one tenth of a bucket of lava and use 4 of the 64 charge
     * operations made from the piped bucket of water; no empty bucket appears anywhere.
     */
    public static void pipsterPipesFeedAWorkingMachine(GameTestHelper helper) {
        BlockPos m = new BlockPos(3, 3, 3);
        GeocyclerBlockEntity be = placeFacing(helper, m, Direction.NORTH);
        // Selecting a recipe needs a matching input; the other three gravel come through the pipe
        be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.GRAVEL, 1));
        select(helper, be, "gravel_to_dirt");

        BlockPos lavaBack = m.south(3);
        helper.setBlock(lavaBack, Blocks.LAVA_CAULDRON);
        List<ConduitBlockEntity> backLine = line(helper, m, Direction.SOUTH, ResourceKind.FLUID, Tier.T3);

        BlockPos waterSide = m.east(3);
        helper.setBlock(waterSide, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        List<ConduitBlockEntity> sideLine = line(helper, m, Direction.EAST, ResourceKind.FLUID, Tier.T3);

        BlockPos lavaWrongSide = m.west(3);
        helper.setBlock(lavaWrongSide, Blocks.LAVA_CAULDRON);
        List<ConduitBlockEntity> wrongSideLine = line(helper, m, Direction.WEST, ResourceKind.FLUID, Tier.T3);

        BlockPos waterFront = m.north(3);
        helper.setBlock(waterFront, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        List<ConduitBlockEntity> frontLine = line(helper, m, Direction.NORTH, ResourceKind.FLUID, Tier.T3);

        BlockPos inputChest = m.above(3);
        helper.setBlock(inputChest, Blocks.CHEST);
        helper.getBlockEntity(inputChest, ChestBlockEntity.class).setItem(0, new ItemStack(Items.GRAVEL, 3));
        line(helper, m, Direction.UP, ResourceKind.ITEM, Tier.T2);

        BlockPos outputChest = m.below(2);
        helper.setBlock(outputChest, Blocks.CHEST);
        helper.setBlock(m.below(), PipsterBlocks.conduit(ResourceKind.ITEM, Tier.T2).get().defaultBlockState());
        mode(helper.getBlockEntity(m.below(), ConduitBlockEntity.class), Direction.UP, PortMode.EXTRACT);

        helper.onEachTick(() -> {
            GeocyclerFluidTank additive = be.getAdditiveTank();
            GeocyclerFluidTank fuel = be.getFuelTank();
            check(helper, additive.isEmpty() || additive.getFluid() == Fluids.WATER, "only water may enter the additive tank: " + additive.getFluid());
            check(helper, fuel.isEmpty() || fuel.getFluid() == Fluids.LAVA, "only lava may enter the fuel tank: " + fuel.getFluid());
            check(helper, count(helper, outputChest, Items.BUCKET) == 0 && !hasBucket(be), "no empty bucket may appear");
        });

        helper.succeedWhen(() -> {
            check(helper, count(helper, outputChest, Items.DIRT) == 4, "output chest should get 4 dirt, has " + count(helper, outputChest, Items.DIRT));
            check(helper, count(helper, inputChest, Items.GRAVEL) == 0, "all gravel piped in");
            check(helper, helper.getBlockState(lavaBack).is(Blocks.CAULDRON), "back lava cauldron emptied: " + helper.getBlockState(lavaBack));
            check(helper, helper.getBlockState(waterSide).is(Blocks.CAULDRON), "side water cauldron emptied: " + helper.getBlockState(waterSide));
            check(helper, buffered(backLine) == 0 && buffered(sideLine) == 0, "pipes still carry fluid");
            GeocyclerFluidTests.checkTank(helper, be.getFuelTank(), Fluids.LAVA, GeocyclerFluidTank.BUCKET * 9 / 10, "one step of lava burnt");
            check(helper, be.getAdditiveTank().isEmpty(), "the piped water bucket became the charge");
            check(helper, be.getChargeUses() == 60 && be.getChargeMax() == 64 && be.getChargeItem().is(Items.WATER_BUCKET),
                    "charge 60/64 from water, was " + be.getChargeUses() + "/" + be.getChargeMax() + " " + be.getChargeItem());
            // The front exposes no fluid storage, so the pipe there forms no port towards the machine
            check(helper, helper.getBlockState(m.north()).getValue(ConduitBlock.ARMS.get(Direction.SOUTH)) != Joint.PORT,
                    "front pipe must not connect to the machine");
            // Refused fluids are conserved: still in their cauldron or in the pipe buffers
            check(helper, helper.getBlockState(waterFront).is(Blocks.WATER_CAULDRON) || buffered(frontLine) > 0, "front water vanished");
            check(helper, helper.getBlockState(lavaWrongSide).is(Blocks.LAVA_CAULDRON) || buffered(wrongSideLine) > 0, "side lava vanished");
            // ... and the side pipe did form a port (the face is a fluid input, it just refuses lava)
            check(helper, helper.getBlockState(m.west()).getValue(ConduitBlock.ARMS.get(Direction.EAST)) == Joint.PORT,
                    "right-side pipe should connect to the additive tank");
        });
    }

    /** Two pipes leading away from the machine in {@code dir}; the outer pipe's port extracts from the source beyond it. */
    private static List<ConduitBlockEntity> line(GameTestHelper helper, BlockPos machine, Direction dir, ResourceKind kind, Tier tier) {
        BlockPos near = machine.relative(dir);
        BlockPos far = machine.relative(dir, 2);
        helper.setBlock(near, PipsterBlocks.conduit(kind, tier).get().defaultBlockState());
        helper.setBlock(far, PipsterBlocks.conduit(kind, tier).get().defaultBlockState());
        ConduitBlockEntity farPipe = helper.getBlockEntity(far, ConduitBlockEntity.class);
        mode(farPipe, dir, PortMode.EXTRACT);
        return List.of(helper.getBlockEntity(near, ConduitBlockEntity.class), farPipe);
    }

    private static void mode(ConduitBlockEntity pipe, Direction side, PortMode mode) {
        pipe.sideOrCreate(side.get3DDataValue()).config.setMode(mode);
    }

    private static long buffered(List<ConduitBlockEntity> pipes) {
        long total = 0;
        for (ConduitBlockEntity pipe : pipes) {
            total += pipe.bufferedTotal();
        }
        return total;
    }

    private static int count(GameTestHelper helper, BlockPos pos, Item item) {
        return helper.getBlockEntity(pos, ChestBlockEntity.class).countItem(item);
    }

    private static boolean hasBucket(GeocyclerBlockEntity be) {
        for (int slot = 0; slot < GeocyclerBlockEntity.SLOT_COUNT; slot++) {
            if (be.getItem(slot).is(Items.BUCKET)) {
                return true;
            }
        }
        return false;
    }
}
