package com.refinedspectrum.autocrafting;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.autocrafting.AutocraftingNetworkComponent;
import com.refinedmods.refinedstorage.api.network.autocrafting.PatternProvider;
import com.refinedmods.refinedstorage.api.network.impl.node.patternprovider.PatternProviderNetworkNode;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.autocrafting.task.Task;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedmods.refinedstorage.common.autocrafting.autocrafter.AutocrafterBlockEntity;
import com.refinedmods.refinedstorage.common.support.AbstractDirectionalBlock;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedspectrum.mixin.AutocraftingNetworkComponentImplAccessor;
import com.refinedspectrum.pastel.PastelNetworkBridge;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Routes crafted outputs (and crafting remainders) from Spectrum crafting machines directly into the
 * connected Refined Storage network — supporting BOTH:
 * 1) An adjacent RS Autocrafter facing the Spectrum machine, and
 * 2) Direct RS Cable connection to the Spectrum machine (via SpectrumMachineNetworkNode).
 */
public final class SpectrumMachineOutputRouter {
    private static final Actor MACHINE_ACTOR = () -> "SpectrumMachine";

    private SpectrumMachineOutputRouter() {
    }

    public static Optional<Network> findConnectedNetwork(Level level, BlockPos machinePos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        // 1. Check direct RS Cable network node on the machine itself
        BlockEntity machineBe = serverLevel.getBlockEntity(machinePos);
        if (machineBe instanceof SpectrumCableNodeHolder holder) {
            SpectrumMachineNetworkNode node = holder.refinedSpectrum$getMachineNode();
            if (node != null && node.isActive() && node.getNetwork() != null) {
                return Optional.of(node.getNetwork());
            }
        }
        // 2. Check any adjacent RS Autocrafter facing this Spectrum machine
        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = machinePos.relative(dir);
            if (!serverLevel.isLoaded(neighborPos)) {
                continue;
            }
            if (serverLevel.getBlockEntity(neighborPos) instanceof AutocrafterBlockEntity autocrafter) {
                Direction facing = AbstractDirectionalBlock.tryExtractDirection(autocrafter.getBlockState());
                if (facing == dir.getOpposite() && autocrafter.getNetworkForItem() != null) {
                    return Optional.of(autocrafter.getNetworkForItem());
                }
            }
        }
        // 3. Check Spectrum Pastel Network Nodes attached to this Spectrum machine (direct or wireless)
        return PastelNetworkBridge.findConnectedRsNetworkForBlock(serverLevel, machinePos);
    }

    /**
     * Attempts to insert an output ItemStack directly into the connected RS Network.
     * Returns the remaining ItemStack that could not fit (empty if 100% inserted).
     */
    public static ItemStack insertOutputIntoNetwork(Level level, BlockPos machinePos, ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Optional<Network> netOpt = findConnectedNetwork(level, machinePos);
        if (netOpt.isEmpty()) {
            return stack;
        }
        Network network = netOpt.get();
        RootStorage rootStorage = network.getComponent(StorageNetworkComponent.class);
        ItemResource resource = ItemResource.ofItemStack(stack);
        long count = stack.getCount();
        long inserted = rootStorage.insert(resource, count, Action.EXECUTE, MACHINE_ACTOR);
        if (inserted > 0L) {
            notifyAutocraftingOutputReceived(level, machinePos, network);
        }
        if (inserted >= count) {
            return ItemStack.EMPTY;
        }
        ItemStack remainder = stack.copy();
        remainder.setCount((int) (count - inserted));
        return remainder;
    }

    /**
     * Completes an RS autocrafting task for an output-less Fusion Shrine ritual (e.g. advancement sync or
     * weather control) by inserting its deterministic virtual ritual token into the RS network (so RS2's
     * TaskImpl receives the completion signal) and immediately extracting it back out so zero junk stays
     * in RS storage.
     */
    public static void completeVirtualRitualOutput(Level level, BlockPos machinePos, ItemStack ritualToken) {
        if (ritualToken.isEmpty()) {
            return;
        }
        Optional<Network> netOpt = findConnectedNetwork(level, machinePos);
        if (netOpt.isEmpty()) {
            return;
        }
        Network network = netOpt.get();
        RootStorage rootStorage = network.getComponent(StorageNetworkComponent.class);
        ItemResource resource = ItemResource.ofItemStack(ritualToken);
        long inserted = rootStorage.insert(resource, 1L, Action.EXECUTE, MACHINE_ACTOR);
        if (inserted > 0L) {
            notifyAutocraftingOutputReceived(level, machinePos, network);
            // Immediately remove the virtual marker from RS storage so it never lingers as a physical item
            rootStorage.extract(resource, inserted, Action.EXECUTE, MACHINE_ACTOR);
            return;
        }
        // Fallback when RS storage is full on a root output-less ritual task:
        // notify active tasks directly via afterInsert so the Autocrafting Monitor completes cleanly.
        AutocraftingNetworkComponent autocrafting = network.getComponent(AutocraftingNetworkComponent.class);
        if (autocrafting instanceof AutocraftingNetworkComponentImplAccessor accessor) {
            for (PatternProvider provider : accessor.refinedSpectrum$getProviders()) {
                if (provider instanceof PatternProviderNetworkNode node) {
                    for (Task task : node.getTasks()) {
                        if (task.afterInsert(resource, 1L) > 0L) {
                            notifyAutocraftingOutputReceived(level, machinePos, network);
                            return;
                        }
                    }
                }
            }
        }
    }

    public static void insertAllOutputsOrKeepRemainder(Level level, BlockPos machinePos, List<ItemStack> stacks) {
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack current = stacks.get(i);
            if (!current.isEmpty()) {
                ItemStack rem = insertOutputIntoNetwork(level, machinePos, current);
                stacks.set(i, rem);
            }
        }
    }

    /**
     * Simulates whether all stray items and optional stray fluid currently sitting on an idle Spectrum
     * machine can be cleanly reclaimed back into the connected RS network.
     */
    public static boolean canReclaimIntoNetwork(Level level, BlockPos machinePos, List<ItemStack> items, FluidStack fluid) {
        boolean hasItems = items.stream().anyMatch(s -> !s.isEmpty());
        boolean hasFluid = !fluid.isEmpty();
        if (!hasItems && !hasFluid) {
            return true;
        }
        Optional<Network> netOpt = findConnectedNetwork(level, machinePos);
        if (netOpt.isEmpty()) {
            return false;
        }
        RootStorage rootStorage = netOpt.get().getComponent(StorageNetworkComponent.class);
        // Aggregate identical resources so multiple stray stacks competing for limited disk space
        // cannot falsely pass individual simulation checks.
        Map<ResourceKey, Long> totals = new LinkedHashMap<>();
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                totals.merge(ItemResource.ofItemStack(stack), (long) stack.getCount(), Long::sum);
            }
        }
        if (hasFluid) {
            FluidResource fluidRes = new FluidResource(fluid.getFluid(), fluid.getComponentsPatch());
            totals.merge(fluidRes, (long) fluid.getAmount(), Long::sum);
        }
        for (Map.Entry<ResourceKey, Long> entry : totals.entrySet()) {
            long sim = rootStorage.insert(entry.getKey(), entry.getValue(), Action.SIMULATE, MACHINE_ACTOR);
            if (sim < entry.getValue()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Reclaims a FluidStack from a Spectrum machine back into the connected RS network.
     * Returns the remaining amount that could not fit (0 if 100% reclaimed).
     */
    public static int reclaimFluidIntoNetwork(Level level, BlockPos machinePos, FluidStack fluid) {
        if (fluid.isEmpty()) {
            return 0;
        }
        Optional<Network> netOpt = findConnectedNetwork(level, machinePos);
        if (netOpt.isEmpty()) {
            return fluid.getAmount();
        }
        RootStorage rootStorage = netOpt.get().getComponent(StorageNetworkComponent.class);
        FluidResource fluidRes = new FluidResource(fluid.getFluid(), fluid.getComponentsPatch());
        long inserted = rootStorage.insert(fluidRes, fluid.getAmount(), Action.EXECUTE, MACHINE_ACTOR);
        return (int) Math.max(0L, fluid.getAmount() - inserted);
    }

    private static void notifyAutocraftingOutputReceived(Level level, BlockPos machinePos, Network network) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = machinePos.relative(dir);
            if (serverLevel.isLoaded(neighborPos)
                && serverLevel.getBlockEntity(neighborPos) instanceof AutocrafterBlockEntity autocrafter) {
                Direction facing = AbstractDirectionalBlock.tryExtractDirection(autocrafter.getBlockState());
                if (facing == dir.getOpposite() && autocrafter.getNetworkForItem() == network) {
                    autocrafter.receivedExternalIteration();
                }
            }
        }
    }
}
