package com.refinedspectrum.pastel;

import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.impl.node.externalstorage.ExternalStorageNetworkNode;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedspectrum.autocrafting.SpectrumCraftingHelper;
import de.dafuqs.spectrum.blocks.pastel_network.network.ServerPastelNetwork;
import de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeBlockEntity;
import de.dafuqs.spectrum.blocks.pastel_network.nodes.PastelNodeType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * RS2 NetworkNode hosted on every Spectrum {@link PastelNodeBlockEntity}.
 * Extends {@link ExternalStorageNetworkNode} so Pastel {@code STORAGE}, {@code PROVIDER}, and
 * {@code INK} nodes seamlessly register as native RS2 External Storage, while {@link #doWork()}
 * drives Importer ({@code SENDER}), Exporter ({@code GATHER}), and Spectrum machine harvesting.
 */
public final class PastelNodeRsNetworkNode extends ExternalStorageNetworkNode {
    private static final int DETECT_CHANGES_INTERVAL_TICKS = 5;
    private final PastelNodeBlockEntity pastelNode;
    private int tickCounter = 0;

    public PastelNodeRsNetworkNode(PastelNodeBlockEntity pastelNode) {
        super(0L, System::currentTimeMillis);
        this.pastelNode = pastelNode;
        this.initialize(new PastelNetworkExternalStorageProvider(this));
    }

    public PastelNodeBlockEntity getPastelNode() {
        return this.pastelNode;
    }

    @Override
    public void setActive(boolean active) {
        if (this.isActive() == active) {
            return;
        }
        super.setActive(active);
    }

    @Override
    public void doWork() {
        super.doWork();
        if (!this.isActive() || this.pastelNode.isRemoved()) {
            return;
        }
        Network rsNetwork = this.getNetwork();
        if (rsNetwork == null || !(this.pastelNode.getLevel() instanceof ServerLevel level)) {
            return;
        }

        this.tickCounter++;
        // Periodically sync external storage contents (chests/tanks/ink storages on this Pastel Network)
        if (this.tickCounter % DETECT_CHANGES_INTERVAL_TICKS == 0) {
            this.detectChanges();
        }

        // Only the canonical leader runs Importer/Exporter/Harvest ticks for a shared ServerPastelNetwork
        PastelNodeNetworkComponent comp = rsNetwork.getComponent(PastelNodeNetworkComponent.class);
        ServerPastelNetwork pastelNet = this.pastelNode.getServerNetwork().orElse(null);
        if (comp != null && !comp.isCanonicalLeader(this, pastelNet)) {
            return;
        }

        RootStorage rootStorage = rsNetwork.getComponent(StorageNetworkComponent.class);

        // 1. SENDER nodes -> RS Importer
        for (PastelNodeBlockEntity sender : PastelNetworkBridge.collectReachableNodes(this, PastelNodeType.SENDER)) {
            if (sender.getLevel() instanceof ServerLevel senderLevel) {
                PastelNetworkBridge.tickImporterNode(senderLevel, sender, rootStorage);
            }
        }

        // 2. GATHER nodes -> RS Exporter
        for (PastelNodeBlockEntity gather : PastelNetworkBridge.collectReachableNodes(this, PastelNodeType.GATHER)) {
            if (gather.getLevel() instanceof ServerLevel gatherLevel) {
                PastelNetworkBridge.tickExporterNode(gatherLevel, gather, rootStorage);
            }
        }

        // 3. Harvest finished outputs from any Spectrum crafting machines connected via Pastel Nodes
        if (this.tickCounter % 10 == 0) {
            for (PastelNodeBlockEntity peer : PastelNetworkBridge.collectReachableNodes(this, null)) {
                BlockEntity machine = PastelNetworkBridge.getAttachedSpectrumMachine(peer);
                if (machine != null && machine.getLevel() instanceof ServerLevel machineLevel) {
                    SpectrumCraftingHelper.harvestOutputs(machineLevel, machine, rsNetwork);
                }
            }
        }
    }
}
