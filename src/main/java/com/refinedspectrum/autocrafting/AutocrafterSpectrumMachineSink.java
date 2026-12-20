package com.refinedspectrum.autocrafting;

import com.refinedmods.refinedstorage.api.autocrafting.Pattern;
import com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSink;
import com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSinkKey;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.autocrafting.PlatformPatternProviderExternalPatternSink;
import com.refinedmods.refinedstorage.common.autocrafting.autocrafter.AutocrafterBlockEntity;
import com.refinedmods.refinedstorage.common.autocrafting.autocrafter.InWorldExternalPatternSinkKey;
import com.refinedmods.refinedstorage.common.support.FilteredContainer;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedspectrum.content.ModDataComponents;
import com.refinedspectrum.pastel.PastelNodeNetworkComponent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Smart wrapper around an RS {@link AutocrafterBlockEntity}'s external pattern sink:
 * <ol>
 *   <li>If facing a Spectrum crafting block directly -> dispatches directly into that machine.</li>
 *   <li>Otherwise, if the pattern is a Spectrum pattern (or the vanilla delegate sink skips it) ->
 *       dispatches over RS Cables to any matching idle Spectrum crafting block on the same RS network!</li>
 *   <li>Otherwise -> delegates seamlessly to RS2's standard external pattern sink.</li>
 * </ol>
 */
public final class AutocrafterSpectrumMachineSink implements PlatformPatternProviderExternalPatternSink {
    private final AutocrafterBlockEntity autocrafter;
    private final FilteredContainer patternContainer;
    private final ServerLevel level;
    private final BlockPos facingPos;
    @Nullable
    private final PlatformPatternProviderExternalPatternSink delegate;
    @Nullable
    private ExternalPatternSinkKey lastSpectrumSinkKey;

    public AutocrafterSpectrumMachineSink(
        AutocrafterBlockEntity autocrafter,
        FilteredContainer patternContainer,
        ServerLevel level,
        BlockPos facingPos,
        @Nullable PlatformPatternProviderExternalPatternSink delegate
    ) {
        this.autocrafter = autocrafter;
        this.patternContainer = patternContainer;
        this.level = level;
        this.facingPos = facingPos;
        this.delegate = delegate;
    }

    @Nullable
    public ExternalPatternSinkKey getLastSpectrumSinkKey() {
        return this.lastSpectrumSinkKey;
    }

    private void recordSpectrumSinkKey(@Nullable BlockEntity machine) {
        if (machine == null) {
            this.lastSpectrumSinkKey = null;
            return;
        }
        ItemStack icon = new ItemStack(machine.getBlockState().getBlock().asItem());
        if (icon.isEmpty()) {
            this.lastSpectrumSinkKey = null;
            return;
        }
        String name = machine.getBlockState().getBlock().getName().getString();
        this.lastSpectrumSinkKey = new InWorldExternalPatternSinkKey(name, icon);
    }

    @Override
    public ExternalPatternSink.Result accept(Collection<ResourceAmount> resources, Action action) {
        // 1. Direct facing Spectrum machine
        if (this.level.isLoaded(this.facingPos)) {
            BlockEntity facingBe = this.level.getBlockEntity(this.facingPos);
            if (facingBe != null && SpectrumCraftingHelper.isSupportedMachine(facingBe)) {
                this.recordSpectrumSinkKey(facingBe);
                List<Pattern> patterns = this.collectPatterns();
                return SpectrumCraftingHelper.acceptIntoMachine(this.level, facingBe, resources, patterns, action);
            }
        }

        // 2. Check if matching pattern explicitly belongs to a Spectrum crafting mode
        SpectrumPatternMode taggedMode = this.findTaggedMode(resources);
        if (taggedMode.isActive()) {
            return this.dispatchToCableConnectedMachine(resources, action, taggedMode);
        }

        // 3. Try vanilla RS delegate sink first (chests, furnaces, other mod machines, etc.)
        if (this.delegate != null) {
            ExternalPatternSink.Result vanillaResult = this.delegate.accept(resources, action);
            if (vanillaResult != ExternalPatternSink.Result.SKIPPED) {
                this.lastSpectrumSinkKey = null;
                return vanillaResult;
            }
        }

        // 4. Fallback: Autocrafter not facing an inventory (e.g. sitting on cables) -> try cable-connected Spectrum machines
        return this.dispatchToCableConnectedMachine(resources, action, SpectrumPatternMode.NONE);
    }

