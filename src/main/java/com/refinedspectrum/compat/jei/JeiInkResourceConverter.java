package com.refinedspectrum.compat.jei;

import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.common.api.support.resource.PlatformResourceKey;
import com.refinedmods.refinedstorage.common.api.support.resource.RecipeModIngredientConverter;
import com.refinedspectrum.ink.InkResource;
import java.util.Optional;

public final class JeiInkResourceConverter implements RecipeModIngredientConverter {
    @Override
    public Optional<PlatformResourceKey> convertToResource(Object ingredient) {
        if (ingredient instanceof InkStack stack && stack.amount() > 0L) {
            return Optional.of(new InkResource(stack.color()));
        }
        return Optional.empty();
    }

    @Override
    public Optional<ResourceAmount> convertToResourceAmount(Object ingredient) {
        if (ingredient instanceof InkStack stack && stack.amount() > 0L) {
            return Optional.of(new ResourceAmount(new InkResource(stack.color()), stack.amount()));
        }
        return Optional.empty();
    }

    @Override
    public Optional<Object> convertToIngredient(PlatformResourceKey resourceKey) {
        if (resourceKey instanceof InkResource inkResource) {
            return Optional.of(new InkStack(inkResource.color(), 100L));
        }
        return Optional.empty();
    }
}
