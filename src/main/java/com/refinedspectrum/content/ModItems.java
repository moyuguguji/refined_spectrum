package com.refinedspectrum.content;

import com.refinedspectrum.ink.storage.InkStorageVariant;
import com.refinedspectrum.upgrade.ResonanceUpgradeItem;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;

public final class ModItems {
    private static final Map<InkStorageVariant, Supplier<Item>> INK_STORAGE_PARTS = new EnumMap<>(InkStorageVariant.class);
    private static final Map<InkStorageVariant, Supplier<Item>> INK_STORAGE_DISKS = new EnumMap<>(InkStorageVariant.class);
    private static final Map<InkStorageVariant, Supplier<Item>> INK_STORAGE_BLOCKS = new EnumMap<>(InkStorageVariant.class);
    private static Supplier<Item> inkCharger;
    private static Supplier<ResonanceUpgradeItem> resonanceUpgrade;

    private ModItems() {
    }

    public static void setInkStoragePart(InkStorageVariant variant, Supplier<Item> supplier) {
        INK_STORAGE_PARTS.put(variant, supplier);
    }

    public static Item getInkStoragePart(InkStorageVariant variant) {
        return Objects.requireNonNull(INK_STORAGE_PARTS.get(variant)).get();
    }

    public static void setInkStorageDisk(InkStorageVariant variant, Supplier<Item> supplier) {
        INK_STORAGE_DISKS.put(variant, supplier);
    }

    public static Item getInkStorageDisk(InkStorageVariant variant) {
        return Objects.requireNonNull(INK_STORAGE_DISKS.get(variant)).get();
    }

    public static void setInkStorageBlock(InkStorageVariant variant, Supplier<Item> supplier) {
        INK_STORAGE_BLOCKS.put(variant, supplier);
    }

    public static Item getInkStorageBlock(InkStorageVariant variant) {
        return Objects.requireNonNull(INK_STORAGE_BLOCKS.get(variant)).get();
    }

    public static void setInkCharger(Supplier<Item> supplier) {
        inkCharger = supplier;
    }

    public static Item getInkCharger() {
        return Objects.requireNonNull(inkCharger).get();
    }

    public static void setResonanceUpgrade(Supplier<ResonanceUpgradeItem> supplier) {
        resonanceUpgrade = supplier;
    }

    public static ResonanceUpgradeItem getResonanceUpgrade() {
        return Objects.requireNonNull(resonanceUpgrade).get();
    }
}