    private ExternalPatternSink.Result dispatchToCableConnectedMachine(
        Collection<ResourceAmount> resources,
        Action action,
        SpectrumPatternMode requiredMode
    ) {
        Network network = this.autocrafter.getNetworkForItem();
        if (network == null) {
            this.lastSpectrumSinkKey = null;
            return ExternalPatternSink.Result.SKIPPED;
        }
        SpectrumMachineNetworkComponent component = network.getComponent(SpectrumMachineNetworkComponent.class);
        PastelNodeNetworkComponent pastelComponent = network.getComponent(PastelNodeNetworkComponent.class);
        boolean hasCableMachines = component != null && !component.getMachines().isEmpty();
        List<BlockEntity> pastelMachines = pastelComponent != null ? pastelComponent.collectConnectedSpectrumMachines() : List.of();
        if (!hasCableMachines && pastelMachines.isEmpty()) {
            this.lastSpectrumSinkKey = null;
            return ExternalPatternSink.Result.SKIPPED;
        }
        List<Pattern> patterns = this.collectPatterns();
        Set<BlockPos> seenPositions = new LinkedHashSet<>();
        BlockEntity fallbackMatchingMachine = null;
        if (hasCableMachines) {
            for (SpectrumMachineNetworkNode node : component.getActiveMachines()) {
                BlockEntity be = node.getBlockEntity();
                if (be == null || !(be.getLevel() instanceof ServerLevel machineLevel) || !SpectrumCraftingHelper.isSupportedMachine(be)) {
                    continue;
                }
                if (!seenPositions.add(be.getBlockPos()) || !requiredMode.matchesBlockEntity(be)) {
                    continue;
                }
                if (fallbackMatchingMachine == null) {
                    fallbackMatchingMachine = be;
                }
                ExternalPatternSink.Result result = SpectrumCraftingHelper.acceptIntoMachine(machineLevel, be, resources, patterns, action);
                if (result == ExternalPatternSink.Result.ACCEPTED) {
                    this.recordSpectrumSinkKey(be);
                    return ExternalPatternSink.Result.ACCEPTED;
                }
            }
        }
        for (BlockEntity be : pastelMachines) {
            if (be == null || !(be.getLevel() instanceof ServerLevel machineLevel) || !SpectrumCraftingHelper.isSupportedMachine(be)) {
                continue;
            }
            if (!seenPositions.add(be.getBlockPos()) || !requiredMode.matchesBlockEntity(be)) {
                continue;
            }
            if (fallbackMatchingMachine == null) {
                fallbackMatchingMachine = be;
            }
            ExternalPatternSink.Result result = SpectrumCraftingHelper.acceptIntoMachine(machineLevel, be, resources, patterns, action);
            if (result == ExternalPatternSink.Result.ACCEPTED) {
                this.recordSpectrumSinkKey(be);
                return ExternalPatternSink.Result.ACCEPTED;
            }
        }
        this.recordSpectrumSinkKey(fallbackMatchingMachine);
        return fallbackMatchingMachine != null ? ExternalPatternSink.Result.REJECTED : ExternalPatternSink.Result.SKIPPED;
    }

