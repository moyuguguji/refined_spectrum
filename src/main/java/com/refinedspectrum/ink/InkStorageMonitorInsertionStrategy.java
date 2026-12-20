package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedmods.refinedstorage.common.api.storagemonitor.StorageMonitorInsertionStrategy;
import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;

public final class InkStorageMonitorInsertionStrategy implements StorageMonitorInsertionStrategy {
    @Override
    public Optional<ItemStack> insert(ResourceKey configuredResource, ItemStack stack, Actor actor, Network network) {
        if (!(configuredResource instanceof InkResource configuredInk) || stack.getCount() != 1) {
            return Optional.empty();
        }
        ItemStack modified = stack.copy();
        InkCapability cap = modified.getCapability(InkCapabilities.ITEM, null);
        if (cap == null || !cap.canDrain(false)) {
            return Optional.empty();
        }
        InkStorage storage = cap.getStorage();
        InkColor color = configuredInk.color();
        long available = storage.getEnergy(color);
        if (available <= 0L) {
            return Optional.empty();
        }
        RootStorage rootStorage = network.getComponent(StorageNetworkComponent.class);
        long simulated = rootStorage.insert(configuredInk, available, Action.SIMULATE, actor);
        if (simulated <= 0L) {
            return Optional.empty();
        }
        long drained = storage.drainEnergy(color, simulated);
        if (drained <= 0L) {
            return Optional.empty();
        }
        cap.markDirty();
        rootStorage.insert(configuredInk, drained, Action.EXECUTE, actor);
        return Optional.of(modified);
    }
}
