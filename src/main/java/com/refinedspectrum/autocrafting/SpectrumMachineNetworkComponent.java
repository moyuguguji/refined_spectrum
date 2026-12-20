package com.refinedspectrum.autocrafting;

import com.refinedmods.refinedstorage.api.network.NetworkComponent;
import com.refinedmods.refinedstorage.api.network.node.container.NetworkNodeContainer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * RS2 NetworkComponent tracking all Spectrum crafting machines directly connected via RS Cables.
 */
public final class SpectrumMachineNetworkComponent implements NetworkComponent {
    private final Set<SpectrumMachineNetworkNode> machines = new LinkedHashSet<>();

    @Override
    public void onContainerAdded(NetworkNodeContainer container) {
        if (container.getNode() instanceof SpectrumMachineNetworkNode machineNode) {
            this.machines.add(machineNode);
        }
    }

    @Override
    public void onContainerRemoved(NetworkNodeContainer container) {
        if (container.getNode() instanceof SpectrumMachineNetworkNode machineNode) {
            this.machines.remove(machineNode);
        }
    }

    public Set<SpectrumMachineNetworkNode> getMachines() {
        return Collections.unmodifiableSet(this.machines);
    }

    public List<SpectrumMachineNetworkNode> getActiveMachines() {
        List<SpectrumMachineNetworkNode> active = new ArrayList<>(this.machines.size());
        for (SpectrumMachineNetworkNode node : this.machines) {
            if (node.isActive() && node.getBlockEntity() != null && !node.getBlockEntity().isRemoved()) {
                active.add(node);
            }
        }
        return active;
    }
}
