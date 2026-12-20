package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridBlockEntity;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridContainerMenu;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternType;
import com.refinedspectrum.autocrafting.PatternGridSpectrumAccess;
import com.refinedspectrum.autocrafting.SpectrumPatternMode;
import com.refinedspectrum.network.PatternGridSpectrumModePayload;
import com.refinedspectrum.network.PatternGridSpectrumSyncPayload;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PatternGridContainerMenu.class, remap = false)
public abstract class PatternGridContainerMenuMixin implements PatternGridSpectrumAccess {
    @Shadow
    @Nullable
    private PatternGridBlockEntity patternGrid;

    @Shadow
    abstract PatternType getPatternType();

    @Shadow
    abstract void setPatternType(PatternType patternType);

    @Unique
    private SpectrumPatternMode refinedSpectrum$clientMode = SpectrumPatternMode.NONE;

    @Unique
    private boolean refinedSpectrum$clientMatched = false;

    @Unique
    private int refinedSpectrum$lastSyncedMode = -1;

    @Unique
    private boolean refinedSpectrum$lastSyncedMatched = false;

    @Unique
    private boolean refinedSpectrum$syncedOnce = false;

    @Override
    public boolean refinedSpectrum$isProcessingPatternType() {
        return this.getPatternType() == PatternType.PROCESSING;
    }

    @Override
    public PatternType refinedSpectrum$getCurrentPatternType() {
        return this.getPatternType();
    }

    @Override
    public SpectrumPatternMode refinedSpectrum$getSpectrumMode() {
        if (this.patternGrid instanceof PatternGridSpectrumAccess access) {
            return access.refinedSpectrum$getSpectrumMode();
        }
        return this.refinedSpectrum$clientMode;
    }

    @Override
    public void refinedSpectrum$setSpectrumMode(SpectrumPatternMode mode) {
        SpectrumPatternMode next = mode == null ? SpectrumPatternMode.NONE : mode;
        if (this.patternGrid instanceof PatternGridSpectrumAccess access) {
            // PatternGridBlockEntityMixin.refinedSpectrum$setSpectrumMode already sets PatternType.PROCESSING
            // on the BlockEntity; do NOT call menu.setPatternType() on the server because RS2's
            // PatternGridContainerMenu.setPatternType casts to ClientProperty!
            access.refinedSpectrum$setSpectrumMode(next);
        } else {
            this.refinedSpectrum$clientMode = next;
            if (!next.isActive()) {
                this.refinedSpectrum$clientMatched = false;
            }
            PatternGridContainerMenu self = (PatternGridContainerMenu) (Object) this;
            PacketDistributor.sendToServer(new PatternGridSpectrumModePayload(self.containerId, next.id()));
        }
    }

    @Override
    public boolean refinedSpectrum$isSpectrumRecipeMatched() {
        if (this.patternGrid instanceof PatternGridSpectrumAccess access) {
            return access.refinedSpectrum$isSpectrumRecipeMatched();
        }
        return this.refinedSpectrum$clientMatched;
    }

    @Override
    public void refinedSpectrum$applyClientSync(SpectrumPatternMode mode, boolean matched) {
        this.refinedSpectrum$clientMode = mode == null ? SpectrumPatternMode.NONE : mode;
        this.refinedSpectrum$clientMatched = matched;
    }

    @Override
    public void refinedSpectrum$syncToPlayer(ServerPlayer serverPlayer) {
        if (this.patternGrid instanceof PatternGridSpectrumAccess access) {
            PatternGridContainerMenu self = (PatternGridContainerMenu) (Object) this;
            int modeId = access.refinedSpectrum$getSpectrumMode().id();
            boolean matched = access.refinedSpectrum$isSpectrumRecipeMatched();
            if (!this.refinedSpectrum$syncedOnce
                || modeId != this.refinedSpectrum$lastSyncedMode
                || matched != this.refinedSpectrum$lastSyncedMatched) {
                this.refinedSpectrum$syncedOnce = true;
                this.refinedSpectrum$lastSyncedMode = modeId;
                this.refinedSpectrum$lastSyncedMatched = matched;
                PacketDistributor.sendToPlayer(
                    serverPlayer,
                    new PatternGridSpectrumSyncPayload(self.containerId, modeId, matched)
                );
            }
        }
    }

    @Inject(method = "setPatternType", at = @At("HEAD"))
    private void refinedSpectrum$clearSpectrumModeOnVanillaButtonClick(PatternType patternType, CallbackInfo ci) {
        if (this.patternGrid == null && this.refinedSpectrum$clientMode.isActive()) {
            this.refinedSpectrum$clientMode = SpectrumPatternMode.NONE;
            this.refinedSpectrum$clientMatched = false;
            PatternGridContainerMenu self = (PatternGridContainerMenu) (Object) this;
            PacketDistributor.sendToServer(new PatternGridSpectrumModePayload(self.containerId, SpectrumPatternMode.NONE.id()));
        }
    }
}
