package com.refinedspectrum.ink.grid;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.node.grid.GridExtractMode;
import com.refinedmods.refinedstorage.api.network.node.grid.GridOperations;
import com.refinedmods.refinedstorage.common.api.grid.Grid;
import com.refinedmods.refinedstorage.common.api.grid.strategy.GridExtractionStrategy;
import com.refinedmods.refinedstorage.common.api.support.resource.PlatformResourceKey;
import com.refinedspectrum.ink.InkResource;
import com.refinedspectrum.ink.InkResourceType;
import com.refinedspectrum.ink.InkStorageUtil;
import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import de.dafuqs.spectrum.items.ink.InkFlaskItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/**
 * Allows charging any Spectrum Ink-capable item (Ink Flasks, Ink Assortments, Palettes, Ink-powered tools/weapons/trinkets)
 * directly in the Refined Storage Grid by clicking on stored Ink, or automatically filling an empty Ink Flask from the
 * player's inventory when clicking with an empty cursor.
 */
public final class InkGridExtractionStrategy implements GridExtractionStrategy {
    private final AbstractContainerMenu menu;
    private final ServerPlayer player;
    private final GridOperations gridOperations;

    public InkGridExtractionStrategy(AbstractContainerMenu menu, ServerPlayer player, Grid grid) {
        this.menu = menu;
        this.player = player;
        this.gridOperations = grid.createOperations(InkResourceType.INSTANCE, player);
    }

    @Override
    public boolean onExtract(PlatformResourceKey resource, GridExtractMode extractMode, boolean cursor) {
        if (!(resource instanceof InkResource inkResource)) {
            return false;
        }
        ItemStack carried = this.menu.getCarried();
        if (!carried.isEmpty()) {
            return this.chargeCarriedItem(inkResource, extractMode, carried);
        }
        return this.fillFlaskFromInventory(inkResource, extractMode, cursor);
    }

    private boolean chargeCarriedItem(InkResource inkResource, GridExtractMode extractMode, ItemStack carried) {
        if (carried.getCount() != 1) {
            return false;
        }
        InkCapability cap = carried.getCapability(InkCapabilities.ITEM, null);
        if (cap == null || !cap.canFill()) {
            return false;
        }
        InkColor color = inkResource.color();
        InkStorage probe = cap.getStorage();
        if (InkStorageUtil.getSafeRoom(probe, color) <= 0L) {
            return false;
        }
        this.gridOperations.extract(inkResource, GridExtractMode.ENTIRE_RESOURCE, (res, amount, action, source) -> {
            if (!(res instanceof InkResource targetInk)) {
                return 0L;
            }
            ItemStack currentCarried = this.menu.getCarried();
            InkCapability currentCap = currentCarried.getCapability(InkCapabilities.ITEM, null);
            if (currentCap == null || !currentCap.canFill()) {
                return 0L;
            }
            InkStorage storage = currentCap.getStorage();
            long room = InkStorageUtil.getSafeRoom(storage, targetInk.color());
            if (room <= 0L) {
                return 0L;
            }
            long desired = extractMode == GridExtractMode.HALF_RESOURCE
                ? Math.max(1L, room / 2L)
                : room;
            long toFill = Math.min(amount, desired);
            if (toFill <= 0L) {
                return 0L;
            }
            if (action == Action.SIMULATE) {
                return toFill;
            }
            long added = InkStorageUtil.addInk(storage, targetInk.color(), toFill);
            if (added > 0L) {
                currentCap.markDirty();
                this.menu.setCarried(currentCarried);
            }
            return added;
        });
        return true;
    }

    private boolean fillFlaskFromInventory(InkResource inkResource, GridExtractMode extractMode, boolean toCursor) {
        Inventory inventory = this.player.getInventory();
        int foundSlot = -1;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof InkFlaskItem) {
                ItemStack single = stack.copyWithCount(1);
                InkCapability cap = single.getCapability(InkCapabilities.ITEM, null);
                if (cap != null && cap.canFill() && cap.getStorage().isEmpty() && InkStorageUtil.getSafeRoom(cap.getStorage(), inkResource.color()) > 0L) {
                    foundSlot = i;
                    break;
                }
            }
        }
        if (foundSlot < 0) {
            return false;
        }
        final int targetSlot = foundSlot;
        ItemStack template = inventory.getItem(targetSlot).copyWithCount(1);
        this.gridOperations.extract(inkResource, GridExtractMode.ENTIRE_RESOURCE, (res, amount, action, source) -> {
            if (!(res instanceof InkResource targetInk)) {
                return 0L;
            }
            ItemStack candidate = template.copy();
            InkCapability cap = candidate.getCapability(InkCapabilities.ITEM, null);
            if (cap == null || !cap.canFill()) {
                return 0L;
            }
            InkStorage storage = cap.getStorage();
            long room = InkStorageUtil.getSafeRoom(storage, targetInk.color());
            long desired = extractMode == GridExtractMode.HALF_RESOURCE ? Math.max(1L, room / 2L) : room;
            long toFill = Math.min(amount, desired);
            if (toFill <= 0L) {
                return 0L;
            }
            if (action == Action.SIMULATE) {
                return toFill;
            }
            long added = InkStorageUtil.addInk(storage, targetInk.color(), toFill);
            if (added <= 0L) {
                return 0L;
            }
            cap.markDirty();
            inventory.removeItem(targetSlot, 1);
            if (toCursor && this.menu.getCarried().isEmpty()) {
                this.menu.setCarried(candidate);
            } else if (!inventory.add(candidate)) {
                this.player.drop(candidate, false);
            }
            return added;
        });
        return true;
    }
}
