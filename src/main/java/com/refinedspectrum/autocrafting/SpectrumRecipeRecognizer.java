package com.refinedspectrum.autocrafting;

import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceContainer;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedspectrum.ink.InkResource;
import com.refinedspectrum.mixin.FusionShrineRecipeAccessor;
import de.dafuqs.spectrum.api.item.ExperienceStorageItem;
import de.dafuqs.spectrum.api.item.Preenchanted;
import de.dafuqs.spectrum.api.recipe.IngredientStack;
import de.dafuqs.spectrum.blocks.pedestal.BuiltinGemstoneColor;
import de.dafuqs.spectrum.recipe.cinderhearth.CinderhearthRecipe;
import de.dafuqs.spectrum.recipe.color_picker.InkConvertingRecipe;
import de.dafuqs.spectrum.recipe.enchanter.EnchanterRecipe;
import de.dafuqs.spectrum.recipe.enchanter.EnchantmentUpgradeRecipe;
import de.dafuqs.spectrum.recipe.fusion_shrine.FusionShrineRecipe;
import de.dafuqs.spectrum.recipe.pedestal.PedestalRecipe;
import de.dafuqs.spectrum.recipe.potion_workshop.PotionWorkshopBrewingRecipe;
import de.dafuqs.spectrum.recipe.potion_workshop.PotionWorkshopCraftingRecipe;
import de.dafuqs.spectrum.recipe.potion_workshop.PotionWorkshopReactingRecipe;
import de.dafuqs.spectrum.recipe.spirit_instiller.SpiritInstillerRecipe;
import de.dafuqs.spectrum.registries.SpectrumItems;
import de.dafuqs.spectrum.registries.SpectrumRecipeTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Automatically recognizes Spectrum recipes directly from the RS Pattern Grid's input slots
 * for each {@link SpectrumPatternMode} and computes the exact output {@link ResourceAmount} list.
 */
public final class SpectrumRecipeRecognizer {
    private SpectrumRecipeRecognizer() {
    }

    public static Optional<List<ResourceAmount>> recognize(Level level, SpectrumPatternMode mode, ResourceContainer inputContainer) {
        if (!mode.isActive() || inputContainer.isEmpty()) {
            return Optional.empty();
        }
        List<ItemStack> itemInputs = new ArrayList<>();
        FluidStack fluidInput = FluidStack.EMPTY;
        for (int i = 0; i < inputContainer.size(); i++) {
            ResourceAmount ra = inputContainer.get(i);
            if (ra == null) {
                continue;
            }
            if (ra.resource() instanceof ItemResource itemRes) {
                int count = (int) Math.min(Integer.MAX_VALUE, ra.amount());
                ItemStack template = itemRes.toItemStack(1);
                int maxStack = Math.max(1, template.getMaxStackSize());
                while (count > 0) {
                    int take = Math.min(count, maxStack);
                    itemInputs.add(itemRes.toItemStack(take));
                    count -= take;
                }
            } else if (ra.resource() instanceof FluidResource fluidRes && fluidInput.isEmpty()) {
                fluidInput = new FluidStack(fluidRes.fluid(), (int) Math.min(Integer.MAX_VALUE, ra.amount()));
            }
        }

        return switch (mode) {
            case NONE -> Optional.empty();
            case PEDESTAL -> recognizePedestal(level, inputContainer, itemInputs);
            case FUSION_SHRINE -> recognizeFusionShrine(level, itemInputs, fluidInput);
            case ENCHANTER -> recognizeEnchanter(level, itemInputs);
            case SPIRIT_INSTILLER -> recognizeSpiritInstiller(level, itemInputs);
            case CINDERHEARTH -> recognizeCinderhearth(level, itemInputs);
            case POTION_WORKSHOP -> recognizePotionWorkshop(level, itemInputs);
            case COLOR_PICKER -> recognizeColorPicker(level, itemInputs);
        };
    }