    private List<Pattern> collectPatterns() {
        List<Pattern> patterns = new ArrayList<>();
        for (int i = 0; i < this.patternContainer.getContainerSize(); i++) {
            ItemStack stack = this.patternContainer.getItem(i);
            if (!stack.isEmpty()) {
                RefinedStorageApi.INSTANCE.getPattern(stack, this.level).ifPresent(patterns::add);
            }
        }
        return patterns;
    }

    private SpectrumPatternMode findTaggedMode(Collection<ResourceAmount> resources) {
        for (int i = 0; i < this.patternContainer.getContainerSize(); i++) {
            ItemStack stack = this.patternContainer.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            String savedMode = stack.get(ModDataComponents.getSpectrumPatternMode());
            if (savedMode == null || savedMode.isEmpty()) {
                continue;
            }
            SpectrumPatternMode mode = SpectrumPatternMode.byName(savedMode);
            if (!mode.isActive()) {
                continue;
            }
            var patternOpt = RefinedStorageApi.INSTANCE.getPattern(stack, this.level);
            if (patternOpt.isPresent() && matchesPatternResources(patternOpt.get(), resources)) {
                return mode;
            }
        }
        return SpectrumPatternMode.NONE;
    }

    private static boolean matchesPatternResources(Pattern pattern, Collection<ResourceAmount> resources) {
        List<ResourceAmount> remaining = new ArrayList<>(resources);
        for (var ing : pattern.layout().ingredients()) {
            long need = ing.amount();
            for (int i = 0; i < remaining.size() && need > 0L; i++) {
                ResourceAmount ra = remaining.get(i);
                if (matchesIngredientResource(ing.inputs(), ra.resource())) {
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

    private static boolean matchesIngredientResource(List<ResourceKey> inputs, ResourceKey actual) {
        if (inputs.contains(actual)) {
            return true;
        }
        if (actual instanceof ItemResource actualItem && SpectrumNbtHelper.isEnchantableOrDamageableGear(actualItem.item())) {
            for (ResourceKey candidate : inputs) {
                if (candidate instanceof ItemResource candItem && candItem.item() == actualItem.item()) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean isEmpty() {
        if (this.level.isLoaded(this.facingPos)) {
            BlockEntity be = this.level.getBlockEntity(this.facingPos);
            if (be != null && SpectrumCraftingHelper.isSupportedMachine(be)) {
                return SpectrumCraftingHelper.isMachineEmpty(this.level, be);
            }
        }
        return this.delegate == null || this.delegate.isEmpty();
    }

    @Override
    public boolean applies(ResourceKey resource) {
        return true;
    }

    public void tickHarvest() {
        Network network = this.autocrafter.getNetworkForItem();
        if (network == null) {
            return;
        }
        if (this.level.isLoaded(this.facingPos)) {
            BlockEntity be = this.level.getBlockEntity(this.facingPos);
            if (be != null && SpectrumCraftingHelper.isSupportedMachine(be)) {
                SpectrumCraftingHelper.harvestOutputs(this.level, be, network);
            }
        }
        SpectrumMachineNetworkComponent component = network.getComponent(SpectrumMachineNetworkComponent.class);
        if (component != null) {
            for (SpectrumMachineNetworkNode node : component.getActiveMachines()) {
                BlockEntity be = node.getBlockEntity();
                if (be != null && be.getLevel() instanceof ServerLevel machineLevel && SpectrumCraftingHelper.isSupportedMachine(be)) {
                    SpectrumCraftingHelper.harvestOutputs(machineLevel, be, network);
                }
            }
        }
        PastelNodeNetworkComponent pastelComponent = network.getComponent(PastelNodeNetworkComponent.class);
        if (pastelComponent != null) {
            for (BlockEntity be : pastelComponent.collectConnectedSpectrumMachines()) {
                if (be != null && be.getLevel() instanceof ServerLevel machineLevel && SpectrumCraftingHelper.isSupportedMachine(be)) {
                    SpectrumCraftingHelper.harvestOutputs(machineLevel, be, network);
                }
            }
        }
    }
}
