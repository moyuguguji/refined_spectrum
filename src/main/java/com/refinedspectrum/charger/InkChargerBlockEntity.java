package com.refinedspectrum.charger;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.Network;
import com.refinedmods.refinedstorage.api.network.impl.node.SimpleNetworkNode;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.root.RootStorage;
import com.refinedmods.refinedstorage.common.support.BlockEntityWithDrops;
import com.refinedmods.refinedstorage.common.support.containermenu.NetworkNodeExtendedMenuProvider;
import com.refinedmods.refinedstorage.common.support.network.AbstractBaseNetworkNodeContainerBlockEntity;
import com.refinedmods.refinedstorage.common.util.ContainerUtil;
import com.refinedspectrum.content.ModBlockEntities;
import com.refinedspectrum.ink.InkResource;
import com.refinedspectrum.ink.InkStorageUtil;
import com.refinedspectrum.ink.RsNetworkInkCapability;
import com.refinedspectrum.ink.RsNetworkInkCapability.TransferMode;
import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.api.ink.capability.InkCapability;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.api.ink.storage.InkStorage;
import de.dafuqs.spectrum.api.ink.storage.SingleInkStorage;
import de.dafuqs.spectrum.config.SpectrumConfig;
import de.dafuqs.spectrum.networking.s2c_payloads.PlayParticleWithRandomOffsetAndVelocityPayload;
import de.dafuqs.spectrum.particle.effect.ColoredFluidRisingParticleEffect;
import de.dafuqs.spectrum.recipe.color_picker.InkConvertingRecipe;
import de.dafuqs.spectrum.registries.SpectrumRecipeTypes;
import de.dafuqs.spectrum.registries.SpectrumSoundEvents;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamEncoder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * RS-connected Spectrum Color Picker-style Ink Accessor.
 *
 * <p>Stores <b>zero</b> Ink internally — it reads from and writes directly to the connected
 * Refined Storage network's {@link RootStorage}:
 * <ul>
 *   <li>Slot 0 ({@value #INK_SLOT_ID}): Charges, drains, or balances Ink-capable items directly with RS storage.
 *       In {@link TransferMode#BALANCE} mode, follows Spectrum's Color Picker equilibrium rule (taking at most
 *       half of RS's stored Ink for each color, balancing to {@code (rs + item) / 2}).</li>
 *   <li>Slot 1 ({@value #PIGMENT_SLOT_ID}): Supports all vanilla Spectrum Color Picker {@link InkConvertingRecipe}
 *       recipes, converting pigments/dyes/items directly into Ink inside RS storage.</li>
 *   <li>Exposes {@link InkCapabilities#BLOCK} backed directly by RS {@link RootStorage} for Spectrum Pastel Ink Nodes.</li>
 * </ul>
 */
public final class InkChargerBlockEntity
    extends AbstractBaseNetworkNodeContainerBlockEntity<SimpleNetworkNode>
    implements NetworkNodeExtendedMenuProvider<InkChargerData>, BlockEntityWithDrops {
    public static final int INK_SLOT_ID = 0;
    public static final int PIGMENT_SLOT_ID = 1;
    public static final int SLOTS = 2;
    private static final long BASE_ENERGY_USAGE = 8L;
    private static final long ITEM_TRANSFER_RATE = 4_096L;
    private static final long TICKS_PER_CONVERSION = 5L;
    private static final String TAG_ITEMS = "items";
    private static final String TAG_SELECTED_COLOR = "selected_color";
    private static final String TAG_TRANSFER_MODE = "transfer_mode";

    private final Actor actor = () -> "InkCharger";
    private final SimpleContainer itemContainer;
    private final IItemHandler automationItemHandler;
    private final RsNetworkInkCapability inkCapability;
    private Optional<InkColor> selectedColor = Optional.empty();
    private TransferMode transferMode = TransferMode.EXPORT_CHARGE;
    @Nullable
    private RecipeHolder<InkConvertingRecipe> cachedConvertingRecipe;

    public InkChargerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.getInkCharger(), pos, state, new SimpleNetworkNode(BASE_ENERGY_USAGE));
        this.itemContainer = new SimpleContainer(SLOTS) {
            @Override
            public boolean canPlaceItem(int slot, ItemStack stack) {
                return slot == INK_SLOT_ID ? isInkItem(stack) : isPigmentInput(stack);
            }
        };
        this.itemContainer.addListener(c -> this.setChanged());
        this.automationItemHandler = new AutomationItemHandler();
        this.inkCapability = new RsNetworkInkCapability(
            this::getActiveNetwork,
            this::getTransferMode,
            this::getSelectedColor,
            this::setChanged
        );
    }

    public static boolean isInkItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ItemStack single = stack.copyWithCount(1);
        return single.getCapability(InkCapabilities.ITEM, null) != null;
    }

    public static boolean isPigmentInput(ItemStack stack) {
        return !stack.isEmpty() && InkConvertingRecipe.isInput(stack.getItem());
    }

    /**
     * Computes signed equilibrium transfer amount for Spectrum Color Picker's Balance rule:
     * positive = RS -> Item (at most half of RS's stored ink per color, balancing at midpoint {@code (rs + item) / 2});
     * negative = Item -> RS; {@code 0} = already balanced.
     */
    public static long computeBalanceTransfer(long rsStored, long itemStored, long itemRoom, long maxRate) {
        if (maxRate <= 0L) {
            return 0L;
        }
        long midpoint = (rsStored + itemStored) / 2L;
        if (itemStored < midpoint) {
            long need = midpoint - itemStored;
            return Math.min(need, Math.min(Math.max(0L, itemRoom), maxRate));
        }
        if (itemStored > midpoint) {
            long excess = itemStored - midpoint;
            return -Math.min(excess, maxRate);
        }
        return 0L;
    }

    @Nullable
    private Network getActiveNetwork() {
        return this.mainNetworkNode.isActive() ? this.mainNetworkNode.getNetwork() : null;
    }

    public InkCapability getInkCapability() {
        return this.inkCapability;
    }

    public Optional<InkColor> getSelectedColor() {
        return this.selectedColor;
    }

    public void setSelectedColor(Optional<InkColor> selectedColor) {
        this.selectedColor = selectedColor;
        this.setChanged();
    }

    public TransferMode getTransferMode() {
        return this.transferMode;
    }

    public void setTransferMode(TransferMode transferMode) {
        this.transferMode = transferMode;
        this.setChanged();
    }

    public SimpleContainer getItemContainer() {
        return this.itemContainer;
    }

    public IItemHandler getAutomationItemHandler() {
        return this.automationItemHandler;
    }

    public Map<InkColor, Long> snapshotRsInk() {
        Map<InkColor, Long> snapshot = new HashMap<>();
        Network network = this.getActiveNetwork();
        if (network == null) {
            return snapshot;
        }
        RootStorage root = network.getComponent(StorageNetworkComponent.class);
        for (InkColor color : InkColors.ordered()) {
            long amount = root.get(new InkResource(color));
            if (amount > 0L) {
                snapshot.put(color, amount);
            }
        }
        return snapshot;
    }

    public long snapshotRsInkCapacity(Map<InkColor, Long> storedSnapshot) {
        long storedTotal = 0L;
        for (long v : storedSnapshot.values()) {
            storedTotal += v;
        }
        Network network = this.getActiveNetwork();
        if (network == null) {
            return Math.max(1L, storedTotal);
        }
        RootStorage root = network.getComponent(StorageNetworkComponent.class);
        long freeSample = root.insert(new InkResource(InkColors.CYAN), 1_000_000_000L, Action.SIMULATE, this.actor);
        long estTotal = storedTotal + freeSample;
        return Math.max(Math.max(1L, storedTotal), estTotal);
    }

    @Override
    public void doWork() {
        super.doWork();
        if (this.level == null || this.level.isClientSide()) {
            return;
        }
        Network network = this.getActiveNetwork();
        if (network == null) {
            return;
        }
        RootStorage rootStorage = network.getComponent(StorageNetworkComponent.class);
        boolean changed = false;

        // 1. Handle Ink-capable item in slot 0 according to current mode
        ItemStack inkStack = this.itemContainer.getItem(INK_SLOT_ID);
        if (!inkStack.isEmpty()) {
            boolean inkChanged = switch (this.transferMode) {
                case EXPORT_CHARGE -> this.chargeItemFromRs(inkStack, rootStorage);
                case IMPORT_DRAIN -> this.drainItemToRs(inkStack, rootStorage);
                case BALANCE -> this.balanceItemWithRs(inkStack, rootStorage);
            };
            if (inkChanged) {
                changed = true;
            }
        }

        // 2. Handle vanilla Color Picker InkConvertingRecipe in slot 1 (every 5 ticks, directly into RS storage)
        if (this.level instanceof ServerLevel serverLevel
            && serverLevel.getGameTime() % TICKS_PER_CONVERSION == 0L
            && !this.itemContainer.getItem(PIGMENT_SLOT_ID).isEmpty()) {
            if (this.tryConvertPigmentToRs(serverLevel, rootStorage)) {
                changed = true;
            }
        }

        if (changed) {
            this.itemContainer.setChanged();
            this.setChanged();
        }
    }

    private boolean tryConvertPigmentToRs(ServerLevel serverLevel, RootStorage rootStorage) {
        ItemStack pigmentStack = this.itemContainer.getItem(PIGMENT_SLOT_ID);
        if (pigmentStack.isEmpty()) {
            return false;
        }
        Optional<RecipeHolder<InkConvertingRecipe>> recipeOpt = serverLevel.getRecipeManager()
            .getRecipeFor(SpectrumRecipeTypes.INK_CONVERTING, new SingleRecipeInput(pigmentStack), serverLevel, this.cachedConvertingRecipe);
        if (recipeOpt.isEmpty()) {
            this.cachedConvertingRecipe = null;
            return false;
        }
        this.cachedConvertingRecipe = recipeOpt.get();
        InkConvertingRecipe recipe = this.cachedConvertingRecipe.value();
        InkColor inkColor = recipe.getInkColor();
        long inkAmount = recipe.getInkAmount();
        if (inkAmount <= 0L) {
            return false;
        }
        InkResource key = new InkResource(inkColor);
        long simulated = rootStorage.insert(key, inkAmount, Action.SIMULATE, this.actor);
        if (simulated < inkAmount) {
            return false;
        }
        long inserted = rootStorage.insert(key, inkAmount, Action.EXECUTE, this.actor);
        if (inserted < inkAmount) {
            return false;
        }
        pigmentStack.shrink(1);
        if (SpectrumConfig.CONFIG.BlockSoundVolume.get() > 0.0) {
            serverLevel.playSound(
                null,
                this.worldPosition,
                SpectrumSoundEvents.COLOR_PICKER_PROCESSING,
                SoundSource.BLOCKS,
                SpectrumConfig.CONFIG.BlockSoundVolume.get().floatValue() / 3.0F,
                1.0F
            );
        }
        PlayParticleWithRandomOffsetAndVelocityPayload.playParticleWithRandomOffsetAndVelocity(
            serverLevel,
            new Vec3(this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 0.7, this.worldPosition.getZ() + 0.5),
            ColoredFluidRisingParticleEffect.of(inkColor.getColorARGB()),
            5,
            new Vec3(0.22, 0.0, 0.22),
            new Vec3(0.0, 0.1, 0.0)
        );
        return true;
    }

    private boolean balanceItemWithRs(ItemStack stack, RootStorage rootStorage) {
        InkCapability cap = stack.getCapability(InkCapabilities.ITEM, null);
        if (cap == null) {
            return false;
        }
        InkStorage storage = cap.getStorage();
        if (this.selectedColor.isPresent()) {
            return this.balanceColor(cap, storage, this.selectedColor.get(), ITEM_TRANSFER_RATE, rootStorage) > 0L;
        }
        if (storage instanceof SingleInkStorage single && !single.isEmpty() && single.getStoredColor() != null) {
            return this.balanceColor(cap, storage, single.getStoredColor(), ITEM_TRANSFER_RATE, rootStorage) > 0L;
        }
        long remaining = ITEM_TRANSFER_RATE;
        boolean any = false;
        for (InkColor color : InkColors.ordered()) {
            if (remaining <= 0L) {
                break;
            }
            if (!storage.accepts(color) && storage.getEnergy(color) <= 0L) {
                continue;
            }
            long moved = this.balanceColor(cap, storage, color, remaining, rootStorage);
            if (moved > 0L) {
                any = true;
                remaining -= moved;
                if (storage instanceof SingleInkStorage) {
                    break;
                }
            }
        }
        return any;
    }

    private long balanceColor(InkCapability cap, InkStorage storage, InkColor color, long maxTransfer, RootStorage rootStorage) {
        long rsStored = rootStorage.get(new InkResource(color));
        long itemStored = storage.getEnergy(color);
        long itemRoom = cap.canFill() ? InkStorageUtil.getSafeRoom(storage, color) : 0L;
        long signedDelta = computeBalanceTransfer(rsStored, itemStored, itemRoom, maxTransfer);
        if (signedDelta > 0L && cap.canFill()) {
            return this.chargeColor(cap, storage, color, signedDelta, rootStorage);
        }
        if (signedDelta < 0L && cap.canDrain(false)) {
            return this.drainColor(cap, storage, color, -signedDelta, rootStorage);
        }
        return 0L;
    }

    private boolean chargeItemFromRs(ItemStack stack, RootStorage rootStorage) {
        InkCapability cap = stack.getCapability(InkCapabilities.ITEM, null);
        if (cap == null || !cap.canFill()) {
            return false;
        }
        InkStorage storage = cap.getStorage();
        if (storage.isFull()) {
            return false;
        }
        if (this.selectedColor.isPresent()) {
            return this.chargeColor(cap, storage, this.selectedColor.get(), ITEM_TRANSFER_RATE, rootStorage) > 0L;
        }
        if (storage instanceof SingleInkStorage single && !single.isEmpty() && single.getStoredColor() != null) {
            return this.chargeColor(cap, storage, single.getStoredColor(), ITEM_TRANSFER_RATE, rootStorage) > 0L;
        }
        long remaining = ITEM_TRANSFER_RATE;
        boolean any = false;
        for (InkColor color : InkColors.ordered()) {
            if (remaining <= 0L) {
                break;
            }
            if (InkStorageUtil.getSafeRoom(storage, color) <= 0L) {
                continue;
            }
            long added = this.chargeColor(cap, storage, color, remaining, rootStorage);
            if (added > 0L) {
                any = true;
                remaining -= added;
                if (storage instanceof SingleInkStorage) {
                    break;
                }
            }
        }
        return any;
    }

    private long chargeColor(InkCapability cap, InkStorage storage, InkColor color, long maxTransfer, RootStorage rootStorage) {
        long room = InkStorageUtil.getSafeRoom(storage, color);
        long want = Math.min(room, maxTransfer);
        if (want <= 0L) {
            return 0L;
        }
        InkResource key = new InkResource(color);
        long available = rootStorage.extract(key, want, Action.SIMULATE, this.actor);
        if (available <= 0L) {
            return 0L;
        }
        long extracted = rootStorage.extract(key, available, Action.EXECUTE, this.actor);
        if (extracted <= 0L) {
            return 0L;
        }
        long added = InkStorageUtil.addInk(storage, color, extracted);
        if (added < extracted) {
            rootStorage.insert(key, extracted - added, Action.EXECUTE, this.actor);
        }
        if (added > 0L) {
            cap.markDirty();
        }
        return added;
    }

    private boolean drainItemToRs(ItemStack stack, RootStorage rootStorage) {
        InkCapability cap = stack.getCapability(InkCapabilities.ITEM, null);
        if (cap == null || !cap.canDrain(false)) {
            return false;
        }
        InkStorage storage = cap.getStorage();
        if (storage.isEmpty()) {
            return false;
        }
        if (this.selectedColor.isPresent()) {
            return this.drainColor(cap, storage, this.selectedColor.get(), ITEM_TRANSFER_RATE, rootStorage) > 0L;
        }
        long remaining = ITEM_TRANSFER_RATE;
        boolean any = false;
        for (InkColor color : InkColors.ordered()) {
            if (remaining <= 0L) {
                break;
            }
            long drained = this.drainColor(cap, storage, color, remaining, rootStorage);
            if (drained > 0L) {
                any = true;
                remaining -= drained;
            }
        }
        return any;
    }

    private long drainColor(InkCapability cap, InkStorage storage, InkColor color, long maxTransfer, RootStorage rootStorage) {
        long stored = storage.getEnergy(color);
        long want = Math.min(stored, maxTransfer);
        if (want <= 0L) {
            return 0L;
        }
        InkResource key = new InkResource(color);
        long canInsert = rootStorage.insert(key, want, Action.SIMULATE, this.actor);
        if (canInsert <= 0L) {
            return 0L;
        }
        long drained = InkStorageUtil.drainInk(storage, color, canInsert);
        if (drained <= 0L) {
            return 0L;
        }
        long inserted = rootStorage.insert(key, drained, Action.EXECUTE, this.actor);
        if (inserted < drained) {
            InkStorageUtil.addInk(storage, color, drained - inserted);
        }
        if (inserted > 0L) {
            cap.markDirty();
        }
        return inserted;
    }

    public boolean isItemFinished(ItemStack stack) {
        InkCapability cap = stack.getCapability(InkCapabilities.ITEM, null);
        if (cap == null) {
            return true;
        }
        InkStorage storage = cap.getStorage();
        if (this.transferMode == TransferMode.IMPORT_DRAIN) {
            if (this.selectedColor.isPresent()) {
                return storage.getEnergy(this.selectedColor.get()) <= 0L;
            }
            return storage.isEmpty();
        }
        if (this.transferMode == TransferMode.BALANCE) {
            Network net = this.getActiveNetwork();
            if (net == null) {
                return false;
            }
            RootStorage root = net.getComponent(StorageNetworkComponent.class);
            if (this.selectedColor.isPresent()) {
                InkColor c = this.selectedColor.get();
                return computeBalanceTransfer(root.get(new InkResource(c)), storage.getEnergy(c), InkStorageUtil.getSafeRoom(storage, c), 1L) == 0L;
            }
            for (InkColor c : InkColors.ordered()) {
                if (computeBalanceTransfer(root.get(new InkResource(c)), storage.getEnergy(c), InkStorageUtil.getSafeRoom(storage, c), 1L) != 0L) {
                    return false;
                }
            }
            return true;
        }
        if (this.selectedColor.isPresent()) {
            return InkStorageUtil.getSafeRoom(storage, this.selectedColor.get()) <= 0L;
        }
        return storage.isFull();
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.put(TAG_ITEMS, ContainerUtil.write(this.itemContainer, provider));
    }

    @Override
    public void writeConfiguration(CompoundTag tag, HolderLookup.Provider provider) {
        super.writeConfiguration(tag, provider);
        tag.putInt(TAG_TRANSFER_MODE, this.transferMode.id());
        this.selectedColor.ifPresent(color -> tag.putString(TAG_SELECTED_COLOR, color.getID().toString()));
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        if (tag.contains(TAG_ITEMS)) {
            ContainerUtil.read(tag.getCompound(TAG_ITEMS), this.itemContainer, provider);
        }
        super.loadAdditional(tag, provider);
    }

    @Override
    public void readConfiguration(CompoundTag tag, HolderLookup.Provider provider) {
        super.readConfiguration(tag, provider);
        if (tag.contains(TAG_TRANSFER_MODE)) {
            this.transferMode = TransferMode.byId(tag.getInt(TAG_TRANSFER_MODE));
        }
        if (tag.contains(TAG_SELECTED_COLOR)) {
            this.selectedColor = InkColor.ofIdString(tag.getString(TAG_SELECTED_COLOR));
        } else {
            this.selectedColor = Optional.empty();
        }
    }

    @Override
    public NonNullList<ItemStack> getDrops() {
        NonNullList<ItemStack> drops = NonNullList.create();
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = this.itemContainer.getItem(i);
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
        return drops;
    }

    @Override
    public Component getName() {
        return this.overrideName(Component.translatable("block.refined_spectrum.ink_charger"));
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory inventory, Player player) {
        return new InkChargerContainerMenu(syncId, player, this, this.itemContainer);
    }

    @Override
    public InkChargerData getMenuData() {
        Map<InkColor, Long> snapshot = this.snapshotRsInk();
        long cap = this.snapshotRsInkCapacity(snapshot);
        return new InkChargerData(snapshot, cap, this.selectedColor, this.transferMode.id());
    }

    @Override
    public StreamEncoder<RegistryFriendlyByteBuf, InkChargerData> getMenuCodec() {
        return InkChargerData.STREAM_CODEC;
    }

    private final class AutomationItemHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot >= 0 && slot < SLOTS ? InkChargerBlockEntity.this.itemContainer.getItem(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) {
                return stack;
            }
            if (slot == INK_SLOT_ID) {
                if (!isInkItem(stack) || !InkChargerBlockEntity.this.itemContainer.getItem(INK_SLOT_ID).isEmpty()) {
                    return stack;
                }
                ItemStack single = stack.copyWithCount(1);
                if (InkChargerBlockEntity.this.isItemFinished(single)) {
                    return stack;
                }
                if (!simulate) {
                    InkChargerBlockEntity.this.itemContainer.setItem(INK_SLOT_ID, single);
                }
                return stack.copyWithCount(stack.getCount() - 1);
            }
            if (slot == PIGMENT_SLOT_ID) {
                if (!isPigmentInput(stack)) {
                    return stack;
                }
                ItemStack existing = InkChargerBlockEntity.this.itemContainer.getItem(PIGMENT_SLOT_ID);
                if (existing.isEmpty()) {
                    int max = Math.min(stack.getCount(), stack.getMaxStackSize());
                    if (!simulate) {
                        InkChargerBlockEntity.this.itemContainer.setItem(PIGMENT_SLOT_ID, stack.copyWithCount(max));
                    }
                    return stack.getCount() == max ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - max);
                }
                if (!ItemStack.isSameItemSameComponents(existing, stack)) {
                    return stack;
                }
                int space = existing.getMaxStackSize() - existing.getCount();
                if (space <= 0) {
                    return stack;
                }
                int toAdd = Math.min(space, stack.getCount());
                if (!simulate) {
                    existing.grow(toAdd);
                    InkChargerBlockEntity.this.itemContainer.setChanged();
                }
                return stack.getCount() == toAdd ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - toAdd);
            }
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot != INK_SLOT_ID || amount <= 0) {
                return ItemStack.EMPTY;
            }
            ItemStack current = InkChargerBlockEntity.this.itemContainer.getItem(INK_SLOT_ID);
            if (current.isEmpty() || !InkChargerBlockEntity.this.isItemFinished(current)) {
                return ItemStack.EMPTY;
            }
            if (simulate) {
                return current.copy();
            }
            return InkChargerBlockEntity.this.itemContainer.removeItem(INK_SLOT_ID, 1);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == INK_SLOT_ID ? 1 : 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == INK_SLOT_ID ? isInkItem(stack) : isPigmentInput(stack);
        }
    }
}
