package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.support.network.InWorldNetworkNodeContainer;
import com.refinedmods.refinedstorage.common.api.support.network.NetworkNodeContainerProvider;
import com.refinedmods.refinedstorage.common.support.network.NetworkNodeTicker;
import com.refinedspectrum.autocrafting.SpectrumCableNodeHolder;
import com.refinedspectrum.autocrafting.SpectrumCraftingHelper;
import com.refinedspectrum.autocrafting.SpectrumMachineNetworkNode;
import javax.annotation.Nullable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntity.class)
public abstract class SpectrumMachineCableMixin implements SpectrumCableNodeHolder {
    @Shadow
    @Nullable
    protected Level level;

    @Unique
    @Nullable
    private NetworkNodeContainerProvider refinedSpectrum$containers;

    @Unique
    @Nullable
    private SpectrumMachineNetworkNode refinedSpectrum$machineNode;

    @Unique
    private void refinedSpectrum$ensureInitialized() {
        BlockEntity self = (BlockEntity) (Object) this;
        if (!SpectrumCraftingHelper.isSupportedMachine(self)) {
            return;
        }
        if (this.refinedSpectrum$containers == null) {
            this.refinedSpectrum$machineNode = new SpectrumMachineNetworkNode(self);
            this.refinedSpectrum$machineNode.setActive(true);
            this.refinedSpectrum$containers = RefinedStorageApi.INSTANCE.createNetworkNodeContainerProvider();
            InWorldNetworkNodeContainer container = RefinedStorageApi.INSTANCE
                .createNetworkNodeContainer(self, this.refinedSpectrum$machineNode)
                .build();
            this.refinedSpectrum$containers.addContainer(container);
        }
    }

    @Nullable
    @Override
    public NetworkNodeContainerProvider refinedSpectrum$getContainerProvider() {
        BlockEntity self = (BlockEntity) (Object) this;
        if (!SpectrumCraftingHelper.isSupportedMachine(self)) {
            return null;
        }
        this.refinedSpectrum$ensureInitialized();
        return this.refinedSpectrum$containers;
    }

    @Nullable
    @Override
    public SpectrumMachineNetworkNode refinedSpectrum$getMachineNode() {
        BlockEntity self = (BlockEntity) (Object) this;
        if (!SpectrumCraftingHelper.isSupportedMachine(self)) {
            return null;
        }
        this.refinedSpectrum$ensureInitialized();
        return this.refinedSpectrum$machineNode;
    }

    @Inject(method = "clearRemoved", at = @At("TAIL"))
    private void refinedSpectrum$onClearRemoved(CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (SpectrumCraftingHelper.isSupportedMachine(self)) {
            this.refinedSpectrum$ensureInitialized();
            if (this.refinedSpectrum$containers != null) {
                this.refinedSpectrum$containers.initialize(this.level, () -> {
                    if (this.refinedSpectrum$machineNode != null) {
                        this.refinedSpectrum$machineNode.setActive(true);
                    }
                });
            }
        }
    }

    @Inject(method = "setRemoved", at = @At("TAIL"))
    private void refinedSpectrum$onSetRemoved(CallbackInfo ci) {
        if (this.refinedSpectrum$containers != null) {
            this.refinedSpectrum$containers.remove(this.level);
        }
    }

    @Inject(method = "setChanged()V", at = @At("TAIL"))
    private void refinedSpectrum$tickMachineNodeOnActivity(CallbackInfo ci) {
        if (this.refinedSpectrum$machineNode != null && this.level != null && !this.level.isClientSide()) {
            NetworkNodeTicker.IMMEDIATE.tick(this.refinedSpectrum$machineNode);
        }
    }
}
