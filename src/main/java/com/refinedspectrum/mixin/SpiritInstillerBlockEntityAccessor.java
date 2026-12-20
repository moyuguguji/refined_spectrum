package com.refinedspectrum.mixin;

import de.dafuqs.spectrum.blocks.spirit_instiller.SpiritInstillerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = SpiritInstillerBlockEntity.class, remap = false)
public interface SpiritInstillerBlockEntityAccessor {
    @Accessor("craftingTime")
    int refinedSpectrum$getCraftingTime();
}
