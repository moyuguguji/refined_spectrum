package com.refinedspectrum.autocrafting;

import com.refinedmods.refinedstorage.common.api.support.network.NetworkNodeContainerProvider;
import javax.annotation.Nullable;

public interface SpectrumCableNodeHolder {
    @Nullable
    NetworkNodeContainerProvider refinedSpectrum$getContainerProvider();

    @Nullable
    SpectrumMachineNetworkNode refinedSpectrum$getMachineNode();
}
