package io.github.wayyllon.renewableminerals.neoforge;

import io.github.wayyllon.renewableminerals.Constants;
import io.github.wayyllon.renewableminerals.RenewableMinerals;
import io.github.wayyllon.renewableminerals.block.GeocyclerFluidTank;
import io.github.wayyllon.renewableminerals.registry.RMContent;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;

@Mod(Constants.MOD_ID)
public class RenewableMineralsNeoForge {
    public RenewableMineralsNeoForge(IEventBus modBus) {
        RenewableMinerals.init("NeoForge");
        modBus.addListener(RenewableMineralsNeoForge::onRegister);
        modBus.addListener(RenewableMineralsNeoForge::onRegisterCapabilities);
        modBus.addListener(RenewableMineralsNeoForge::onBuildCreativeTabs);
        // Geocycling recipes are server-only by default; the client needs them for the recipe selector.
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> event.sendRecipes(RMContent.GEOCYCLING));
    }

    private static void onRegister(RegisterEvent event) {
        var key = event.getRegistryKey();
        if (key.equals(Registries.BLOCK)) {
            RMContent.registerBlocks();
        } else if (key.equals(Registries.ITEM)) {
            RMContent.registerItems();
        } else if (key.equals(Registries.BLOCK_ENTITY_TYPE)) {
            RMContent.registerBlockEntities();
        } else if (key.equals(Registries.MENU)) {
            RMContent.registerMenus();
        } else if (key.equals(Registries.RECIPE_TYPE)) {
            RMContent.registerRecipeTypes();
        } else if (key.equals(Registries.RECIPE_SERIALIZER)) {
            RMContent.registerRecipeSerializers();
        } else if (key.equals(Registries.RECIPE_BOOK_CATEGORY)) {
            RMContent.registerRecipeBookCategories();
        }
    }

    private static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        // Expose the sided (WorldlyContainer) slots to hoppers/pipes, like vanilla furnaces.
        event.registerBlockEntity(Capabilities.Item.BLOCK, RMContent.GEOCYCLER_BLOCK_ENTITY, WorldlyContainerWrapper::new);
        // Pipes can fill the fuel tank (back) and the additive tank (left/right); nothing can be extracted.
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, RMContent.GEOCYCLER_BLOCK_ENTITY, (be, side) -> {
            GeocyclerFluidTank tank = be.getTankForFace(side);
            return tank == null ? null : GeocyclerTankHandler.of(tank);
        });
    }

    private static void onBuildCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(RenewableMinerals.FUNCTIONAL_BLOCKS_TAB)) {
            event.accept(RMContent.GEOCYCLER_ITEM);
        }
    }
}
