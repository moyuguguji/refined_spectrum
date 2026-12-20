package com.refinedspectrum.autocrafting;

import de.dafuqs.spectrum.api.item.ExperienceStorageItem;
import de.dafuqs.spectrum.api.item.Preenchanted;
import de.dafuqs.spectrum.helpers.SpectrumEnchantmentHelper;
import de.dafuqs.spectrum.registries.SpectrumDataComponentTypes;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.TippedArrowItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Shared helpers for fuzzy (NBT/enchantment-insensitive) matching of Spectrum pre-enchanted gear
 * and equipment across Pattern Grid recognition, EMI transfers, RS2 pattern resolution, and
 * Spectrum {@code copy_components} recipes.
 */
public final class SpectrumNbtHelper {
    private SpectrumNbtHelper() {
    }

    /**
     * Returns true for items whose NBT/enchantments/damage should be matched fuzzily in Spectrum
     * patterns (excluding enchanted books, potions, tipped arrows, infused beverages, and experience
     * storage items where components distinguish different recipes).
     */
    public static boolean isFuzzyEquipmentItem(@Nullable Item item) {
        if (item == null) {
            return false;
        }
        if (item instanceof Preenchanted) {
            return true;
        }
        if (item instanceof EnchantedBookItem
            || item instanceof PotionItem
            || item instanceof TippedArrowItem
            || item instanceof ExperienceStorageItem) {
            return false;
        }
        ItemStack def = item.getDefaultInstance();
        if (def.has(SpectrumDataComponentTypes.INFUSED_BEVERAGE)) {
            return false;
        }
        return true;
    }

    /**
     * Returns true specifically for equipment/gear items (Preenchanted or damageable tools/weapons/armor)
     * that frequently carry enchantments or durability components in RS storage.
     */
    public static boolean isEnchantableOrDamageableGear(@Nullable Item item) {
        if (item == null || item instanceof EnchantedBookItem || item instanceof PotionItem
            || item instanceof TippedArrowItem || item instanceof ExperienceStorageItem) {
            return false;
        }
        if (item instanceof Preenchanted) {
            return true;
        }
        ItemStack def = item.getDefaultInstance();
        return def.isDamageableItem() || def.getMaxStackSize() == 1;
    }

    public static boolean matchesIngredientFuzzy(Ingredient ingredient, ItemStack stack) {
        if (ingredient.isEmpty() || stack.isEmpty()) {
            return false;
        }
        if (ingredient.test(stack)) {
            return true;
        }
        if (!isFuzzyEquipmentItem(stack.getItem())) {
            return false;
        }
        return Arrays.stream(ingredient.getItems()).anyMatch(candidate -> candidate.is(stack.getItem()));
    }

    @SuppressWarnings("unchecked")
    @Nullable
    public static ItemStack getDefaultPreEnchantedStack(HolderLookup.Provider registries, Item item) {
        if (item instanceof Preenchanted) {
            return getDefaultPreEnchantedStackUnchecked(registries, item);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Item & Preenchanted> ItemStack getDefaultPreEnchantedStackUnchecked(
        HolderLookup.Provider registries,
        Item item
    ) {
        return Preenchanted.getDefaultEnchantedStack(registries, (T) item);
    }

    /**
     * Mirrors {@code GatedSpectrumRecipe.copyComponents(output, baseInput)}: copies components and
     * merges enchantments from {@code baseInput} onto {@code recipeOutput} while preserving
     * {@code recipeOutput}'s own built-in enchantments.
     */
    public static ItemStack copyComponentsLikeSpectrum(ItemStack recipeOutput, ItemStack baseInput) {
        if (recipeOutput.isEmpty() || baseInput.isEmpty()) {
            return recipeOutput.copy();
        }
        ItemEnchantments recipeOutputEnchantments = recipeOutput.getTagEnchantments();
        ItemEnchantments inputEnchantments = baseInput.getTagEnchantments();
        ItemStack merged = baseInput.transmuteCopy(recipeOutput.getItem(), recipeOutput.getCount());
        // Preserve any non-enchantment components specified directly on recipeOutput
        merged.applyComponents(recipeOutput.getComponentsPatch());
        if (!recipeOutputEnchantments.isEmpty()) {
            EnchantmentHelper.setEnchantments(merged, recipeOutputEnchantments);
        }
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : inputEnchantments.entrySet()) {
            merged = SpectrumEnchantmentHelper.addOrUpgradeEnchantment(
                merged,
                entry.getKey(),
                entry.getIntValue(),
                false,
                false
            ).getB();
        }
        // Clear damage if input was damaged? Keep exact Spectrum behavior (transmuteCopy copies components)
        if (!merged.has(DataComponents.ENCHANTMENTS) && !recipeOutputEnchantments.isEmpty()) {
            EnchantmentHelper.setEnchantments(merged, recipeOutputEnchantments);
        }
        return merged;
    }
}
