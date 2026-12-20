package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedmods.refinedstorage.common.iface.ExportedResourcesContainer;
import com.refinedmods.refinedstorage.common.iface.InterfaceBlockEntity;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/**
 * Adapts Refined Storage's {@link InterfaceBlockEntity} to Spectrum's {@link InkCapability}
 * so Spectrum Pastel Network Ink Nodes ({@code ink_node}, {@code omni_*_node}) can both
 * <b>import</b> and <b>export</b> Ink reliably without equalization ping-pong:
 *
 * <ul>
 *   <li><b>Export (configured in RS Interface export filter)</b>: reports a high pressure head
 *       ({@value #EXPORT_PRESSURE_HEAD}) whenever the RS Interface (or connected RS storage) holds
 *       that color, reports {@code getRoom == 0}, and drains strictly from the Interface export
 *       buffer (falling back to RS {@link RootStorage} if needed).</li>
 *   <li><b>Import (NOT configured in RS Interface export filter)</b>: reports {@code getEnergy == 0}
 *       and {@code getRoom > 0}, inserting incoming Ink directly into the RS network's
 *       {@link RootStorage} (never sitting in the export buffer so {@code equalizeInk} never
 *       bounces it back!).</li>
 * </ul>
 */
public final class InterfaceInkCapabilityAdapter implements InkCapability {
    public static final long EXPORT_PRESSURE_HEAD = 16_777_216L;
    private static final Actor PASTEL_ACTOR = () -> "SpectrumPastelInterface";

    private final InterfaceBlockEntity blockEntity;
    private final InkStorage storage;

    public InterfaceInkCapabilityAdapter(InterfaceBlockEntity blockEntity) {
        this.blockEntity = blockEntity;
        this.storage = new AdapterStorage(blockEntity);
    }

    @Override
    public InkStorage getStorage() {
        return this.storage;
    }

    @Override
    public void markDirty() {
        this.blockEntity.setChanged();
    }

    @Override
    public boolean canFill() {
        return true;
    }

    @Override
    public boolean canDrain(boolean creative) {
        return true;
    }

    private static final class AdapterStorage extends InkStorage {
        private final InterfaceBlockEntity blockEntity;
        private final ExportedResourcesContainer container;

        private AdapterStorage(InterfaceBlockEntity blockEntity) {
            this.blockEntity = blockEntity;
            this.container = blockEntity.getExportedResources();
        }

        @Nullable
        private RootStorage getRootStorage() {
            Network network = this.blockEntity.getNetworkForItem();
            return network == null ? null : network.getComponent(StorageNetworkComponent.class);
        }

        private boolean isConfiguredForExport(InkColor color) {
            for (int i = 0; i < this.container.getSlots(); i++) {
                ResourceKey requested = this.container.getRequestedResource(i);
                if (requested instanceof InkResource inkRes && inkRes.color().equals(color)) {
                    return true;
                }
            }
            return false;
        }

        private long getExportedStored(InkColor color) {
            long total = 0L;
            for (int i = 0; i < this.container.size(); i++) {
                ResourceAmount ra = this.container.get(i);
                if (ra != null && ra.resource() instanceof InkResource inkRes && inkRes.color().equals(color)) {
                    total += ra.amount();
                }
            }
            return total;
        }

        @Override
        public boolean accepts(InkColor color) {
            return true;
        }

        @Override
        public long addEnergy(InkColor color, long amount) {
            if (amount <= 0L) {
                return 0L;
            }
            // Do not re-accept colors actively configured for export out of this Interface
            if (this.isConfiguredForExport(color)) {
                return amount;
            }
            long remaining = amount;
            InkResource key = new InkResource(color);
            RootStorage root = this.getRootStorage();
            if (root != null) {
                long inserted = root.insert(key, remaining, Action.EXECUTE, PASTEL_ACTOR);
                remaining -= inserted;
            }
            // Return overflow/leftover per Spectrum's InkStorage.addEnergy contract
            return Math.max(0L, remaining);
        }

        @Override
        public long drainEnergy(InkColor color, long amount) {
            if (amount <= 0L || !this.isConfiguredForExport(color)) {
                return 0L;
            }
            long remaining = amount;
            for (int i = 0; i < this.container.size() && remaining > 0L; i++) {
                ResourceAmount current = this.container.get(i);
                if (current != null && current.resource() instanceof InkResource inkRes && inkRes.color().equals(color)) {
                    long toDrain = Math.min(remaining, current.amount());
                    if (toDrain > 0L) {
                        this.container.shrink(i, toDrain);
                        remaining -= toDrain;
                    }
                }
            }
            if (remaining > 0L) {
                RootStorage root = this.getRootStorage();
                if (root != null) {
                    long extracted = root.extract(new InkResource(color), remaining, Action.EXECUTE, PASTEL_ACTOR);
                    remaining -= extracted;
                }
            }
            return amount - remaining;
        }

        @Override
        public long getEnergy(InkColor color) {
            if (!this.isConfiguredForExport(color)) {
                return 0L;
            }
            long actual = this.getExportedStored(color);
            if (actual <= 0L) {
                RootStorage root = this.getRootStorage();
                if (root != null) {
                    actual = root.get(new InkResource(color));
                }
            }
            return actual > 0L ? Math.max(actual, EXPORT_PRESSURE_HEAD) : 0L;
        }

        @Override
        @Deprecated
        public Map<InkColor, Long> getEnergy() {
            Map<InkColor, Long> map = new HashMap<>();
            for (InkColor color : InkColors.ordered()) {
                if (this.isConfiguredForExport(color)) {
                    long actual = this.getExportedStored(color);
                    if (actual > 0L) {
                        map.put(color, actual);
                    }
                }
            }
            return map;
        }

        @Override
        @Deprecated
        public void setEnergy(Map<InkColor, Long> energy, long total) {
        }

        @Override
        public long getMaxPerColor() {
            return EXPORT_PRESSURE_HEAD;
        }

        @Override
        public long getMaxTotal() {
            return EXPORT_PRESSURE_HEAD * 16L;
        }

        @Override
        public long getCurrentTotal() {
            long total = 0L;
            for (InkColor color : InkColors.ordered()) {
                total += this.getExportedStored(color);
            }
            return total;
        }

        @Override
        public boolean isEmpty() {
            return this.getCurrentTotal() == 0L;
        }

        @Override
        public boolean isFull() {
            return false;
        }

        @Override
        public void fillCompletely() {
        }

        @Override
        public List<Component> getTooltip() {
            return List.of();
        }

        @Override
        public long getRoom(InkColor color) {
            if (this.isConfiguredForExport(color)) {
                return 0L;
            }
            RootStorage root = this.getRootStorage();
            if (root == null) {
                return 0L;
            }
            return root.insert(new InkResource(color), EXPORT_PRESSURE_HEAD, Action.SIMULATE, PASTEL_ACTOR);
        }

        @Override
        public void clearContent() {
            for (int i = 0; i < this.container.size(); i++) {
                ResourceAmount current = this.container.get(i);
                if (current != null && current.resource() instanceof InkResource) {
                    this.container.remove(i);
                }
            }
        }
    }
}
