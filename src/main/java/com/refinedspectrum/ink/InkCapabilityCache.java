package com.refinedspectrum.ink;

import com.google.common.collect.AbstractIterator;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;

public final class InkCapabilityCache {
    private final BlockCapabilityCache<InkCapability, Void> cache;

    public InkCapabilityCache(ServerLevel level, BlockPos pos) {
        this.cache = BlockCapabilityCache.create(InkCapabilities.BLOCK, level, pos, null);
    }

    public Optional<InkCapability> getCapability() {
        return Optional.ofNullable(this.cache.getCapability());
    }

    public Iterator<ResourceAmount> createAmountIterator() {
        return this.getCapability().<Iterator<ResourceAmount>>map(cap -> {
            InkStorage storage = cap.getStorage();
            List<InkColor> colors = com.google.common.collect.Lists.newArrayList(InkColors.ordered());
            return new AbstractIterator<>() {
                private int index;

                @Nullable
                @Override
                protected ResourceAmount computeNext() {
                    while (this.index < colors.size()) {
                        InkColor color = colors.get(this.index++);
                        long amount = storage.getEnergy(color);
                        if (amount > 0L) {
                            return new ResourceAmount(new InkResource(color), amount);
                        }
                    }
                    return this.endOfData();
                }
            };
        }).orElse(Collections.emptyIterator());
    }

    public Iterator<ResourceKey> createIterator() {
        return this.getCapability().<Iterator<ResourceKey>>map(cap -> {
            InkStorage storage = cap.getStorage();
            List<InkColor> colors = com.google.common.collect.Lists.newArrayList(InkColors.ordered());
            return new AbstractIterator<>() {
                private int index;

                @Nullable
                @Override
                protected ResourceKey computeNext() {
                    while (this.index < colors.size()) {
                        InkColor color = colors.get(this.index++);
                        if (storage.getEnergy(color) > 0L) {
                            return new InkResource(color);
                        }
                    }
                    return this.endOfData();
                }
            };
        }).orElse(Collections.emptyIterator());
    }
}
