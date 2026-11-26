package io.github.wayyllon.renewableminerals.fabric.clientgametest;

import io.github.wayyllon.renewableminerals.block.GeocyclerBlockEntity;
import io.github.wayyllon.renewableminerals.block.GeocyclerFluidTank;
import io.github.wayyllon.renewableminerals.client.GeocyclerScreen;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipe;
import io.github.wayyllon.renewableminerals.registry.RMContent;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * Client smoke test: opens the Geocycler screen in a real (headless) client, checks that the recipe list arrived
 * through recipe sync, selects a recipe by clicking its button, checks progress and charge sync, and saves
 * screenshots of the idle, running, partially-charged and tanks-filled states (runs/clientGametest/screenshots).
 */
public class GeocyclerScreenClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            context.waitTicks(20);

            BlockPos pos = singleplayer.getServer().computeOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                ServerLevel level = player.level();
                BlockPos at = player.blockPosition().north(2);
                level.setBlockAndUpdate(at, RMContent.GEOCYCLER.defaultBlockState());
                GeocyclerBlockEntity be = (GeocyclerBlockEntity) level.getBlockEntity(at);
                be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.COBBLESTONE, 8));
                player.openMenu(be);
                return at;
            });

            context.waitForScreen(GeocyclerScreen.class);
            context.waitTicks(5);

            List<Identifier> visible = context.computeOnClient(client -> ((GeocyclerScreen) client.gui.screen()).getMenu()
                    .getVisibleRecipes().stream().map(RecipeHolder::id).map(key -> key.identifier()).toList());
            if (visible.size() != 5) {
                throw new AssertionError("expected 5 cobblestone recipes on the client, got " + visible);
            }
            // (a) idle: cobblestone in the input, nothing burning, no charge (gauge frame only)
            parkCursor(context);
            context.takeScreenshot("geocycler_a_idle");

            // Click the first recipe button
            double[] cursor = guiToWindow(context, GeocyclerScreen.RECIPES_X + 8, GeocyclerScreen.RECIPES_Y + 9);
            context.getInput().setCursorPos(cursor[0], cursor[1]);
            context.getInput().pressMouse(0 /* GLFW_MOUSE_BUTTON_LEFT */);
            context.waitTicks(5);

            Identifier selected = singleplayer.getServer().computeOnServer(server -> {
                GeocyclerBlockEntity be = (GeocyclerBlockEntity) server.overworld().getBlockEntity(pos);
                return be.getSelectedRecipe() == null ? null : be.getSelectedRecipe().identifier();
            });
            if (!visible.getFirst().equals(selected)) {
                throw new AssertionError("clicking the first recipe button should select " + visible.getFirst() + ", server has " + selected);
            }

            // (b) mid-operation: short-burning fuel so both the flame and the arrow are part-way
            singleplayer.getServer().runOnServer(server -> {
                GeocyclerBlockEntity be = (GeocyclerBlockEntity) server.overworld().getBlockEntity(pos);
                be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.STICK, 4));
            });
            context.waitTicks(70);
            parkCursor(context);
            float[] running = context.computeOnClient(client -> {
                GeocyclerScreen screen = (GeocyclerScreen) client.gui.screen();
                return new float[] {screen.getMenu().getProgress(), screen.getMenu().isLit() ? 1 : 0};
            });
            if (running[0] <= 0.0F || running[0] >= 1.0F || running[1] == 0) {
                throw new AssertionError("expected a lit machine part-way through an operation, progress=" + running[0]);
            }
            context.takeScreenshot("geocycler_b_running");

            // (c) water-bucket recipe with a partial charge (37 of 64 left)
            singleplayer.getServer().runOnServer(server -> {
                GeocyclerBlockEntity be = (GeocyclerBlockEntity) server.overworld().getBlockEntity(pos);
                be.setItem(GeocyclerBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
                be.setItem(GeocyclerBlockEntity.SLOT_INPUT, new ItemStack(Items.CALCITE, 8));
                be.setItem(GeocyclerBlockEntity.SLOT_ADDITIVE, new ItemStack(Items.WATER_BUCKET));
                be.setItem(GeocyclerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 4));
            });
            singleplayer.getServer().waitFor(server ->
                    ((GeocyclerBlockEntity) server.overworld().getBlockEntity(pos)).getChargeMax() == 64);
            singleplayer.getServer().runOnServer(server -> {
                GeocyclerBlockEntity be = (GeocyclerBlockEntity) server.overworld().getBlockEntity(pos);
                CompoundTag tag = be.saveCustomOnly(server.registryAccess());
                tag.putInt("charge_uses", 37);
                be.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), tag));
                be.setChanged();
            });
            context.waitTicks(5);
            String tooltip = context.computeOnClient(client -> {
                GeocyclerScreen screen = (GeocyclerScreen) client.gui.screen();
                return screen.getMenu().getChargeUses() + "/" + screen.getMenu().getChargeMax() + " " + screen.chargeTooltip().getString();
            });
            if (!tooltip.equals("37/64 Water Bucket: 37/64 operations")) {
                throw new AssertionError("charge not synced to the client as expected: " + tooltip);
            }
            parkCursor(context);
            context.takeScreenshot("geocycler_c_charge");
            double[] gauge = guiToWindow(context, GeocyclerScreen.GAUGE_X + 3, GeocyclerScreen.GAUGE_Y + 9);
            context.getInput().setCursorPos(gauge[0], gauge[1]);
            context.waitTicks(2);
            context.takeScreenshot("geocycler_c_charge_tooltip");

            // (d) piped fluids: 400 mB of lava in the fuel tank, 250 mB of water in the additive tank
            singleplayer.getServer().runOnServer(server -> {
                GeocyclerBlockEntity be = (GeocyclerBlockEntity) server.overworld().getBlockEntity(pos);
                be.getFuelTank().fill(Fluids.LAVA, 400 * GeocyclerFluidTank.DROPLETS_PER_MB);
                be.getFuelTank().markChanged();
                be.getAdditiveTank().fill(Fluids.WATER, 250 * GeocyclerFluidTank.DROPLETS_PER_MB);
                be.getAdditiveTank().markChanged();
            });
            context.waitTicks(5);
            String tanks = context.computeOnClient(client -> {
                GeocyclerScreen screen = (GeocyclerScreen) client.gui.screen();
                return screen.fuelTankTooltip().getString() + " | " + screen.additiveTankTooltip().getString();
            });
            if (!tanks.equals("Fuel tank: Lava 400 / 1000 mB | Tank: Water 250 / 1000 mB")) {
                throw new AssertionError("tank contents not synced to the client as expected: " + tanks);
            }
            parkCursor(context);
            context.takeScreenshot("geocycler_d_tanks");
            double[] fuelGauge = guiToWindow(context, GeocyclerScreen.FUEL_GAUGE_X + 3, GeocyclerScreen.FUEL_GAUGE_Y + 9);
            context.getInput().setCursorPos(fuelGauge[0], fuelGauge[1]);
            context.waitTicks(2);
            context.takeScreenshot("geocycler_d_fuel_tank_tooltip");
            context.getInput().setCursorPos(gauge[0], gauge[1]);
            context.waitTicks(2);
            context.takeScreenshot("geocycler_d_additive_tank_tooltip");

            context.getInput().pressKey(256 /* GLFW_KEY_ESCAPE */);
            context.waitTicks(2);
        }
    }

    /** Converts a position relative to the screen's top-left corner into window (framebuffer) coordinates. */
    private static double[] guiToWindow(ClientGameTestContext context, int guiX, int guiY) {
        return context.computeOnClient(client -> {
            GeocyclerScreen screen = (GeocyclerScreen) client.gui.screen();
            int scale = client.getWindow().getGuiScale();
            int left = (screen.width - GeocyclerScreen.IMAGE_WIDTH) / 2;
            int top = (screen.height - GeocyclerScreen.IMAGE_HEIGHT) / 2;
            return new double[] {(left + guiX + 0.5) * scale, (top + guiY + 0.5) * scale};
        });
    }

    /** Moves the cursor off the GUI so screenshots show no hover highlight or tooltip. */
    private static void parkCursor(ClientGameTestContext context) {
        context.getInput().setCursorPos(1, 1);
        context.waitTicks(1);
    }
}
