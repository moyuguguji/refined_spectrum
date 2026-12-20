package com.refinedspectrum.pastel;

import com.refinedmods.refinedstorage.common.api.support.network.NetworkNodeContainerProvider;
import javax.annotation.Nullable;

public interface PastelNodeRsHolder {
    @Nullable
    NetworkNodeContainerProvider refinedSpectrum$getContainerProvider();

    @Nullable
    PastelNodeRsNetworkNode refinedSpectrum$getRsNetworkNode();
}
