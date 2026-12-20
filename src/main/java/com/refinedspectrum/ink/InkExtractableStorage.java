package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.ExtractableStorage;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;

public final class InkExtractableStorage implements ExtractableStorage {
    private final InkCapabilityCache capabilityCache;

    public InkExtractableStorage(InkCapabilityCache capabilityCache) {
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
    public long extract(ResourceKey resource, long amount, Action action, Actor actor) {
        if (amount <= 0L || !(resource instanceof InkResource inkResource)) {
            return 0L;
        }
        return this.capabilityCache.getCapability().map(cap -> {
            if (!cap.canDrain(false)) {
                return 0L;
            }
            InkStorage storage = cap.getStorage();
            InkColor color = inkResource.color();
            long available = storage.getEnergy(color);
            long toDrain = Math.min(amount, available);
            if (toDrain <= 0L) {
                return 0L;
            }
            if (action == Action.SIMULATE) {
                return toDrain;
            }
            long drained = storage.drainEnergy(color, toDrain);
            if (drained > 0L) {
                cap.markDirty();
            }
            return drained;
        }).orElse(0L);
    }
}
