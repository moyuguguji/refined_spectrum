package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "com.refinedmods.refinedstorage.api.autocrafting.task.AbstractTaskPattern", remap = false)
public interface AbstractTaskPatternAccessor {
    @Accessor("ingredients")
    Map<Integer, Map<ResourceKey, Long>> refinedSpectrum$getIngredients();
}
