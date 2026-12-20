package com.refinedspectrum.ink.storage;

import com.refinedmods.refinedstorage.common.api.storage.AbstractStorageContainerItem;
import com.refinedmods.refinedstorage.common.api.storage.SerializableStorage;
import com.refinedmods.refinedstorage.common.api.storage.StorageContainerItemHelper;
import com.refinedmods.refinedstorage.common.api.storage.StorageRepository;
import com.refinedmods.refinedstorage.common.api.support.HelpTooltipComponent;
import com.refinedmods.refinedstorage.common.content.Items;
import com.refinedmods.refinedstorage.common.storage.StorageVariant;
import com.refinedmods.refinedstorage.common.storage.UpgradeableStorageContainer;
import com.refinedspectrum.content.ModItems;
import com.refinedspectrum.ink.InkAmountFormatter;
import com.refinedspectrum.ink.InkResourceType;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class InkStorageDiskItem extends AbstractStorageContainerItem implements UpgradeableStorageContainer {
    private static final Component CREATIVE_HELP = Component.translatable("item.refined_spectrum.creative_ink_storage_disk.help");

    private final InkStorageVariant variant;
    private final Component helpText;

    public InkStorageDiskItem(StorageContainerItemHelper helper, InkStorageVariant variant) {
        super(new Item.Properties().stacksTo(1).fireResistant(), helper);
        this.variant = variant;
        this.helpText = variant.getCapacity() == null
            ? CREATIVE_HELP
            : Component.translatable("item.refined_spectrum.ink_storage_disk.help", InkAmountFormatter.format(variant.getCapacity()));
    }

    @Nullable
    @Override
    protected Long getCapacity() {
        return this.variant.getCapacity();
    }

    @Override
    protected String formatAmount(long amount) {
        return InkAmountFormatter.format(amount);
    }

    @Override
    protected SerializableStorage createStorage(StorageRepository storageRepository) {
        return InkResourceType.STORAGE_TYPE.create(this.variant.getCapacity(), storageRepository::markAsChanged);
    }

    @Override
    protected ItemStack createPrimaryDisassemblyByproduct(int count) {
        return new ItemStack(Items.INSTANCE.getStorageHousing(), count);
    }

    @Nullable
    @Override
    protected ItemStack createSecondaryDisassemblyByproduct(int count) {
        return this.variant == InkStorageVariant.CREATIVE
            ? null
            : new ItemStack(ModItems.getInkStoragePart(this.variant), count);
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(new HelpTooltipComponent(this.helpText));
    }

    @Override
    public StorageVariant getVariant() {
        return this.variant;
    }

    @Override
    public void transferTo(ItemStack from, ItemStack to) {
        this.helper.markAsToTransfer(from, to);
    }
}
