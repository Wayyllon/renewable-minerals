package io.github.wayyllon.renewableminerals.neoforge;

import io.github.wayyllon.renewableminerals.block.GeocyclerFluidTank;
import java.util.Objects;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * NeoForge fluid resource handler for one Geocycler tank: one index, insertion only.
 *
 * <p>NeoForge counts in millibuckets, the tank in droplets (81 per millibucket). Insertion converts exactly
 * (mB × 81) and only ever accepts whole millibuckets, so nothing is rounded away or created. Reported amounts are
 * rounded down to whole millibuckets. One instance per tank, cached on the tank, so a transaction always journals the
 * same object.
 */
public final class GeocyclerTankHandler extends SnapshotJournal<GeocyclerFluidTank.Snapshot> implements ResourceHandler<FluidResource> {
    private final GeocyclerFluidTank tank;

    private GeocyclerTankHandler(GeocyclerFluidTank tank) {
        this.tank = tank;
    }

    public static GeocyclerTankHandler of(GeocyclerFluidTank tank) {
        if (tank.getLoaderHandle() instanceof GeocyclerTankHandler handler) {
            return handler;
        }
        GeocyclerTankHandler handler = new GeocyclerTankHandler(tank);
        tank.setLoaderHandle(handler);
        return handler;
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public FluidResource getResource(int index) {
        Objects.checkIndex(index, 1);
        return this.tank.isEmpty() ? FluidResource.EMPTY : FluidResource.of(this.tank.getFluid());
    }

    @Override
    public long getAmountAsLong(int index) {
        Objects.checkIndex(index, 1);
        return this.tank.getAmount() / GeocyclerFluidTank.DROPLETS_PER_MB;
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        Objects.checkIndex(index, 1);
        return resource.isEmpty() || this.isValid(index, resource) ? GeocyclerFluidTank.CAPACITY_MB : 0;
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        Objects.checkIndex(index, 1);
        return !resource.isEmpty() && resource.isComponentsPatchEmpty() && this.tank.accepts(resource.getFluid());
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        Objects.checkIndex(index, 1);
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        if (amount == 0 || !resource.isComponentsPatchEmpty()) {
            return 0;
        }
        long fits = this.tank.insertable(resource.getFluid(), amount * GeocyclerFluidTank.DROPLETS_PER_MB);
        int millibuckets = (int) (fits / GeocyclerFluidTank.DROPLETS_PER_MB);
        if (millibuckets > 0) {
            this.updateSnapshots(transaction);
            this.tank.fill(resource.getFluid(), millibuckets * GeocyclerFluidTank.DROPLETS_PER_MB);
        }
        return millibuckets;
    }

    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        Objects.checkIndex(index, 1);
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        return 0; // insertion only: fluid leaves the tank only when the machine uses it
    }

    @Override
    protected GeocyclerFluidTank.Snapshot createSnapshot() {
        return this.tank.snapshot();
    }

    @Override
    protected void revertToSnapshot(GeocyclerFluidTank.Snapshot snapshot) {
        this.tank.restore(snapshot);
    }

    @Override
    protected void onRootCommit(GeocyclerFluidTank.Snapshot originalState) {
        this.tank.markChanged();
    }
}
