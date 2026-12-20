package com.refinedspectrum.autocrafting;

import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.impl.node.SimpleNetworkNode;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Lightweight RS2 NetworkNode attached to Spectrum crafting BlockEntities when connected via RS Cables.
 * Periodically harvests finished outputs (e.g. from Cinderhearth, Potion Workshop, Color Picker, Pedestal)
 * into the RS network storage.
 */
public final class SpectrumMachineNetworkNode extends SimpleNetworkNode {
    private final BlockEntity blockEntity;

    public SpectrumMachineNetworkNode(BlockEntity blockEntity) {
        super(2L);
        this.blockEntity = blockEntity;
    }

    @Nullable
    public BlockEntity getBlockEntity() {
        return this.blockEntity;
    }

    @Override
    public void doWork() {
        super.doWork();
        if (!this.isActive() || this.blockEntity.isRemoved()) {
            return;
        }
        Network network = this.getNetwork();
        if (network == null) {
            return;
        }
        if (this.blockEntity.getLevel() instanceof ServerLevel serverLevel) {
            SpectrumCraftingHelper.harvestOutputs(serverLevel, this.blockEntity, network);
        }
    }
}
