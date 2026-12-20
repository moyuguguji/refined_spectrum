package com.refinedspectrum.compat.emi;

import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridContainerMenu;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedspectrum.autocrafting.FusionShrineRitualHelper;
import com.refinedspectrum.autocrafting.PatternGridSpectrumAccess;
import com.refinedspectrum.autocrafting.SpectrumNbtHelper;
import com.refinedspectrum.autocrafting.SpectrumPatternMode;
import com.refinedspectrum.ink.InkResource;
import com.refinedspectrum.mixin.FusionShrineRecipeAccessor;
import de.dafuqs.spectrum.api.item.Preenchanted;
import de.dafuqs.spectrum.api.recipe.IngredientStack;
import de.dafuqs.spectrum.blocks.pedestal.BuiltinGemstoneColor;
import de.dafuqs.spectrum.compat.emi.GatedSpectrumEmiRecipe;
import de.dafuqs.spectrum.compat.emi.SpectrumEmiRecipeCategories;
import de.dafuqs.spectrum.recipe.StackWithChance;
import de.dafuqs.spectrum.recipe.cinderhearth.CinderhearthRecipe;
import de.dafuqs.spectrum.recipe.color_picker.InkConvertingRecipe;
import de.dafuqs.spectrum.recipe.enchanter.EnchanterRecipe;
import de.dafuqs.spectrum.recipe.enchanter.EnchantmentUpgradeRecipe;
import de.dafuqs.spectrum.recipe.fusion_shrine.FusionShrineRecipe;
import de.dafuqs.spectrum.recipe.pedestal.PedestalRecipe;
import de.dafuqs.spectrum.recipe.potion_workshop.PotionWorkshopBrewingRecipe;
import de.dafuqs.spectrum.recipe.potion_workshop.PotionWorkshopCraftingRecipe;
import de.dafuqs.spectrum.recipe.spirit_instiller.SpiritInstillerRecipe;
import de.dafuqs.spectrum.registries.SpectrumItems;
import dev.emi.emi.api.recipe.EmiPlayerInventory;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Transfers Spectrum recipes from EMI directly into Refined Storage's Pattern Grid as Processing Patterns.
 */
public final class SpectrumPatternGridEmiHandler implements EmiRecipeHandler<PatternGridContainerMenu> {
    private static final Set<EmiRecipeCategory> SUPPORTED_CATEGORIES = Set.of(
        SpectrumEmiRecipeCategories.PEDESTAL_CRAFTING,
        SpectrumEmiRecipeCategories.FUSION_SHRINE,
        SpectrumEmiRecipeCategories.ENCHANTER,
        SpectrumEmiRecipeCategories.ENCHANTMENT_UPGRADE,
        SpectrumEmiRecipeCategories.SPIRIT_INSTILLER,
        SpectrumEmiRecipeCategories.CINDERHEARTH,
        SpectrumEmiRecipeCategories.POTION_WORKSHOP_CRAFTING,
        SpectrumEmiRecipeCategories.POTION_WORKSHOP_BREWING,
        SpectrumEmiRecipeCategories.INK_CONVERTING
    );

    @Override
    public EmiPlayerInventory getInventory(AbstractContainerScreen<PatternGridContainerMenu> screen) {
        return new EmiPlayerInventory(List.of());
    }

    @Override
    public boolean supportsRecipe(EmiRecipe recipe) {
        return recipe instanceof GatedSpectrumEmiRecipe<?> gated
            && gated.isUnlocked()
            && SUPPORTED_CATEGORIES.contains(recipe.getCategory());
    }

    @Override
    public boolean canCraft(EmiRecipe recipe, EmiCraftContext<PatternGridContainerMenu> context) {
        return this.supportsRecipe(recipe);
    }

