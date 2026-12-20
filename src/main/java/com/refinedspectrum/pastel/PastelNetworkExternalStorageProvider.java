package com.refinedspectrum.pastel;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.external.ExternalStorageProvider;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import com.refinedspectrum.ink.InkResource;
import com.refinedspectrum.ink.InkStorageUtil;
import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import de.dafuqs.spectrum.blocks.pastel_network.network.ServerPastelNetwork;
import de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeBlockEntity;
import de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeType;
import de.dafuqs.spectrum.blocks.pastel_network.payloads.SpectrumPastelPayloadTypes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Exposes all Spectrum Pastel Network {@code STORAGE} (read/write), {@code PROVIDER} (extract-only),
 * and {@code INK} nodes reachable from an RS-connected Pastel Node as native RS2 External Storage.
 */
public final class PastelNetworkExternalStorageProvider implements ExternalStorageProvider {
    private final PastelNodeRsNetworkNode owner;

    public PastelNetworkExternalStorageProvider(PastelNodeRsNetworkNode owner) {
        this.owner = owner;
    }

    private List<PastelNodeBlockEntity> collectStorageNodes(boolean includeProviders) {
        Network rsNet = this.owner.getNetwork();
        if (rsNet == null || !this.owner.isActive() || this.owner.getPastelNode().isRemoved()) {
            return List.of();
        }
        PastelNodeNetworkComponent comp = rsNet.getComponent(PastelNodeNetworkComponent.class);
        ServerPastelNetwork pastelNet = this.owner.getPastelNode().getServerNetwork().orElse(null);
        if (comp != null && !comp.isCanonicalLeader(this.owner, pastelNet)) {
            return List.of();
        }
        List<PastelNodeBlockEntity> result = new ArrayList<>();
        result.addAll(PastelNetworkBridge.collectReachableNodes(this.owner, PastelNodeType.STORAGE));
        if (includeProviders) {
            result.addAll(PastelNetworkBridge.collectReachableNodes(this.owner, PastelNodeType.PROVIDER));
        }
        return result;
    }

    @Override
    public Iterator<ResourceAmount> iterator() {
        List<PastelNodeBlockEntity> nodes = this.collectStorageNodes(true);
        if (nodes.isEmpty()) {
            return Collections.emptyIterator();
        }
        List<ResourceAmount> amounts = new ArrayList<>();
        Set<BlockPos> seenItemTargets = new LinkedHashSet<>();
        Set<BlockPos> seenFluidTargets = new LinkedHashSet<>();
        Set<BlockPos> seenInkTargets = new LinkedHashSet<>();

        for (PastelNodeBlockEntity node : nodes) {
            if (!(node.getLevel() instanceof ServerLevel level)) {
                continue;
            }
            Direction facing = PastelNetworkBridge.getNodeFacing(node);
            BlockPos targetPos = PastelNetworkBridge.getAttachedPos(node);
            if (facing == null || targetPos == null || !level.isLoaded(targetPos)) {
                continue;
            }
            BlockEntity targetBe = level.getBlockEntity(targetPos);
            if (PastelNetworkBridge.isRsOrPastelBlock(targetBe)) {
                continue;
            }

            if (PastelNetworkBridge.supportsPayload(node, SpectrumPastelPayloadTypes.ITEM)
                && !PastelNetworkBridge.isExcludedFromGenericItemFluidExternalStorage(targetBe)
                && seenItemTargets.add(targetPos)) {
                IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, targetPos, facing);
                if (handler != null) {
                    boolean filtered = node.getNodeType().usesFilters() && !node.hasEmptyFilter();
                    for (int slot = 0; slot < handler.getSlots(); slot++) {
                        ItemStack stack = handler.getStackInSlot(slot);
                        if (!stack.isEmpty() && (!filtered || node.acceptsItem(stack.getItem()))) {
                            amounts.add(new ResourceAmount(ItemResource.ofItemStack(stack), stack.getCount()));
                        }
                    }
                }
            }

            if (PastelNetworkBridge.supportsPayload(node, SpectrumPastelPayloadTypes.FLUID)
                && !PastelNetworkBridge.isExcludedFromGenericItemFluidExternalStorage(targetBe)
                && seenFluidTargets.add(targetPos)) {
                IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, targetPos, facing);
                if (handler != null) {
                    for (int tank = 0; tank < handler.getTanks(); tank++) {
                        FluidStack fs = handler.getFluidInTank(tank);
                        if (!fs.isEmpty() && PastelNetworkBridge.acceptsFluid(node, fs.getFluid())) {
                            amounts.add(new ResourceAmount(new FluidResource(fs.getFluid(), fs.getComponentsPatch()), fs.getAmount()));
                        }
                    }
                }
            }

