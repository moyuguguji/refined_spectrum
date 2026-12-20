package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.support.network.InWorldNetworkNodeContainer;
import com.refinedmods.refinedstorage.common.api.support.network.NetworkNodeContainerProvider;
import com.refinedspectrum.pastel.PastelNodeRsHolder;
import com.refinedspectrum.pastel.PastelNodeRsNetworkNode;
import de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Attaches an RS2 {@link PastelNodeRsNetworkNode} to every Spectrum {@link PastelNodeBlockEntity},
 * allowing Pastel Nodes to join RS networks (when placed on any RS block or connected to an RS Cable),
 * bridge Spectrum crafting blocks wirelessly, expose STORAGE/PROVIDER/INK nodes as RS External Storage,
 * and operate SENDER/GATHER nodes as RS Importers/Exporters.
 */
@Mixin(value = PastelNodeBlockEntity.class, remap = false)
public abstract class PastelNodeCableMixin implements PastelNodeRsHolder {
    @Unique
    @Nullable
    private NetworkNodeContainerProvider refinedSpectrum$rsContainers;

    @Unique
    @Nullable
    private PastelNodeRsNetworkNode refinedSpectrum$rsNode;

    @Unique
    private boolean refinedSpectrum$rsInitialized = false;

    @Unique
    private void refinedSpectrum$ensureRsNodeCreated() {
        if (this.refinedSpectrum$rsContainers == null) {
            PastelNodeBlockEntity self = (PastelNodeBlockEntity) (Object) this;
            this.refinedSpectrum$rsNode = new PastelNodeRsNetworkNode(self);
            this.refinedSpectrum$rsContainers = RefinedStorageApi.INSTANCE.createNetworkNodeContainerProvider();
            InWorldNetworkNodeContainer container = RefinedStorageApi.INSTANCE
                .createNetworkNodeContainer(self, this.refinedSpectrum$rsNode)
                .build();
            this.refinedSpectrum$rsContainers.addContainer(container);
        }
    }

    @Nullable
    @Override
    public NetworkNodeContainerProvider refinedSpectrum$getContainerProvider() {
        this.refinedSpectrum$ensureRsNodeCreated();
        return this.refinedSpectrum$rsContainers;
    }

    @Nullable
    @Override
    public PastelNodeRsNetworkNode refinedSpectrum$getRsNetworkNode() {
        this.refinedSpectrum$ensureRsNodeCreated();
        return this.refinedSpectrum$rsNode;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private static void refinedSpectrum$tickRsBridge(
        Level level,
        BlockPos pos,
        BlockState state,
        PastelNodeBlockEntity node,
        CallbackInfo ci
    ) {
        if (level.isClientSide()) {
            return;
        }
        PastelNodeCableMixin self = (PastelNodeCableMixin) (Object) node;
        self.refinedSpectrum$ensureRsNodeCreated();
        if (!self.refinedSpectrum$rsInitialized && self.refinedSpectrum$rsContainers != null) {
            self.refinedSpectrum$rsInitialized = true;
            self.refinedSpectrum$rsContainers.initialize(level, () -> {
                if (!node.isRemoved() && self.refinedSpectrum$rsNode != null) {
                    self.refinedSpectrum$rsNode.setActive(true);
                }
            });
        }
        if (self.refinedSpectrum$rsNode != null) {
            self.refinedSpectrum$rsNode.doWork();
        }
    }

    @Inject(method = "setRemoved", at = @At("TAIL"))
    private void refinedSpectrum$onRemoveNode(CallbackInfo ci) {
        PastelNodeBlockEntity self = (PastelNodeBlockEntity) (Object) this;
        if (this.refinedSpectrum$rsNode != null) {
            this.refinedSpectrum$rsNode.setActive(false);
        }
        if (this.refinedSpectrum$rsContainers != null && self.getLevel() != null) {
            this.refinedSpectrum$rsContainers.remove(self.getLevel());
        }
        this.refinedSpectrum$rsInitialized = false;
    }
}
