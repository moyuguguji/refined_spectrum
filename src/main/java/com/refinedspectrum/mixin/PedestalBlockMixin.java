package com.refinedspectrum.mixin;

import com.refinedspectrum.autocrafting.PedestalAutoStartAccess;
import de.dafuqs.spectrum.blocks.pedestal.PedestalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PedestalBlock.class, remap = false)
public abstract class PedestalBlockMixin {
    @Inject(method = "neighborChanged", at = @At("HEAD"), cancellable = true)
    private void refinedSpectrum$keepTemporaryPowerDuringAutocraft(
        BlockState state,
        Level world,
        BlockPos pos,
        Block block,
        BlockPos fromPos,
        boolean notify,
        CallbackInfo ci
    ) {
        if (!world.isClientSide()
            && world.getBlockEntity(pos) instanceof PedestalAutoStartAccess access
            && access.refinedSpectrum$isTemporarilyPowered()) {
            ci.cancel();
        }
    }
}
