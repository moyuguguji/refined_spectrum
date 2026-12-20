package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceContainerInsertStrategy;
import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;

public final class InkResourceContainerInsertStrategy implements ResourceContainerInsertStrategy {
    @Override
    public Optional<InsertResult> insert(ItemStack container, ResourceAmount resourceAmount) {
        if (!(resourceAmount.resource() instanceof InkResource inkResource)) {
            return Optional.empty();
        }
        ItemStack copy = container.copyWithCount(1);
        InkCapability cap = copy.getCapability(InkCapabilities.ITEM, null);
        if (cap == null || !cap.canFill()) {
            return Optional.empty();
        }
        InkStorage storage = cap.getStorage();
        InkColor color = inkResource.color();
        if (!storage.accepts(color)) {
            return Optional.empty();
        }
        long room = InkStorageUtil.getSafeRoom(storage, color);
        long toAdd = Math.min(resourceAmount.amount(), room);
        if (toAdd <= 0L) {
            return Optional.empty();
        }
        long added = InkStorageUtil.addInk(storage, color, toAdd);
        if (added <= 0L) {
            return Optional.empty();
        }
        cap.markDirty();
        return Optional.of(new InsertResult(copy, added));
    }

    @Override
    public Optional<ConversionInfo> getConversionInfo(ResourceKey resource, ItemStack carriedStack) {
        if (!(resource instanceof InkResource inkResource)) {
            return Optional.empty();
        }
        ItemStack copy = carriedStack.copyWithCount(1);
        InkCapability cap = copy.getCapability(InkCapabilities.ITEM, null);
        if (cap == null || !cap.canFill()) {
            return Optional.empty();
        }
        InkStorage storage = cap.getStorage();
        InkColor color = inkResource.color();
        long room = InkStorageUtil.getSafeRoom(storage, color);
        if (room <= 0L) {
            return Optional.empty();
        }
        long added = InkStorageUtil.addInk(storage, color, Math.min(room, InkResourceType.DEFAULT_FLASK_AMOUNT));
        if (added <= 0L) {
            return Optional.empty();
        }
        cap.markDirty();
        return Optional.of(new ConversionInfo(carriedStack, copy));
    }
}
