package io.github.wayyllon.renewableminerals.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The loader's item transfer API as other mods' pipes see it (NeoForge item-handler capability, Fabric transfer API).
 * Each loader's test glue installs an implementation in {@link GeocyclerTests#ACCESS}.
 */
public interface SidedItemAccess {
    /** Inserts as much of the stack as the given face accepts and returns the inserted amount. */
    int insert(ServerLevel level, BlockPos pos, Direction side, ItemStack stack);

    /** Extracts up to {@code max} of the item through the given face and returns the extracted amount. */
    int extract(ServerLevel level, BlockPos pos, Direction side, Item item, int max);
}
