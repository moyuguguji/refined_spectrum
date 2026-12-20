package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.resource.list.MutableResourceList;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedspectrum.autocrafting.AutocraftingTaskContext;
import com.refinedspectrum.autocrafting.SpectrumNbtHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allows RS2 external autocrafting tasks to complete cleanly when a Spectrum {@code copy_components}
 * or {@code Preenchanted} recipe outputs equipment whose enchantment/durability NBT differs from the
 * exact component patch saved on the pattern output.
 */
@Mixin(targets = "com.refinedmods.refinedstorage.api.autocrafting.task.ExternalTaskPattern", remap = false)
public abstract class ExternalTaskPatternMixin {
    @Shadow
    @Final
    private MutableResourceList expectedOutputs;

    @Shadow
    private boolean interceptedAnythingSinceLastStep;

    @Shadow
    private boolean interceptedAnIterationAtLeastOnceSinceLastStep;

    @Shadow
    private long getClaimable(ResourceKey resource) {
        throw new AssertionError();
    }

    @Shadow
    private boolean updateIterationsReceived() {
        throw new AssertionError();
    }

    @Inject(method = "trySatisfy", at = @At("RETURN"), cancellable = true)
    private void refinedSpectrum$fuzzySatisfyEnchantedEquipment(
        ResourceKey resource,
        long amount,
        CallbackInfoReturnable<Long> cir
    ) {
        if (cir.getReturnValueJ() > 0L || amount <= 0L) {
            return;
        }
        if (!(resource instanceof ItemResource actualRes)
            || !SpectrumNbtHelper.isEnchantableOrDamageableGear(actualRes.item())) {
            return;
        }
        for (ResourceKey candidate : this.expectedOutputs.getAll()) {
            if (candidate instanceof ItemResource expectedRes && expectedRes.item() == actualRes.item()) {
                long claimable = this.getClaimable(expectedRes);
                if (claimable > 0L) {
                    long satisfied = Math.min(claimable, amount);
                    this.expectedOutputs.remove(expectedRes, satisfied);
                    AutocraftingTaskContext.recordFuzzySubstitution(expectedRes, actualRes, satisfied);
                    if (this.updateIterationsReceived()) {
                        this.interceptedAnIterationAtLeastOnceSinceLastStep = true;
                    }
                    this.interceptedAnythingSinceLastStep = true;
                    cir.setReturnValue(satisfied);
                    return;
                }
            }
        }
    }
}
