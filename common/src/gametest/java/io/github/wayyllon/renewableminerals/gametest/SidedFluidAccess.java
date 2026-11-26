package io.github.wayyllon.renewableminerals.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;

/**
 * The loader's fluid transfer API as other mods' pipes see it (Fabric {@code FluidStorage.SIDED}, NeoForge
 * {@code Capabilities.Fluid.BLOCK}). Amounts are in droplets (81000 per bucket); the NeoForge glue converts to and from
 * millibuckets, so tests only use multiples of 81. Installed by each loader's test glue in
 * {@link GeocyclerFluidTests#ACCESS}.
 */
public interface SidedFluidAccess {
    /** True if the face exposes any fluid storage. */
    boolean exposes(ServerLevel level, BlockPos pos, Direction side);

    /** Inserts up to {@code droplets}; commits only if {@code commit}, otherwise aborts (simulation). Returns droplets inserted. */
    long insert(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long droplets, boolean commit);

    /**
     * Inserts up to {@code droplets} in a transaction nested in an outer one; commits the inner one only if
     * {@code commitInner} and the outer one only if {@code commitOuter}. Returns what the inner insert reported.
     */
    long insertNested(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long droplets, boolean commitInner, boolean commitOuter);

    /** Tries to extract up to {@code droplets} of the fluid and commits. Returns droplets extracted. */
    long extract(ServerLevel level, BlockPos pos, Direction side, Fluid fluid, long droplets);

}
