package io.github.wayyllon.renewableminerals.fabric;

import io.github.wayyllon.renewableminerals.block.GeocyclerBlockEntity;
import io.github.wayyllon.renewableminerals.block.GeocyclerFluidTank;
import java.util.Collections;
import java.util.Iterator;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.InsertionOnlyStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Fabric Transfer API view of one Geocycler tank: insertion only, amounts in droplets (the tank's own unit, so no
 * conversion). One instance per tank, cached on the tank, so a transaction always journals the same participant.
 */
public final class GeocyclerTankStorage extends SnapshotParticipant<GeocyclerFluidTank.Snapshot> implements InsertionOnlyStorage<FluidVariant> {
    private final GeocyclerFluidTank tank;

    private GeocyclerTankStorage(GeocyclerFluidTank tank) {
        this.tank = tank;
    }

    public static GeocyclerTankStorage of(GeocyclerFluidTank tank) {
        if (tank.getLoaderHandle() instanceof GeocyclerTankStorage storage) {
            return storage;
        }
        GeocyclerTankStorage storage = new GeocyclerTankStorage(tank);
        tank.setLoaderHandle(storage);
        return storage;
    }

    /** BACK → fuel tank, LEFT/RIGHT → additive tank; top, bottom, front and the null side expose nothing. */
    public static void register(BlockEntityType<GeocyclerBlockEntity> type) {
        FluidStorage.SIDED.registerForBlockEntity((be, side) -> {
            GeocyclerFluidTank tank = be.getTankForFace(side);
            return tank == null ? null : of(tank);
        }, type);
    }

    @Override
    public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
        if (resource.isBlank() || maxAmount <= 0 || !resource.getComponentsPatch().isEmpty()) {
            return 0;
        }
        long inserted = this.tank.insertable(resource.getFluid(), maxAmount);
        if (inserted > 0) {
            this.updateSnapshots(transaction);
            this.tank.fill(resource.getFluid(), inserted);
        }
        return inserted;
    }

    @Override
    public Iterator<StorageView<FluidVariant>> iterator() {
        return Collections.emptyIterator();
    }

    @Override
    protected GeocyclerFluidTank.Snapshot createSnapshot() {
        return this.tank.snapshot();
    }

    @Override
    protected void readSnapshot(GeocyclerFluidTank.Snapshot snapshot) {
        this.tank.restore(snapshot);
    }

    @Override
    protected void onFinalCommit() {
        this.tank.markChanged();
    }
}
