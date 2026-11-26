package io.github.wayyllon.renewableminerals.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jspecify.annotations.Nullable;

/**
 * One of the Geocycler's two internal, insertion-only fluid tanks (fuel and additive), in a loader-neutral form.
 *
 * <p>Amounts are kept in droplets, Fabric's unit: {@value #BUCKET} per bucket, {@value #DROPLETS_PER_MB} per NeoForge
 * millibucket. Both loaders' units convert into droplets without rounding, so no fluid is lost or created whichever
 * loader inserts it. The tank holds one fluid type at a time, never more than {@link #CAPACITY}, and only fluids that
 * pass its filter (see {@link GeocyclerBlockEntity}). Fluid with data components is never accepted, so nothing can be
 * stripped from it.
 *
 * <p>There is no extraction: fluid leaves only when the machine uses it. Loader adapters (Fabric transfer API storage,
 * NeoForge resource handler) wrap the tank, journal its {@link #snapshot()} in their transactions, and restore it with
 * {@link #restore(Snapshot)} on abort.
 */
public final class GeocyclerFluidTank {
    /** One bucket in droplets (Fabric's {@code FluidConstants.BUCKET}). */
    public static final long BUCKET = 81000L;
    /** Droplets per millibucket (NeoForge's unit, 1000 per bucket). */
    public static final long DROPLETS_PER_MB = 81L;
    public static final long CAPACITY = BUCKET;
    public static final int CAPACITY_MB = (int) (CAPACITY / DROPLETS_PER_MB);

    /** Saved form of the tank contents. */
    public record Snapshot(Fluid fluid, long amount) {
        public static final Snapshot EMPTY = new Snapshot(Fluids.EMPTY, 0L);
        public static final Codec<Snapshot> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").forGetter(Snapshot::fluid),
                Codec.LONG.fieldOf("amount").forGetter(Snapshot::amount)
        ).apply(i, Snapshot::new));
    }

    private final Predicate<Fluid> filter;
    private final Runnable onChange;
    private Fluid fluid = Fluids.EMPTY;
    private long amount;
    /** Cache slot for the loader's adapter object, so every lookup gets the same transaction participant. */
    private @Nullable Object loaderHandle;

    GeocyclerFluidTank(Predicate<Fluid> filter, Runnable onChange) {
        this.filter = filter;
        this.onChange = onChange;
    }

    public Fluid getFluid() {
        return this.fluid;
    }

    /** Amount in droplets. */
    public long getAmount() {
        return this.amount;
    }

    public boolean isEmpty() {
        return this.amount <= 0;
    }

    /** True if this tank would take this fluid at all (ignoring its current contents and free space). */
    public boolean accepts(Fluid fluid) {
        return isPlainSource(fluid) && this.filter.test(fluid);
    }

    /** How many droplets of {@code fluid} (up to {@code max}) an insertion would accept right now. */
    public long insertable(Fluid fluid, long max) {
        if (max <= 0 || !this.accepts(fluid)) {
            return 0;
        }
        if (this.amount > 0 && this.fluid != fluid) {
            return 0;
        }
        return Math.min(max, CAPACITY - this.amount);
    }

    /**
     * Adds exactly {@code droplets} of {@code fluid}. Callers must have checked {@link #insertable} first (adapters
     * do so in the same transaction step) and take care of snapshots; the change callback is not run here.
     */
    public void fill(Fluid fluid, long droplets) {
        long allowed = this.insertable(fluid, droplets);
        if (allowed != droplets) {
            throw new IllegalStateException("cannot fill " + droplets + " of " + fluid + " (allowed " + allowed + ")");
        }
        this.fluid = fluid;
        this.amount += droplets;
    }

    /** Removes {@code droplets} for the machine's own use (outside any transaction) and marks the machine changed. */
    void drain(long droplets) {
        if (droplets <= 0 || droplets > this.amount) {
            throw new IllegalStateException("cannot drain " + droplets + " from " + this.amount);
        }
        this.amount -= droplets;
        if (this.amount == 0) {
            this.fluid = Fluids.EMPTY;
        }
        this.onChange.run();
    }

    public Snapshot snapshot() {
        return this.amount <= 0 ? Snapshot.EMPTY : new Snapshot(this.fluid, this.amount);
    }

    /** Restores saved or journalled contents. Invalid data (unknown fluid, out-of-range amount) leaves the tank empty. */
    public void restore(Snapshot snapshot) {
        if (snapshot.amount() <= 0 || snapshot.amount() > CAPACITY || snapshot.fluid() == Fluids.EMPTY) {
            this.fluid = Fluids.EMPTY;
            this.amount = 0;
        } else {
            this.fluid = snapshot.fluid();
            this.amount = snapshot.amount();
        }
    }

    /** Called by adapters once an insertion has been committed. */
    public void markChanged() {
        this.onChange.run();
    }

    /** Amount in whole millibuckets (rounded down; only for display). */
    public int getAmountMb() {
        return (int) (this.amount / DROPLETS_PER_MB);
    }

    public @Nullable Object getLoaderHandle() {
        return this.loaderHandle;
    }

    public void setLoaderHandle(Object handle) {
        this.loaderHandle = handle;
    }

    /** The fluid's bucket item, or air for fluids without one (and for flowing fluids). */
    public static Item bucketOf(Fluid fluid) {
        return isPlainSource(fluid) ? fluid.getBucket() : Items.AIR;
    }

    /** A source fluid with a bucket item. Flowing variants are refused so each tank only ever holds one fluid id. */
    private static boolean isPlainSource(Fluid fluid) {
        return fluid != Fluids.EMPTY && fluid.defaultFluidState().isSource() && fluid.getBucket() != Items.AIR;
    }
}
