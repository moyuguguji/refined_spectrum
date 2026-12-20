package com.refinedspectrum.mixin;

import com.refinedspectrum.autocrafting.SpectrumMachineOutputRouter;
import de.dafuqs.spectrum.blocks.enchanter.EnchanterBlockEntity;
import de.dafuqs.spectrum.recipe.enchanter.EnchanterRecipe;
import de.dafuqs.spectrum.recipe.enchanter.EnchantmentUpgradeRecipe;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EnchanterBlockEntity.class, remap = false)
public abstract class EnchanterOutputMixin {
    @Inject(method = "craftEnchanterRecipe", at = @At("RETURN"))
    private static void refinedSpectrum$routeEnchanterOutput(
        Level world,
        EnchanterBlockEntity enchanterBlockEntity,
        EnchanterRecipe enchanterRecipe,
        CallbackInfo ci
    ) {
        ItemStack result = enchanterBlockEntity.getItem(0);
        if (!result.isEmpty()) {
            ItemStack leftover = SpectrumMachineOutputRouter.insertOutputIntoNetwork(
                world, enchanterBlockEntity.getBlockPos(), result
            );
            if (leftover.getCount() != result.getCount()) {
                enchanterBlockEntity.setItem(0, leftover);
                enchanterBlockEntity.inventoryChanged();
                enchanterBlockEntity.updateInClientWorld();
            }
        }
    }

    @Inject(method = "craftEnchantmentUpgradeRecipe", at = @At("RETURN"))
    private void refinedSpectrum$routeEnchantmentUpgradeOutput(
        Level world,
        EnchantmentUpgradeRecipe upgrade,
        CallbackInfo ci
    ) {
        EnchanterBlockEntity self = (EnchanterBlockEntity) (Object) this;
        ItemStack result = self.getItem(0);
        if (!result.isEmpty()) {
            ItemStack leftover = SpectrumMachineOutputRouter.insertOutputIntoNetwork(
                world, self.getBlockPos(), result
            );
            if (leftover.getCount() != result.getCount()) {
                self.setItem(0, leftover);
                self.inventoryChanged();
                self.updateInClientWorld();
            }
        }
    }
}
