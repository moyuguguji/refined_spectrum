package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.external.ExternalStorageProvider;
import com.refinedmods.refinedstorage.common.api.storage.externalstorage.ExternalStorageProviderFactory;
import java.util.Iterator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

public final class InkExternalStorageProviderFactory implements ExternalStorageProviderFactory {
    @Override
    public ExternalStorageProvider create(ServerLevel level, BlockPos pos, Direction direction) {
        return new Provider(new InkCapabilityCache(level, pos));
    }

    private static final class Provider implements ExternalStorageProvider {
        private final InkCapabilityCache cache;
        private final InkInsertableStorage insertTarget;
        private final InkExtractableStorage extractTarget;

        private Provider(InkCapabilityCache cache) {
            this.cache = cache;
            this.insertTarget = new InkInsertableStorage(cache);
            this.extractTarget = new InkExtractableStorage(cache);
        }

        @Override
        public Iterator<ResourceAmount> iterator() {
            return this.cache.createAmountIterator();
        }

        @Override
        public long extract(ResourceKey resource, long amount, Action action, Actor actor) {
            return this.extractTarget.extract(resource, amount, action, actor);
        }

        @Override
        public long insert(ResourceKey resource, long amount, Action action, Actor actor) {
            return this.insertTarget.insert(resource, amount, action, actor);
        }
    }
}
