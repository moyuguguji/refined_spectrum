package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.api.autocrafting.task.ExternalPatternSinkKey;
import com.refinedmods.refinedstorage.common.api.autocrafting.PlatformPatternProviderExternalPatternSink;
import com.refinedmods.refinedstorage.common.autocrafting.autocrafter.AutocrafterBlockEntity;
import com.refinedmods.refinedstorage.common.support.FilteredContainer;
import com.refinedspectrum.autocrafting.AutocrafterSpectrumMachineSink;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AutocrafterBlockEntity.class, remap = false)
public abstract class AutocrafterBlockEntityMixin {
    @Shadow
    @Nullable
    private PlatformPatternProviderExternalPatternSink sink;

    @Shadow
    abstract FilteredContainer getPatternContainer();

    @Inject(method = "initialize(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/Direction;)V", at = @At("TAIL"))
    private void refinedSpectrum$wrapSpectrumMachineSink(ServerLevel level, Direction direction, CallbackInfo ci) {
        AutocrafterBlockEntity self = (AutocrafterBlockEntity) (Object) this;
        BlockPos targetPos = self.getBlockPos().relative(direction);
        if (!(this.sink instanceof AutocrafterSpectrumMachineSink)) {
            this.sink = new AutocrafterSpectrumMachineSink(self, this.getPatternContainer(), level, targetPos, this.sink);
        }
    }

    @Inject(method = "getKey", at = @At("HEAD"), cancellable = true)
    private void refinedSpectrum$provideSpectrumSinkKey(CallbackInfoReturnable<ExternalPatternSinkKey> cir) {
        if (this.sink instanceof AutocrafterSpectrumMachineSink spectrumSink) {
            ExternalPatternSinkKey spectrumKey = spectrumSink.getLastSpectrumSinkKey();
            if (spectrumKey != null) {
                cir.setReturnValue(spectrumKey);
            }
        }
    }

    @Inject(method = "doWork()V", at = @At("TAIL"))
    private void refinedSpectrum$harvestSpectrumMachineOutputs(CallbackInfo ci) {
        if (this.sink instanceof AutocrafterSpectrumMachineSink spectrumSink) {
            spectrumSink.tickHarvest();
        }
    }
}
