package io.github.wayyllon.renewableminerals;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;

/** Shared bootstrap helpers. */
public final class RenewableMinerals {
    /** Vanilla's Functional Blocks tab (its key constant is private in CreativeModeTabs). */
    public static final ResourceKey<CreativeModeTab> FUNCTIONAL_BLOCKS_TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("functional_blocks"));

    private RenewableMinerals() {
    }

    public static void init(String platform) {
        Constants.LOG.info("{} initialising on {}", Constants.MOD_NAME, platform);
    }
}
