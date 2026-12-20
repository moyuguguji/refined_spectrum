package com.refinedspectrum.autocrafting;

import com.refinedmods.refinedstorage.api.autocrafting.Pattern;
import com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSink;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedspectrum.ink.InkResource;
import com.refinedspectrum.ink.InkStorageUtil;
import com.refinedspectrum.pastel.PastelNetworkBridge;
import com.refinedspectrum.mixin.CinderhearthBlockEntityAccessor;
import com.refinedspectrum.mixin.EnchanterBlockEntityAccessor;
import com.refinedspectrum.mixin.FusionShrineBlockEntityAccessor;
import com.refinedspectrum.mixin.PedestalBlockEntityAccessor;
import com.refinedspectrum.mixin.PotionWorkshopBlockEntityAccessor;
import com.refinedspectrum.mixin.SpiritInstillerBlockEntityAccessor;
import de.dafuqs.spectrum.api.block.PlayerOwned;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import de.dafuqs.spectrum.api.item.ExperienceStorageItem;
import de.dafuqs.spectrum.api.item.GemstoneColor;
import de.dafuqs.spectrum.api.recipe.GatedRecipe;
import de.dafuqs.spectrum.api.recipe.IngredientStack;
import de.dafuqs.spectrum.blocks.enchanter.EnchanterBlockEntity;
import de.dafuqs.spectrum.blocks.fusion_shrine.FusionShrineBlock;
import de.dafuqs.spectrum.blocks.fusion_shrine.FusionShrineBlockEntity;
import de.dafuqs.spectrum.blocks.ink.gen.ColorPickerBlockEntity;
import de.dafuqs.spectrum.blocks.ink.sink.CinderhearthBlockEntity;
import de.dafuqs.spectrum.blocks.item_bowl.ItemBowlBlockEntity;
import de.dafuqs.spectrum.blocks.pedestal.BuiltinGemstoneColor;
import de.dafuqs.spectrum.blocks.pedestal.PedestalBlockEntity;
import de.dafuqs.spectrum.blocks.potion_workshop.PotionWorkshopBlockEntity;
import de.dafuqs.spectrum.blocks.spirit_instiller.SpiritInstillerBlock;
import de.dafuqs.spectrum.blocks.spirit_instiller.SpiritInstillerBlockEntity;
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
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class SpectrumCraftingHelper {
    private static final Actor HARVEST_ACTOR = () -> "SpectrumMachineHarvest";
    /**
     * Brief grace window (in ticks) after dispatching inputs to a machine so RS2 never reclaims a
     * batch it just dispatched before the machine's next serverTick increments its crafting timer.
     */
    private static final long DISPATCH_GRACE_TICKS = 5L;
    private static final Map<GlobalPos, Long> LAST_DISPATCH_TICK = new ConcurrentHashMap<>();

    private SpectrumCraftingHelper() {
    }

    private static boolean isFreshlyDispatched(ServerLevel level, BlockPos pos) {
        Long last = LAST_DISPATCH_TICK.get(GlobalPos.of(level.dimension(), pos));
        return last != null && (level.getGameTime() - last) < DISPATCH_GRACE_TICKS;
    }

    private static void markDispatched(ServerLevel level, BlockPos pos) {
        LAST_DISPATCH_TICK.put(GlobalPos.of(level.dimension(), pos.immutable()), level.getGameTime());
    }

    public static boolean isSupportedMachine(@Nullable BlockEntity be) {
        return be instanceof PedestalBlockEntity
            || be instanceof FusionShrineBlockEntity
            || be instanceof EnchanterBlockEntity
            || be instanceof SpiritInstillerBlockEntity
            || be instanceof CinderhearthBlockEntity
            || be instanceof PotionWorkshopBlockEntity
            || be instanceof ColorPickerBlockEntity;
    }

    public static boolean isMachineEmpty(ServerLevel level, BlockEntity be) {
        if (be instanceof PedestalBlockEntity pedestal) {
            for (int i = 0; i <= 13; i++) {
                if (!pedestal.getItem(i).isEmpty()) {
                    return false;
                }
            }
            return pedestal.getItem(PedestalBlockEntity.OUTPUT_SLOT_ID).isEmpty();
        }
        if (be instanceof FusionShrineBlockEntity shrine) {
            return shrine.isEmpty();
        }
        if (be instanceof EnchanterBlockEntity enchanter) {
            if (!enchanter.getItem(0).isEmpty()) {
                return false;
            }
            for (Vec3i offset : EnchanterBlockEntity.ITEM_BOWL_OFFSETS) {
                if (level.getBlockEntity(enchanter.getBlockPos().offset(offset)) instanceof ItemBowlBlockEntity bowl
                    && !bowl.getItem(0).isEmpty()) {
                    return false;
                }
            }
            return true;
        }
        if (be instanceof SpiritInstillerBlockEntity instiller) {
            if (!instiller.getItem(0).isEmpty()) {
                return false;
            }
            BlockPos leftPos = SpiritInstillerBlockEntity.getItemBowlPos(instiller, false);
            BlockPos rightPos = SpiritInstillerBlockEntity.getItemBowlPos(instiller, true);
            if (level.getBlockEntity(leftPos) instanceof ItemBowlBlockEntity left && !left.getItem(0).isEmpty()) {
                return false;
            }
            if (level.getBlockEntity(rightPos) instanceof ItemBowlBlockEntity right && !right.getItem(0).isEmpty()) {
                return false;
            }
            return true;
        }
        if (be instanceof CinderhearthBlockEntity cinderhearth) {
            return cinderhearth.getItem(CinderhearthBlockEntity.INPUT_SLOT_ID).isEmpty();
        }
        if (be instanceof PotionWorkshopBlockEntity workshop) {
            for (int i = 1; i <= 8; i++) {
                if (!workshop.getItem(i).isEmpty()) {
                    return false;
                }
            }
            return true;
        }
        if (be instanceof ColorPickerBlockEntity picker) {
            return picker.getItem(ColorPickerBlockEntity.INPUT_SLOT_ID).isEmpty();
        }
        return true;
    }

    public static ExternalPatternSink.Result acceptIntoMachine(
        ServerLevel level,
        BlockEntity be,
        Collection<ResourceAmount> resources,
        Collection<Pattern> candidatePatterns,
        Action action
    ) {
        List<ResourceAmount> expectedOutputs = resolveExpectedOutputs(resources, candidatePatterns);
        if (be instanceof PedestalBlockEntity pedestal) {
            return acceptPedestal(level, pedestal, resources, expectedOutputs, action);
        }
        if (be instanceof FusionShrineBlockEntity shrine) {
            return acceptFusionShrine(level, shrine, resources, action);
        }
        if (be instanceof EnchanterBlockEntity enchanter) {
            return acceptEnchanter(level, enchanter, resources, expectedOutputs, action);
        }
        if (be instanceof SpiritInstillerBlockEntity instiller) {
            return acceptSpiritInstiller(level, instiller, resources, expectedOutputs, action);
        }
        if (be instanceof CinderhearthBlockEntity cinderhearth) {
            return acceptCinderhearth(level, cinderhearth, resources, action);
        }
        if (be instanceof PotionWorkshopBlockEntity workshop) {
            return acceptPotionWorkshop(level, workshop, resources, expectedOutputs, action);
        }
        if (be instanceof ColorPickerBlockEntity picker) {
            return acceptColorPicker(level, picker, resources, expectedOutputs, action);
        }
        return ExternalPatternSink.Result.SKIPPED;
    }

    private static List<ResourceAmount> resolveExpectedOutputs(
        Collection<ResourceAmount> resources,
        Collection<Pattern> candidatePatterns
    ) {
        for (Pattern pattern : candidatePatterns) {
            if (doesPatternMatchInputs(pattern, resources)) {
                return pattern.layout().outputs();
            }
        }
        return List.of();
    }

    private static boolean doesPatternMatchInputs(Pattern pattern, Collection<ResourceAmount> resources) {
        List<com.refinedmods.refinedstorage.api.autocrafting.Ingredient> ingredients = pattern.layout().ingredients();
        List<ResourceAmount> remaining = new ArrayList<>(resources);
        for (com.refinedmods.refinedstorage.api.autocrafting.Ingredient ing : ingredients) {
            long need = ing.amount();
            for (int i = 0; i < remaining.size() && need > 0L; i++) {
                ResourceAmount ra = remaining.get(i);
                if (matchesPatternIngredient(ing.inputs(), ra.resource())) {
                    long take = Math.min(need, ra.amount());
                    need -= take;
                    if (ra.amount() == take) {
                        remaining.remove(i);
                        i--;
                    } else {
                        remaining.set(i, new ResourceAmount(ra.resource(), ra.amount() - take));
                    }
                }
            }
            if (need > 0L) {
                return false;
            }
        }
        return remaining.isEmpty();
    }

    private static boolean matchesPatternIngredient(
        List<com.refinedmods.refinedstorage.api.resource.ResourceKey> inputs,
        com.refinedmods.refinedstorage.api.resource.ResourceKey actual
    ) {
        if (inputs.contains(actual)) {
            return true;
        }
        if (actual instanceof ItemResource actualItem && SpectrumNbtHelper.isEnchantableOrDamageableGear(actualItem.item())) {
            for (var candidate : inputs) {
                if (candidate instanceof ItemResource candItem && candItem.item() == actualItem.item()) {
                    return true;
                }
            }
        }
        return false;
    }

    // ===================== 1. PEDESTAL =====================

    private static ExternalPatternSink.Result acceptPedestal(
        ServerLevel level,
        PedestalBlockEntity pedestal,
        Collection<ResourceAmount> resources,
        List<ResourceAmount> expectedOutputs,
        Action action
    ) {
        PedestalBlockEntityAccessor accessor = (PedestalBlockEntityAccessor) pedestal;
        boolean empty = isMachineEmpty(level, pedestal);
        if (!empty) {
            // Never interrupt an active craft or a batch just dispatched
            if (isFreshlyDispatched(level, pedestal.getBlockPos())
                || accessor.refinedSpectrum$getPropertyDelegate().get(0) > 0) {
                return ExternalPatternSink.Result.REJECTED;
            }
            List<ItemStack> stray = collectPedestalStrayItems(pedestal);
            if (!SpectrumMachineOutputRouter.canReclaimIntoNetwork(level, pedestal.getBlockPos(), stray, FluidStack.EMPTY)) {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        for (ResourceAmount ra : resources) {
            if (!(ra.resource() instanceof ItemResource)) {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        List<ItemStack> itemInputs = toItemStacks(resources);
        ItemStack[] plannedSlots = planPedestalSlots(level, itemInputs, expectedOutputs);
        if (plannedSlots == null) {
            return ExternalPatternSink.Result.REJECTED;
        }
        if (action == Action.EXECUTE) {
            if (!empty) {
                reclaimPedestalStrayItems(level, pedestal);
            }
            for (int slot = 0; slot < 14; slot++) {
                if (plannedSlots[slot] != null && !plannedSlots[slot].isEmpty()) {
                    pedestal.setItem(slot, plannedSlots[slot]);
                }
            }
            ensureValidOwner(level, pedestal, pedestal.getBlockPos(), null);
            accessor.refinedSpectrum$setInventoryChanged(true);
            accessor.refinedSpectrum$setShouldCraft(true);
            ((PedestalAutoStartAccess) pedestal).refinedSpectrum$activateForAutocraft();
            pedestal.setChanged();
            pedestal.updateInClientWorld();
            markDispatched(level, pedestal.getBlockPos());
        }
        return ExternalPatternSink.Result.ACCEPTED;
    }

    private static List<ItemStack> collectPedestalStrayItems(PedestalBlockEntity pedestal) {
        List<ItemStack> stray = new ArrayList<>();
        // Reclaim crafting grid (0..8), powders (9..13), and output (15); preserve Crafting Tablet slot 14
        for (int i = 0; i <= 13; i++) {
            ItemStack s = pedestal.getItem(i);
            if (!s.isEmpty()) {
                stray.add(s);
            }
        }
        ItemStack out = pedestal.getItem(PedestalBlockEntity.OUTPUT_SLOT_ID);
        if (!out.isEmpty()) {
            stray.add(out);
        }
        return stray;
    }

    private static void reclaimPedestalStrayItems(ServerLevel level, PedestalBlockEntity pedestal) {
        BlockPos pos = pedestal.getBlockPos();
        for (int i = 0; i <= 13; i++) {
            ItemStack s = pedestal.getItem(i);
            if (!s.isEmpty()) {
                pedestal.setItem(i, SpectrumMachineOutputRouter.insertOutputIntoNetwork(level, pos, s));
            }
        }
        ItemStack out = pedestal.getItem(PedestalBlockEntity.OUTPUT_SLOT_ID);
        if (!out.isEmpty()) {
            pedestal.setItem(
                PedestalBlockEntity.OUTPUT_SLOT_ID,
                SpectrumMachineOutputRouter.insertOutputIntoNetwork(level, pos, out)
            );
        }
    }

    @Nullable
    private static ItemStack[] planPedestalSlots(
        ServerLevel level,
        List<ItemStack> rawInputs,
        List<ResourceAmount> expectedOutputs
    ) {
        List<RecipeHolder<PedestalRecipe>> allPedestal = level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.PEDESTAL);
        PedestalRecipe bestMatch = null;
        for (RecipeHolder<PedestalRecipe> holder : allPedestal) {
            PedestalRecipe recipe = holder.value();
            if (matchesExpectedItemOutput(recipe.getResultItem(level.registryAccess()), expectedOutputs)
                && tryAssignPedestalRecipe(recipe, rawInputs) != null) {
                bestMatch = recipe;
                break;
            }
        }
        if (bestMatch == null) {
            for (RecipeHolder<PedestalRecipe> holder : allPedestal) {
                PedestalRecipe recipe = holder.value();
                if (tryAssignPedestalRecipe(recipe, rawInputs) != null) {
                    bestMatch = recipe;
                    break;
                }
            }
        }
        if (bestMatch != null) {
            return tryAssignPedestalRecipe(bestMatch, rawInputs);
        }

        // Also support vanilla crafting recipes on Pedestal
        for (RecipeHolder<CraftingRecipe> holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            CraftingRecipe craftingRecipe = holder.value();
            if (!expectedOutputs.isEmpty()
                && !matchesExpectedItemOutput(craftingRecipe.getResultItem(level.registryAccess()), expectedOutputs)) {
                continue;
            }
            ItemStack[] assigned = tryAssignVanillaCraftingOnPedestal(craftingRecipe, rawInputs);
            if (assigned != null) {
                return assigned;
            }
        }
        return null;
    }

    @Nullable
    private static ItemStack[] tryAssignPedestalRecipe(PedestalRecipe recipe, List<ItemStack> rawInputs) {
        List<ItemStack> pool = copyPool(rawInputs);
        ItemStack[] slots = new ItemStack[14];

        // 1. Reserve required Gemstone Powders first (slots 9..13)
        if (!consumePowder(pool, slots, 9, SpectrumItems.TOPAZ_POWDER.get(), recipe.getGemstonePowderAmount(BuiltinGemstoneColor.CYAN))
            || !consumePowder(pool, slots, 10, SpectrumItems.AMETHYST_POWDER.get(), recipe.getGemstonePowderAmount(BuiltinGemstoneColor.MAGENTA))
            || !consumePowder(pool, slots, 11, SpectrumItems.CITRINE_POWDER.get(), recipe.getGemstonePowderAmount(BuiltinGemstoneColor.YELLOW))
            || !consumePowder(pool, slots, 12, SpectrumItems.ONYX_POWDER.get(), recipe.getGemstonePowderAmount(BuiltinGemstoneColor.BLACK))
            || !consumePowder(pool, slots, 13, SpectrumItems.MOONSTONE_POWDER.get(), recipe.getGemstonePowderAmount(BuiltinGemstoneColor.WHITE))) {
            return null;
        }

        // 2. Place crafting grid ingredients into exact shaped/shapeless slots (0..8)
        List<IngredientStack> gridIngredients = recipe.getIngredientStacks();
        for (int i = 0; i < gridIngredients.size(); i++) {
            IngredientStack req = gridIngredients.get(i);
            if (req.isEmpty()) {
                continue;
            }
            int targetSlot = recipe.isShapeless() ? i : recipe.getGridSlotId(i);
            if (targetSlot < 0 || targetSlot >= 9) {
                return null;
            }
            ItemStack taken = takeMatchingFromPool(pool, req);
            if (taken.isEmpty()) {
                return null;
            }
            slots[targetSlot] = taken;
        }

        return isPoolEmpty(pool) ? slots : null;
    }

    @Nullable
    private static ItemStack[] tryAssignVanillaCraftingOnPedestal(CraftingRecipe recipe, List<ItemStack> rawInputs) {
        List<ItemStack> pool = copyPool(rawInputs);
        ItemStack[] slots = new ItemStack[14];
        List<Ingredient> ingredients = recipe.getIngredients();
        int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        for (int i = 0; i < ingredients.size(); i++) {
            Ingredient ing = ingredients.get(i);
            if (ing.isEmpty()) {
                continue;
            }
            int x = i % width;
            int y = i / width;
            int targetSlot = recipe instanceof ShapedRecipe ? (y * 3 + x) : i;
            if (targetSlot >= 9) {
                return null;
            }
            ItemStack taken = takeMatchingFromPool(pool, ing, 1);
            if (taken.isEmpty()) {
                return null;
            }
            slots[targetSlot] = taken;
        }
        return isPoolEmpty(pool) ? slots : null;
    }

    private static boolean consumePowder(List<ItemStack> pool, ItemStack[] slots, int slot, Item powderItem, int required) {
        if (required <= 0) {
            return true;
        }
        int remaining = required;
        for (ItemStack stack : pool) {
            if (!stack.isEmpty() && stack.is(powderItem)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
                if (remaining == 0) {
                    slots[slot] = new ItemStack(powderItem, required);
                    return true;
                }
            }
        }
        return false;
    }

    // ===================== 2. FUSION SHRINE =====================

    private static ExternalPatternSink.Result acceptFusionShrine(
        ServerLevel level,
        FusionShrineBlockEntity shrine,
        Collection<ResourceAmount> resources,
        Action action
    ) {
        boolean hasExistingItems = !shrine.isEmpty();
        boolean hasExistingFluid = !shrine.tank.isEmpty();
        boolean needsReclaim = hasExistingItems || hasExistingFluid;
        if (needsReclaim) {
            // Never interrupt an actively crafting Fusion Shrine or a batch just dispatched
            if (isFreshlyDispatched(level, shrine.getBlockPos())
                || ((FusionShrineBlockEntityAccessor) shrine).refinedSpectrum$getCraftingTime() > 0) {
                return ExternalPatternSink.Result.REJECTED;
            }
            List<ItemStack> strayItems = new ArrayList<>();
            for (int i = 0; i < shrine.getContainerSize(); i++) {
                ItemStack s = shrine.getItem(i);
                if (!s.isEmpty()) {
                    strayItems.add(s);
                }
            }
            FluidStack strayFluid = shrine.tank.getFluid().copy();
            if (!SpectrumMachineOutputRouter.canReclaimIntoNetwork(level, shrine.getBlockPos(), strayItems, strayFluid)) {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        List<ItemStack> items = new ArrayList<>();
        FluidStack fluidToInsert = FluidStack.EMPTY;
        for (ResourceAmount ra : resources) {
            if (ra.resource() instanceof ItemResource itemRes) {
                addMergedItemStacks(items, splitItemResource(itemRes, ra.amount()));
            } else if (ra.resource() instanceof FluidResource fluidRes) {
                if (!fluidToInsert.isEmpty()) {
                    return ExternalPatternSink.Result.REJECTED;
                }
                fluidToInsert = PastelNetworkBridge.toFluidStack(fluidRes, (int) Math.min(Integer.MAX_VALUE, ra.amount()));
            } else {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        if (items.isEmpty() || items.size() > shrine.getContainerSize()) {
            return ExternalPatternSink.Result.REJECTED;
        }
        if (!fluidToInsert.isEmpty()) {
            if (fluidToInsert.getAmount() > shrine.tank.getCapacity()) {
                return ExternalPatternSink.Result.REJECTED;
            }
            if (!needsReclaim) {
                int filledSim = shrine.tank.fill(fluidToInsert, IFluidHandler.FluidAction.SIMULATE);
                if (filledSim < fluidToInsert.getAmount()) {
                    return ExternalPatternSink.Result.REJECTED;
                }
            }
        }
        if (action == Action.EXECUTE) {
            if (needsReclaim) {
                BlockPos pos = shrine.getBlockPos();
                for (int i = 0; i < shrine.getContainerSize(); i++) {
                    ItemStack s = shrine.getItem(i);
                    if (!s.isEmpty()) {
                        shrine.setItem(i, SpectrumMachineOutputRouter.insertOutputIntoNetwork(level, pos, s));
                    }
                }
                if (!shrine.tank.isEmpty()) {
                    FluidStack currentFluid = shrine.tank.getFluid().copy();
                    int leftoverAmt = SpectrumMachineOutputRouter.reclaimFluidIntoNetwork(level, pos, currentFluid);
                    int drained = currentFluid.getAmount() - leftoverAmt;
                    if (drained > 0) {
                        shrine.tank.drain(drained, IFluidHandler.FluidAction.EXECUTE);
                    }
                }
            }
            if (!fluidToInsert.isEmpty()) {
                shrine.tank.fill(fluidToInsert, IFluidHandler.FluidAction.EXECUTE);
            }
            for (int i = 0; i < items.size(); i++) {
                shrine.setItem(i, items.get(i));
            }
            // FusionShrineBlock never sets ownerUUID on block placement — only on manual right-click!
            // Without an online owner who unlocked the recipe, serverTick rejects canPlayerCraft(null)
            // and leaves items sitting on the shrine forever. Assign a valid online owner automatically.
            FusionShrineRecipe matchedRecipe = level.getRecipeManager()
                .getRecipeFor(SpectrumRecipeTypes.FUSION_SHRINE, shrine.getRecipeInput(), level)
                .map(RecipeHolder::value)
                .orElse(null);
            ServerPlayer owner = ensureValidOwner(level, shrine, shrine.getBlockPos(), matchedRecipe);
            if (owner != null) {
                FusionShrineBlock.verifyStructure(level, shrine.getBlockPos(), owner);
            }
            shrine.calculateUpgrades(level);
            shrine.inventoryChanged();
            shrine.setChanged();
            shrine.updateInClientWorld();
            markDispatched(level, shrine.getBlockPos());
        }
        return ExternalPatternSink.Result.ACCEPTED;
    }

    private static void addMergedItemStacks(List<ItemStack> target, List<ItemStack> incoming) {
        for (ItemStack next : incoming) {
            if (next.isEmpty()) {
                continue;
            }
            ItemStack remaining = next.copy();
            for (ItemStack existing : target) {
                if (ItemStack.isSameItemSameComponents(existing, remaining)
                    && existing.getCount() < existing.getMaxStackSize()) {
                    int space = existing.getMaxStackSize() - existing.getCount();
                    int move = Math.min(space, remaining.getCount());
                    existing.grow(move);
                    remaining.shrink(move);
                    if (remaining.isEmpty()) {
                        break;
                    }
                }
            }
            if (!remaining.isEmpty()) {
                target.add(remaining);
            }
        }
    }

    @Nullable
    private static ServerPlayer ensureValidOwner(
        ServerLevel level,
        PlayerOwned owned,
        BlockPos pos,
        @Nullable GatedRecipe<?> recipe
    ) {
        // 1. Highest priority: bind the exact player who submitted this RS autocrafting task
        String requesterName = AutocraftingTaskContext.getCurrentPlayerName();
        if (requesterName != null && level.getServer() != null) {
            ServerPlayer requester = level.getServer().getPlayerList().getPlayerByName(requesterName);
            if (requester != null) {
                owned.setOwner(requester);
                return requester;
            }
        }
        // 2. Fallback for automated/non-player triggers (Exporter, Interface, Requester) or offline requester:
        // keep current online owner if qualified, else pick nearest qualified online player.
        Player existing = owned.getOwnerIfOnline(level);
        if (existing instanceof ServerPlayer sp && (recipe == null || recipe.canPlayerCraft(sp))) {
            return sp;
        }
        if (level.getServer() == null) {
            return null;
        }
        ServerPlayer bestQualified = null;
        double bestQualifiedDist = Double.MAX_VALUE;
        ServerPlayer bestFallback = null;
        double bestFallbackDist = Double.MAX_VALUE;
        for (ServerPlayer candidate : level.getServer().getPlayerList().getPlayers()) {
            double dist = candidate.level() == level
                ? candidate.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
                : Double.MAX_VALUE / 2.0;
            if (recipe == null || recipe.canPlayerCraft(candidate)) {
                if (bestQualified == null || dist < bestQualifiedDist) {
                    bestQualified = candidate;
                    bestQualifiedDist = dist;
                }
            }
            if (bestFallback == null || dist < bestFallbackDist) {
                bestFallback = candidate;
                bestFallbackDist = dist;
            }
        }
        ServerPlayer chosen = bestQualified != null ? bestQualified : bestFallback;
        if (chosen != null) {
            owned.setOwner(chosen);
        }
        return chosen;
    }

    // ===================== 3. ENCHANTER =====================

    private static ExternalPatternSink.Result acceptEnchanter(
        ServerLevel level,
        EnchanterBlockEntity enchanter,
        Collection<ResourceAmount> resources,
        List<ResourceAmount> expectedOutputs,
        Action action
    ) {
        List<ItemBowlBlockEntity> bowls = new ArrayList<>(8);
        for (Vec3i offset : EnchanterBlockEntity.ITEM_BOWL_OFFSETS) {
            if (level.getBlockEntity(enchanter.getBlockPos().offset(offset)) instanceof ItemBowlBlockEntity bowl) {
                bowls.add(bowl);
            } else {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        boolean empty = isMachineEmpty(level, enchanter);
        if (!empty) {
            EnchanterBlockEntityAccessor encAcc = (EnchanterBlockEntityAccessor) enchanter;
            if (isFreshlyDispatched(level, enchanter.getBlockPos())
                || encAcc.refinedSpectrum$getCraftingTime() > 0
                || encAcc.refinedSpectrum$getCurrentItemProcessingTime() > -1) {
                return ExternalPatternSink.Result.REJECTED;
            }
            // Reclaim stray center slot 0 + 8 bowls ONLY; ALWAYS preserve Knowledge Gem in slot 1!
            List<ItemStack> stray = new ArrayList<>();
            if (!enchanter.getItem(0).isEmpty()) {
                stray.add(enchanter.getItem(0));
            }
            for (ItemBowlBlockEntity bowl : bowls) {
                if (!bowl.getItem(0).isEmpty()) {
                    stray.add(bowl.getItem(0));
                }
            }
            if (!SpectrumMachineOutputRouter.canReclaimIntoNetwork(level, enchanter.getBlockPos(), stray, FluidStack.EMPTY)) {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        for (ResourceAmount ra : resources) {
            if (!(ra.resource() instanceof ItemResource)) {
                return ExternalPatternSink.Result.REJECTED;
            }
        }

        List<ItemStack> rawInputs = toItemStacks(resources);
        EnchanterAssignment assignment = planEnchanterAssignment(level, enchanter, rawInputs, expectedOutputs);
        if (assignment == null) {
            return ExternalPatternSink.Result.REJECTED;
        }
        // Check that the Enchanter already has a Knowledge Gem with enough stored XP (or one was supplied in the pattern).
        // Patterns do NOT need to include a Knowledge Gem — players leave their Knowledge Gem on the Enchanter.
        if (assignment.requiredExperience > 0) {
            ItemStack activeGem = !assignment.knowledgeGemStack.isEmpty() ? assignment.knowledgeGemStack : enchanter.getItem(1);
            if (activeGem.isEmpty()
                || !(activeGem.getItem() instanceof ExperienceStorageItem)
                || ExperienceStorageItem.getStoredExperience(activeGem) < assignment.requiredExperience) {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        if (action == Action.EXECUTE) {
            if (!empty) {
                BlockPos encPos = enchanter.getBlockPos();
                if (!enchanter.getItem(0).isEmpty()) {
                    enchanter.setItem(0, SpectrumMachineOutputRouter.insertOutputIntoNetwork(level, encPos, enchanter.getItem(0)));
                }
                for (ItemBowlBlockEntity bowl : bowls) {
                    if (!bowl.getItem(0).isEmpty()) {
                        bowl.setItem(0, SpectrumMachineOutputRouter.insertOutputIntoNetwork(level, encPos, bowl.getItem(0)));
                        bowl.inventoryChanged();
                        bowl.updateInClientWorld();
                    }
                }
            }
            enchanter.setItem(0, assignment.centerStack);
            if (!assignment.knowledgeGemStack.isEmpty() && enchanter.getItem(1).isEmpty()) {
                enchanter.setItem(1, assignment.knowledgeGemStack);
            }
            for (int i = 0; i < 8; i++) {
                ItemStack bowlStack = assignment.bowlStacks[i];
                if (bowlStack != null && !bowlStack.isEmpty()) {
                    ItemBowlBlockEntity bowl = bowls.get(i);
                    bowl.setItem(0, bowlStack);
                    bowl.inventoryChanged();
                    bowl.updateInClientWorld();
                }
            }
            ensureValidOwner(level, enchanter, enchanter.getBlockPos(), null);
            enchanter.inventoryChanged();
            enchanter.setChanged();
            enchanter.updateInClientWorld();
            markDispatched(level, enchanter.getBlockPos());
        }
        return ExternalPatternSink.Result.ACCEPTED;
    }

    @Nullable
    private static EnchanterAssignment planEnchanterAssignment(
        ServerLevel level,
        EnchanterBlockEntity enchanter,
        List<ItemStack> rawInputs,
        List<ResourceAmount> expectedOutputs
    ) {
        List<ItemStack> pool = copyPool(rawInputs);
        ItemStack knowledgeGem = ItemStack.EMPTY;
        for (ItemStack s : pool) {
            if (!s.isEmpty() && s.getItem() instanceof ExperienceStorageItem && enchanter.getItem(1).isEmpty()) {
                knowledgeGem = s.split(1);
                break;
            }
        }

        // Try EnchanterRecipe first
        for (RecipeHolder<EnchanterRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.ENCHANTER)) {
            EnchanterRecipe recipe = holder.value();
            if (!expectedOutputs.isEmpty() && !matchesExpectedItemOutput(recipe.getResultItem(level.registryAccess()), expectedOutputs)) {
                continue;
            }
            EnchanterAssignment assigned = tryAssignEnchanterRecipe(recipe, pool, knowledgeGem);
            if (assigned != null) {
                return assigned;
            }
        }
        for (RecipeHolder<EnchanterRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.ENCHANTER)) {
            EnchanterAssignment assigned = tryAssignEnchanterRecipe(holder.value(), pool, knowledgeGem);
            if (assigned != null) {
                return assigned;
            }
        }

        // Try EnchantmentUpgradeRecipe (center book + 8 * countPerBowl items)
        for (RecipeHolder<EnchantmentUpgradeRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.ENCHANTMENT_UPGRADE)) {
            EnchanterAssignment assigned = tryAssignEnchantmentUpgradeRecipe(holder.value(), pool, knowledgeGem);
            if (assigned != null) {
                return assigned;
            }
        }
        return null;
    }

    @Nullable
    private static EnchanterAssignment tryAssignEnchanterRecipe(
        EnchanterRecipe recipe,
        List<ItemStack> basePool,
        ItemStack knowledgeGem
    ) {
        List<Ingredient> ingredients = recipe.getIngredients();
        if (ingredients.size() < 9) {
            return null;
        }
        List<ItemStack> pool = copyPool(basePool);
        ItemStack center = takeMatchingFromPool(pool, ingredients.get(0), 1);
        if (center.isEmpty()) {
            return null;
        }
        ItemStack[] bowlStacks = new ItemStack[8];
        for (int i = 0; i < 8; i++) {
            ItemStack b = takeMatchingFromPool(pool, ingredients.get(i + 1), 1);
            if (b.isEmpty()) {
                return null;
            }
            bowlStacks[i] = b;
        }
        return isPoolEmpty(pool) ? new EnchanterAssignment(center, knowledgeGem, bowlStacks, recipe.getRequiredExperience()) : null;
    }

    @Nullable
    private static EnchanterAssignment tryAssignEnchantmentUpgradeRecipe(
        EnchantmentUpgradeRecipe recipe,
        List<ItemStack> basePool,
        ItemStack knowledgeGem
    ) {
        List<ItemStack> pool = copyPool(basePool);
        ItemStack bookStack = ItemStack.EMPTY;
        int sourceLevel = 0;
        for (ItemStack candidate : pool) {
            if (candidate.isEmpty()) {
                continue;
            }
            ItemEnchantments stored = candidate.get(DataComponents.STORED_ENCHANTMENTS);
            if (stored != null) {
                int lvl = stored.getLevel(recipe.getEnchantment());
                if (lvl > 0 && lvl < recipe.getLevelCap()) {
                    bookStack = candidate.split(1);
                    sourceLevel = lvl;
                    break;
                }
            }
        }
        if (bookStack.isEmpty() || sourceLevel <= 0) {
            return null;
        }
        EnchantmentUpgradeRecipe.LevelData levelData = recipe.getForSourceLevel(sourceLevel);
        int perBowl = levelData.countPerBowl();
        ItemStack[] bowlStacks = new ItemStack[8];
        for (int i = 0; i < 8; i++) {
            ItemStack b = takeMatchingFromPool(pool, levelData.ingredient(), perBowl);
            if (b.isEmpty()) {
                return null;
            }
            bowlStacks[i] = b;
        }
        return isPoolEmpty(pool) ? new EnchanterAssignment(bookStack, knowledgeGem, bowlStacks, levelData.experience()) : null;
    }

    private record EnchanterAssignment(ItemStack centerStack, ItemStack knowledgeGemStack, ItemStack[] bowlStacks, int requiredExperience) {
    }

    // ===================== 4. SPIRIT INSTILLER =====================

    private static ExternalPatternSink.Result acceptSpiritInstiller(
        ServerLevel level,
        SpiritInstillerBlockEntity instiller,
        Collection<ResourceAmount> resources,
        List<ResourceAmount> expectedOutputs,
        Action action
    ) {
        SpiritInstillerBlock.verifyStructure(level, instiller.getBlockPos(), null, instiller);
        BlockPos leftPos = SpiritInstillerBlockEntity.getItemBowlPos(instiller, false);
        BlockPos rightPos = SpiritInstillerBlockEntity.getItemBowlPos(instiller, true);
        if (!(level.getBlockEntity(leftPos) instanceof ItemBowlBlockEntity leftBowl)
            || !(level.getBlockEntity(rightPos) instanceof ItemBowlBlockEntity rightBowl)) {
            return ExternalPatternSink.Result.REJECTED;
        }
        boolean empty = isMachineEmpty(level, instiller);
        if (!empty) {
            if (isFreshlyDispatched(level, instiller.getBlockPos())
                || ((SpiritInstillerBlockEntityAccessor) instiller).refinedSpectrum$getCraftingTime() > 0) {
                return ExternalPatternSink.Result.REJECTED;
            }
            List<ItemStack> stray = new ArrayList<>();
            if (!instiller.getItem(0).isEmpty()) {
                stray.add(instiller.getItem(0));
            }
            if (!leftBowl.getItem(0).isEmpty()) {
                stray.add(leftBowl.getItem(0));
            }
            if (!rightBowl.getItem(0).isEmpty()) {
                stray.add(rightBowl.getItem(0));
            }
            if (!SpectrumMachineOutputRouter.canReclaimIntoNetwork(level, instiller.getBlockPos(), stray, FluidStack.EMPTY)) {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        for (ResourceAmount ra : resources) {
            if (!(ra.resource() instanceof ItemResource)) {
                return ExternalPatternSink.Result.REJECTED;
            }
        }

        List<ItemStack> rawInputs = toItemStacks(resources);
        ItemStack[] assigned = planSpiritInstiller(level, rawInputs, expectedOutputs);
        if (assigned == null) {
            return ExternalPatternSink.Result.REJECTED;
        }
        if (action == Action.EXECUTE) {
            if (!empty) {
                BlockPos instPos = instiller.getBlockPos();
                if (!instiller.getItem(0).isEmpty()) {
                    instiller.setItem(0, SpectrumMachineOutputRouter.insertOutputIntoNetwork(level, instPos, instiller.getItem(0)));
                }
                if (!leftBowl.getItem(0).isEmpty()) {
                    leftBowl.setItem(0, SpectrumMachineOutputRouter.insertOutputIntoNetwork(level, instPos, leftBowl.getItem(0)));
                }
                if (!rightBowl.getItem(0).isEmpty()) {
                    rightBowl.setItem(0, SpectrumMachineOutputRouter.insertOutputIntoNetwork(level, instPos, rightBowl.getItem(0)));
                }
            }
            instiller.setItem(0, assigned[0]);
            leftBowl.setItem(0, assigned[1]);
            rightBowl.setItem(0, assigned[2]);
            leftBowl.inventoryChanged();
            leftBowl.updateInClientWorld();
            rightBowl.inventoryChanged();
            rightBowl.updateInClientWorld();
            ensureValidOwner(level, instiller, instiller.getBlockPos(), null);
            instiller.inventoryChanged();
            instiller.setChanged();
            instiller.updateInClientWorld();
            markDispatched(level, instiller.getBlockPos());
        }
        return ExternalPatternSink.Result.ACCEPTED;
    }

    @Nullable
    private static ItemStack[] planSpiritInstiller(
        ServerLevel level,
        List<ItemStack> rawInputs,
        List<ResourceAmount> expectedOutputs
    ) {
        List<RecipeHolder<SpiritInstillerRecipe>> all = level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.SPIRIT_INSTILLING);
        for (RecipeHolder<SpiritInstillerRecipe> holder : all) {
            SpiritInstillerRecipe recipe = holder.value();
            if (!expectedOutputs.isEmpty() && !matchesExpectedItemOutput(recipe.getResultItem(level.registryAccess()), expectedOutputs)) {
                continue;
            }
            ItemStack[] match = tryAssignSpiritInstillerRecipe(recipe, rawInputs);
            if (match != null) {
                return match;
            }
        }
        for (RecipeHolder<SpiritInstillerRecipe> holder : all) {
            ItemStack[] match = tryAssignSpiritInstillerRecipe(holder.value(), rawInputs);
            if (match != null) {
                return match;
            }
        }
        return null;
    }

    @Nullable
    private static ItemStack[] tryAssignSpiritInstillerRecipe(SpiritInstillerRecipe recipe, List<ItemStack> rawInputs) {
        List<IngredientStack> reqs = recipe.getIngredientStacks();
        if (reqs.size() < 3) {
            return null;
        }
        List<ItemStack> pool = copyPool(rawInputs);
        ItemStack center = takeMatchingFromPool(pool, reqs.get(0));
        ItemStack left = takeMatchingFromPool(pool, reqs.get(1));
        ItemStack right = takeMatchingFromPool(pool, reqs.get(2));
        if (center.isEmpty() || left.isEmpty() || right.isEmpty() || !isPoolEmpty(pool)) {
            return null;
        }
        return new ItemStack[]{center, left, right};
    }

    // ===================== 5. CINDERHEARTH =====================

    private static ExternalPatternSink.Result acceptCinderhearth(
        ServerLevel level,
        CinderhearthBlockEntity cinderhearth,
        Collection<ResourceAmount> resources,
        Action action
    ) {
        ItemStack currentInput = cinderhearth.getItem(CinderhearthBlockEntity.INPUT_SLOT_ID);
        List<ItemStack> itemInputs = new ArrayList<>();
        List<ResourceAmount> inkInputs = new ArrayList<>();
        for (ResourceAmount ra : resources) {
            if (ra.resource() instanceof ItemResource itemRes) {
                itemInputs.addAll(splitItemResource(itemRes, ra.amount()));
            } else if (ra.resource() instanceof InkResource) {
                inkInputs.add(ra);
            } else {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        if (itemInputs.size() != 1) {
            return ExternalPatternSink.Result.REJECTED;
        }
        ItemStack toInsert = itemInputs.getFirst();
        boolean needsReclaim = false;
        if (!currentInput.isEmpty()) {
            boolean canStack = ItemStack.isSameItemSameComponents(currentInput, toInsert)
                && currentInput.getCount() + toInsert.getCount() <= currentInput.getMaxStackSize();
            if (!canStack) {
                if (isFreshlyDispatched(level, cinderhearth.getBlockPos())
                    || ((CinderhearthBlockEntityAccessor) cinderhearth).refinedSpectrum$getPropertyDelegate().get(0) > 0) {
                    return ExternalPatternSink.Result.REJECTED;
                }
                if (!SpectrumMachineOutputRouter.canReclaimIntoNetwork(level, cinderhearth.getBlockPos(), List.of(currentInput), FluidStack.EMPTY)) {
                    return ExternalPatternSink.Result.REJECTED;
                }
                needsReclaim = true;
            }
        }
        InkStorage inkStorage = cinderhearth.getInkStorage();
        for (ResourceAmount inkRa : inkInputs) {
            InkColor color = ((InkResource) inkRa.resource()).color();
            if (InkStorageUtil.getSafeRoom(inkStorage, color) < inkRa.amount()) {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        if (action == Action.EXECUTE) {
            if (needsReclaim && !currentInput.isEmpty()) {
                ItemStack leftover = SpectrumMachineOutputRouter.insertOutputIntoNetwork(level, cinderhearth.getBlockPos(), currentInput);
                cinderhearth.setItem(CinderhearthBlockEntity.INPUT_SLOT_ID, leftover);
                currentInput = leftover;
            }
            if (currentInput.isEmpty()) {
                cinderhearth.setItem(CinderhearthBlockEntity.INPUT_SLOT_ID, toInsert);
            } else {
                currentInput.grow(toInsert.getCount());
                cinderhearth.setChanged();
            }
            for (ResourceAmount inkRa : inkInputs) {
                InkStorageUtil.addInk(inkStorage, ((InkResource) inkRa.resource()).color(), inkRa.amount());
            }
            if (!inkInputs.isEmpty()) {
                cinderhearth.setInkDirty();
            }
            markDispatched(level, cinderhearth.getBlockPos());
        }
        return ExternalPatternSink.Result.ACCEPTED;
    }

    // ===================== 6. POTION WORKSHOP =====================

    private static ExternalPatternSink.Result acceptPotionWorkshop(
        ServerLevel level,
        PotionWorkshopBlockEntity workshop,
        Collection<ResourceAmount> resources,
        List<ResourceAmount> expectedOutputs,
        Action action
    ) {
        boolean empty = isMachineEmpty(level, workshop);
        if (!empty) {
            if (isFreshlyDispatched(level, workshop.getBlockPos())
                || ((PotionWorkshopBlockEntityAccessor) workshop).refinedSpectrum$getBrewTime() > 0) {
                return ExternalPatternSink.Result.REJECTED;
            }
            // Reclaim stray inputs (1..8) and leftover outputs (9..20); preserve Mermaid's Gem in slot 0
            List<ItemStack> stray = new ArrayList<>();
            for (int i = 1; i <= 20; i++) {
                ItemStack s = workshop.getItem(i);
                if (!s.isEmpty()) {
                    stray.add(s);
                }
            }
            if (!SpectrumMachineOutputRouter.canReclaimIntoNetwork(level, workshop.getBlockPos(), stray, FluidStack.EMPTY)) {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        for (ResourceAmount ra : resources) {
            if (!(ra.resource() instanceof ItemResource)) {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        List<ItemStack> pool = copyPool(toItemStacks(resources));
        ItemStack mermaidsGem = ItemStack.EMPTY;
        for (ItemStack s : pool) {
            if (!s.isEmpty() && s.is(SpectrumItems.MERMAIDS_GEM.get())) {
                mermaidsGem = s.split(1);
                break;
            }
        }
        if (workshop.getItem(PotionWorkshopBlockEntity.MERMAIDS_GEM_INPUT_SLOT_ID).isEmpty() && mermaidsGem.isEmpty()) {
            return ExternalPatternSink.Result.REJECTED;
        }

        ItemStack baseStack = ItemStack.EMPTY;
        List<ItemStack> ingredients = new ArrayList<>();
        List<ItemStack> reagents = new ArrayList<>();

        // Try matching PotionWorkshopCraftingRecipe first, then PotionWorkshopBrewingRecipe
        boolean matched = false;
        for (RecipeHolder<PotionWorkshopCraftingRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.POTION_WORKSHOP_CRAFTING)) {
            PotionWorkshopCraftingRecipe recipe = holder.value();
            if (!expectedOutputs.isEmpty() && !matchesExpectedItemOutput(recipe.getResultItem(level.registryAccess()), expectedOutputs)) {
                continue;
            }
            List<ItemStack> tryPool = copyPool(pool);
            ItemStack b = takeMatchingFromPool(tryPool, recipe.getBaseIngredient());
            if (b.isEmpty()) {
                continue;
            }
            List<ItemStack> ings = new ArrayList<>();
            boolean ok = true;
            for (IngredientStack req : recipe.getOtherIngredients()) {
                ItemStack t = takeMatchingFromPool(tryPool, req);
                if (t.isEmpty()) {
                    ok = false;
                    break;
                }
                ings.add(t);
            }
            if (ok && isPoolEmpty(tryPool)) {
                baseStack = b;
                ingredients.addAll(ings);
                matched = true;
                break;
            }
        }

        if (!matched) {
            for (RecipeHolder<PotionWorkshopBrewingRecipe> holder : level.getRecipeManager().getAllRecipesFor(SpectrumRecipeTypes.POTION_WORKSHOP_BREWING)) {
                PotionWorkshopBrewingRecipe recipe = holder.value();
                List<ItemStack> tryPool = copyPool(pool);
                ItemStack b = ItemStack.EMPTY;
                for (ItemStack cand : tryPool) {
                    if (!cand.isEmpty() && recipe.isValidBaseIngredient(cand)) {
                        b = cand.split(1);
                        break;
                    }
                }
                if (b.isEmpty()) {
                    continue;
                }
                List<ItemStack> ings = new ArrayList<>();
                boolean ok = true;
                for (IngredientStack req : recipe.getOtherIngredients()) {
                    ItemStack t = takeMatchingFromPool(tryPool, req);
                    if (t.isEmpty()) {
                        ok = false;
                        break;
                    }
                    ings.add(t);
                }
                if (!ok) {
                    continue;
                }
                List<ItemStack> reags = new ArrayList<>();
                for (ItemStack rem : tryPool) {
                    if (!rem.isEmpty()) {
                        if (PotionWorkshopReactingRecipe.isReagent(rem) && reags.size() < 4) {
                            reags.add(rem.copy());
                            rem.setCount(0);
                        } else {
                            ok = false;
                            break;
                        }
                    }
                }
                if (ok && isPoolEmpty(tryPool)) {
                    baseStack = b;
                    ingredients.addAll(ings);
                    reagents.addAll(reags);
                    matched = true;
                    break;
                }
            }
        }

        if (!matched || baseStack.isEmpty() || ingredients.size() > 3 || reagents.size() > 4) {
            return ExternalPatternSink.Result.REJECTED;
        }

        if (action == Action.EXECUTE) {
            if (!empty) {
                BlockPos wsPos = workshop.getBlockPos();
                for (int i = 1; i <= 20; i++) {
                    ItemStack s = workshop.getItem(i);
                    if (!s.isEmpty()) {
                        workshop.setItem(i, SpectrumMachineOutputRouter.insertOutputIntoNetwork(level, wsPos, s));
                    }
                }
            }
            if (workshop.getItem(0).isEmpty() && !mermaidsGem.isEmpty()) {
                workshop.setItem(0, mermaidsGem);
            } else if (!mermaidsGem.isEmpty()) {
                // Already has a Mermaid's Gem installed; return redundant gem to network
                SpectrumMachineOutputRouter.insertOutputIntoNetwork(level, workshop.getBlockPos(), mermaidsGem);
            }
            workshop.setItem(1, baseStack);
            for (int i = 0; i < ingredients.size(); i++) {
                workshop.setItem(2 + i, ingredients.get(i));
            }
            for (int i = 0; i < reagents.size(); i++) {
                workshop.setItem(5 + i, reagents.get(i));
            }
            ensureValidOwner(level, workshop, workshop.getBlockPos(), null);
            ((PotionWorkshopBlockEntityAccessor) workshop).refinedSpectrum$setInventoryChanged(true);
            workshop.setChanged();
            markDispatched(level, workshop.getBlockPos());
        }
        return ExternalPatternSink.Result.ACCEPTED;
    }

    // ===================== 7. COLOR PICKER =====================

    private static ExternalPatternSink.Result acceptColorPicker(
        ServerLevel level,
        ColorPickerBlockEntity picker,
        Collection<ResourceAmount> resources,
        List<ResourceAmount> expectedOutputs,
        Action action
    ) {
        List<ItemStack> items = new ArrayList<>();
        for (ResourceAmount ra : resources) {
            if (ra.resource() instanceof ItemResource itemRes) {
                items.addAll(splitItemResource(itemRes, ra.amount()));
            } else {
                return ExternalPatternSink.Result.REJECTED;
            }
        }
        if (items.size() != 1) {
            return ExternalPatternSink.Result.REJECTED;
        }
        ItemStack input = items.getFirst();
        if (!InkConvertingRecipe.isInput(input.getItem())) {
            return ExternalPatternSink.Result.REJECTED;
        }
        ItemStack existing = picker.getItem(ColorPickerBlockEntity.INPUT_SLOT_ID);
        boolean needsReclaim = false;
        if (!existing.isEmpty()) {
            boolean canStack = ItemStack.isSameItemSameComponents(existing, input)
                && existing.getCount() + input.getCount() <= existing.getMaxStackSize();
            if (!canStack) {
                // Reclaim incompatible stray item in input slot 1 (preserving Ink Flask slot 0!) when not freshly dispatched
                if (isFreshlyDispatched(level, picker.getBlockPos())
                    || InkConvertingRecipe.isInput(existing.getItem())) {
                    return ExternalPatternSink.Result.REJECTED;
                }
                if (!SpectrumMachineOutputRouter.canReclaimIntoNetwork(level, picker.getBlockPos(), List.of(existing), FluidStack.EMPTY)) {
                    return ExternalPatternSink.Result.REJECTED;
                }
                needsReclaim = true;
            }
        }
        if (action == Action.EXECUTE) {
            if (needsReclaim && !existing.isEmpty()) {
                ItemStack leftover = SpectrumMachineOutputRouter.insertOutputIntoNetwork(level, picker.getBlockPos(), existing);
                picker.setItem(ColorPickerBlockEntity.INPUT_SLOT_ID, leftover);
                existing = leftover;
            }
            if (existing.isEmpty()) {
                picker.setItem(ColorPickerBlockEntity.INPUT_SLOT_ID, input);
            } else {
                existing.grow(input.getCount());
                picker.setChanged();
            }
            markDispatched(level, picker.getBlockPos());
        }
        return ExternalPatternSink.Result.ACCEPTED;
    }

    // ===================== OUTPUT HARVESTING =====================

    public static void harvestOutputs(ServerLevel level, BlockEntity be, Network network) {
        RootStorage rootStorage = network.getComponent(StorageNetworkComponent.class);
        if (be instanceof PedestalBlockEntity pedestal) {
            harvestSlot(level, pedestal.getBlockPos(), pedestal, PedestalBlockEntity.OUTPUT_SLOT_ID, rootStorage, network);
        } else if (be instanceof CinderhearthBlockEntity cinderhearth) {
            for (int slot : CinderhearthBlockEntity.OUTPUT_SLOT_IDS) {
                harvestSlot(level, cinderhearth.getBlockPos(), cinderhearth, slot, rootStorage, network);
            }
        } else if (be instanceof PotionWorkshopBlockEntity workshop) {
            for (int slot = 9; slot <= 20; slot++) {
                harvestSlot(level, workshop.getBlockPos(), workshop, slot, rootStorage, network);
            }
        } else if (be instanceof ColorPickerBlockEntity picker) {
            InkStorage inkStorage = picker.getInkStorage();
            if (!inkStorage.isEmpty()) {
                boolean drainedAny = false;
                for (InkColor color : InkColors.ordered()) {
                    long avail = inkStorage.getEnergy(color);
                    if (avail <= 0L) {
                        continue;
                    }
                    InkResource inkRes = new InkResource(color);
                    // Insert via drain-then-EXECUTE-with-refund so RootStorageImpl invokes
                    // TaskImpl.beforeInsert even when RS Ink storage disks are completely full.
                    long drained = inkStorage.drainEnergy(color, avail);
                    if (drained > 0L) {
                        long inserted = rootStorage.insert(inkRes, drained, Action.EXECUTE, HARVEST_ACTOR);
                        if (inserted < drained) {
                            InkStorageUtil.addInk(inkStorage, color, drained - inserted);
                        }
                        if (inserted > 0L) {
                            drainedAny = true;
                        }
                    }
                }
                if (drainedAny) {
                    picker.setInkDirty();
                }
            }
        }
    }

    private static void harvestSlot(
        ServerLevel level,
        BlockPos pos,
        net.minecraft.world.Container container,
        int slot,
        RootStorage rootStorage,
        Network network
    ) {
        ItemStack stack = container.getItem(slot);
        if (stack.isEmpty()) {
            return;
        }
        ItemResource itemRes = ItemResource.ofItemStack(stack);
        long inserted = rootStorage.insert(itemRes, stack.getCount(), Action.EXECUTE, HARVEST_ACTOR);
        if (inserted > 0L) {
            if (inserted >= stack.getCount()) {
                container.setItem(slot, ItemStack.EMPTY);
            } else {
                stack.shrink((int) inserted);
                container.setChanged();
            }
        }
    }

    // ===================== POOL HELPERS =====================

    private static boolean matchesExpectedItemOutput(ItemStack recipeResult, List<ResourceAmount> expectedOutputs) {
        if (expectedOutputs.isEmpty() || recipeResult.isEmpty()) {
            return expectedOutputs.isEmpty();
        }
        for (ResourceAmount ra : expectedOutputs) {
            if (ra.resource() instanceof ItemResource itemRes) {
                ItemStack expected = itemRes.toItemStack();
                if (ItemStack.isSameItemSameComponents(expected, recipeResult)) {
                    return true;
                }
                if (SpectrumNbtHelper.isEnchantableOrDamageableGear(recipeResult.getItem())
                    && ItemStack.isSameItem(expected, recipeResult)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<ItemStack> toItemStacks(Collection<ResourceAmount> resources) {
        List<ItemStack> result = new ArrayList<>();
        for (ResourceAmount ra : resources) {
            if (ra.resource() instanceof ItemResource itemRes) {
                result.addAll(splitItemResource(itemRes, ra.amount()));
            }
        }
        return result;
    }

    private static List<ItemStack> splitItemResource(ItemResource itemRes, long totalAmount) {
        List<ItemStack> stacks = new ArrayList<>();
        ItemStack prototype = itemRes.toItemStack();
        int maxStack = Math.max(1, prototype.getMaxStackSize());
        long rem = totalAmount;
        while (rem > 0L) {
            int count = (int) Math.min(rem, maxStack);
            ItemStack s = prototype.copy();
            s.setCount(count);
            stacks.add(s);
            rem -= count;
        }
        return stacks;
    }

    private static List<ItemStack> copyPool(List<ItemStack> source) {
        List<ItemStack> copy = new ArrayList<>(source.size());
        for (ItemStack s : source) {
            if (!s.isEmpty()) {
                copy.add(s.copy());
            }
        }
        return copy;
    }

    private static ItemStack takeMatchingFromPool(List<ItemStack> pool, IngredientStack req) {
        int needed = Math.max(1, req.getCount());
        ItemStack collected = ItemStack.EMPTY;
        for (ItemStack candidate : pool) {
            if (candidate.isEmpty()) {
                continue;
            }
            ItemStack probe = candidate.copyWithCount(Math.max(candidate.getCount(), needed));
            if (!req.test(probe) && !SpectrumNbtHelper.matchesIngredientFuzzy(req.getIngredient(), candidate)) {
                continue;
            }
            if (collected.isEmpty()) {
                int take = Math.min(needed, candidate.getCount());
                collected = candidate.split(take);
                if (collected.getCount() == needed) {
                    return collected;
                }
            } else if (ItemStack.isSameItemSameComponents(collected, candidate)) {
                int take = Math.min(needed - collected.getCount(), candidate.getCount());
                candidate.shrink(take);
                collected.grow(take);
                if (collected.getCount() == needed) {
                    return collected;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack takeMatchingFromPool(List<ItemStack> pool, Ingredient req, int needed) {
        ItemStack collected = ItemStack.EMPTY;
        for (ItemStack candidate : pool) {
            if (candidate.isEmpty() || !SpectrumNbtHelper.matchesIngredientFuzzy(req, candidate)) {
                continue;
            }
            if (collected.isEmpty()) {
                int take = Math.min(needed, candidate.getCount());
                collected = candidate.split(take);
                if (collected.getCount() == needed) {
                    return collected;
                }
            } else if (ItemStack.isSameItemSameComponents(collected, candidate)) {
                int take = Math.min(needed - collected.getCount(), candidate.getCount());
                candidate.shrink(take);
                collected.grow(take);
                if (collected.getCount() == needed) {
                    return collected;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean isPoolEmpty(List<ItemStack> pool) {
        for (ItemStack s : pool) {
            if (!s.isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
