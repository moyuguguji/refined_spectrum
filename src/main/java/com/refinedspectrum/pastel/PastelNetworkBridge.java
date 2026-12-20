package com.refinedspectrum.pastel;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedmods.refinedstorage.common.api.support.network.AbstractNetworkNodeContainerBlockEntity;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedspectrum.autocrafting.SpectrumCraftingHelper;
import com.refinedspectrum.charger.InkChargerBlockEntity;
import com.refinedspectrum.ink.InkResource;
import com.refinedspectrum.ink.InkStorageUtil;
import com.refinedspectrum.mixin.PastelNodeBlockEntityAccessor;
import com.refinedmods.refinedstorage.neoforge.api.RefinedStorageNeoForgeApi;
import de.dafuqs.spectrum.api.color.ColorRegistry;
import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import de.dafuqs.spectrum.blocks.ink.gen.ColorPickerBlockEntity;
import de.dafuqs.spectrum.blocks.pastel_network.network.ServerPastelNetwork;
import de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeBlock;
import de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeBlockEntity;
import de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeType;
import de.dafuqs.spectrum.blocks.pastel_network.payloads.PastelPayloadType;
import de.dafuqs.spectrum.blocks.pastel_network.payloads.SpectrumPastelPayloadTypes;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Core bridge logic connecting Spectrum Pastel Network Nodes to Refined Storage 2 networks:
 * <ul>
 *   <li>Wireless & direct discovery of Spectrum crafting blocks attached to Pastel Nodes</li>
 *   <li>External storage access via {@code STORAGE}, {@code PROVIDER}, and {@code INK} Pastel Nodes</li>
 *   <li>Importer transfers via {@code SENDER} Pastel Nodes (Items, Fluids, Ink)</li>
 *   <li>Exporter transfers via {@code GATHER} Pastel Nodes (Items, Fluids, Ink, honoring Filter GUI)</li>
 * </ul>
 */
public final class PastelNetworkBridge {
    private static final Actor PASTEL_ACTOR = () -> "PastelNetworkNode";
    private static final int BASE_ITEM_TRANSFER = 8;
    private static final int BASE_FLUID_TRANSFER_MB = 500;
    private static final long BASE_INK_TRANSFER = 500L;

    private PastelNetworkBridge() {
    }

    @Nullable
    public static Direction getNodeFacing(PastelNodeBlockEntity node) {
        BlockState state = node.getBlockState();
        if (state.getBlock() instanceof PastelNodeBlock && state.hasProperty(PastelNodeBlock.FACING)) {
            return state.getValue(PastelNodeBlock.FACING);
        }
        return null;
    }

    @Nullable
    public static BlockPos getAttachedPos(PastelNodeBlockEntity node) {
        Direction facing = getNodeFacing(node);
        return facing == null ? null : node.getBlockPos().relative(facing.getOpposite());
    }

