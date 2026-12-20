package com.refinedspectrum.mixin;

import de.dafuqs.spectrum.blocks.fusion_shrine.FusionShrineBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = FusionShrineBlockEntity.class, remap = false)
public interface FusionShrineBlockEntityAccessor {
    @Accessor("craftingTime")
    int refinedSpectrum$getCraftingTime();
}
