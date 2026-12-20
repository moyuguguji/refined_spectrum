package com.refinedspectrum;

import com.refinedmods.refinedstorage.common.api.RefinedStorageApi;
import com.refinedmods.refinedstorage.common.api.support.network.AbstractNetworkNodeContainerBlockEntity;
import com.refinedmods.refinedstorage.common.content.BlockConstants;
import com.refinedmods.refinedstorage.common.content.BlockEntities;
import com.refinedmods.refinedstorage.common.content.Items;
import com.refinedmods.refinedstorage.common.storage.StorageContainerUpgradeRecipe;
import com.refinedmods.refinedstorage.common.storage.StorageContainerUpgradeRecipeSerializer;
import com.refinedmods.refinedstorage.common.support.SimpleItem;
import com.refinedmods.refinedstorage.common.upgrade.UpgradeDestinations;
import com.refinedmods.refinedstorage.neoforge.api.RefinedStorageNeoForgeApi;
import com.refinedspectrum.autocrafting.SpectrumCableNodeHolder;
import com.refinedspectrum.autocrafting.SpectrumMachineNetworkComponent;
import com.refinedspectrum.charger.InkChargerBlock;
import com.refinedspectrum.charger.InkChargerBlockEntity;
import com.refinedspectrum.charger.InkChargerContainerMenu;
import com.refinedspectrum.charger.InkChargerData;
import com.refinedspectrum.content.ModBlockEntities;
import com.refinedspectrum.content.ModBlocks;
import com.refinedspectrum.content.ModDataComponents;
import com.refinedspectrum.content.ModItems;
import com.refinedspectrum.content.ModMenus;
import com.refinedspectrum.ink.InkExporterTransferStrategyFactory;
import com.refinedspectrum.ink.InkExternalStorageProviderFactory;
import com.refinedspectrum.ink.InkImporterTransferStrategyFactory;
import com.refinedspectrum.ink.InkPatternProviderExternalPatternSinkFactory;
import com.refinedspectrum.ink.InkResource;
import com.refinedspectrum.ink.InkResourceContainerInsertStrategy;
import com.refinedspectrum.ink.InkResourceFactory;
import com.refinedspectrum.ink.InkResourceType;
import com.refinedspectrum.ink.InkStorageMonitorInsertionStrategy;
import com.refinedspectrum.ink.InterfaceInkCapabilityAdapter;
import com.refinedspectrum.ink.RsNetworkInkCapability;
import com.refinedspectrum.ink.grid.InkGridExtractionStrategy;
import com.refinedspectrum.ink.grid.InkGridInsertionStrategy;
import com.refinedspectrum.ink.grid.InkGridResourceRepositoryMapper;
import com.refinedspectrum.ink.storage.InkStorageBlockBlockItem;
import com.refinedspectrum.ink.storage.InkStorageDiskItem;
import com.refinedspectrum.ink.storage.InkStorageVariant;
import com.refinedspectrum.network.ModPayloads;
import com.refinedspectrum.pastel.PastelNodeNetworkComponent;
import com.refinedspectrum.pastel.PastelNodeRsHolder;
import com.refinedspectrum.upgrade.ResonanceUpgradeItem;
import com.refinedspectrum.xp.KnowledgeGemFluidHandlerItem;
import com.refinedspectrum.xp.KnowledgeGemLiquidXpHandler;
import de.dafuqs.spectrum.api.ink.capability.InkCapabilities;
import de.dafuqs.spectrum.items.magic_items.KnowledgeGemItem;
import de.dafuqs.spectrum.registries.SpectrumBlockEntities;
import de.dafuqs.spectrum.registries.SpectrumItems;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(RefinedSpectrumMod.MOD_ID)
public final class RefinedSpectrumMod {
    public static final String MOD_ID = "refined_spectrum";
    public static final ResourceLocation INK_RESOURCE_ID = id("ink");

