package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSink;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.common.api.autocrafting.PatternProviderExternalPatternSinkFactory;
import com.refinedmods.refinedstorage.common.api.autocrafting.PlatformPatternProviderExternalPatternSink;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

public final class InkPatternProviderExternalPatternSinkFactory implements PatternProviderExternalPatternSinkFactory {
    @Override
    public PlatformPatternProviderExternalPatternSink create(ServerLevel level, BlockPos pos, Direction direction) {
        return new Sink(new InkCapabilityCache(level, pos));
    }

    private static final class Sink implements PlatformPatternProviderExternalPatternSink {
        private final InkCapabilityCache cache;

        private Sink(InkCapabilityCache cache) {
            this.cache = cache;
        }

        @Override
        public ExternalPatternSink.Result accept(Collection<ResourceAmount> resources, Action action) {
            return this.cache.getCapability()
                .map(cap -> acceptInto(resources, action, cap))
                .orElse(ExternalPatternSink.Result.SKIPPED);
        }

        private static ExternalPatternSink.Result acceptInto(
            Collection<ResourceAmount> resources,
            Action action,
            InkCapability cap
        ) {
            if (!cap.canFill()) {
                return ExternalPatternSink.Result.REJECTED;
            }
            InkStorage storage = cap.getStorage();
            for (ResourceAmount ra : resources) {
                if (ra.resource() instanceof InkResource inkRes) {
                    InkColor color = inkRes.color();
                    if (InkStorageUtil.getSafeRoom(storage, color) < ra.amount()) {
                        return ExternalPatternSink.Result.REJECTED;
                    }
                }
            }
            if (action == Action.EXECUTE) {
                boolean changed = false;
                for (ResourceAmount ra : resources) {
                    if (ra.resource() instanceof InkResource inkRes) {
                        long added = InkStorageUtil.addInk(storage, inkRes.color(), ra.amount());
                        if (added > 0L) {
                            changed = true;
                        }
                    }
                }
                if (changed) {
                    cap.markDirty();
                }
            }
            return ExternalPatternSink.Result.ACCEPTED;
        }

        @Override
        public boolean isEmpty() {
            return this.cache.getCapability()
                .map(cap -> cap.getStorage().isEmpty())
                .orElse(true);
        }

        @Override
        public boolean applies(ResourceKey resource) {
            return resource instanceof InkResource;
        }
    }
}