    public static boolean supportsPayload(PastelNodeBlockEntity node, DeferredHolder<PastelPayloadType, ?> targetType) {
        PastelPayloadType expected = targetType.get();
        for (Supplier<? extends PastelPayloadType> sup : node.getSupportedPayloads()) {
            if (sup.get().equals(expected)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Prevents feedback loops by skipping RS network blocks and other Pastel Nodes as storage/transfer targets.
     */
    public static boolean isRsOrPastelBlock(@Nullable BlockEntity be) {
        return be instanceof PastelNodeBlockEntity
            || be instanceof AbstractNetworkNodeContainerBlockEntity<?>
            || be instanceof InkChargerBlockEntity;
    }

    /**
     * Returns true if {@code targetBe} is a Spectrum crafting block whose internal crafting slots should NOT
     * be exposed as generic RS External Storage (to avoid RS dumping random items into crafting grids).
     * Color Picker ink storage IS still allowed for INK payload external storage.
     */
    public static boolean isExcludedFromGenericItemFluidExternalStorage(@Nullable BlockEntity targetBe) {
        return targetBe != null && SpectrumCraftingHelper.isSupportedMachine(targetBe);
    }

    @Nullable
    public static BlockEntity getAttachedSpectrumMachine(PastelNodeBlockEntity node) {
        if (node.isRemoved() || !(node.getLevel() instanceof ServerLevel serverLevel) || !node.isEnabled()) {
            return null;
        }
        BlockPos attachedPos = getAttachedPos(node);
        if (attachedPos == null || !serverLevel.isLoaded(attachedPos)) {
            return null;
        }
        BlockEntity be = serverLevel.getBlockEntity(attachedPos);
        return be != null && SpectrumCraftingHelper.isSupportedMachine(be) ? be : null;
    }

    /**
     * Collects all enabled, loaded Pastel Nodes reachable from {@code rsNode}:
     * if {@code rsNode} belongs to a {@link ServerPastelNetwork}, collects all matching loaded nodes in that
     * Pastel Network; otherwise returns {@code rsNode}'s own Pastel Node (if matching).
     */
    public static List<PastelNodeBlockEntity> collectReachableNodes(
        PastelNodeRsNetworkNode rsNode,
        @Nullable PastelNodeType filterType
    ) {
        PastelNodeBlockEntity self = rsNode.getPastelNode();
        if (self.isRemoved() || !(self.getLevel() instanceof ServerLevel)) {
            return List.of();
        }
        Optional<ServerPastelNetwork> pastelNetOpt = self.getServerNetwork();
        List<PastelNodeBlockEntity> result = new ArrayList<>();
        if (pastelNetOpt.isEmpty()) {
            if ((filterType == null || self.getNodeType() == filterType) && self.isEnabled()) {
                result.add(self);
            }
            return result;
        }
        ServerPastelNetwork pastelNet = pastelNetOpt.get();
        if (filterType != null) {
            for (PastelNodeBlockEntity candidate : pastelNet.getLoadedNodes(filterType)) {
                if (!candidate.isRemoved() && candidate.getLevel() instanceof ServerLevel && candidate.isEnabled()) {
                    result.add(candidate);
                }
            }
        } else {
            for (PastelNodeType type : PastelNodeType.values()) {
                for (PastelNodeBlockEntity candidate : pastelNet.getLoadedNodes(type)) {
                    if (!candidate.isRemoved() && candidate.getLevel() instanceof ServerLevel && candidate.isEnabled()) {
                        result.add(candidate);
                    }
                }
            }
        }
        return result;
    }

    /**
     * Finds the RS {@link Network} linked to {@code targetPos} via any adjacent attached Pastel Node
     * (either directly connected to RS or wirelessly linked through a {@link ServerPastelNetwork}).
     */
    public static Optional<Network> findConnectedRsNetworkForBlock(Level level, BlockPos targetPos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        for (Direction dir : Direction.values()) {
            BlockPos nodePos = targetPos.relative(dir);
            if (!serverLevel.isLoaded(nodePos)) {
                continue;
            }
            BlockEntity neighborBe = serverLevel.getBlockEntity(nodePos);
            if (!(neighborBe instanceof PastelNodeBlockEntity pastelNode) || !pastelNode.isEnabled()) {
                continue;
            }
            BlockPos attached = getAttachedPos(pastelNode);
            if (attached == null || !attached.equals(targetPos)) {
                continue;
            }
            // 1. Direct RS connection on this Pastel Node itself
            Optional<Network> direct = getDirectRsNetwork(pastelNode);
            if (direct.isPresent()) {
                return direct;
            }
            // 2. Wireless RS connection through this Pastel Node's ServerPastelNetwork
            Optional<ServerPastelNetwork> pastelNetOpt = pastelNode.getServerNetwork();
            if (pastelNetOpt.isPresent()) {
                ServerPastelNetwork pastelNet = pastelNetOpt.get();
                for (PastelNodeType type : PastelNodeType.values()) {
                    for (PastelNodeBlockEntity peer : pastelNet.getLoadedNodes(type)) {
                        if (!peer.isRemoved()) {
                            Optional<Network> peerRs = getDirectRsNetwork(peer);
                            if (peerRs.isPresent()) {
                                return peerRs;
                            }
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    public static Optional<Network> getDirectRsNetwork(PastelNodeBlockEntity node) {
        if (node instanceof PastelNodeRsHolder holder) {
            PastelNodeRsNetworkNode rsNode = holder.refinedSpectrum$getRsNetworkNode();
            if (rsNode != null && rsNode.isActive() && rsNode.getNetwork() != null) {
                return Optional.of(rsNode.getNetwork());
            }
        }
        return Optional.empty();
    }

    // ===================== FLUID & INK FILTER HELPERS =====================

    public static Set<Fluid> extractFluidFilters(PastelNodeBlockEntity node) {
        Set<Fluid> fluids = new LinkedHashSet<>();
        if (!node.getNodeType().usesFilters() || node.hasEmptyFilter()) {
            return fluids;
        }
        for (ItemStack filterStack : node.getItemFilters()) {
            if (!filterStack.isEmpty()) {
                FluidUtil.getFluidContained(filterStack).ifPresent(fs -> {
                    if (!fs.isEmpty()) {
                        fluids.add(fs.getFluid());
                    }
                });
            }
        }
        return fluids;
    }

    public static boolean acceptsFluid(PastelNodeBlockEntity node, Fluid fluid) {
        Set<Fluid> filterFluids = extractFluidFilters(node);
        return filterFluids.isEmpty() || filterFluids.contains(fluid);
    }

    public static FluidStack toFluidStack(FluidResource fluidRes, int amount) {
        if (amount <= 0) {
            return FluidStack.EMPTY;
        }
        return fluidRes.components().isEmpty()
            ? new FluidStack(fluidRes.fluid(), amount)
            : new FluidStack(BuiltInRegistries.FLUID.wrapAsHolder(fluidRes.fluid()), amount, fluidRes.components());
    }

    public static Set<InkColor> extractInkFilters(PastelNodeBlockEntity node) {
        Set<InkColor> colors = new LinkedHashSet<>();
        if (!node.getNodeType().usesFilters() || node.hasEmptyFilter()) {
            return colors;
        }
        for (ItemStack filterStack : node.getItemFilters()) {
            if (filterStack.isEmpty()) {
                continue;
            }
            InkCapability itemCap = filterStack.getCapability(InkCapabilities.ITEM, null);
            if (itemCap != null) {
                InkStorage s = itemCap.getStorage();
                for (InkColor c : InkColors.ordered()) {
                    if (s.getEnergy(c) > 0L) {
                        colors.add(c);
                    }
                }
            } else {
                ColorRegistry.ITEM_COLORS.getInkColor(filterStack.getItem()).ifPresent(colors::add);
            }
        }
        return colors;
    }

    public static boolean acceptsInk(PastelNodeBlockEntity node, InkColor color) {
        Set<InkColor> filterColors = extractInkFilters(node);
        return filterColors.isEmpty() || filterColors.contains(color);
    }

    // ===================== IMPORTER (SENDER NODE) =====================

    public static void tickImporterNode(ServerLevel level, PastelNodeBlockEntity node, RootStorage rootStorage) {
        if (node.isRemoved() || !node.isEnabled()) {
            return;
        }
        long now = level.getGameTime();
        long lastTick = ((PastelNodeBlockEntityAccessor) node).refinedSpectrum$getLastTransferTick();
        if (now < lastTick + node.getTransferCooldownTicks()) {
            return;
        }
        Direction facing = getNodeFacing(node);
        BlockPos targetPos = getAttachedPos(node);
        if (facing == null || targetPos == null || !level.isLoaded(targetPos)) {
            return;
        }
        BlockEntity targetBe = level.getBlockEntity(targetPos);
        if (isRsOrPastelBlock(targetBe)) {
            return;
        }

        boolean transferred = false;
        int mult = Math.max(1, node.transferMultiplier());

        if (supportsPayload(node, SpectrumPastelPayloadTypes.ITEM)) {
            IItemHandler itemHandler = level.getCapability(Capabilities.ItemHandler.BLOCK, targetPos, facing);
            if (itemHandler != null) {
                int budget = Math.min(64, mult * BASE_ITEM_TRANSFER);
                transferred |= importItems(itemHandler, rootStorage, budget);
            }
        }
        if (supportsPayload(node, SpectrumPastelPayloadTypes.FLUID)) {
            IFluidHandler fluidHandler = level.getCapability(Capabilities.FluidHandler.BLOCK, targetPos, facing);
            if (fluidHandler != null) {
                int budgetMb = Math.min(16_000, mult * BASE_FLUID_TRANSFER_MB);
                transferred |= importFluids(fluidHandler, rootStorage, budgetMb);
            }
        }
        if (supportsPayload(node, SpectrumPastelPayloadTypes.INK)) {
            InkCapability inkCap = level.getCapability(InkCapabilities.BLOCK, targetPos, null);
            if (inkCap != null && inkCap.canDrain(false)) {
                long budgetInk = mult * BASE_INK_TRANSFER;
                transferred |= importInk(inkCap, rootStorage, budgetInk);
            }
        }

        if (transferred) {
            node.markTransferred(true);
            if (node.isSensor()) {
                node.notifySensor();
            }
        }
    }

    private static boolean importItems(IItemHandler handler, RootStorage rootStorage, int maxItems) {
        int remaining = maxItems;
        boolean movedAny = false;
        for (int slot = 0; slot < handler.getSlots() && remaining > 0; slot++) {
            ItemStack simExtracted = handler.extractItem(slot, remaining, true);
            if (simExtracted.isEmpty()) {
                continue;
            }
            ItemResource res = ItemResource.ofItemStack(simExtracted);
            long canInsert = rootStorage.insert(res, simExtracted.getCount(), Action.SIMULATE, PASTEL_ACTOR);
            if (canInsert <= 0L) {
                continue;
            }
            ItemStack extracted = handler.extractItem(slot, (int) Math.min(remaining, canInsert), false);
            if (!extracted.isEmpty()) {
                long inserted = rootStorage.insert(ItemResource.ofItemStack(extracted), extracted.getCount(), Action.EXECUTE, PASTEL_ACTOR);
                if (inserted < extracted.getCount()) {
                    ItemStack overflow = extracted.copyWithCount((int) (extracted.getCount() - inserted));
                    ItemHandlerHelper.insertItemStacked(handler, overflow, false);
                }
                if (inserted > 0L) {
                    remaining -= (int) inserted;
                    movedAny = true;
                }
            }
        }
        return movedAny;
    }

    private static boolean importFluids(IFluidHandler handler, RootStorage rootStorage, int maxMb) {
        int remaining = maxMb;
        boolean movedAny = false;
        for (int tank = 0; tank < handler.getTanks() && remaining > 0; tank++) {
            FluidStack inTank = handler.getFluidInTank(tank);
            if (inTank.isEmpty()) {
                continue;
            }
            FluidStack simDrained = handler.drain(inTank.copyWithAmount(remaining), IFluidHandler.FluidAction.SIMULATE);
            if (simDrained.isEmpty()) {
                continue;
            }
            FluidResource res = new FluidResource(simDrained.getFluid(), simDrained.getComponentsPatch());
            long canInsert = rootStorage.insert(res, simDrained.getAmount(), Action.SIMULATE, PASTEL_ACTOR);
            if (canInsert <= 0L) {
                continue;
            }
            FluidStack drained = handler.drain(
                simDrained.copyWithAmount((int) Math.min(remaining, canInsert)),
                IFluidHandler.FluidAction.EXECUTE
            );
            if (!drained.isEmpty()) {
                FluidResource drainedRes = new FluidResource(drained.getFluid(), drained.getComponentsPatch());
                long inserted = rootStorage.insert(drainedRes, drained.getAmount(), Action.EXECUTE, PASTEL_ACTOR);
                if (inserted < drained.getAmount()) {
                    handler.fill(drained.copyWithAmount((int) (drained.getAmount() - inserted)), IFluidHandler.FluidAction.EXECUTE);
                }
                if (inserted > 0L) {
                    remaining -= (int) inserted;
                    movedAny = true;
                }
            }
        }
        return movedAny;
    }

    private static boolean importInk(InkCapability inkCap, RootStorage rootStorage, long maxInk) {
        InkStorage storage = inkCap.getStorage();
        if (storage.isEmpty()) {
            return false;
        }
        long remaining = maxInk;
        boolean movedAny = false;
        for (InkColor color : InkColors.ordered()) {
            if (remaining <= 0L) {
                break;
            }
            long avail = storage.getEnergy(color);
            if (avail <= 0L) {
                continue;
            }
            long want = Math.min(avail, remaining);
            InkResource res = new InkResource(color);
            long canInsert = rootStorage.insert(res, want, Action.SIMULATE, PASTEL_ACTOR);
            if (canInsert <= 0L) {
                continue;
            }
            long drained = InkStorageUtil.drainInk(storage, color, canInsert);
            if (drained > 0L) {
                long inserted = rootStorage.insert(res, drained, Action.EXECUTE, PASTEL_ACTOR);
                if (inserted < drained) {
                    InkStorageUtil.addInk(storage, color, drained - inserted);
                }
                if (inserted > 0L) {
                    remaining -= inserted;
                    movedAny = true;
                }
            }
        }
        if (movedAny) {
            inkCap.markDirty();
        }
        return movedAny;
    }

    // ===================== EXPORTER (GATHER NODE) =====================

    public static void tickExporterNode(ServerLevel level, PastelNodeBlockEntity node, RootStorage rootStorage) {
        if (node.isRemoved() || !node.isEnabled()) {
            return;
        }
        long now = level.getGameTime();
        long lastTick = ((PastelNodeBlockEntityAccessor) node).refinedSpectrum$getLastTransferTick();
        if (now < lastTick + node.getTransferCooldownTicks()) {
            return;
        }
        Direction facing = getNodeFacing(node);
        BlockPos targetPos = getAttachedPos(node);
        if (facing == null || targetPos == null || !level.isLoaded(targetPos)) {
            return;
        }
        BlockEntity targetBe = level.getBlockEntity(targetPos);
        if (isRsOrPastelBlock(targetBe)) {
            return;
        }

        boolean transferred = false;
        int mult = Math.max(1, node.transferMultiplier());

        if (supportsPayload(node, SpectrumPastelPayloadTypes.ITEM) && !node.hasEmptyFilter()) {
            IItemHandler itemHandler = level.getCapability(Capabilities.ItemHandler.BLOCK, targetPos, facing);
            if (itemHandler != null) {
                int budget = Math.min(64, mult * BASE_ITEM_TRANSFER);
                transferred |= exportItems(node, itemHandler, rootStorage, budget);
            }
        }
        if (supportsPayload(node, SpectrumPastelPayloadTypes.FLUID)) {
            IFluidHandler fluidHandler = level.getCapability(Capabilities.FluidHandler.BLOCK, targetPos, facing);
            if (fluidHandler != null) {
                int budgetMb = Math.min(16_000, mult * BASE_FLUID_TRANSFER_MB);
                transferred |= exportFluids(node, fluidHandler, rootStorage, budgetMb);
            }
        }
        if (supportsPayload(node, SpectrumPastelPayloadTypes.INK)) {
            InkCapability inkCap = level.getCapability(InkCapabilities.BLOCK, targetPos, null);
            if (inkCap != null && inkCap.canFill()) {
                long budgetInk = mult * BASE_INK_TRANSFER;
                transferred |= exportInk(node, inkCap, rootStorage, budgetInk);
            }
        }

        if (transferred) {
            node.markTransferred(true);
            if (node.isSensor()) {
                node.notifySensor();
            }
        }
    }

    private static boolean exportItems(PastelNodeBlockEntity node, IItemHandler target, RootStorage rootStorage, int maxItems) {
        int remaining = maxItems;
        boolean movedAny = false;
        for (ResourceAmount ra : rootStorage.getAll()) {
            if (remaining <= 0) {
                break;
            }
            if (!(ra.resource() instanceof ItemResource itemRes) || ra.amount() <= 0L) {
                continue;
            }
            if (!node.acceptsItem(itemRes.item())) {
                continue;
            }
            int want = (int) Math.min(remaining, Math.min(ra.amount(), itemRes.toItemStack(1).getMaxStackSize()));
            if (want <= 0) {
                continue;
            }
            ItemStack probe = itemRes.toItemStack(want);
            ItemStack leftoverSim = ItemHandlerHelper.insertItemStacked(target, probe, true);
            int canAccept = want - leftoverSim.getCount();
            if (canAccept <= 0) {
                continue;
            }
            long extracted = rootStorage.extract(itemRes, canAccept, Action.EXECUTE, PASTEL_ACTOR);
            if (extracted > 0L) {
                ItemStack leftover = ItemHandlerHelper.insertItemStacked(target, itemRes.toItemStack((int) extracted), false);
                if (!leftover.isEmpty()) {
                    rootStorage.insert(ItemResource.ofItemStack(leftover), leftover.getCount(), Action.EXECUTE, PASTEL_ACTOR);
                }
                int delivered = (int) extracted - leftover.getCount();
                if (delivered > 0) {
                    remaining -= delivered;
                    movedAny = true;
                }
            }
        }
        return movedAny;
    }

    private static boolean exportFluids(PastelNodeBlockEntity node, IFluidHandler target, RootStorage rootStorage, int maxMb) {
        Set<Fluid> filterFluids = extractFluidFilters(node);
        if (filterFluids.isEmpty()) {
            // If no bucket filter is configured on a Fluid Gather Node, top off whichever fluid is already in the target tank
            for (int t = 0; t < target.getTanks(); t++) {
                FluidStack existing = target.getFluidInTank(t);
                if (!existing.isEmpty()) {
                    filterFluids.add(existing.getFluid());
                }
            }
        }
        if (filterFluids.isEmpty()) {
            return false;
        }
        int remaining = maxMb;
        boolean movedAny = false;
        for (ResourceAmount ra : rootStorage.getAll()) {
            if (remaining <= 0) {
                break;
            }
            if (!(ra.resource() instanceof FluidResource fluidRes) || ra.amount() <= 0L) {
                continue;
            }
            if (!filterFluids.contains(fluidRes.fluid())) {
                continue;
            }
            int want = (int) Math.min(remaining, ra.amount());
            FluidStack probe = toFluidStack(fluidRes, want);
            int canFill = target.fill(probe, IFluidHandler.FluidAction.SIMULATE);
            if (canFill <= 0) {
                continue;
            }
            long extracted = rootStorage.extract(fluidRes, canFill, Action.EXECUTE, PASTEL_ACTOR);
            if (extracted > 0L) {
                int filled = target.fill(toFluidStack(fluidRes, (int) extracted), IFluidHandler.FluidAction.EXECUTE);
                if (filled < extracted) {
                    rootStorage.insert(fluidRes, extracted - filled, Action.EXECUTE, PASTEL_ACTOR);
                }
                if (filled > 0) {
                    remaining -= filled;
                    movedAny = true;
                }
            }
        }
        return movedAny;
    }

    private static boolean exportInk(PastelNodeBlockEntity node, InkCapability inkCap, RootStorage rootStorage, long maxInk) {
        InkStorage storage = inkCap.getStorage();
        Set<InkColor> filterColors = extractInkFilters(node);
        long remaining = maxInk;
        boolean movedAny = false;
        for (InkColor color : InkColors.ordered()) {
            if (remaining <= 0L) {
                break;
            }
            if (!filterColors.isEmpty() && !filterColors.contains(color)) {
                continue;
            }
            long room = InkStorageUtil.getSafeRoom(storage, color);
            if (room <= 0L) {
                continue;
            }
            InkResource res = new InkResource(color);
            long want = Math.min(room, remaining);
            long simExtract = rootStorage.extract(res, want, Action.SIMULATE, PASTEL_ACTOR);
            if (simExtract <= 0L) {
                continue;
            }
            long extracted = rootStorage.extract(res, simExtract, Action.EXECUTE, PASTEL_ACTOR);
            if (extracted > 0L) {
                long added = InkStorageUtil.addInk(storage, color, extracted);
                if (added < extracted) {
                    rootStorage.insert(res, extracted - added, Action.EXECUTE, PASTEL_ACTOR);
                }
                if (added > 0L) {
                    remaining -= added;
                    movedAny = true;
                }
            }
        }
        if (movedAny) {
            inkCap.markDirty();
        }
        return movedAny;
    }

    /**
     * Checks whether a block is a valid target for attaching a Pastel Node from RS's perspective
     * (Spectrum crafting blocks + RS network blocks such as Cables, Controllers, Interfaces, Autocrafters).
     */
    public static boolean isValidRsOrSpectrumAttachment(@Nullable BlockEntity be) {
        if (be == null) {
            return false;
        }
        if (SpectrumCraftingHelper.isSupportedMachine(be)
            || be instanceof AbstractNetworkNodeContainerBlockEntity<?>
            || be instanceof InkChargerBlockEntity) {
            return true;
        }
        Level level = be.getLevel();
        if (level != null && !(be instanceof PastelNodeBlockEntity)) {
            return level.getCapability(
                RefinedStorageNeoForgeApi.INSTANCE.getNetworkNodeContainerProviderCapability(),
                be.getBlockPos(),
                null
            ) != null;
        }
        return false;
    }

    public static boolean isColorPicker(@Nullable BlockEntity be) {
        return be instanceof ColorPickerBlockEntity;
    }
}
