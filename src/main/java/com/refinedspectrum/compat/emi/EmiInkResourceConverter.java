package com.refinedspectrum.compat.emi;

import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.common.api.support.resource.PlatformResourceKey;
import com.refinedmods.refinedstorage.common.api.support.resource.RecipeModIngredientConverter;
import com.refinedspectrum.ink.InkResource;
import java.util.Optional;

public final class EmiInkResourceConverter implements RecipeModIngredientConverter {
    @Override
    public Optional<PlatformResourceKey> convertToResource(Object ingredient) {
        if (ingredient instanceof InkEmiStack inkStack && !inkStack.isEmpty()) {
            return Optional.of(inkStack.getResource());
        }
        return Optional.empty();
    }

    @Override
    public Optional<ResourceAmount> convertToResourceAmount(Object ingredient) {
        if (ingredient instanceof InkEmiStack inkStack && !inkStack.isEmpty()) {
            return Optional.of(new ResourceAmount(inkStack.getResource(), Math.max(1L, inkStack.getAmount())));
        }
        return Optional.empty();
    }

    @Override
    public Optional<Object> convertToIngredient(PlatformResourceKey resourceKey) {
        if (resourceKey instanceof InkResource inkResource) {
            return Optional.of(new InkEmiStack(inkResource.color(), 100L));
        }
        return Optional.empty();
    }
}
