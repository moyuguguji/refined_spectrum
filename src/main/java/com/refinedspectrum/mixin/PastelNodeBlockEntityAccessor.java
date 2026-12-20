package com.refinedspectrum.mixin;

import de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = PastelNodeBlockEntity.class, remap = false)
public interface PastelNodeBlockEntityAccessor {
    @Accessor("lastTransferTick")
    long refinedSpectrum$getLastTransferTick();
}
