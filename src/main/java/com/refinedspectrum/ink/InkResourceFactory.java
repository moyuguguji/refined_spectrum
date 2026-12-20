package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceFactory;
import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;

public enum InkResourceFactory implements ResourceFactory {
    INSTANCE;

    @Override
    public Optional<ResourceAmount> create(ItemStack stack) {
        InkCapability cap = stack.getCapability(InkCapabilities.ITEM, null);
        if (cap == null) {
            return Optional.empty();
        }
        InkStorage storage = cap.getStorage();
        for (InkColor color : InkColors.ordered()) {
            long stored = storage.getEnergy(color);
            if (stored > 0L) {
                return Optional.of(new ResourceAmount(new InkResource(color), stored));
            }
        }
        return Optional.empty();
    }

    @Override
    public boolean isValid(ResourceKey resourceKey) {
        return resourceKey instanceof InkResource;
    }
}
