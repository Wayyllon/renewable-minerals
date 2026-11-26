package io.github.wayyllon.renewableminerals.fabric.clientgametest;

import io.github.wayyllon.renewableminerals.block.GeocyclerBlockEntity;
import io.github.wayyllon.renewableminerals.client.GeocyclerScreen;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipe;
import io.github.wayyllon.renewableminerals.registry.RMContent;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Client smoke test: opens the Geocycler screen in a real (headless) client, checks that the recipe list arrived
 * through recipe sync, renders it, and selects a recipe by clicking its button.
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
            context.takeScreenshot("geocycler_screen");

            // Click the first recipe button (screen layout: list at x+58, y+14, buttons 16x18)
            double[] cursor = context.computeOnClient(client -> {
                GeocyclerScreen screen = (GeocyclerScreen) client.gui.screen();
                int scale = client.getWindow().getGuiScale();
                int left = (screen.width - 176) / 2;
                int top = (screen.height - 186) / 2;
                return new double[] {(left + 58 + 8) * (double) scale, (top + 14 + 9) * (double) scale};
            });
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
            context.takeScreenshot("geocycler_screen_selected");

            context.getInput().pressKey(256 /* GLFW_KEY_ESCAPE */);
            context.waitTicks(2);
        }
    }
}
