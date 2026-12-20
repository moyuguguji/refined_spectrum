package com.refinedspectrum.mixin;

import de.dafuqs.spectrum.recipe.fusion_shrine.FusionShrineRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = FusionShrineRecipe.class, remap = false)
public interface FusionShrineRecipeAccessor {
    @Accessor("copyComponents")
    boolean refinedSpectrum$isCopyComponents();
}
