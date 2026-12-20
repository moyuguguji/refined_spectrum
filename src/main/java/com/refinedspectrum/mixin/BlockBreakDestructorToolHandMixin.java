package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.resource.filter.Filter;
import com.refinedmods.refinedstorage.api.storage.Actor;
import java.util.function.Supplier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.refinedmods.refinedstorage.common.constructordestructor.BlockBreakDestructorStrategy", remap = false)
public abstract class BlockBreakDestructorToolHandMixin {
    @Shadow
    @Final
    private ItemStack tool;

    @Unique
    private ItemStack refinedSpectrum$previousMainHand = ItemStack.EMPTY;

    @Inject(method = "apply", at = @At("HEAD"))
    private void refinedSpectrum$equipToolInFakePlayerHand(
        Filter filter,
        Actor actor,
        Supplier<Network> networkProvider,
        Player player,
        CallbackInfoReturnable<Boolean> cir
    ) {
        this.refinedSpectrum$previousMainHand = player.getItemInHand(InteractionHand.MAIN_HAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, this.tool);
    }

    @Inject(method = "apply", at = @At("RETURN"))
    private void refinedSpectrum$restoreFakePlayerHand(
        Filter filter,
        Actor actor,
        Supplier<Network> networkProvider,
        Player player,
        CallbackInfoReturnable<Boolean> cir
    ) {
        player.setItemInHand(InteractionHand.MAIN_HAND, this.refinedSpectrum$previousMainHand);
        this.refinedSpectrum$previousMainHand = ItemStack.EMPTY;
    }
}
