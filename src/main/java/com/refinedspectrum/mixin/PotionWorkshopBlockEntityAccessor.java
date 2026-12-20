package com.refinedspectrum.mixin;

import de.dafuqs.spectrum.blocks.potion_workshop.PotionWorkshopBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = PotionWorkshopBlockEntity.class, remap = false)
public interface PotionWorkshopBlockEntityAccessor {
    @Accessor("inventoryChanged")
    void refinedSpectrum$setInventoryChanged(boolean inventoryChanged);

    @Accessor("brewTime")
    int refinedSpectrum$getBrewTime();
}
