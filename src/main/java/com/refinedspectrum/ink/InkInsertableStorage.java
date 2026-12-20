package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.InsertableStorage;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;

public final class InkInsertableStorage implements InsertableStorage {
    private final InkCapabilityCache capabilityCache;

    public InkInsertableStorage(InkCapabilityCache capabilityCache) {
        this.capabilityCache = capabilityCache;
    }

    public long getAmount(ResourceKey resource) {
        if (!(resource instanceof InkResource inkResource)) {
            return 0L;
        }
        return this.capabilityCache.getCapability()
            .map(cap -> cap.getStorage().getEnergy(inkResource.color()))
            .orElse(0L);
    }

    @Override
    public long insert(ResourceKey resource, long amount, Action action, Actor actor) {
        if (amount <= 0L || !(resource instanceof InkResource inkResource)) {
            return 0L;
        }
        return this.capabilityCache.getCapability().map(cap -> {
            if (!cap.canFill()) {
                return 0L;
            }
            InkStorage storage = cap.getStorage();
            InkColor color = inkResource.color();
            if (!storage.accepts(color)) {
                return 0L;
            }
            long room = InkStorageUtil.getSafeRoom(storage, color);
            long toAdd = Math.min(amount, room);
            if (toAdd <= 0L) {
                return 0L;
            }
            if (action == Action.SIMULATE) {
                return toAdd;
            }
            long added = InkStorageUtil.addInk(storage, color, toAdd);
            if (added > 0L) {
                cap.markDirty();
            }
            return added;
        }).orElse(0L);
    }
}
