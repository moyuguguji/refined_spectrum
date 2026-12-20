package com.refinedspectrum.content;

import com.refinedmods.refinedstorage.common.api.support.network.AbstractNetworkNodeContainerBlockEntity;
import com.refinedspectrum.charger.InkChargerBlockEntity;
import com.refinedspectrum.ink.storage.InkStorageVariant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
    private static final Map<InkStorageVariant, Supplier<BlockEntityType<AbstractNetworkNodeContainerBlockEntity<?>>>> INK_STORAGE_BLOCKS =
        new EnumMap<>(InkStorageVariant.class);
    private static Supplier<BlockEntityType<InkChargerBlockEntity>> inkCharger;

    private ModBlockEntities() {
    }

    public static void setInkStorageBlock(
        InkStorageVariant variant,
        Supplier<BlockEntityType<AbstractNetworkNodeContainerBlockEntity<?>>> supplier
    ) {
        INK_STORAGE_BLOCKS.put(variant, supplier);
    }

    public static BlockEntityType<AbstractNetworkNodeContainerBlockEntity<?>> getInkStorageBlock(InkStorageVariant variant) {
        return Objects.requireNonNull(INK_STORAGE_BLOCKS.get(variant)).get();
    }

    public static void setInkCharger(Supplier<BlockEntityType<InkChargerBlockEntity>> supplier) {
        inkCharger = supplier;
    }

    public static BlockEntityType<InkChargerBlockEntity> getInkCharger() {
        return Objects.requireNonNull(inkCharger).get();
    }
}