            if (PastelNetworkBridge.supportsPayload(node, SpectrumPastelPayloadTypes.INK)
                && seenInkTargets.add(targetPos)) {
                InkCapability inkCap = level.getCapability(InkCapabilities.BLOCK, targetPos, null);
                if (inkCap != null) {
                    InkStorage storage = inkCap.getStorage();
                    for (InkColor color : InkColors.ordered()) {
                        long amt = storage.getEnergy(color);
                        if (amt > 0L && PastelNetworkBridge.acceptsInk(node, color)) {
                            amounts.add(new ResourceAmount(new InkResource(color), amt));
                        }
                    }
                }
            }
        }
        return amounts.iterator();
    }

    @Override
    public long insert(ResourceKey resource, long amount, Action action, Actor actor) {
        if (amount <= 0L) {
            return 0L;
        }
        // Only STORAGE nodes accept insertions (PROVIDER nodes are extract-only!)
        List<PastelNodeBlockEntity> storageNodes = this.collectStorageNodes(false);
        if (storageNodes.isEmpty()) {
            return 0L;
        }
        long remaining = amount;

        if (resource instanceof ItemResource itemRes) {
            for (PastelNodeBlockEntity node : storageNodes) {
                if (remaining <= 0L) {
                    break;
                }
                if (!PastelNetworkBridge.supportsPayload(node, SpectrumPastelPayloadTypes.ITEM)
                    || !(node.getLevel() instanceof ServerLevel level)) {
                    continue;
                }
                if (node.getNodeType().usesFilters() && !node.hasEmptyFilter() && !node.acceptsItem(itemRes.item())) {
                    continue;
                }
                Direction facing = PastelNetworkBridge.getNodeFacing(node);
                BlockPos targetPos = PastelNetworkBridge.getAttachedPos(node);
                if (facing == null || targetPos == null || !level.isLoaded(targetPos)) {
                    continue;
                }
                BlockEntity targetBe = level.getBlockEntity(targetPos);
                if (PastelNetworkBridge.isRsOrPastelBlock(targetBe)
                    || PastelNetworkBridge.isExcludedFromGenericItemFluidExternalStorage(targetBe)) {
                    continue;
                }
                IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, targetPos, facing);
                if (handler == null) {
                    continue;
                }
                boolean simulate = action == Action.SIMULATE;
                int maxStack = Math.max(1, itemRes.toItemStack(1).getMaxStackSize());
                while (remaining > 0L) {
                    int batch = (int) Math.min(remaining, maxStack);
                    ItemStack leftover = ItemHandlerHelper.insertItemStacked(handler, itemRes.toItemStack(batch), simulate);
                    int inserted = batch - leftover.getCount();
                    if (inserted <= 0) {
                        break;
                    }
                    remaining -= inserted;
                    if (simulate) {
                        break;
                    }
                }
            }
            return amount - remaining;
        }

        if (resource instanceof FluidResource fluidRes) {
            for (PastelNodeBlockEntity node : storageNodes) {
                if (remaining <= 0L) {
                    break;
                }
                if (!PastelNetworkBridge.supportsPayload(node, SpectrumPastelPayloadTypes.FLUID)
                    || !(node.getLevel() instanceof ServerLevel level)) {
                    continue;
                }
                if (!PastelNetworkBridge.acceptsFluid(node, fluidRes.fluid())) {
                    continue;
                }
                Direction facing = PastelNetworkBridge.getNodeFacing(node);
                BlockPos targetPos = PastelNetworkBridge.getAttachedPos(node);
                if (facing == null || targetPos == null || !level.isLoaded(targetPos)) {
                    continue;
                }
                BlockEntity targetBe = level.getBlockEntity(targetPos);
                if (PastelNetworkBridge.isRsOrPastelBlock(targetBe)
                    || PastelNetworkBridge.isExcludedFromGenericItemFluidExternalStorage(targetBe)) {
                    continue;
                }
                IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, targetPos, facing);
                if (handler == null) {
                    continue;
                }
                int toFill = (int) Math.min(remaining, Integer.MAX_VALUE);
                FluidStack fs = PastelNetworkBridge.toFluidStack(fluidRes, toFill);
                int filled = handler.fill(fs, action == Action.EXECUTE ? IFluidHandler.FluidAction.EXECUTE : IFluidHandler.FluidAction.SIMULATE);
                remaining -= filled;
            }
            return amount - remaining;
        }

        if (resource instanceof InkResource inkRes) {
            for (PastelNodeBlockEntity node : storageNodes) {
                if (remaining <= 0L) {
                    break;
                }
                if (!PastelNetworkBridge.supportsPayload(node, SpectrumPastelPayloadTypes.INK)
                    || !(node.getLevel() instanceof ServerLevel level)) {
                    continue;
                }
                if (!PastelNetworkBridge.acceptsInk(node, inkRes.color())) {
                    continue;
                }
                BlockPos targetPos = PastelNetworkBridge.getAttachedPos(node);
                if (targetPos == null || !level.isLoaded(targetPos)) {
                    continue;
                }
                BlockEntity targetBe = level.getBlockEntity(targetPos);
                if (PastelNetworkBridge.isRsOrPastelBlock(targetBe)) {
                    continue;
                }
                InkCapability inkCap = level.getCapability(InkCapabilities.BLOCK, targetPos, null);
                if (inkCap == null || !inkCap.canFill()) {
                    continue;
                }
                InkStorage storage = inkCap.getStorage();
                long room = InkStorageUtil.getSafeRoom(storage, inkRes.color());
                long toAdd = Math.min(remaining, room);
                if (toAdd <= 0L) {
                    continue;
                }
                if (action == Action.EXECUTE) {
                    long added = InkStorageUtil.addInk(storage, inkRes.color(), toAdd);
                    if (added > 0L) {
                        inkCap.markDirty();
                        remaining -= added;
                    }
                } else {
                    remaining -= toAdd;
                }
            }
            return amount - remaining;
        }

        return 0L;
    }

    @Override
    public long extract(ResourceKey resource, long amount, Action action, Actor actor) {
        if (amount <= 0L) {
            return 0L;
        }
        // Both STORAGE and PROVIDER nodes allow extraction!
        List<PastelNodeBlockEntity> nodes = this.collectStorageNodes(true);
        if (nodes.isEmpty()) {
            return 0L;
        }
        long remaining = amount;

        if (resource instanceof ItemResource itemRes) {
            ItemStack targetTemplate = itemRes.toItemStack(1);
            for (PastelNodeBlockEntity node : nodes) {
                if (remaining <= 0L) {
                    break;
                }
                if (!PastelNetworkBridge.supportsPayload(node, SpectrumPastelPayloadTypes.ITEM)
                    || !(node.getLevel() instanceof ServerLevel level)) {
                    continue;
                }
                if (node.getNodeType().usesFilters() && !node.hasEmptyFilter() && !node.acceptsItem(itemRes.item())) {
                    continue;
                }
                Direction facing = PastelNetworkBridge.getNodeFacing(node);
                BlockPos targetPos = PastelNetworkBridge.getAttachedPos(node);
                if (facing == null || targetPos == null || !level.isLoaded(targetPos)) {
                    continue;
                }
                BlockEntity targetBe = level.getBlockEntity(targetPos);
                if (PastelNetworkBridge.isRsOrPastelBlock(targetBe)
                    || PastelNetworkBridge.isExcludedFromGenericItemFluidExternalStorage(targetBe)) {
                    continue;
                }
                IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, targetPos, facing);
                if (handler == null) {
                    continue;
                }
                boolean simulate = action == Action.SIMULATE;
                for (int slot = 0; slot < handler.getSlots() && remaining > 0L; slot++) {
                    ItemStack inSlot = handler.getStackInSlot(slot);
                    if (!inSlot.isEmpty() && ItemStack.isSameItemSameComponents(inSlot, targetTemplate)) {
                        int want = (int) Math.min(remaining, inSlot.getCount());
                        ItemStack extracted = handler.extractItem(slot, want, simulate);
                        remaining -= extracted.getCount();
                    }
                }
            }
            return amount - remaining;
        }

        if (resource instanceof FluidResource fluidRes) {
            for (PastelNodeBlockEntity node : nodes) {
                if (remaining <= 0L) {
                    break;
                }
                if (!PastelNetworkBridge.supportsPayload(node, SpectrumPastelPayloadTypes.FLUID)
                    || !(node.getLevel() instanceof ServerLevel level)) {
                    continue;
                }
                if (!PastelNetworkBridge.acceptsFluid(node, fluidRes.fluid())) {
                    continue;
                }
                Direction facing = PastelNetworkBridge.getNodeFacing(node);
                BlockPos targetPos = PastelNetworkBridge.getAttachedPos(node);
                if (facing == null || targetPos == null || !level.isLoaded(targetPos)) {
                    continue;
                }
                BlockEntity targetBe = level.getBlockEntity(targetPos);
                if (PastelNetworkBridge.isRsOrPastelBlock(targetBe)
                    || PastelNetworkBridge.isExcludedFromGenericItemFluidExternalStorage(targetBe)) {
                    continue;
                }
                IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, targetPos, facing);
                if (handler == null) {
                    continue;
                }
                int want = (int) Math.min(remaining, Integer.MAX_VALUE);
                FluidStack drained = handler.drain(
                    PastelNetworkBridge.toFluidStack(fluidRes, want),
                    action == Action.EXECUTE ? IFluidHandler.FluidAction.EXECUTE : IFluidHandler.FluidAction.SIMULATE
                );
                remaining -= drained.getAmount();
            }
            return amount - remaining;
        }

        if (resource instanceof InkResource inkRes) {
            for (PastelNodeBlockEntity node : nodes) {
                if (remaining <= 0L) {
                    break;
                }
                if (!PastelNetworkBridge.supportsPayload(node, SpectrumPastelPayloadTypes.INK)
                    || !(node.getLevel() instanceof ServerLevel level)) {
                    continue;
                }
                if (!PastelNetworkBridge.acceptsInk(node, inkRes.color())) {
                    continue;
                }
                BlockPos targetPos = PastelNetworkBridge.getAttachedPos(node);
                if (targetPos == null || !level.isLoaded(targetPos)) {
                    continue;
                }
                BlockEntity targetBe = level.getBlockEntity(targetPos);
                if (PastelNetworkBridge.isRsOrPastelBlock(targetBe)) {
                    continue;
                }
                InkCapability inkCap = level.getCapability(InkCapabilities.BLOCK, targetPos, null);
                if (inkCap == null || !inkCap.canDrain(false)) {
                    continue;
                }
                InkStorage storage = inkCap.getStorage();
                long avail = storage.getEnergy(inkRes.color());
                long toDrain = Math.min(remaining, avail);
                if (toDrain <= 0L) {
                    continue;
                }
                if (action == Action.EXECUTE) {
                    long drained = InkStorageUtil.drainInk(storage, inkRes.color(), toDrain);
                    if (drained > 0L) {
                        inkCap.markDirty();
                        remaining -= drained;
                    }
                } else {
                    remaining -= toDrain;
                }
            }
            return amount - remaining;
        }

        return 0L;
    }
}
