package io.github.wayyllon.renewableminerals.neoforge.client;

import io.github.wayyllon.renewableminerals.Constants;
import io.github.wayyllon.renewableminerals.client.GeocyclerScreen;
import io.github.wayyllon.renewableminerals.recipe.GeocyclingRecipes;
import io.github.wayyllon.renewableminerals.registry.RMContent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = Constants.MOD_ID, dist = Dist.CLIENT)
public class RenewableMineralsNeoForgeClient {
    public RenewableMineralsNeoForgeClient(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent event) -> event.register(RMContent.GEOCYCLER_MENU, GeocyclerScreen::new));
        NeoForge.EVENT_BUS.addListener((RecipesReceivedEvent event) ->
                GeocyclingRecipes.setClientRecipes(event.getRecipeMap().byType(RMContent.GEOCYCLING)));
    }
}