    private static Optional<List<ResourceAmount>> recognizePedestal(Level level, ResourceContainer inputContainer, List<ItemStack> allItems) {
        if (allItems.isEmpty()) {
            return Optional.empty();
        }
        // 1. Check Spectrum PedestalRecipe (matching powders + grid ingredients)
        for (RecipeHolder<PedestalRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.PEDESTAL)) {
            PedestalRecipe recipe = holder.value();
            if (matchesPedestalRecipe(recipe, allItems)) {
                ItemStack out = recipe.getResultItem(level.registryAccess()).copy();
                if (!out.isEmpty()) {
                    return Optional.of(List.of(new ResourceAmount(ItemResource.ofItemStack(out), out.getCount())));
                }
            }
        }
        // 2. Fallback: vanilla CraftingRecipe in first 9 slots (3x3)
        List<ItemStack> grid = new ArrayList<>(9);
        boolean hasExtraSlots = false;
        for (int i = 0; i < 9; i++) {
            ResourceAmount ra = inputContainer.get(i);
            if (ra != null && ra.resource() instanceof ItemResource itemRes) {
                grid.add(itemRes.toItemStack(1));
            } else {
                grid.add(ItemStack.EMPTY);
            }
        }
        for (int i = 9; i < inputContainer.size(); i++) {
            if (inputContainer.get(i) != null) {
                hasExtraSlots = true;
                break;
            }
        }
        if (!hasExtraSlots) {
            CraftingInput craftInput = CraftingInput.of(3, 3, grid);
            Optional<RecipeHolder<CraftingRecipe>> vanilla = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, craftInput, level);
            if (vanilla.isEmpty()) {
                // Retry ignoring irrelevant NBT/enchantments on equipment items
                List<ItemStack> plainGrid = new ArrayList<>(9);
                boolean strippedAny = false;
                for (ItemStack s : grid) {
                    if (!s.isEmpty() && !s.getComponentsPatch().isEmpty() && SpectrumNbtHelper.isFuzzyEquipmentItem(s.getItem())) {
                        plainGrid.add(new ItemStack(s.getItem(), 1));
                        strippedAny = true;
                    } else {
                        plainGrid.add(s);
                    }
                }
                if (strippedAny) {
                    craftInput = CraftingInput.of(3, 3, plainGrid);
                    vanilla = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, craftInput, level);
                }
            }
            if (vanilla.isPresent()) {
                ItemStack out = vanilla.get().value().assemble(craftInput, level.registryAccess());
                if (!out.isEmpty()) {
                    return Optional.of(List.of(new ResourceAmount(ItemResource.ofItemStack(out), out.getCount())));
                }
            }
        }
        return Optional.empty();
    }

    private static boolean matchesPedestalRecipe(PedestalRecipe recipe, List<ItemStack> rawInputs) {
        List<ItemStack> pool = copyPool(rawInputs);
        if (!consumePowder(pool, SpectrumItems.TOPAZ_POWDER.get(), recipe.getGemstonePowderAmount(BuiltinGemstoneColor.CYAN))
            || !consumePowder(pool, SpectrumItems.AMETHYST_POWDER.get(), recipe.getGemstonePowderAmount(BuiltinGemstoneColor.MAGENTA))
            || !consumePowder(pool, SpectrumItems.CITRINE_POWDER.get(), recipe.getGemstonePowderAmount(BuiltinGemstoneColor.YELLOW))
            || !consumePowder(pool, SpectrumItems.ONYX_POWDER.get(), recipe.getGemstonePowderAmount(BuiltinGemstoneColor.BLACK))
            || !consumePowder(pool, SpectrumItems.MOONSTONE_POWDER.get(), recipe.getGemstonePowderAmount(BuiltinGemstoneColor.WHITE))) {
            return false;
        }
        for (IngredientStack req : recipe.getIngredientStacks()) {
            if (req.isEmpty()) {
                continue;
            }
            if (!takeMatchingFromPool(pool, req)) {
                return false;
            }
        }
        return isPoolEmpty(pool);
    }

    public static Optional<List<ResourceAmount>> recognizeFusionShrine(Level level, ResourceContainer inputContainer) {
        return recognize(level, SpectrumPatternMode.FUSION_SHRINE, inputContainer);
    }

    private static Optional<List<ResourceAmount>> recognizeFusionShrine(Level level, List<ItemStack> items, FluidStack fluid) {
        if (items.isEmpty()) {
            return Optional.empty();
        }
        for (RecipeHolder<FusionShrineRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.FUSION_SHRINE)) {
            FusionShrineRecipe recipe = holder.value();
            if (!recipe.getFluid().isEmpty()) {
                if (fluid.isEmpty() || !recipe.getFluid().test(fluid)) {
                    continue;
                }
            } else if (!fluid.isEmpty()) {
                continue;
            }
            List<ItemStack> pool = copyPool(items);
            boolean ok = true;
            ItemStack firstMatchedInput = ItemStack.EMPTY;
            for (IngredientStack req : recipe.getIngredientStacks()) {
                if (!req.isEmpty()) {
                    ItemStack taken = takeMatchingStackFromPool(pool, req.getIngredient(), req.getCount());
                    if (taken.isEmpty()) {
                        ok = false;
                        break;
                    }
                    if (firstMatchedInput.isEmpty()) {
                        firstMatchedInput = taken;
                    }
                }
            }
            if (ok && isPoolEmpty(pool)) {
                ItemStack out = recipe.getResultItem(level.registryAccess()).copy();
                if (!out.isEmpty()) {
                    if (((FusionShrineRecipeAccessor) recipe).refinedSpectrum$isCopyComponents() && !firstMatchedInput.isEmpty()) {
                        ItemStack sourceForCopy = firstMatchedInput;
                        if (sourceForCopy.getItem() instanceof Preenchanted && sourceForCopy.getTagEnchantments().isEmpty()) {
                            ItemStack pre = SpectrumNbtHelper.getDefaultPreEnchantedStack(level.registryAccess(), sourceForCopy.getItem());
                            if (pre != null) {
                                sourceForCopy = pre;
                            }
                        }
                        if (!sourceForCopy.getComponentsPatch().isEmpty()) {
                            out = SpectrumNbtHelper.copyComponentsLikeSpectrum(out, sourceForCopy);
                        }
                    }
                    return Optional.of(List.of(new ResourceAmount(ItemResource.ofItemStack(out), out.getCount())));
                }
                // Output-less Fusion Shrine rituals (e.g. advancement sync, weather control) get a deterministic ritual output token
                ItemStack ritualToken = FusionShrineRitualHelper.createRitualOutputStack(holder.id(), recipe);
                return Optional.of(List.of(new ResourceAmount(ItemResource.ofItemStack(ritualToken), 1L)));
            }
        }
        return Optional.empty();
    }

    private static Optional<List<ResourceAmount>> recognizeEnchanter(Level level, List<ItemStack> items) {
        if (items.isEmpty()) {
            return Optional.empty();
        }
        List<ItemStack> stripped = copyPool(items);
        // Optional Knowledge Gem is ignored for recipe matching
        for (ItemStack s : stripped) {
            if (!s.isEmpty() && s.getItem() instanceof ExperienceStorageItem) {
                s.shrink(1);
                break;
            }
        }
        for (RecipeHolder<EnchanterRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.ENCHANTER)) {
            EnchanterRecipe recipe = holder.value();
            List<Ingredient> ings = recipe.getIngredients();
            if (ings.size() < 9) {
                continue;
            }
            List<ItemStack> pool = copyPool(stripped);
            boolean ok = true;
            ItemStack centerInput = ItemStack.EMPTY;
            for (int i = 0; i < 9; i++) {
                ItemStack taken = takeMatchingStackFromPool(pool, ings.get(i), 1);
                if (taken.isEmpty() && !ings.get(i).isEmpty()) {
                    ok = false;
                    break;
                }
                if (i == 0) {
                    centerInput = taken;
                }
            }
            if (ok && isPoolEmpty(pool)) {
                ItemStack out = recipe.getResultItem(level.registryAccess()).copy();
                if (!out.isEmpty()) {
                    if (recipe.copyComponents() && !centerInput.isEmpty() && !centerInput.getComponentsPatch().isEmpty()) {
                        out = SpectrumNbtHelper.copyComponentsLikeSpectrum(out, centerInput);
                    }
                    return Optional.of(List.of(new ResourceAmount(ItemResource.ofItemStack(out), out.getCount())));
                }
            }
        }
        for (RecipeHolder<EnchantmentUpgradeRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.ENCHANTMENT_UPGRADE)) {
            EnchantmentUpgradeRecipe recipe = holder.value();
            List<ItemStack> pool = copyPool(stripped);
            ItemStack book = ItemStack.EMPTY;
            int sourceLevel = 0;
            for (ItemStack cand : pool) {
                if (cand.isEmpty()) {
                    continue;
                }
                ItemEnchantments stored = cand.get(DataComponents.STORED_ENCHANTMENTS);
                if (stored != null) {
                    int lvl = stored.getLevel(recipe.getEnchantment());
                    if (lvl > 0 && lvl < recipe.getLevelCap()) {
                        book = cand.split(1);
                        sourceLevel = lvl;
                        break;
                    }
                }
            }
            if (book.isEmpty() || sourceLevel <= 0) {
                continue;
            }
            EnchantmentUpgradeRecipe.LevelData data = recipe.getForSourceLevel(sourceLevel);
            boolean ok = takeMatchingFromPool(pool, data.ingredient(), data.countPerBowl() * 8);
            if (ok && isPoolEmpty(pool)) {
                ItemStack out = book.copy();
                ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(out.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY));
                mutable.set(recipe.getEnchantment(), sourceLevel + 1);
                out.set(DataComponents.STORED_ENCHANTMENTS, mutable.toImmutable());
                return Optional.of(List.of(new ResourceAmount(ItemResource.ofItemStack(out), 1L)));
            }
        }
        return Optional.empty();
    }

    private static Optional<List<ResourceAmount>> recognizeSpiritInstiller(Level level, List<ItemStack> items) {
        if (items.isEmpty()) {
            return Optional.empty();
        }
        for (RecipeHolder<SpiritInstillerRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.SPIRIT_INSTILLING)) {
            SpiritInstillerRecipe recipe = holder.value();
            List<IngredientStack> reqs = recipe.getIngredientStacks();
            if (reqs.size() < 3) {
                continue;
            }
            List<ItemStack> pool = copyPool(items);
            ItemStack centerInput = takeMatchingStackFromPool(pool, reqs.get(0).getIngredient(), reqs.get(0).getCount());
            if ((!centerInput.isEmpty() || reqs.get(0).isEmpty())
                && takeMatchingFromPool(pool, reqs.get(1))
                && takeMatchingFromPool(pool, reqs.get(2))
                && isPoolEmpty(pool)) {
                ItemStack out = recipe.getResultItem(level.registryAccess()).copy();
                if (!out.isEmpty()) {
                    if (recipe.copyComponents() && !centerInput.isEmpty() && !centerInput.getComponentsPatch().isEmpty()) {
                        out = SpectrumNbtHelper.copyComponentsLikeSpectrum(out, centerInput);
                    }
                    return Optional.of(List.of(new ResourceAmount(ItemResource.ofItemStack(out), out.getCount())));
                }
            }
        }
        return Optional.empty();
    }

    private static Optional<List<ResourceAmount>> recognizeCinderhearth(Level level, List<ItemStack> items) {
        if (items.size() != 1) {
            return Optional.empty();
        }
        ItemStack input = items.getFirst();
        Optional<RecipeHolder<CinderhearthRecipe>> holder = level.getRecipeManager()
            .getRecipeFor(SpectrumRecipeTypes.CINDERHEARTH, new SingleRecipeInput(input), level);
        if (holder.isEmpty() && !input.getComponentsPatch().isEmpty() && SpectrumNbtHelper.isFuzzyEquipmentItem(input.getItem())) {
            holder = level.getRecipeManager()
                .getRecipeFor(SpectrumRecipeTypes.CINDERHEARTH, new SingleRecipeInput(new ItemStack(input.getItem(), input.getCount())), level);
        }
        if (holder.isPresent()) {
            ItemStack out = holder.get().value().getResultItem(level.registryAccess()).copy();
            if (!out.isEmpty()) {
                return Optional.of(List.of(new ResourceAmount(ItemResource.ofItemStack(out), out.getCount())));
            }
        }
        return Optional.empty();
    }

    private static Optional<List<ResourceAmount>> recognizePotionWorkshop(Level level, List<ItemStack> items) {
        if (items.isEmpty()) {
            return Optional.empty();
        }
        List<ItemStack> poolBase = copyPool(items);
        // Strip optional Mermaid's Gem catalyst
        for (ItemStack s : poolBase) {
            if (!s.isEmpty() && s.is(SpectrumItems.MERMAIDS_GEM.get())) {
                s.shrink(1);
                break;
            }
        }
        for (RecipeHolder<PotionWorkshopCraftingRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.POTION_WORKSHOP_CRAFTING)) {
            PotionWorkshopCraftingRecipe recipe = holder.value();
            List<ItemStack> pool = copyPool(poolBase);
            if (!takeMatchingFromPool(pool, recipe.getBaseIngredient())) {
                continue;
            }
            boolean ok = true;
            for (IngredientStack req : recipe.getOtherIngredients()) {
                if (!takeMatchingFromPool(pool, req)) {
                    ok = false;
                    break;
                }
            }
            if (ok && isPoolEmpty(pool)) {
                ItemStack out = recipe.getResultItem(level.registryAccess()).copy();
                if (!out.isEmpty()) {
                    return Optional.of(List.of(new ResourceAmount(ItemResource.ofItemStack(out), out.getCount())));
                }
            }
        }
        for (RecipeHolder<PotionWorkshopBrewingRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.POTION_WORKSHOP_BREWING)) {
            PotionWorkshopBrewingRecipe recipe = holder.value();
            List<ItemStack> pool = copyPool(poolBase);
            boolean tookBase = false;
            for (ItemStack cand : pool) {
                if (!cand.isEmpty() && recipe.isValidBaseIngredient(cand)) {
                    cand.shrink(1);
                    tookBase = true;
                    break;
                }
            }
            if (!tookBase) {
                continue;
            }
            boolean ok = true;
            for (IngredientStack req : recipe.getOtherIngredients()) {
                if (!takeMatchingFromPool(pool, req)) {
                    ok = false;
                    break;
                }
            }
            // Allow optional reacting reagents (redstone/glowstone/etc.) without failing recognition
            if (ok) {
                boolean onlyReagentsLeft = true;
                for (ItemStack rem : pool) {
                    if (!rem.isEmpty() && !isPotionReagent(level, rem)) {
                        onlyReagentsLeft = false;
                        break;
                    }
                }
                if (onlyReagentsLeft) {
                    ItemStack out = recipe.getResultItem(level.registryAccess()).copy();
                    if (!out.isEmpty()) {
                        return Optional.of(List.of(new ResourceAmount(ItemResource.ofItemStack(out), out.getCount())));
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static boolean isPotionReagent(Level level, ItemStack stack) {
        if (stack.is(Items.REDSTONE) || stack.is(Items.GLOWSTONE_DUST) || stack.is(Items.GUNPOWDER) || stack.is(Items.DRAGON_BREATH)) {
            return true;
        }
        for (RecipeHolder<PotionWorkshopReactingRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.POTION_WORKSHOP_REACTING)) {
            if (holder.value().getIngredients().stream().anyMatch(ing -> ing.test(stack))) {
                return true;
            }
        }
        return false;
    }

    private static Optional<List<ResourceAmount>> recognizeColorPicker(Level level, List<ItemStack> items) {
        if (items.size() != 1) {
            return Optional.empty();
        }
        ItemStack input = items.getFirst();
        Optional<RecipeHolder<InkConvertingRecipe>> holder = level.getRecipeManager()
            .getRecipeFor(SpectrumRecipeTypes.INK_CONVERTING, new SingleRecipeInput(input), level);
        if (holder.isPresent()) {
            InkConvertingRecipe recipe = holder.get().value();
            long totalInk = recipe.getInkAmount() * input.getCount();
            if (totalInk > 0L) {
                return Optional.of(List.of(new ResourceAmount(new InkResource(recipe.getInkColor()), totalInk)));
            }
        }
        return Optional.empty();
    }

    private static List<ItemStack> copyPool(List<ItemStack> items) {
        List<ItemStack> copy = new ArrayList<>(items.size());
        for (ItemStack s : items) {
            if (!s.isEmpty()) {
                copy.add(s.copy());
            }
        }
        return copy;
    }

    private static boolean isPoolEmpty(List<ItemStack> pool) {
        for (ItemStack s : pool) {
            if (!s.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static boolean consumePowder(List<ItemStack> pool, Item powderItem, int required) {
        if (required <= 0) {
            return true;
        }
        int remaining = required;
        for (ItemStack s : pool) {
            if (!s.isEmpty() && s.is(powderItem)) {
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                remaining -= take;
                if (remaining == 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean takeMatchingFromPool(List<ItemStack> pool, IngredientStack req) {
        return takeMatchingFromPool(pool, req.getIngredient(), req.getCount());
    }

    private static boolean takeMatchingFromPool(List<ItemStack> pool, Ingredient ing, int count) {
        if (ing.isEmpty() || count <= 0) {
            return true;
        }
        return !takeMatchingStackFromPool(pool, ing, count).isEmpty();
    }

    private static ItemStack takeMatchingStackFromPool(List<ItemStack> pool, Ingredient ing, int count) {
        if (ing.isEmpty() || count <= 0) {
            return ItemStack.EMPTY;
        }
        int remaining = count;
        ItemStack sample = ItemStack.EMPTY;
        for (ItemStack s : pool) {
            if (!s.isEmpty() && SpectrumNbtHelper.matchesIngredientFuzzy(ing, s)) {
                if (sample.isEmpty()) {
                    sample = s.copyWithCount(1);
                }
                int take = Math.min(remaining, s.getCount());
                s.shrink(take);
                remaining -= take;
                if (remaining == 0) {
                    sample.setCount(count);
                    return sample;
                }
            }
        }
        return ItemStack.EMPTY;
    }
}
