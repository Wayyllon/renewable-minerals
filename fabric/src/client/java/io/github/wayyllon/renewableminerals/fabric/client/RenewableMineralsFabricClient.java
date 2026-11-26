package io.github.wayyllon.renewableminerals.fabric.client;

import io.github.wayyllon.renewableminerals.client.GeocyclerScreen;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipes;
import io.github.wayyllon.renewableminerals.registry.RMContent;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.recipe.v1.sync.ClientRecipeSynchronizedEvent;
import net.minecraft.client.gui.screens.MenuScreens;

public class RenewableMineralsFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MenuScreens.register(RMContent.GEOCYCLER_MENU, GeocyclerScreen::new);
        ClientRecipeSynchronizedEvent.EVENT.register((client, recipes) ->
                GeocyclingRecipes.setClientRecipes(recipes.getAllOfType(RMContent.GEOCYCLING)));
    }
}
