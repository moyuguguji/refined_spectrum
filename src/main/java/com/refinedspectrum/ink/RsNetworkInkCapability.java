package com.refinedspectrum.ink;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/**
 * Direct RS {@link RootStorage}-backed {@link InkCapability} with zero internal storage.
 * Supports configurable transfer direction ({@link TransferMode}) and optional {@link InkColor} filter
 * for seamless Spectrum Pastel Ink Node connectivity and live GUI visualization.
 */
public final class RsNetworkInkCapability implements InkCapability {
    public static final long PRESSURE_HEAD = 16_777_216L;
    private static final Actor ACTOR = () -> "RefinedSpectrumInkAccessor";

    public enum TransferMode {
        /** Export from RS -> Pastel Nodes & Charge items from RS. */
        EXPORT_CHARGE(0, "export_charge"),
        /** Import from Pastel Nodes -> RS & Drain items / convert pigments into RS. */
        IMPORT_DRAIN(1, "import_drain"),
        /** Balance with RS's real stored ink (Color Picker rule: equalize to midpoint, taking at most half of RS's stored ink per color). */
        BALANCE(2, "balance");

        private final int id;
        private final String serializedName;

        TransferMode(int id, String serializedName) {
            this.id = id;
            this.serializedName = serializedName;
        }

        public int id() {
            return this.id;
        }

        public String serializedName() {
            return this.serializedName;
        }

        public TransferMode next() {
            TransferMode[] vals = values();
            return vals[(this.ordinal() + 1) % vals.length];
        }

        public static TransferMode byId(int id) {
            for (TransferMode mode : values()) {
                if (mode.id == id) {
                    return mode;
                }
            }
            return EXPORT_CHARGE;
        }
    }

    private final Supplier<Network> networkSupplier;
    private final Supplier<TransferMode> modeSupplier;
    private final Supplier<Optional<InkColor>> selectedColorSupplier;
    private final Runnable markDirtyCallback;
    private final RsNetworkInkStorage storage;

    public RsNetworkInkCapability(
        Supplier<Network> networkSupplier,
        Supplier<TransferMode> modeSupplier,
        Supplier<Optional<InkColor>> selectedColorSupplier,
        Runnable markDirtyCallback
    ) {
        this.networkSupplier = networkSupplier;
        this.modeSupplier = modeSupplier;
        this.selectedColorSupplier = selectedColorSupplier;
        this.markDirtyCallback = markDirtyCallback;
        this.storage = new RsNetworkInkStorage();
    }

    @Override
    public InkStorage getStorage() {
        return this.storage;
    }

    @Override
    public void markDirty() {
        this.markDirtyCallback.run();
    }

    @Override
    public boolean canFill() {
        return this.modeSupplier.get() != TransferMode.EXPORT_CHARGE;
    }

    @Override
    public boolean canDrain(boolean creative) {
        return this.modeSupplier.get() != TransferMode.IMPORT_DRAIN;
    }

    private final class RsNetworkInkStorage extends InkStorage {
        @Nullable
        private RootStorage root() {
            Network net = networkSupplier.get();
            return net == null ? null : net.getComponent(StorageNetworkComponent.class);
        }

        @Override
        public boolean accepts(InkColor color) {
            Optional<InkColor> filter = selectedColorSupplier.get();
            return filter.isEmpty() || filter.get().equals(color);
        }

        @Override
        public long addEnergy(InkColor color, long amount) {
            if (amount <= 0L) {
                return 0L;
            }
            if (!this.accepts(color) || !canFill()) {
                return amount;
            }
            RootStorage root = this.root();
            if (root == null) {
                return amount;
            }
            long inserted = root.insert(new InkResource(color), amount, Action.EXECUTE, ACTOR);
            return Math.max(0L, amount - inserted);
        }

        @Override
        public long drainEnergy(InkColor color, long amount) {
            if (amount <= 0L || !this.accepts(color) || !canDrain(false)) {
                return 0L;
            }
            RootStorage root = this.root();
            if (root == null) {
                return 0L;
            }
            return root.extract(new InkResource(color), amount, Action.EXECUTE, ACTOR);
        }

        @Override
        public long getEnergy(InkColor color) {
            if (!this.accepts(color)) {
                return 0L;
            }
            TransferMode mode = modeSupplier.get();
            if (mode == TransferMode.IMPORT_DRAIN) {
                return 0L;
            }
            RootStorage root = this.root();
            if (root == null) {
                return 0L;
            }
            long actual = root.get(new InkResource(color));
            if (actual <= 0L) {
                return 0L;
            }
            return mode == TransferMode.EXPORT_CHARGE ? Math.max(actual, PRESSURE_HEAD) : actual;
        }

        @Override
        @Deprecated
        public Map<InkColor, Long> getEnergy() {
            Map<InkColor, Long> map = new HashMap<>();
            RootStorage root = this.root();
            if (root == null) {
                return map;
            }
            for (InkColor color : InkColors.ordered()) {
                long amt = root.get(new InkResource(color));
                if (amt > 0L) {
                    map.put(color, amt);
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
            return PRESSURE_HEAD;
        }

        @Override
        public long getMaxTotal() {
            return PRESSURE_HEAD * 16L;
        }

        @Override
        public long getCurrentTotal() {
            RootStorage root = this.root();
            if (root == null) {
                return 0L;
            }
            long total = 0L;
            for (InkColor color : InkColors.ordered()) {
                total += root.get(new InkResource(color));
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
            if (!this.accepts(color) || !canFill()) {
                return 0L;
            }
            RootStorage root = this.root();
            if (root == null) {
                return 0L;
            }
            return root.insert(new InkResource(color), PRESSURE_HEAD, Action.SIMULATE, ACTOR);
        }

        @Override
        public void clearContent() {
        }
    }
}
