package com.refinedspectrum.pastel;

import com.refinedmods.refinedstorage.api.network.NetworkComponent;
import com.refinedmods.refinedstorage.api.network.node.container.NetworkNodeContainer;
import de.dafuqs.spectrum.blocks.pastel_network.network.ServerPastelNetwork;
import de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeBlockEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * RS2 NetworkComponent tracking all Spectrum Pastel Network Nodes directly attached to this RS network.
 * Handles canonical leader election (so multiple RS-attached nodes in the same Pastel Network never
 * double-count external storage or double-tick transfers) and wireless discovery of Spectrum crafting blocks.
 */
public final class PastelNodeNetworkComponent implements NetworkComponent {
    private final Set<PastelNodeRsNetworkNode> nodes = new LinkedHashSet<>();

    @Override
    public void onContainerAdded(NetworkNodeContainer container) {
        if (container.getNode() instanceof PastelNodeRsNetworkNode pastelRsNode) {
            this.nodes.add(pastelRsNode);
        }
    }

    @Override
    public void onContainerRemoved(NetworkNodeContainer container) {
        if (container.getNode() instanceof PastelNodeRsNetworkNode pastelRsNode) {
            this.nodes.remove(pastelRsNode);
        }
    }

    public Set<PastelNodeRsNetworkNode> getNodes() {
        return Collections.unmodifiableSet(this.nodes);
    }

    /**
     * Returns true iff {@code candidate} is the canonical leader for its Pastel Network on this RS network
     * (lowest BlockPos.asLong() among active RS-connected nodes sharing the same ServerPastelNetwork).
     * Standalone nodes (not in any ServerPastelNetwork) are always their own leader.
     */
    public boolean isCanonicalLeader(PastelNodeRsNetworkNode candidate, @Nullable ServerPastelNetwork pastelNet) {
        if (!candidate.isActive() || candidate.getPastelNode().isRemoved()) {
            return false;
        }
        if (pastelNet == null) {
            return true;
        }
        long candidatePos = candidate.getPastelNode().getBlockPos().asLong();
        for (PastelNodeRsNetworkNode other : this.nodes) {
            if (other == candidate || !other.isActive() || other.getPastelNode().isRemoved()) {
                continue;
            }
            Optional<ServerPastelNetwork> otherNet = other.getPastelNode().getServerNetwork();
            if (otherNet.isPresent() && otherNet.get() == pastelNet) {
                if (other.getPastelNode().getBlockPos().asLong() < candidatePos) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Collects all deduplicated Spectrum crafting BlockEntities attached to enabled Pastel Nodes
     * reachable from this RS network (both standalone RS-attached nodes and wireless Pastel Networks).
     */
    public List<BlockEntity> collectConnectedSpectrumMachines() {
        if (this.nodes.isEmpty()) {
            return List.of();
        }
        Set<BlockPos> seenMachinePos = new LinkedHashSet<>();
        List<BlockEntity> machines = new ArrayList<>();
        for (PastelNodeRsNetworkNode rsNode : this.nodes) {
            if (!rsNode.isActive() || rsNode.getPastelNode().isRemoved()) {
                continue;
            }
            ServerPastelNetwork pastelNet = rsNode.getPastelNode().getServerNetwork().orElse(null);
            if (!this.isCanonicalLeader(rsNode, pastelNet)) {
                continue;
            }
            for (PastelNodeBlockEntity pNode : PastelNetworkBridge.collectReachableNodes(rsNode, null)) {
                BlockEntity machine = PastelNetworkBridge.getAttachedSpectrumMachine(pNode);
                if (machine != null && !machine.isRemoved() && seenMachinePos.add(machine.getBlockPos())) {
                    machines.add(machine);
                }
            }
        }
        return machines;
    }
}
