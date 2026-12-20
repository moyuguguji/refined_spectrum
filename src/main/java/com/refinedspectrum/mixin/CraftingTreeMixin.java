package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.api.autocrafting.Ingredient;
import com.refinedmods.refinedstorage.api.autocrafting.Pattern;
import com.refinedmods.refinedstorage.api.autocrafting.PatternRepository;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.resource.list.MutableResourceList;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedspectrum.autocrafting.SpectrumNbtHelper;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Enables NBT-insensitive fuzzy matching during RS2 autocrafting calculation for Spectrum
 * pre-enchanted items and enchantable/damageable equipment (tools, weapons, armor):
 * if a pattern requires e.g. {@code spectrum:malachite_bident} or {@code minecraft:golden_sword},
 * any variant of that same Item present in RS storage, internal storage, or craftable pattern outputs
 * (with built-in enchantments, extra enchantments, or durability) can automatically satisfy it.
 */
@Mixin(targets = "com.refinedmods.refinedstorage.api.autocrafting.calculation.CraftingTree", remap = false)
public abstract class CraftingTreeMixin {
    @Unique
    @Nullable
    private static Field refinedSpectrum$craftingStateField;
    @Unique
    @Nullable
    private static Field refinedSpectrum$storageField;
    @Unique
    @Nullable
    private static Field refinedSpectrum$internalStorageField;

    @Shadow
    @Final
    private Pattern pattern;

    @Shadow
    @Final
    private PatternRepository patternRepository;

    @ModifyVariable(method = "calculate", at = @At("STORE"), ordinal = 0)
    private Ingredient refinedSpectrum$expandFuzzyEquipmentIngredient(Ingredient ingredient) {
        if (ingredient == null || ingredient.inputs().isEmpty()) {
            return ingredient;
        }
        Set<Item> fuzzyItems = null;
        for (ResourceKey key : ingredient.inputs()) {
            if (key instanceof ItemResource itemRes && SpectrumNbtHelper.isEnchantableOrDamageableGear(itemRes.item())) {
                if (fuzzyItems == null) {
                    fuzzyItems = new LinkedHashSet<>();
                }
                fuzzyItems.add(itemRes.item());
            }
        }
        if (fuzzyItems == null) {
            return ingredient;
        }

        Set<ResourceKey> expanded = new LinkedHashSet<>(ingredient.inputs());
        boolean changed = false;

        // 1. Check matching same-Item variants in RS storage & internal storage
        Object state = refinedSpectrum$getField(this, refinedSpectrum$getCraftingStateField());
        if (state != null) {
            changed |= refinedSpectrum$collectMatchingFromList(refinedSpectrum$getList(state, true), fuzzyItems, expanded);
            changed |= refinedSpectrum$collectMatchingFromList(refinedSpectrum$getList(state, false), fuzzyItems, expanded);
        }
        // 2. Check matching same-Item variants craftable by registered RS patterns (e.g. Preenchanted outputs!)
        for (ResourceKey outputKey : this.patternRepository.getOutputs()) {
            if (outputKey instanceof ItemResource itemRes && fuzzyItems.contains(itemRes.item())) {
                if (expanded.add(itemRes)) {
                    changed = true;
                }
            }
        }
        return changed ? new Ingredient(ingredient.amount(), new ArrayList<>(expanded)) : ingredient;
    }

    @Unique
    private static boolean refinedSpectrum$collectMatchingFromList(
        @Nullable MutableResourceList list,
        Set<Item> fuzzyItems,
        Set<ResourceKey> target
    ) {
        if (list == null) {
            return false;
        }
        boolean changed = false;
        for (ResourceKey key : list.getAll()) {
            if (key instanceof ItemResource itemRes && fuzzyItems.contains(itemRes.item())) {
                if (target.add(itemRes)) {
                    changed = true;
                }
            }
        }
        return changed;
    }

    @Unique
    @Nullable
    private Field refinedSpectrum$getCraftingStateField() {
        if (refinedSpectrum$craftingStateField == null) {
            try {
                Field f = this.getClass().getDeclaredField("craftingState");
                f.setAccessible(true);
                refinedSpectrum$craftingStateField = f;
            } catch (ReflectiveOperationException ignored) {
                return null;
            }
        }
        return refinedSpectrum$craftingStateField;
    }

    @Unique
    @Nullable
    private static MutableResourceList refinedSpectrum$getList(Object state, boolean mainStorage) {
        try {
            Field f = mainStorage ? refinedSpectrum$storageField : refinedSpectrum$internalStorageField;
            if (f == null) {
                f = state.getClass().getDeclaredField(mainStorage ? "storage" : "internalStorage");
                f.setAccessible(true);
                if (mainStorage) {
                    refinedSpectrum$storageField = f;
                } else {
                    refinedSpectrum$internalStorageField = f;
                }
            }
            Object val = f.get(state);
            return val instanceof MutableResourceList list ? list : null;
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    @Unique
    @Nullable
    private static Object refinedSpectrum$getField(Object target, @Nullable Field field) {
        if (field == null) {
            return null;
        }
        try {
            return field.get(target);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }
}
