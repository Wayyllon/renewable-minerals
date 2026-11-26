package io.github.wayyllon.renewableminerals.fabric;

import io.github.wayyllon.renewableminerals.RenewableMinerals;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipe;
import io.github.wayyllon.renewableminerals.registry.RMContent;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;

public class RenewableMineralsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        RenewableMinerals.init("Fabric");
        RMContent.registerAll();
        // Pipes can fill the fuel tank (back) and the additive tank (left/right); nothing can be extracted.
        GeocyclerTankStorage.register(RMContent.GEOCYCLER_BLOCK_ENTITY);
        // Geocycling recipes are server-only by default; the client needs them for the recipe selector.
        RecipeSynchronization.synchronizeRecipeSerializer(GeocyclingRecipe.SERIALIZER);
        CreativeModeTabEvents.modifyOutputEvent(RenewableMinerals.FUNCTIONAL_BLOCKS_TAB)
                .register(output -> output.accept(RMContent.GEOCYCLER_ITEM));
    }
}
