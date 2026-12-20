package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.impl.node.importer.ImporterSource;
import com.refinedmods.refinedstorage.api.network.impl.node.importer.ImporterTransferStrategyImpl;
import com.refinedmods.refinedstorage.api.network.node.importer.ImporterTransferStrategy;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.common.api.importer.ImporterTransferStrategyFactory;
import com.refinedmods.refinedstorage.common.api.upgrade.UpgradeState;
import com.refinedmods.refinedstorage.common.content.Items;
import com.refinedmods.refinedstorage.common.importer.ImporterTransferQuotaProvider;
import java.util.Iterator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

public final class InkImporterTransferStrategyFactory implements ImporterTransferStrategyFactory {
    @Override
    public ImporterTransferStrategy create(ServerLevel level, BlockPos pos, Direction direction, UpgradeState upgradeState) {
        InkSource source = new InkSource(new InkCapabilityCache(level, pos));
        long singleAmount = upgradeState.has(Items.INSTANCE.getStackUpgrade()) ? 64_000L : 1_000L;
        ImporterTransferQuotaProvider quotaProvider = new ImporterTransferQuotaProvider(singleAmount, upgradeState, source::getAmount);
        return new ImporterTransferStrategyImpl(source, quotaProvider);
    }

    private static final class InkSource implements ImporterSource {
        private final InkCapabilityCache cache;
        private final InkInsertableStorage insertTarget;
        private final InkExtractableStorage extractTarget;

        private InkSource(InkCapabilityCache cache) {
            this.cache = cache;
            this.insertTarget = new InkInsertableStorage(cache);
            this.extractTarget = new InkExtractableStorage(cache);
        }

        public long getAmount(ResourceKey resource) {
            return this.extractTarget.getAmount(resource);
        }

        @Override
        public Iterator<ResourceKey> getResources() {
            return this.cache.createIterator();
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
