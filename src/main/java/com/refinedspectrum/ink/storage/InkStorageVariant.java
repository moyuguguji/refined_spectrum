package com.refinedspectrum.ink.storage;

import com.refinedmods.refinedstorage.common.storage.StorageVariant;
import com.refinedspectrum.RefinedSpectrumMod;
import com.refinedspectrum.content.ModItems;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;

public enum InkStorageVariant implements StringRepresentable, StorageVariant {
    SIXTY_FOUR_K("64k", 64_000L, 4L),
    TWO_HUNDRED_FIFTY_SIX_K("256k", 256_000L, 8L),
    THOUSAND_TWENTY_FOUR_K("1024k", 1_024_000L, 12L),
    FOUR_THOUSAND_NINETY_SIX_K("4096k", 4_096_000L, 16L),
    CREATIVE("creative", null, 0L);

    private final String name;
    @Nullable
    private final Long capacity;
    private final long energyUsage;
    @Nullable
    private final ResourceLocation storagePartId;
    private final ResourceLocation storageDiskId;
    private final ResourceLocation storageBlockId;

    InkStorageVariant(String name, @Nullable Long capacity, long energyUsage) {
        this.name = name;
        this.capacity = capacity;
        this.energyUsage = energyUsage;
        this.storagePartId = capacity != null ? RefinedSpectrumMod.id(name + "_ink_storage_part") : null;
        this.storageDiskId = RefinedSpectrumMod.id(name + "_ink_storage_disk");
        this.storageBlockId = RefinedSpectrumMod.id(name + "_ink_storage_block");
    }

    @Nullable
    @Override
    public Long getCapacity() {
        return this.capacity;
    }

    public long getEnergyUsage() {
        return this.energyUsage;
    }

    @Nullable
    @Override
    public Item getStoragePart() {
        return this == CREATIVE ? null : ModItems.getInkStoragePart(this);
    }

    @Nullable
    public ResourceLocation getStoragePartId() {
        return this.storagePartId;
    }

    public ResourceLocation getStorageDiskId() {
        return this.storageDiskId;
    }

    public ResourceLocation getStorageBlockId() {
        return this.storageBlockId;
    }

    public String getName() {
        return this.name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
