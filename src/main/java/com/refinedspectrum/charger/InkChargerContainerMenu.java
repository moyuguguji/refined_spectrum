package com.refinedspectrum.charger;

import com.refinedmods.refinedstorage.common.support.AbstractBaseContainerMenu;
import com.refinedmods.refinedstorage.common.support.RedstoneMode;
import com.refinedmods.refinedstorage.common.support.containermenu.ClientProperty;
import com.refinedmods.refinedstorage.common.support.containermenu.PropertyTypes;
import com.refinedmods.refinedstorage.common.support.containermenu.ServerProperty;
import com.refinedspectrum.content.ModMenus;
import com.refinedspectrum.ink.RsNetworkInkCapability.TransferMode;
import com.refinedspectrum.network.InkChargerSyncPayload;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import de.dafuqs.spectrum.inventories.slots.ColorPickerInputSlot;
import de.dafuqs.spectrum.inventories.slots.InkSlot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class InkChargerContainerMenu extends AbstractBaseContainerMenu {
    @Nullable
    private final InkChargerBlockEntity blockEntity;
    private final Player player;
    private final Container itemContainer;
    private final ClientDisplayInkCapability clientDisplayCapability = new ClientDisplayInkCapability();
    private Optional<InkColor> clientSelectedColor = Optional.empty();
    private TransferMode clientTransferMode = TransferMode.EXPORT_CHARGE;

    private Map<InkColor, Long> lastSyncedInk = Map.of();
    private long lastSyncedCapacity = -1L;
    private Optional<InkColor> lastSyncedColor = Optional.empty();
    private int lastSyncedMode = -1;

    // Client constructor
    public InkChargerContainerMenu(int syncId, Inventory playerInventory, InkChargerData data) {
        super(ModMenus.getInkCharger(), syncId);
        this.blockEntity = null;
        this.player = playerInventory.player;
        this.itemContainer = new SimpleContainer(InkChargerBlockEntity.SLOTS) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return slot == InkChargerBlockEntity.INK_SLOT_ID
                    ? InkChargerBlockEntity.isInkItem(stack)
                    : InkChargerBlockEntity.isPigmentInput(stack);
            }
        };
        this.applyClientSync(data.storedInk(), data.totalCapacity(), data.selectedColor(), data.transferMode());
        this.registerProperty(new ClientProperty<>(PropertyTypes.REDSTONE_MODE, RedstoneMode.IGNORE));
        this.addSlots(playerInventory);
    }

    // Server constructor
    public InkChargerContainerMenu(int syncId, Player player, InkChargerBlockEntity blockEntity, Container itemContainer) {
        super(ModMenus.getInkCharger(), syncId);
        this.blockEntity = blockEntity;
        this.player = player;
        this.itemContainer = itemContainer;
        this.clientSelectedColor = blockEntity.getSelectedColor();
        this.clientTransferMode = blockEntity.getTransferMode();
        this.registerProperty(new ServerProperty<>(PropertyTypes.REDSTONE_MODE, blockEntity::getRedstoneMode, blockEntity::setRedstoneMode));
        this.addSlots(player.getInventory());
    }

    private void addSlots(Inventory playerInventory) {
        // Exact Spectrum ColorPickerScreenHandler slot positions:
        // Slot 0 (InkSlot) at (133, 33), Slot 1 (ColorPickerInputSlot) at (26, 33)
        this.addSlot(new InkSlot(this.itemContainer, InkChargerBlockEntity.INK_SLOT_ID, 133, 33));
        this.addSlot(new ColorPickerInputSlot(this.itemContainer, InkChargerBlockEntity.PIGMENT_SLOT_ID, 26, 33));
        // Standard 176x166 Spectrum player inventory layout (y = 84, hotbar y = 142)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (this.blockEntity != null && this.player instanceof ServerPlayer serverPlayer) {
            Map<InkColor, Long> currentInk = this.blockEntity.snapshotRsInk();
            long currentCap = this.blockEntity.snapshotRsInkCapacity(currentInk);
            Optional<InkColor> currentColor = this.blockEntity.getSelectedColor();
            int currentMode = this.blockEntity.getTransferMode().id();
            if (!currentInk.equals(this.lastSyncedInk)
                || currentCap != this.lastSyncedCapacity
                || !currentColor.equals(this.lastSyncedColor)
                || currentMode != this.lastSyncedMode) {
                this.lastSyncedInk = new HashMap<>(currentInk);
                this.lastSyncedCapacity = currentCap;
                this.lastSyncedColor = currentColor;
                this.lastSyncedMode = currentMode;
                PacketDistributor.sendToPlayer(
                    serverPlayer,
                    new InkChargerSyncPayload(this.containerId, currentInk, currentCap, currentColor, currentMode)
                );
            }
        }
    }

    public void applyClientSync(Map<InkColor, Long> storedInk, long totalCapacity, Optional<InkColor> selectedColor, int transferMode) {
        this.clientDisplayCapability.update(storedInk, totalCapacity);
        this.clientSelectedColor = selectedColor;
        this.clientTransferMode = TransferMode.byId(transferMode);
    }

    public void setSelectedColorFromClient(Optional<InkColor> color) {
        this.clientSelectedColor = color;
        if (this.blockEntity != null) {
            this.blockEntity.setSelectedColor(color);
        }
    }

    public void setTransferModeFromClient(int modeId) {
        TransferMode mode = TransferMode.byId(modeId);
        this.clientTransferMode = mode;
        if (this.blockEntity != null) {
            this.blockEntity.setTransferMode(mode);
        }
    }

    public InkCapability getClientDisplayCapability() {
        return this.clientDisplayCapability;
    }

    public Optional<InkColor> getSelectedColor() {
        return this.clientSelectedColor;
    }

    public TransferMode getTransferMode() {
        return this.clientTransferMode;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < InkChargerBlockEntity.SLOTS) {
            if (!this.moveItemStackTo(stack, InkChargerBlockEntity.SLOTS, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean moved = false;
            if (InkChargerBlockEntity.isInkItem(stack)) {
                moved = this.moveItemStackTo(stack, InkChargerBlockEntity.INK_SLOT_ID, InkChargerBlockEntity.INK_SLOT_ID + 1, false);
            }
            if (!moved && InkChargerBlockEntity.isPigmentInput(stack)) {
                moved = this.moveItemStackTo(stack, InkChargerBlockEntity.PIGMENT_SLOT_ID, InkChargerBlockEntity.PIGMENT_SLOT_ID + 1, false);
            }
            if (!moved) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.blockEntity == null || Container.stillValidBlockEntity(this.blockEntity, player);
    }

    private static final class ClientDisplayInkCapability implements InkCapability {
        private final DisplayStorage storage = new DisplayStorage();

        void update(Map<InkColor, Long> stored, long capacity) {
            this.storage.update(stored, capacity);
        }

        @Override
        public InkStorage getStorage() {
            return this.storage;
        }

        @Override
        public void markDirty() {
        }

        @Override
        public boolean canFill() {
            return false;
        }

        @Override
        public boolean canDrain(boolean creative) {
            return false;
        }

        private static final class DisplayStorage extends InkStorage {
            private Map<InkColor, Long> energy = new HashMap<>();
            private long currentTotal = 0L;
            private long maxTotal = 1L;

            void update(Map<InkColor, Long> map, long cap) {
                this.energy = new HashMap<>(map);
                long sum = 0L;
                for (long v : map.values()) {
                    sum += Math.max(0L, v);
                }
                this.currentTotal = sum;
                this.maxTotal = Math.max(Math.max(1L, sum), cap);
            }

            @Override
            public boolean accepts(InkColor color) {
                return true;
            }

            @Override
            public long addEnergy(InkColor color, long amount) {
                return amount;
            }

            @Override
            public long drainEnergy(InkColor color, long amount) {
                return 0L;
            }

            @Override
            public long getEnergy(InkColor color) {
                return this.energy.getOrDefault(color, 0L);
            }

            @Override
            @Deprecated
            public Map<InkColor, Long> getEnergy() {
                return this.energy;
            }

            @Override
            @Deprecated
            public void setEnergy(Map<InkColor, Long> energy, long total) {
                this.update(energy, Math.max(this.maxTotal, total));
            }

            @Override
            public long getMaxPerColor() {
                return this.maxTotal;
            }

            @Override
            public long getMaxTotal() {
                return this.maxTotal;
            }

            @Override
            public long getCurrentTotal() {
                return this.currentTotal;
            }

            @Override
            public boolean isEmpty() {
                return this.currentTotal <= 0L;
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
                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable("gui.refined_spectrum.ink_charger.rs_storage_header"));
                if (this.currentTotal <= 0L) {
                    lines.add(Component.translatable("gui.refined_spectrum.ink_charger.rs_storage_empty"));
                } else {
                    for (InkColor color : InkColors.ordered()) {
                        long amt = this.energy.getOrDefault(color, 0L);
                        if (amt > 0L) {
                            lines.add(InkStorage.getInkStoreBulletTooltip(color, amt));
                        }
                    }
                }
                return lines;
            }

            @Override
            public long getRoom(InkColor color) {
                return 0L;
            }

            @Override
            public void clearContent() {
                this.energy.clear();
                this.currentTotal = 0L;
            }
        }
    }
}
