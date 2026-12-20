package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.api.autocrafting.Ingredient;
import com.refinedmods.refinedstorage.api.autocrafting.Pattern;
import com.refinedmods.refinedstorage.api.autocrafting.PatternLayout;
import com.refinedmods.refinedstorage.api.autocrafting.PatternType;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.common.autocrafting.PatternItem;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedspectrum.autocrafting.SpectrumNbtHelper;
import com.refinedspectrum.autocrafting.SpectrumPatternMode;
import com.refinedspectrum.content.ModDataComponents;
import de.dafuqs.spectrum.api.item.ExperienceStorageItem;
import de.dafuqs.spectrum.api.item.Preenchanted;
import de.dafuqs.spectrum.registries.SpectrumDataComponentTypes;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PatternItem.class, remap = false)
public abstract class PatternItemMixin {
    @Inject(method = "getDescriptionId", at = @At("HEAD"), cancellable = true)
    private void refinedSpectrum$useSpectrumPatternName(ItemStack stack, CallbackInfoReturnable<String> cir) {
        String saved = stack.get(ModDataComponents.getSpectrumPatternMode());
        SpectrumPatternMode mode = SpectrumPatternMode.byName(saved);
        if (mode.isActive()) {
            cir.setReturnValue("misc.refined_spectrum.pattern." + mode.serializedName());
        }
    }

    /**
     * Sanitizes resolved patterns:
     * 1) Strips Spectrum EMI's fake Knowledge Gem XP display stack (and any ExperienceStorageItem on Enchanter patterns).
     * 2) Expands Spectrum {@link Preenchanted} gear (and fuzzy equipment in Spectrum patterns) so BOTH the plain
     *    NBT-free variant and the default pre-enchanted variant are accepted interchangeably in RS2 autocrafting.
     */
    @Inject(method = "getPattern", at = @At("RETURN"), cancellable = true)
    private void refinedSpectrum$sanitizeAndExpandPattern(
        ItemStack stack,
        Level level,
        CallbackInfoReturnable<Optional<Pattern>> cir
    ) {
        Optional<Pattern> resolved = cir.getReturnValue();
        if (resolved == null || resolved.isEmpty()) {
            return;
        }
        Pattern pattern = resolved.get();
        PatternLayout layout = pattern.layout();
        SpectrumPatternMode mode = SpectrumPatternMode.byName(stack.get(ModDataComponents.getSpectrumPatternMode()));
        boolean isEnchanter = mode == SpectrumPatternMode.ENCHANTER;
        boolean isSpectrumPattern = mode.isActive();

        boolean modified = false;
        List<Ingredient> updated = new ArrayList<>(layout.ingredients().size());
        for (Ingredient ingredient : layout.ingredients()) {
            if (layout.type() == PatternType.EXTERNAL && refinedSpectrum$isKnowledgeGemIngredient(ingredient, isEnchanter)) {
                modified = true;
                continue;
            }
            Ingredient expanded = refinedSpectrum$expandPreEnchantedAndFuzzyInputs(ingredient, level, isSpectrumPattern);
            if (expanded != ingredient) {
                modified = true;
            }
            updated.add(expanded);
        }
        if (modified && !updated.isEmpty()) {
            PatternLayout newLayout = layout.type() == PatternType.EXTERNAL
                ? PatternLayout.external(updated, layout.outputs())
                : PatternLayout.internal(updated, layout.outputs(), layout.byproducts());
            cir.setReturnValue(Optional.of(new Pattern(pattern.id(), newLayout)));
        }
    }

    @Unique
    private static Ingredient refinedSpectrum$expandPreEnchantedAndFuzzyInputs(
        Ingredient ingredient,
        Level level,
        boolean isSpectrumPattern
    ) {
        List<ResourceKey> original = ingredient.inputs();
        if (original.isEmpty()) {
            return ingredient;
        }
        Set<ResourceKey> expanded = new LinkedHashSet<>(original);
        boolean changed = false;
        for (ResourceKey key : original) {
            if (!(key instanceof ItemResource itemRes)) {
                continue;
            }
            if (itemRes.item() instanceof Preenchanted) {
                if (level != null) {
                    ItemStack pre = SpectrumNbtHelper.getDefaultPreEnchantedStack(level.registryAccess(), itemRes.item());
                    if (pre != null && expanded.add(ItemResource.ofItemStack(pre))) {
                        changed = true;
                    }
                }
                if (expanded.add(new ItemResource(itemRes.item()))) {
                    changed = true;
                }
            } else if (isSpectrumPattern
                && SpectrumNbtHelper.isFuzzyEquipmentItem(itemRes.item())
                && !itemRes.components().isEmpty()) {
                if (expanded.add(new ItemResource(itemRes.item()))) {
                    changed = true;
                }
            }
        }
        return changed ? new Ingredient(ingredient.amount(), new ArrayList<>(expanded)) : ingredient;
    }

    @Unique
    private static boolean refinedSpectrum$isKnowledgeGemIngredient(Ingredient ingredient, boolean isEnchanter) {
        List<ResourceKey> inputs = ingredient.inputs();
        if (inputs.isEmpty()) {
            return false;
        }
        for (ResourceKey key : inputs) {
            if (!(key instanceof ItemResource itemRes) || !(itemRes.item() instanceof ExperienceStorageItem)) {
                return false;
            }
            if (!isEnchanter && !itemRes.toItemStack().has(SpectrumDataComponentTypes.HIDE_USAGE_TOOLTIP)) {
                return false;
            }
        }
        return true;
    }
}
