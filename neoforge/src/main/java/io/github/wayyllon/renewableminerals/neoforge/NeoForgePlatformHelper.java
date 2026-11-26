package io.github.wayyllon.renewableminerals.neoforge;

import io.github.wayyllon.renewableminerals.platform.services.IPlatformHelper;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;

public class NeoForgePlatformHelper implements IPlatformHelper {
    @Override
    public String getPlatformName() {
        return "NeoForge";
    }

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> createMenuType(MenuFactory<T> factory) {
        return IMenuTypeExtension.create((containerId, inventory, extraData) -> factory.create(containerId, inventory));
    }
}
