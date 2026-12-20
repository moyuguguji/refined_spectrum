package com.refinedspectrum.content;

import com.refinedspectrum.charger.InkChargerBlock;
import com.refinedspectrum.ink.storage.InkStorageVariant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;

public final class ModBlocks {
    private static final Map<InkStorageVariant, Supplier<Block>> INK_STORAGE_BLOCKS = new EnumMap<>(InkStorageVariant.class);
    private static Supplier<InkChargerBlock> inkCharger;

    private ModBlocks() {
    }

    public static void setInkStorageBlock(InkStorageVariant variant, Supplier<Block> supplier) {
        INK_STORAGE_BLOCKS.put(variant, supplier);
    }

    public static Block getInkStorageBlock(InkStorageVariant variant) {
        return Objects.requireNonNull(INK_STORAGE_BLOCKS.get(variant)).get();
    }

    public static void setInkCharger(Supplier<InkChargerBlock> supplier) {
        inkCharger = supplier;
    }

    public static InkChargerBlock getInkCharger() {
        return Objects.requireNonNull(inkCharger).get();
    }
}