    public RefinedSpectrumMod(IEventBus eventBus, ModContainer modContainer) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            eventBus.addListener(ClientModEvents::onClientSetup);
            eventBus.addListener(ClientModEvents::onRegisterMenuScreens);
        }

        eventBus.addListener(this::onCommonSetup);
        eventBus.addListener(this::onBuildCreativeTabContents);
        eventBus.addListener(this::onRegisterCapabilities);
        eventBus.addListener(ModPayloads::onRegisterPayloadHandlers);

        NeoForge.EVENT_BUS.addListener(KnowledgeGemLiquidXpHandler::onRightClickBlock);

        DeferredRegister<DataComponentType<?>> dataComponents = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MOD_ID);
        ModDataComponents.setSpectrumPatternMode(
            dataComponents.register("spectrum_pattern_mode", ModDataComponents::createStringComponent)
        );
        ModDataComponents.setFusionRitualRecipe(
            dataComponents.register("fusion_ritual_recipe", ModDataComponents::createStringComponent)
        );
        dataComponents.register(eventBus);

        DeferredRegister<Block> blocks = DeferredRegister.create(BuiltInRegistries.BLOCK, MOD_ID);
        registerBlocks(blocks);
        blocks.register(eventBus);

        DeferredRegister<Item> items = DeferredRegister.create(BuiltInRegistries.ITEM, MOD_ID);
        registerItems(items);
        items.register(eventBus);

        DeferredRegister<BlockEntityType<?>> blockEntities = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, MOD_ID);
        registerBlockEntities(blockEntities);
        blockEntities.register(eventBus);

        DeferredRegister<MenuType<?>> menus = DeferredRegister.create(BuiltInRegistries.MENU, MOD_ID);
        registerMenus(menus);
        menus.register(eventBus);

        DeferredRegister<RecipeSerializer<?>> recipeSerializers = DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, MOD_ID);
        registerRecipeSerializers(recipeSerializers);
        recipeSerializers.register(eventBus);

        DeferredRegister<CreativeModeTab> creativeTabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
        creativeTabs.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.refined_spectrum"))
            .icon(() -> new ItemStack(ModItems.getInkCharger()))
            .displayItems((params, output) -> populateTabItems(output::accept))
            .build());
        creativeTabs.register(eventBus);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void registerBlocks(DeferredRegister<Block> blocks) {
        for (InkStorageVariant variant : InkStorageVariant.values()) {
            ModBlocks.setInkStorageBlock(
                variant,
                blocks.register(
                    variant.getStorageBlockId().getPath(),
                    () -> RefinedStorageApi.INSTANCE.createStorageBlock(
                        BlockConstants.PROPERTIES,
                        new InkStorageBlockBlockItem.ProviderImpl(variant)
                    )
                )
            );
        }
        ModBlocks.setInkCharger(blocks.register("ink_charger", InkChargerBlock::new));
    }

    private static void registerItems(DeferredRegister<Item> items) {
        for (InkStorageVariant variant : InkStorageVariant.values()) {
            if (variant.getStoragePartId() != null) {
                ModItems.setInkStoragePart(variant, items.register(variant.getStoragePartId().getPath(), SimpleItem::new));
            }
            ModItems.setInkStorageDisk(
                variant,
                items.register(
                    variant.getStorageDiskId().getPath(),
                    () -> new InkStorageDiskItem(RefinedStorageApi.INSTANCE.getStorageContainerItemHelper(), variant)
                )
            );
            ModItems.setInkStorageBlock(
                variant,
                items.register(
                    variant.getStorageBlockId().getPath(),
                    () -> new InkStorageBlockBlockItem(ModBlocks.getInkStorageBlock(variant), variant)
                )
            );
        }
        ModItems.setInkCharger(items.register("ink_charger", () -> ModBlocks.getInkCharger().createBlockItem()));
        ModItems.setResonanceUpgrade(items.register("resonance_upgrade", ResonanceUpgradeItem::new));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerBlockEntities(DeferredRegister<BlockEntityType<?>> blockEntities) {
        for (InkStorageVariant variant : InkStorageVariant.values()) {
            ModBlockEntities.setInkStorageBlock(
                variant,
                blockEntities.register(
                    variant.getStorageBlockId().getPath(),
                    () -> new BlockEntityType(
                        (pos, state) -> RefinedStorageApi.INSTANCE.createStorageBlockEntity(
                            pos, state, new InkStorageBlockBlockItem.ProviderImpl(variant)
                        ),
                        Set.of(ModBlocks.getInkStorageBlock(variant)),
                        null
                    )
                )
            );
        }
        ModBlockEntities.setInkCharger(
            blockEntities.register(
                "ink_charger",
                () -> BlockEntityType.Builder.of(InkChargerBlockEntity::new, ModBlocks.getInkCharger()).build(null)
            )
        );
    }

    private static void registerMenus(DeferredRegister<MenuType<?>> menus) {
        ModMenus.setInkStorageBlock(
            menus.register(
                "ink_storage_block",
                () -> IMenuTypeExtension.create((syncId, inv, buf) -> {
                    var data = RefinedStorageApi.INSTANCE.getStorageBlockDataStreamCodec().decode(buf);
                    return RefinedStorageApi.INSTANCE.createStorageBlockContainerMenu(
                        syncId, inv.player, data, InkResourceFactory.INSTANCE, ModMenus.getInkStorageBlock()
                    );
                })
            )
        );
        ModMenus.setInkCharger(
            menus.register(
                "ink_charger",
                () -> IMenuTypeExtension.create((syncId, inv, buf) ->
                    new InkChargerContainerMenu(syncId, inv, InkChargerData.STREAM_CODEC.decode(buf))
                )
            )
        );
    }

    private static void registerRecipeSerializers(DeferredRegister<RecipeSerializer<?>> serializers) {
        serializers.register(
            "ink_storage_disk_upgrade",
            () -> new StorageContainerUpgradeRecipeSerializer<>(
                InkStorageVariant.values(),
                to -> new StorageContainerUpgradeRecipe<>(InkStorageVariant.values(), to, ModItems::getInkStorageDisk)
            )
        );
        serializers.register(
            "ink_storage_block_upgrade",
            () -> new StorageContainerUpgradeRecipeSerializer<>(
                InkStorageVariant.values(),
                to -> new StorageContainerUpgradeRecipe<>(InkStorageVariant.values(), to, ModItems::getInkStorageBlock)
            )
        );
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            RefinedStorageApi.INSTANCE.getResourceTypeRegistry().register(INK_RESOURCE_ID, InkResourceType.INSTANCE);
            RefinedStorageApi.INSTANCE.getAlternativeResourceFactories().add(InkResourceFactory.INSTANCE);
            RefinedStorageApi.INSTANCE.getStorageTypeRegistry().register(INK_RESOURCE_ID, InkResourceType.STORAGE_TYPE);
            RefinedStorageApi.INSTANCE.addGridResourceRepositoryMapper(InkResource.class, new InkGridResourceRepositoryMapper());
            RefinedStorageApi.INSTANCE.addGridInsertionStrategyFactory(InkGridInsertionStrategy::new);
            RefinedStorageApi.INSTANCE.addGridExtractionStrategyFactory(InkGridExtractionStrategy::new);
            RefinedStorageApi.INSTANCE.addStorageMonitorInsertionStrategy(new InkStorageMonitorInsertionStrategy());
            RefinedStorageApi.INSTANCE.addResourceContainerInsertStrategy(new InkResourceContainerInsertStrategy());
            RefinedStorageApi.INSTANCE.getImporterTransferStrategyRegistry().register(INK_RESOURCE_ID, new InkImporterTransferStrategyFactory());
            RefinedStorageApi.INSTANCE.getExporterTransferStrategyRegistry().register(INK_RESOURCE_ID, new InkExporterTransferStrategyFactory());
            RefinedStorageApi.INSTANCE.addExternalStorageProviderFactory(new InkExternalStorageProviderFactory());
            RefinedStorageApi.INSTANCE.addPatternProviderExternalPatternSinkFactory(new InkPatternProviderExternalPatternSinkFactory());

            RefinedStorageApi.INSTANCE.getNetworkComponentMapFactory().addFactory(
                SpectrumMachineNetworkComponent.class,
                network -> new SpectrumMachineNetworkComponent()
            );
            RefinedStorageApi.INSTANCE.getNetworkComponentMapFactory().addFactory(
                PastelNodeNetworkComponent.class,
                network -> new PastelNodeNetworkComponent()
            );

            RefinedStorageApi.INSTANCE.getUpgradeRegistry()
                .forDestination(UpgradeDestinations.DESTRUCTOR)
                .add(ModItems.getResonanceUpgrade(), 1);

            registerRecipeModConverters();
        });
    }

    private static void registerRecipeModConverters() {
        if (ModList.get().isLoaded("emi")) {
            try {
                Class<?> clazz = Class.forName("com.refinedspectrum.compat.emi.EmiInkResourceConverter");
                RefinedStorageApi.INSTANCE.addIngredientConverter(
                    (com.refinedmods.refinedstorage.common.api.support.resource.RecipeModIngredientConverter) clazz.getDeclaredConstructor().newInstance()
                );
            } catch (ReflectiveOperationException ignored) {
            }
        } else if (ModList.get().isLoaded("jei")) {
            try {
                Class<?> clazz = Class.forName("com.refinedspectrum.compat.jei.JeiInkResourceConverter");
                RefinedStorageApi.INSTANCE.addIngredientConverter(
                    (com.refinedmods.refinedstorage.common.api.support.resource.RecipeModIngredientConverter) clazz.getDeclaredConstructor().newInstance()
                );
            } catch (ReflectiveOperationException ignored) {
            }
        }
    }

    private void onBuildCreativeTabContents(BuildCreativeModeTabContentsEvent event) {
        ResourceKey<CreativeModeTab> rsTab = ResourceKey.create(
            Registries.CREATIVE_MODE_TAB, RefinedStorageApi.INSTANCE.getCreativeModeTabId()
        );
        if (event.getTabKey().equals(rsTab)) {
            populateTabItems(event::accept);
        }
    }

    private static void populateTabItems(java.util.function.Consumer<Item> consumer) {
        consumer.accept(ModItems.getInkCharger());
        consumer.accept(ModItems.getResonanceUpgrade());
        for (InkStorageVariant variant : InkStorageVariant.values()) {
            if (variant.getStoragePartId() != null) {
                consumer.accept(ModItems.getInkStoragePart(variant));
            }
        }
        for (InkStorageVariant variant : InkStorageVariant.values()) {
            consumer.accept(ModItems.getInkStorageDisk(variant));
        }
        for (InkStorageVariant variant : InkStorageVariant.values()) {
            consumer.accept(ModItems.getInkStorageBlock(variant));
        }
    }

    private void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        var rsNodeCap = RefinedStorageNeoForgeApi.INSTANCE.getNetworkNodeContainerProviderCapability();

        for (InkStorageVariant variant : InkStorageVariant.values()) {
            event.registerBlockEntity(
                rsNodeCap,
                ModBlockEntities.getInkStorageBlock(variant),
                (AbstractNetworkNodeContainerBlockEntity<?> be, net.minecraft.core.Direction side) -> be.getContainerProvider()
            );
        }
        event.registerBlockEntity(rsNodeCap, ModBlockEntities.getInkCharger(), (be, side) -> be.getContainerProvider());

        // Expose automation item handler on Ink Charger
        event.registerBlockEntity(
            Capabilities.ItemHandler.BLOCK,
            ModBlockEntities.getInkCharger(),
            (be, side) -> be.getAutomationItemHandler()
        );

        // Expose Spectrum InkCapability on RS Interface, Ink Charger, and Ink Storage Blocks
        // so Spectrum Pastel Network Ink Nodes can import/export Ink seamlessly.
        event.registerBlockEntity(
            InkCapabilities.BLOCK,
            BlockEntities.INSTANCE.getInterface(),
            (be, ctx) -> new InterfaceInkCapabilityAdapter(be)
        );
        event.registerBlockEntity(
            InkCapabilities.BLOCK,
            ModBlockEntities.getInkCharger(),
            (be, ctx) -> be.getInkCapability()
        );
        for (InkStorageVariant variant : InkStorageVariant.values()) {
            event.registerBlockEntity(
                InkCapabilities.BLOCK,
                ModBlockEntities.getInkStorageBlock(variant),
                (be, ctx) -> new RsNetworkInkCapability(
                    () -> be.getContainerProvider().getContainers().stream()
                        .map(c -> c.getNode().getNetwork())
                        .filter(java.util.Objects::nonNull)
                        .findFirst()
                        .orElse(null),
                    () -> RsNetworkInkCapability.TransferMode.BALANCE,
                    Optional::empty,
                    be::setChanged
                )
            );
        }

        // Register RS NetworkNodeContainerProvider on Spectrum's 7 crafting BlockEntityTypes so RS Cables connect directly
        registerSpectrumMachineCableCapability(event, SpectrumBlockEntities.PEDESTAL.get());
        registerSpectrumMachineCableCapability(event, SpectrumBlockEntities.FUSION_SHRINE.get());
        registerSpectrumMachineCableCapability(event, SpectrumBlockEntities.ENCHANTER.get());
        registerSpectrumMachineCableCapability(event, SpectrumBlockEntities.SPIRIT_INSTILLER.get());
        registerSpectrumMachineCableCapability(event, SpectrumBlockEntities.CINDERHEARTH.get());
        registerSpectrumMachineCableCapability(event, SpectrumBlockEntities.POTION_WORKSHOP.get());
        registerSpectrumMachineCableCapability(event, SpectrumBlockEntities.COLOR_PICKER.get());

        // Register RS NetworkNodeContainerProvider on Spectrum Pastel Network Nodes so they connect to RS
        // networks (via RS Cables or direct attachment to RS blocks) as wireless bridges, external storage,
        // importers (SENDER), and exporters (GATHER).
        event.registerBlockEntity(
            rsNodeCap,
            SpectrumBlockEntities.PASTEL_NODE.get(),
            (be, side) -> be instanceof PastelNodeRsHolder holder ? holder.refinedSpectrum$getContainerProvider() : null
        );

        // Expose fill-only FluidHandler on Knowledge Gem so RS Grids (and modded fluid tanks/pipes)
        // can natively fill stored XP from kibe:liquid_xp, sophisticatedcore:xp_still, and #c:experience.
        event.registerItem(
            Capabilities.FluidHandler.ITEM,
            (stack, ctx) -> stack.getItem() instanceof KnowledgeGemItem gem
                ? new KnowledgeGemFluidHandlerItem(stack, gem)
                : null,
            SpectrumItems.KNOWLEDGE_GEM.get()
        );
    }

    private static <T extends BlockEntity> void registerSpectrumMachineCableCapability(
        RegisterCapabilitiesEvent event,
        BlockEntityType<T> type
    ) {
        event.registerBlockEntity(
            RefinedStorageNeoForgeApi.INSTANCE.getNetworkNodeContainerProviderCapability(),
            type,
            (be, side) -> be instanceof SpectrumCableNodeHolder holder ? holder.refinedSpectrum$getContainerProvider() : null
        );
    }
}
