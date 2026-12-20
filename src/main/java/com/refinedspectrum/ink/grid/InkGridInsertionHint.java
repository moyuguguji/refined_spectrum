package com.refinedspectrum.ink.grid;

import com.refinedmods.refinedstorage.common.api.RefinedStorageClientApi;
import com.refinedmods.refinedstorage.common.api.grid.GridInsertionHint;
import com.refinedmods.refinedstorage.common.support.tooltip.MouseClientTooltipComponent;
import com.refinedspectrum.ink.InkResource;
import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import java.util.Optional;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.item.ItemStack;

public final class InkGridInsertionHint implements GridInsertionHint {
    @Override
    public Optional<ClientTooltipComponent> getHint(ItemStack stack) {
        if (stack.isEmpty() || stack.getCount() != 1) {
            return Optional.empty();
        }
        InkCapability cap = stack.getCapability(InkCapabilities.ITEM, null);
        if (cap == null || !cap.canDrain(false)) {
            return Optional.empty();
        }
        InkStorage storage = cap.getStorage();
        for (InkColor color : InkColors.ordered()) {
            long stored = storage.getEnergy(color);
            if (stored > 0L) {
                InkResource inkResource = new InkResource(color);
                String formatted = RefinedStorageClientApi.INSTANCE.getResourceRendering(InkResource.class).formatAmount(stored);
                return Optional.of(MouseClientTooltipComponent.resource(MouseClientTooltipComponent.Type.RIGHT, inkResource, formatted));
            }
        }
        return Optional.empty();
    }
}
