package com.refinedspectrum.autocrafting;

import com.refinedspectrum.content.ModDataComponents;
import de.dafuqs.spectrum.recipe.fusion_shrine.FusionShrineRecipe;
import de.dafuqs.spectrum.registries.SpectrumBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Creates deterministic, locale-independent virtual output tokens for Fusion Shrine recipes
 * that trigger world effects / advancement syncs without producing an output item (such as
 * {@code spectrum:fusion_shrine/advancement/sync_spectrum_once} and weather rituals).
 */
public final class FusionShrineRitualHelper {
    private FusionShrineRitualHelper() {
    }

    public static ItemStack createRitualOutputStack(ResourceLocation recipeId, FusionShrineRecipe recipe) {
        ItemStack stack = new ItemStack(SpectrumBlocks.FUSION_SHRINE_BASALT.get());
        stack.set(ModDataComponents.getFusionRitualRecipe(), recipeId.toString());
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        Component desc = recipe.getDescription()
            .filter(c -> !c.equals(Component.empty()))
            .orElseGet(() -> Component.literal(recipeId.getPath()));
        Component displayName = Component.translatable("misc.refined_spectrum.fusion_ritual.output", desc)
            .withStyle(style -> style.withItalic(false).withColor(ChatFormatting.LIGHT_PURPLE));
        stack.set(DataComponents.CUSTOM_NAME, displayName);
        return stack;
    }

    public static boolean isRitualOutputStack(ItemStack stack) {
        return !stack.isEmpty() && stack.has(ModDataComponents.getFusionRitualRecipe());
    }
}
