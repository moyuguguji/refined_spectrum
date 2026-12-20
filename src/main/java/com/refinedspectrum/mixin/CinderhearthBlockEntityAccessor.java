package com.refinedspectrum.mixin;

import de.dafuqs.spectrum.blocks.CraftingDelegate;
import de.dafuqs.spectrum.blocks.ink.sink.CinderhearthBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = CinderhearthBlockEntity.class, remap = false)
public interface CinderhearthBlockEntityAccessor {
    @Accessor("propertyDelegate")
    CraftingDelegate refinedSpectrum$getPropertyDelegate();
}
