package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.api.network.autocrafting.PatternProvider;
import com.refinedmods.refinedstorage.api.network.impl.autocrafting.AutocraftingNetworkComponentImpl;
import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = AutocraftingNetworkComponentImpl.class, remap = false)
public interface AutocraftingNetworkComponentImplAccessor {
    @Accessor("providers")
    Set<PatternProvider> refinedSpectrum$getProviders();
}
