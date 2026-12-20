package com.refinedspectrum.mixin;

import com.refinedspectrum.autocrafting.FusionShrineRitualHelper;
import com.refinedspectrum.autocrafting.SpectrumMachineOutputRouter;
import de.dafuqs.spectrum.api.block.MultiblockCrafter;
import de.dafuqs.spectrum.blocks.fusion_shrine.FusionShrineBlockEntity;
import de.dafuqs.spectrum.blocks.upgrade.Upgradeable;
import de.dafuqs.spectrum.helpers.Support;
import de.dafuqs.spectrum.recipe.fusion_shrine.FusionShrineRecipe;
import de.dafuqs.spectrum.registries.SpectrumRecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FusionShrineRecipe.class, remap = false)
public abstract class FusionShrineOutputMixin {
    @Shadow
    protected float experience;

    @Shadow
    public abstract boolean areYieldAndEfficiencyUpgradesDisabled();

    @Inject(method = "spawnCraftingResultAndXP", at = @At("HEAD"), cancellable = true)
    private void refinedSpectrum$routeFusionResultToNetwork(
        Level world,
        FusionShrineBlockEntity fusionShrineBlockEntity,
        ItemStack stack,
        int recipeCount,
        CallbackInfo ci
    ) {
        BlockPos shrinePos = fusionShrineBlockEntity.getBlockPos();
        if (SpectrumMachineOutputRouter.findConnectedNetwork(world, shrinePos).isEmpty()) {
            return;
        }
        int resultAmountBeforeMod = recipeCount * stack.getCount();
        double yieldModifier = this.areYieldAndEfficiencyUpgradesDisabled()
            ? 1.0
            : (double) fusionShrineBlockEntity.getUpgradeHolder().getEffectiveValue(Upgradeable.UpgradeType.YIELD);
        int totalAmount = Support.getIntFromDecimalWithChance((double) resultAmountBeforeMod * yieldModifier, world.getRandom());
        int intExperience = Support.getIntFromDecimalWithChance((double) ((float) recipeCount * this.experience), world.getRandom());

        if (stack.isEmpty()) {
            // Output-less Fusion Shrine ritual (e.g. sync_spectrum_once, weather rituals):
            // notify the RS autocrafting task with the deterministic virtual ritual output token
            FusionShrineRecipe selfRecipe = (FusionShrineRecipe) (Object) this;
            for (RecipeHolder<FusionShrineRecipe> holder : world.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.FUSION_SHRINE)) {
                if (holder.value() == selfRecipe) {
                    ItemStack ritualToken = FusionShrineRitualHelper.createRitualOutputStack(holder.id(), selfRecipe);
                    SpectrumMachineOutputRouter.completeVirtualRitualOutput(world, shrinePos, ritualToken);
                    break;
                }
            }
        } else {
            int remaining = totalAmount;
            int maxStack = Math.max(1, stack.getMaxStackSize());
            while (remaining > 0) {
                int batch = Math.min(remaining, maxStack);
                ItemStack chunk = stack.copy();
                chunk.setCount(batch);
                ItemStack leftover = SpectrumMachineOutputRouter.insertOutputIntoNetwork(world, shrinePos, chunk);
                if (!leftover.isEmpty()) {
                    MultiblockCrafter.spawnItemStackAsEntitySplitViaMaxCount(
                        world, shrinePos.above(2), leftover, leftover.getCount(), MultiblockCrafter.RECIPE_STACK_VELOCITY
                    );
                }
                remaining -= batch;
            }
        }

        // Also route any container remainders (e.g. empty buckets/bottles) left inside the Fusion Shrine before scatterContents drops them
        for (int i = 0; i < fusionShrineBlockEntity.getContainerSize(); i++) {
            ItemStack rem = fusionShrineBlockEntity.getItem(i);
            if (!rem.isEmpty()) {
                ItemStack leftover = SpectrumMachineOutputRouter.insertOutputIntoNetwork(world, shrinePos, rem);
                fusionShrineBlockEntity.setItem(i, leftover);
            }
        }

        if (this.experience > 0.0F) {
            MultiblockCrafter.spawnExperience(world, shrinePos, intExperience);
        }
        fusionShrineBlockEntity.grantPlayerFusionCraftingAdvancement(world, stack, intExperience);
        ci.cancel();
    }
}
