package io.github.wayyllon.renewableminerals.platform.services;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

/** Loader-specific hooks needed by common code. Implementations are found via {@link java.util.ServiceLoader}. */
public interface IPlatformHelper {
    String getPlatformName();

    /** Vanilla's MenuType constructor is not public; each loader exposes it differently. */
    <T extends AbstractContainerMenu> MenuType<T> createMenuType(MenuFactory<T> factory);

    @FunctionalInterface
    interface MenuFactory<T extends AbstractContainerMenu> {
        T create(int containerId, Inventory inventory);
    }
}