    @Override
    public boolean craft(EmiRecipe emiRecipe, EmiCraftContext<PatternGridContainerMenu> context) {
        if (!(emiRecipe instanceof GatedSpectrumEmiRecipe<?> gated) || Minecraft.getInstance().level == null) {
            return false;
        }
        RegistryAccess drm = Minecraft.getInstance().level.registryAccess();
        List<List<ResourceAmount>> inputs = new ArrayList<>();
        List<List<ResourceAmount>> outputs = new ArrayList<>();
        Object raw = gated.recipe;
        SpectrumPatternMode targetMode = SpectrumPatternMode.NONE;

        if (raw instanceof PedestalRecipe pedestalRecipe) {
            targetMode = SpectrumPatternMode.PEDESTAL;
            // Place crafting grid ingredients into exact 3x3 slots 0..8 and gemstone powders into slots 9..13
            for (int i = 0; i < 14; i++) {
                inputs.add(new ArrayList<>());
            }
            List<IngredientStack> gridIngs = pedestalRecipe.getIngredientStacks();
            for (int i = 0; i < gridIngs.size(); i++) {
                IngredientStack ing = gridIngs.get(i);
                if (ing.isEmpty()) {
                    continue;
                }
                int slotIdx = pedestalRecipe.isShapeless() ? i : pedestalRecipe.getGridSlotId(i);
                if (slotIdx >= 0 && slotIdx < 9) {
                    setIngredientStackAt(inputs, slotIdx, ing, drm);
                }
            }
            setPowderAt(inputs, 9, SpectrumItems.TOPAZ_POWDER.get(), pedestalRecipe.getGemstonePowderAmount(BuiltinGemstoneColor.CYAN));
            setPowderAt(inputs, 10, SpectrumItems.AMETHYST_POWDER.get(), pedestalRecipe.getGemstonePowderAmount(BuiltinGemstoneColor.MAGENTA));
            setPowderAt(inputs, 11, SpectrumItems.CITRINE_POWDER.get(), pedestalRecipe.getGemstonePowderAmount(BuiltinGemstoneColor.YELLOW));
            setPowderAt(inputs, 12, SpectrumItems.ONYX_POWDER.get(), pedestalRecipe.getGemstonePowderAmount(BuiltinGemstoneColor.BLACK));
            setPowderAt(inputs, 13, SpectrumItems.MOONSTONE_POWDER.get(), pedestalRecipe.getGemstonePowderAmount(BuiltinGemstoneColor.WHITE));
            addSingleItemOutput(outputs, pedestalRecipe.getResultItem(drm));
        } else if (raw instanceof FusionShrineRecipe fusionRecipe) {
            targetMode = SpectrumPatternMode.FUSION_SHRINE;
            // Slots 0..7 = up to 8 item ingredients on top row; slot 8 = fluid input below
            for (int i = 0; i < 9; i++) {
                inputs.add(new ArrayList<>());
            }
            List<IngredientStack> fusionIngs = fusionRecipe.getIngredientStacks();
            for (int i = 0; i < fusionIngs.size() && i < 8; i++) {
                setIngredientStackAt(inputs, i, fusionIngs.get(i), drm);
            }
            if (!fusionRecipe.getFluid().isEmpty()) {
                List<ResourceAmount> fluidChoices = Arrays.stream(fusionRecipe.getFluid().getStacks())
                    .filter(fs -> !fs.isEmpty())
                    .map(fs -> new ResourceAmount(new FluidResource(fs.getFluid(), fs.getComponentsPatch()), 1_000L))
                    .toList();
                if (!fluidChoices.isEmpty()) {
                    inputs.set(8, new ArrayList<>(fluidChoices));
                }
            }
            ItemStack resultStack = fusionRecipe.getResultItem(drm).copy();
            if (!resultStack.isEmpty()) {
                if (((FusionShrineRecipeAccessor) fusionRecipe).refinedSpectrum$isCopyComponents()
                    && !inputs.getFirst().isEmpty()
                    && inputs.getFirst().getFirst().resource() instanceof ItemResource firstRes) {
                    ItemStack firstStack = firstRes.toItemStack(1);
                    if (!firstStack.getComponentsPatch().isEmpty()) {
                        resultStack = SpectrumNbtHelper.copyComponentsLikeSpectrum(resultStack, firstStack);
                    }
                }
                addSingleItemOutput(outputs, resultStack);
            } else {
                addSingleItemOutput(outputs, FusionShrineRitualHelper.createRitualOutputStack(gated.getId(), fusionRecipe));
            }
        } else if (raw instanceof EnchanterRecipe enchanterRecipe) {
            targetMode = SpectrumPatternMode.ENCHANTER;
            for (Ingredient ing : enchanterRecipe.getIngredients()) {
                addVanillaIngredient(inputs, ing, 1, drm);
            }
            addSingleItemOutput(outputs, enchanterRecipe.getResultItem(drm));
        } else if (raw instanceof EnchantmentUpgradeRecipe upgradeRecipe) {
            targetMode = SpectrumPatternMode.ENCHANTER;
            if (upgradeRecipe.getLevelData().isEmpty()) {
                return false;
            }
            EnchantmentUpgradeRecipe.LevelData level1 = upgradeRecipe.getForSourceLevel(1);
            ItemStack bookIn = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(upgradeRecipe.getEnchantment(), 1));
            ItemStack bookOut = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(upgradeRecipe.getEnchantment(), 2));
            inputs.add(new ArrayList<>(List.of(new ResourceAmount(ItemResource.ofItemStack(bookIn), 1L))));
            addVanillaIngredient(inputs, level1.ingredient(), level1.countPerBowl() * 8, drm);
            addSingleItemOutput(outputs, bookOut);
        } else if (raw instanceof SpiritInstillerRecipe instillerRecipe) {
            targetMode = SpectrumPatternMode.SPIRIT_INSTILLER;
            for (IngredientStack ing : instillerRecipe.getIngredientStacks()) {
                addIngredientStack(inputs, ing, drm);
            }
            addSingleItemOutput(outputs, instillerRecipe.getResultItem(drm));
        } else if (raw instanceof CinderhearthRecipe cinderRecipe) {
            targetMode = SpectrumPatternMode.CINDERHEARTH;
            for (IngredientStack ing : cinderRecipe.getIngredientStacks()) {
                addIngredientStack(inputs, ing, drm);
            }
            for (StackWithChance res : cinderRecipe.getResultsWithChance()) {
                if (res.chance() >= 1.0F && !res.stack().isEmpty()) {
                    addSingleItemOutput(outputs, res.stack());
                }
            }
            if (outputs.isEmpty() && !cinderRecipe.getResultsWithChance().isEmpty()) {
                addSingleItemOutput(outputs, cinderRecipe.getResultsWithChance().getFirst().stack());
            }
        } else if (raw instanceof PotionWorkshopCraftingRecipe pwCraft) {
            targetMode = SpectrumPatternMode.POTION_WORKSHOP;
            // Align with PotionWorkshop layout: slot 0 = optional Mermaid's Gem, slot 1 = base bottle/item, slots 2..4 = ingredients
            for (int i = 0; i < 5; i++) {
                inputs.add(new ArrayList<>());
            }
            setIngredientStackAt(inputs, 1, pwCraft.getBaseIngredient(), drm);
            List<IngredientStack> otherIngs = pwCraft.getOtherIngredients();
            for (int i = 0; i < otherIngs.size() && i < 3; i++) {
                setIngredientStackAt(inputs, 2 + i, otherIngs.get(i), drm);
            }
            addSingleItemOutput(outputs, pwCraft.getResultItem(drm));
        } else if (raw instanceof PotionWorkshopBrewingRecipe pwBrew) {
            targetMode = SpectrumPatternMode.POTION_WORKSHOP;
            for (int i = 0; i < 5; i++) {
                inputs.add(new ArrayList<>());
            }
            inputs.set(1, new ArrayList<>(List.of(new ResourceAmount(ItemResource.ofItemStack(new ItemStack(Items.GLASS_BOTTLE)), 1L))));
            List<IngredientStack> otherIngs = pwBrew.getOtherIngredients();
            for (int i = 0; i < otherIngs.size() && i < 3; i++) {
                setIngredientStackAt(inputs, 2 + i, otherIngs.get(i), drm);
            }
            ItemStack out = pwBrew.getResultItem(drm).copy();
            out.setCount(Math.max(1, out.getCount()));
            addSingleItemOutput(outputs, out);
        } else if (raw instanceof InkConvertingRecipe inkRecipe) {
            targetMode = SpectrumPatternMode.COLOR_PICKER;
            for (Ingredient ing : inkRecipe.getIngredients()) {
                addVanillaIngredient(inputs, ing, 1, drm);
            }
            outputs.add(new ArrayList<>(List.of(
                new ResourceAmount(new InkResource(inkRecipe.getInkColor()), inkRecipe.getInkAmount())
            )));
        } else {
            return false;
        }

        if (inputs.isEmpty() || outputs.isEmpty()) {
            return false;
        }
        context.getScreenHandler().transferProcessingRecipe(inputs, outputs);
        if (targetMode.isActive() && context.getScreenHandler() instanceof PatternGridSpectrumAccess access) {
            access.refinedSpectrum$setSpectrumMode(targetMode);
        }
        Minecraft.getInstance().setScreen(context.getScreen());
        return true;
    }

    private static void setIngredientStackAt(List<List<ResourceAmount>> inputs, int slot, IngredientStack ing, RegistryAccess drm) {
        if (ing.isEmpty() || slot < 0 || slot >= inputs.size()) {
            return;
        }
        long count = Math.max(1, ing.getCount());
        List<ResourceAmount> choices = new ArrayList<>();
        ing.getItems().filter(s -> !s.isEmpty()).forEach(s -> appendItemChoices(choices, s, count, drm));
        if (!choices.isEmpty()) {
            inputs.set(slot, choices);
        }
    }

    private static void setPowderAt(List<List<ResourceAmount>> inputs, int slot, Item powder, int count) {
        if (count > 0 && slot >= 0 && slot < inputs.size()) {
            inputs.set(slot, new ArrayList<>(List.of(new ResourceAmount(ItemResource.ofItemStack(new ItemStack(powder)), count))));
        }
    }

    private static void addIngredientStack(List<List<ResourceAmount>> inputs, IngredientStack ing, RegistryAccess drm) {
        if (ing.isEmpty()) {
            return;
        }
        long count = Math.max(1, ing.getCount());
        List<ResourceAmount> choices = new ArrayList<>();
        ing.getItems().filter(s -> !s.isEmpty()).forEach(s -> appendItemChoices(choices, s, count, drm));
        if (!choices.isEmpty()) {
            inputs.add(choices);
        }
    }

    private static void addVanillaIngredient(List<List<ResourceAmount>> inputs, Ingredient ing, int count, RegistryAccess drm) {
        if (ing.isEmpty() || count <= 0) {
            return;
        }
        List<ResourceAmount> choices = new ArrayList<>();
        Arrays.stream(ing.getItems()).filter(s -> !s.isEmpty()).forEach(s -> appendItemChoices(choices, s, count, drm));
        if (!choices.isEmpty()) {
            inputs.add(choices);
        }
    }

    private static void appendItemChoices(List<ResourceAmount> target, ItemStack stack, long count, RegistryAccess drm) {
        if (stack.getItem() instanceof Preenchanted && stack.getTagEnchantments().isEmpty()) {
            ItemStack pre = SpectrumNbtHelper.getDefaultPreEnchantedStack(drm, stack.getItem());
            if (pre != null) {
                target.add(new ResourceAmount(ItemResource.ofItemStack(pre), count));
            }
        }
        target.add(new ResourceAmount(ItemResource.ofItemStack(stack), count));
    }

    private static void addPowder(List<List<ResourceAmount>> inputs, Item powder, int count) {
        if (count > 0) {
            inputs.add(new ArrayList<>(List.of(new ResourceAmount(ItemResource.ofItemStack(new ItemStack(powder)), count))));
        }
    }

    private static void addSingleItemOutput(List<List<ResourceAmount>> outputs, ItemStack stack) {
        if (!stack.isEmpty()) {
            outputs.add(new ArrayList<>(List.of(new ResourceAmount(ItemResource.ofItemStack(stack), stack.getCount()))));
        }
    }
}
