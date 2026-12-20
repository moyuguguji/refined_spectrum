package com.refinedspectrum.upgrade;

import com.refinedmods.refinedstorage.common.Platform;
import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.upgrade.AbstractUpgradeItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class ResonanceUpgradeItem extends AbstractUpgradeItem {
    private static final Component HELP = Component.translatable("item.refined_spectrum.resonance_upgrade.help");

    public ResonanceUpgradeItem() {
        super(new Item.Properties(), RefinedStorageApi.INSTANCE.getUpgradeRegistry(), HELP);
    }

    @Override
    public long getEnergyUsage() {
        return Math.max(16L, Platform.INSTANCE.getConfig().getUpgrade().getSilkTouchUpgradeEnergyUsage());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
