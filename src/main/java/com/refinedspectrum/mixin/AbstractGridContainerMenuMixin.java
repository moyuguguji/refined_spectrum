package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.common.grid.AbstractGridContainerMenu;
import com.refinedspectrum.autocrafting.PatternGridSpectrumAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AbstractGridContainerMenu.class, remap = false)
public abstract class AbstractGridContainerMenuMixin {
    @Shadow
    @Final
    protected Inventory playerInventory;

    @Inject(method = "broadcastChanges", at = @At("TAIL"))
    private void refinedSpectrum$syncPatternGridSpectrumMode(CallbackInfo ci) {
        if (this.playerInventory != null
            && this.playerInventory.player instanceof ServerPlayer serverPlayer
            && (Object) this instanceof PatternGridSpectrumAccess access) {
            access.refinedSpectrum$syncToPlayer(serverPlayer);
        }
    }
}
