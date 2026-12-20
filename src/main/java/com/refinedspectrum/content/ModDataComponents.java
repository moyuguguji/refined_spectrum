package com.refinedspectrum.content;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModDataComponents {
    private static DeferredHolder<DataComponentType<?>, DataComponentType<String>> spectrumPatternMode;
    private static DeferredHolder<DataComponentType<?>, DataComponentType<String>> fusionRitualRecipe;

    private ModDataComponents() {
    }

    public static void setSpectrumPatternMode(DeferredHolder<DataComponentType<?>, DataComponentType<String>> holder) {
        spectrumPatternMode = holder;
    }

    public static DataComponentType<String> getSpectrumPatternMode() {
        return spectrumPatternMode.get();
    }

    public static void setFusionRitualRecipe(DeferredHolder<DataComponentType<?>, DataComponentType<String>> holder) {
        fusionRitualRecipe = holder;
    }

    public static DataComponentType<String> getFusionRitualRecipe() {
        return fusionRitualRecipe.get();
    }

    public static DataComponentType<String> createStringComponent() {
        return DataComponentType.<String>builder()
            .persistent(Codec.STRING)
            .networkSynchronized(ByteBufCodecs.STRING_UTF8)
            .build();
    }
}
