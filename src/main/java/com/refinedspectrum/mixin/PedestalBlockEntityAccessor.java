package com.refinedspectrum.mixin;

import de.dafuqs.spectrum.blocks.CraftingDelegate;
import de.dafuqs.spectrum.blocks.pedestal.PedestalBlockEntity;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = PedestalBlockEntity.class, remap = false)
public interface PedestalBlockEntityAccessor {
    @Accessor("shouldCraft")
    void refinedSpectrum$setShouldCraft(boolean shouldCraft);

    @Accessor("shouldCraft")
    boolean refinedSpectrum$getShouldCraft();

    @Accessor("inventoryChanged")
    void refinedSpectrum$setInventoryChanged(boolean inventoryChanged);

    @Accessor("currentRecipe")
    RecipeHolder<?> refinedSpectrum$getCurrentRecipeHolder();

    @Accessor("propertyDelegate")
    CraftingDelegate refinedSpectrum$getPropertyDelegate();
}
