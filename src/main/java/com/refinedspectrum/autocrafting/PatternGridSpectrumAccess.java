package com.refinedspectrum.autocrafting;

import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternType;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;

public interface PatternGridSpectrumAccess {
    SpectrumPatternMode refinedSpectrum$getSpectrumMode();

    void refinedSpectrum$setSpectrumMode(SpectrumPatternMode mode);

    boolean refinedSpectrum$isSpectrumRecipeMatched();

    default void refinedSpectrum$applyClientSync(SpectrumPatternMode mode, boolean matched) {
        this.refinedSpectrum$setSpectrumMode(mode);
    }

    default boolean refinedSpectrum$isProcessingPatternType() {
        return false;
    }

    @Nullable
    default PatternType refinedSpectrum$getCurrentPatternType() {
        return null;
    }

    default void refinedSpectrum$syncToPlayer(ServerPlayer player) {
    }
}
