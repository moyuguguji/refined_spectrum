package com.refinedspectrum.mixin;

import com.refinedspectrum.autocrafting.SpectrumMachineOutputRouter;
import de.dafuqs.spectrum.blocks.spirit_instiller.SpiritInstillerBlockEntity;
import de.dafuqs.spectrum.recipe.spirit_instiller.SpiritInstillerRecipe;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SpiritInstillerBlockEntity.class, remap = false)
public abstract class SpiritInstillerOutputMixin {
    @Inject(method = "craftSpiritInstillerRecipe", at = @At("RETURN"))
    private static void refinedSpectrum$routeSpiritInstillerOutput(
        Level world,
        SpiritInstillerBlockEntity spiritInstillerBlockEntity,
        RecipeHolder<SpiritInstillerRecipe> spiritInstillerRecipe,
        CallbackInfo ci
    ) {
        ItemStack result = spiritInstillerBlockEntity.getItem(0);
        if (!result.isEmpty()) {
            ItemStack leftover = SpectrumMachineOutputRouter.insertOutputIntoNetwork(
                world, spiritInstillerBlockEntity.getBlockPos(), result
            );
            if (leftover.getCount() != result.getCount()) {
                spiritInstillerBlockEntity.setItem(0, leftover);
                spiritInstillerBlockEntity.inventoryChanged();
                spiritInstillerBlockEntity.updateInClientWorld();
            }
        }
    }
}
