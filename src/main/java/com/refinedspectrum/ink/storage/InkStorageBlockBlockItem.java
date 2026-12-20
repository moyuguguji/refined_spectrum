package com.refinedspectrum.ink.storage;

import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.storage.AbstractStorageContainerBlockItem;
import com.refinedmods.refinedstorage.common.api.storage.SerializableStorage;
import com.refinedmods.refinedstorage.common.api.storage.StorageBlockProvider;
import com.refinedmods.refinedstorage.common.api.storage.StorageRepository;
import com.refinedmods.refinedstorage.common.api.support.HelpTooltipComponent;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceFactory;
import com.refinedmods.refinedstorage.common.content.Blocks;
import com.refinedmods.refinedstorage.common.storage.StorageVariant;
import com.refinedmods.refinedstorage.common.storage.UpgradeableStorageContainer;
import com.refinedspectrum.content.ModBlockEntities;
import com.refinedspectrum.content.ModItems;
import com.refinedspectrum.content.ModMenus;
import com.refinedspectrum.ink.InkAmountFormatter;
import com.refinedspectrum.ink.InkResourceFactory;
import com.refinedspectrum.ink.InkResourceType;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class InkStorageBlockBlockItem extends AbstractStorageContainerBlockItem implements UpgradeableStorageContainer {
    private static final Component CREATIVE_HELP = Component.translatable("item.refined_spectrum.creative_ink_storage_block.help");

    private final InkStorageVariant variant;
    private final Component helpText;

    public InkStorageBlockBlockItem(Block block, InkStorageVariant variant) {
        super(block, new Item.Properties().stacksTo(1).fireResistant(), RefinedStorageApi.INSTANCE.getStorageContainerItemHelper());
        this.variant = variant;
        this.helpText = variant.getCapacity() == null
            ? CREATIVE_HELP
            : Component.translatable("item.refined_spectrum.ink_storage_block.help", InkAmountFormatter.format(variant.getCapacity()));
    }

    @Nullable
    @Override
    protected Long getCapacity() {
        return this.variant.getCapacity();
    }

    @Override
    protected String formatAmount(long amount) {
        return InkAmountFormatter.format(amount);
    }

    @Override
    protected SerializableStorage createStorage(StorageRepository storageRepository) {
        return InkResourceType.STORAGE_TYPE.create(this.variant.getCapacity(), storageRepository::markAsChanged);
    }

    @Override
    protected ItemStack createPrimaryDisassemblyByproduct(int count) {
        return new ItemStack(Blocks.INSTANCE.getMachineCasing(), count);
    }

    @Nullable
    @Override
    protected ItemStack createSecondaryDisassemblyByproduct(int count) {
        return this.variant == InkStorageVariant.CREATIVE
            ? null
            : new ItemStack(ModItems.getInkStoragePart(this.variant), count);
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext ctx, BlockState state) {
        if (ctx.getPlayer() instanceof ServerPlayer serverPlayer
            && !RefinedStorageApi.INSTANCE.canPlaceNetworkNode(serverPlayer, ctx.getLevel(), ctx.getClickedPos(), state)) {
            return false;
        }
        return super.placeBlock(ctx, state);
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.of(new HelpTooltipComponent(this.helpText));
    }

    @Override
    public StorageVariant getVariant() {
        return this.variant;
    }

    @Override
    public void transferTo(ItemStack from, ItemStack to) {
        this.helper.markAsToTransfer(from, to);
    }

    public static final class ProviderImpl implements StorageBlockProvider {
        private final InkStorageVariant variant;
        private final Component displayName;

        public ProviderImpl(InkStorageVariant variant) {
            this.variant = variant;
            this.displayName = Component.translatable("block.refined_spectrum." + variant.getName() + "_ink_storage_block");
        }

        @Override
        public SerializableStorage createStorage(Runnable listener) {
            return InkResourceType.STORAGE_TYPE.create(this.variant.getCapacity(), listener);
        }

        @Override
        public Component getDisplayName() {
            return this.displayName;
        }

        @Override
        public long getEnergyUsage() {
            return this.variant.getEnergyUsage();
        }

        @Override
        public ResourceFactory getResourceFactory() {
            return InkResourceFactory.INSTANCE;
        }

        @Override
        public BlockEntityType<?> getBlockEntityType() {
            return ModBlockEntities.getInkStorageBlock(this.variant);
        }

        @Override
        public MenuType<?> getMenuType() {
            return ModMenus.getInkStorageBlock();
        }
    }
}
