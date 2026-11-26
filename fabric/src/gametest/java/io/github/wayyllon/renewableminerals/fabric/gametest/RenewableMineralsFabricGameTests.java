package io.github.wayyllon.renewableminerals.fabric.gametest;

import io.github.wayyllon.renewableminerals.gametest.GeocyclerTests;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** Fabric glue for the shared {@link GeocyclerTests}. */
public class RenewableMineralsFabricGameTests {
    @GameTest
    public void recipesParse(GameTestHelper helper) {
        GeocyclerTests.recipesParse(helper);
    }

    @GameTest
    public void waterChargeLastsFourOperations(GameTestHelper helper) {
        GeocyclerTests.waterChargeLastsFourOperations(helper);
    }

    @GameTest
    public void gildedBlackstoneConsumesFourNuggets(GameTestHelper helper) {
        GeocyclerTests.gildedBlackstoneConsumesFourNuggets(helper);
    }

    @GameTest
    public void stallsWithoutAdditive(GameTestHelper helper) {
        GeocyclerTests.stallsWithoutAdditive(helper);
    }

    @GameTest
    public void breakingLosesCharge(GameTestHelper helper) {
        GeocyclerTests.breakingLosesCharge(helper);
    }
}
