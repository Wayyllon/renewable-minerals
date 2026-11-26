package io.github.wayyllon.renewableminerals.fabric;

import io.github.wayyllon.renewableminerals.platform.services.IPlatformHelper;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

public class FabricPlatformHelper implements IPlatformHelper {
    @Override
    public String getPlatformName() {
        return "Fabric";
    }

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> createMenuType(MenuFactory<T> factory) {
        // Constructor made accessible by Fabric API's transitive access wideners.
        return new MenuType<>(factory::create, FeatureFlags.VANILLA_SET);
    }
}
