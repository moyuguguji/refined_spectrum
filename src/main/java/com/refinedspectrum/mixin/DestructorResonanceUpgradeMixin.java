package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.common.api.upgrade.UpgradeState;
import com.refinedmods.refinedstorage.common.constructordestructor.BlockBreakDestructorStrategyFactory;
import com.refinedspectrum.content.ModItems;
import de.dafuqs.spectrum.registries.SpectrumEnchantmentKeys;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlockBreakDestructorStrategyFactory.class, remap = false)
public abstract class DestructorResonanceUpgradeMixin {
    @Inject(method = "enchantTool", at = @At("TAIL"))
    private static void refinedSpectrum$applyResonanceEnchantment(
        ServerLevel level,
        UpgradeState upgradeState,
        ItemStack tool,
        CallbackInfo ci
    ) {
        if (upgradeState.has(ModItems.getResonanceUpgrade())) {
            level.holderLookup(Registries.ENCHANTMENT)
                .get(SpectrumEnchantmentKeys.RESONANCE)
                .ifPresent(holder -> tool.enchant(holder, 1));
        }
    }
}
