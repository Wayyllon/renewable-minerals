package io.github.wayyllon.renewableminerals.neoforge.gametest;

import io.github.wayyllon.renewableminerals.gametest.GeocyclerFluidTests;
import io.github.wayyllon.renewableminerals.gametest.GeocyclerTests;
import io.github.wayyllon.renewableminerals.gametest.PipsterIntegrationTests;
import io.github.wayyllon.renewableminerals.gametest.SidedFluidAccess;
import io.github.wayyllon.renewableminerals.gametest.SidedItemAccess;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** NeoForge glue for the shared {@link GeocyclerTests}: vanilla test functions + test instances. */
@Mod(RenewableMineralsNeoForgeGameTests.MOD_ID)
public class RenewableMineralsNeoForgeGameTests {
    public static final String MOD_ID = "renewable_minerals_gametest";

    public RenewableMineralsNeoForgeGameTests(IEventBus modBus) {
        GeocyclerTests.ACCESS = new NeoForgeCapabilityAccess();
        GeocyclerFluidTests.ACCESS = new NeoForgeFluidAccess();
        modBus.addListener(RenewableMineralsNeoForgeGameTests::onRegister);
        modBus.addListener(RenewableMineralsNeoForgeGameTests::onRegisterTests);
    }

    private static void onRegister(RegisterEvent event) {
        if (event.getRegistryKey().equals(Registries.TEST_FUNCTION)) {
            for (Map.Entry<String, GeocyclerTests.Spec> test : allTests().entrySet()) {
                Consumer<GameTestHelper> body = test.getValue().body();
                Registry.register(BuiltInRegistries.TEST_FUNCTION, id(test.getKey()), body);
            }
        }
    }

    private static void onRegisterTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("default"));
        for (Map.Entry<String, GeocyclerTests.Spec> test : allTests().entrySet()) {
            String name = test.getKey();
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(environment, Level.OVERWORLD,
                    Identifier.parse(GeocyclerTests.ARENA), test.getValue().maxTicks(), 0, true, Rotation.NONE, false, 1, 1, false, 0);
            event.registerTest(id(name), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id(name)), data));
        }
    }

    private static Map<String, GeocyclerTests.Spec> allTests() {
        Map<String, GeocyclerTests.Spec> all = new LinkedHashMap<>(GeocyclerTests.TESTS);
        all.putAll(GeocyclerFluidTests.TESTS);
        all.putAll(PipsterIntegrationTests.TESTS);
        return all;
    }

    /**
     * NeoForge fluid capability view of the block. The shared tests count in droplets; NeoForge in millibuckets
     * (81 droplets each), so amounts are converted here and must be whole millibuckets.
     */
    private static final class NeoForgeFluidAccess implements SidedFluidAccess {
        private static final long MB = 81;

        @Override
        public boolean exposes(ServerLevel level, BlockPos pos, Direction side) {
            return level.getCapability(Capabilities.Fluid.BLOCK, pos, side) != null;
        }

        @Override
        public long insert(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long droplets, boolean commit) {
            if (droplets % MB != 0) {
                throw new IllegalArgumentException("not a whole millibucket: " + droplets);
            }
            ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
            if (handler == null) {
                return 0;
            }
            try (Transaction transaction = Transaction.openRoot()) {
                int inserted = handler.insert(FluidResource.of(fluid), (int) (droplets / MB), transaction);
                if (commit) {
                    transaction.commit();
                }
                return inserted * MB;
            }
        }

        @Override
        public long insertNested(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long droplets, boolean commitInner, boolean commitOuter) {
            if (droplets % MB != 0) {
                throw new IllegalArgumentException("not a whole millibucket: " + droplets);
            }
            ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
            if (handler == null) {
                return 0;
            }
            int inserted;
            try (Transaction outer = Transaction.openRoot()) {
                try (Transaction inner = Transaction.open(outer)) {
                    inserted = handler.insert(FluidResource.of(fluid), (int) (droplets / MB), inner);
                    if (commitInner) {
                        inner.commit();
                    }
                }
                if (commitOuter) {
                    outer.commit();
                }
            }
            return inserted * MB;
        }

        @Override
        public long extract(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long droplets) {
            ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
            if (handler == null) {
                return 0;
            }
            int extracted;
            try (Transaction transaction = Transaction.openRoot()) {
                extracted = handler.extract(FluidResource.of(fluid), (int) (droplets / MB), transaction);
                for (int i = 0; i < handler.size(); i++) {
                    FluidResource resource = handler.getResource(i);
                    if (!resource.isEmpty()) {
                        extracted += handler.extract(i, resource, (int) (droplets / MB), transaction);
                    }
                }
                transaction.commit();
            }
            return extracted * MB;
        }
    }

    /** NeoForge item-handler capability view of the block, as pipes from other mods see it. */
    private static final class NeoForgeCapabilityAccess implements SidedItemAccess {
        @Override
        public int insert(ServerLevel level, BlockPos pos, Direction side, ItemStack stack) {
            ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
            if (handler == null) {
                return 0;
            }
            try (Transaction transaction = Transaction.openRoot()) {
                int inserted = handler.insert(ItemResource.of(stack), stack.getCount(), transaction);
                transaction.commit();
                return inserted;
            }
        }

        @Override
        public int extract(ServerLevel level, BlockPos pos, Direction side, Item item, int max) {
            ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
            if (handler == null) {
                return 0;
            }
            try (Transaction transaction = Transaction.openRoot()) {
                int extracted = handler.extract(ItemResource.of(item), max, transaction);
                transaction.commit();
                return extracted;
            }
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
