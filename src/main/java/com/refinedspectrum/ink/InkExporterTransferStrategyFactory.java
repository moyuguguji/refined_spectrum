package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.api.network.impl.node.exporter.ExporterTransferStrategyImpl;
import com.refinedmods.refinedstorage.api.network.impl.node.exporter.MissingResourcesListeningExporterTransferStrategy;
import com.refinedmods.refinedstorage.api.network.impl.node.exporter.MissingResourcesListeningExporterTransferStrategy.OnMissingResources;
import com.refinedmods.refinedstorage.api.network.node.exporter.ExporterTransferStrategy;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.common.api.exporter.ExporterTransferStrategyFactory;
import com.refinedmods.refinedstorage.common.api.storage.root.FuzzyRootStorage;
import com.refinedmods.refinedstorage.common.api.upgrade.UpgradeState;
import com.refinedmods.refinedstorage.common.content.Items;
import com.refinedmods.refinedstorage.common.exporter.ExporterTransferQuotaProvider;
import java.util.function.ToLongFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

public final class InkExporterTransferStrategyFactory implements ExporterTransferStrategyFactory {
    @Override
    public Class<? extends ResourceKey> getResourceType() {
        return InkResource.class;
    }

    @Override
    public ExporterTransferStrategy create(ServerLevel level, BlockPos pos, Direction direction, UpgradeState upgradeState, boolean fuzzyMode) {
        InkCapabilityCache cache = new InkCapabilityCache(level, pos);
        InkInsertableStorage destination = new InkInsertableStorage(cache);
        long singleAmount = upgradeState.has(Items.INSTANCE.getStackUpgrade()) ? 64_000L : 1_000L;
        ExporterTransferStrategy strategy = createStrategy(
            fuzzyMode,
            destination,
            new ExporterTransferQuotaProvider(singleAmount, upgradeState, destination::getAmount, true)
        );
        if (upgradeState.has(Items.INSTANCE.getAutocraftingUpgrade())) {
            return new MissingResourcesListeningExporterTransferStrategy(
                strategy,
                OnMissingResources.scheduleAutocrafting(
                    new ExporterTransferQuotaProvider(singleAmount, upgradeState, destination::getAmount, false)
                )
            );
        }
        return strategy;
    }

    private static ExporterTransferStrategy createStrategy(
        boolean fuzzyMode,
        InkInsertableStorage destination,
        ToLongFunction<ResourceKey> quotaProvider
    ) {
        return fuzzyMode
            ? new ExporterTransferStrategyImpl(destination, quotaProvider, FuzzyRootStorage.expander())
            : new ExporterTransferStrategyImpl(destination, quotaProvider);
    }
}
