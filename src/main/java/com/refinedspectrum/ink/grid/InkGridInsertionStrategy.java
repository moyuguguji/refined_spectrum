package com.refinedspectrum.ink.grid;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.node.grid.GridInsertMode;
import com.refinedmods.refinedstorage.api.network.node.grid.GridOperations;
import com.refinedmods.refinedstorage.common.api.grid.Grid;
import com.refinedmods.refinedstorage.common.api.grid.strategy.GridInsertionStrategy;
import com.refinedspectrum.ink.InkResource;
import com.refinedspectrum.ink.InkResourceType;
import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class InkGridInsertionStrategy implements GridInsertionStrategy {
    private final AbstractContainerMenu menu;
    private final GridOperations gridOperations;

    public InkGridInsertionStrategy(AbstractContainerMenu menu, ServerPlayer player, Grid grid) {
        this.menu = menu;
        this.gridOperations = grid.createOperations(InkResourceType.INSTANCE, player);
    }

    @Override
    public boolean onInsert(GridInsertMode insertMode, boolean tryAlternatives) {
        ItemStack carried = this.menu.getCarried();
        if (carried.isEmpty() || carried.getCount() != 1) {
            return false;
        }
        InkCapability cap = carried.getCapability(InkCapabilities.ITEM, null);
        if (cap == null || !cap.canDrain(false)) {
            return false;
        }
        InkStorage storage = cap.getStorage();
        boolean anyInserted = false;
        for (InkColor color : InkColors.ordered()) {
            long stored = storage.getEnergy(color);
            if (stored <= 0L) {
                continue;
            }
            InkResource inkResource = new InkResource(color);
            this.gridOperations.insert(inkResource, insertMode, (resource, amount, action, source) -> {
                if (!(resource instanceof InkResource targetInk)) {
                    return 0L;
                }
                InkCapability currentCap = this.menu.getCarried().getCapability(InkCapabilities.ITEM, null);
                if (currentCap == null || !currentCap.canDrain(false)) {
                    return 0L;
                }
                InkStorage currentStorage = currentCap.getStorage();
                long avail = currentStorage.getEnergy(targetInk.color());
                long maxToDrain = insertMode == GridInsertMode.SINGLE_RESOURCE
                    ? Math.min(amount, InkResourceType.DEFAULT_FLASK_AMOUNT)
                    : avail;
                long toDrain = Math.min(avail, maxToDrain);
                if (toDrain <= 0L) {
                    return 0L;
                }
                if (action == Action.SIMULATE) {
                    return toDrain;
                }
                long drained = currentStorage.drainEnergy(targetInk.color(), toDrain);
                if (drained > 0L) {
                    currentCap.markDirty();
                    this.menu.setCarried(this.menu.getCarried());
                }
                return drained;
            });
            anyInserted = true;
            if (insertMode == GridInsertMode.SINGLE_RESOURCE) {
                break;
            }
        }
        return anyInserted;
    }

    @Override
    public boolean onTransfer(int slotIndex) {
        // Return false for shift-clicking items so RS's default item transfer handles moving Ink Flasks as items,
        // unless the user clicks directly on the grid with the container on cursor.
        if (slotIndex < 0 || slotIndex >= this.menu.slots.size()) {
            return false;
        }
        Slot slot = this.menu.getSlot(slotIndex);
        if (!slot.hasItem()) {
            return false;
        }
        return false;
    }
}
