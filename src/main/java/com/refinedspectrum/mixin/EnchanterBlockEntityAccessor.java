package com.refinedspectrum.mixin;

import de.dafuqs.spectrum.blocks.enchanter.EnchanterBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = EnchanterBlockEntity.class, remap = false)
public interface EnchanterBlockEntityAccessor {
    @Accessor("craftingTime")
    int refinedSpectrum$getCraftingTime();

    @Accessor("currentItemProcessingTime")
    int refinedSpectrum$getCurrentItemProcessingTime();
}
