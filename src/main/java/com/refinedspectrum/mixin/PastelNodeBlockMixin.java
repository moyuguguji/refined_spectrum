package com.refinedspectrum.mixin;

import com.refinedspectrum.pastel.PastelNetworkBridge;
import de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allows Spectrum Pastel Network Nodes to be placed directly onto any Spectrum crafting block
 * (Pedestal, Fusion Shrine, Enchanter, Spirit Instiller, Cinderhearth, Potion Workshop, Color Picker)
 * as well as any Refined Storage block (including RS Cables, Controllers, Interfaces, Autocrafters).
 */
@Mixin(value = PastelNodeBlock.class, remap = false)
public abstract class PastelNodeBlockMixin {
    @Inject(method = "canSurvive", at = @At("HEAD"), cancellable = true)
    private void refinedSpectrum$allowAttachToRsAndSpectrumMachines(
        BlockState state,
        LevelReader world,
        BlockPos pos,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (state.hasProperty(PastelNodeBlock.FACING)) {
            Direction targetDirection = state.getValue(PastelNodeBlock.FACING).getOpposite();
            BlockPos targetPos = pos.relative(targetDirection);
            BlockEntity targetBe = world.getBlockEntity(targetPos);
            if (PastelNetworkBridge.isValidRsOrSpectrumAttachment(targetBe)) {
                cir.setReturnValue(true);
            }
        }
    }
}
