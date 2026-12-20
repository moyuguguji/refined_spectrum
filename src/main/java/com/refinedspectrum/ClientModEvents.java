package com.refinedspectrum;

import com.refinedmods.refinedstorage.common.api.RefinedStorageClientApi;
import com.refinedspectrum.charger.InkChargerScreen;
import com.refinedspectrum.content.ModItems;
import com.refinedspectrum.content.ModMenus;
import com.refinedspectrum.ink.InkResource;
import com.refinedspectrum.ink.client.InkResourceRendering;
import com.refinedspectrum.ink.grid.InkGridInsertionHint;
import com.refinedspectrum.ink.storage.InkStorageVariant;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class ClientModEvents {
    private ClientModEvents() {
    }

    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            RefinedStorageClientApi.INSTANCE.registerResourceRendering(InkResource.class, new InkResourceRendering());
            RefinedStorageClientApi.INSTANCE.addAlternativeGridInsertionHint(new InkGridInsertionHint());
            ResourceLocation diskModel = RefinedSpectrumMod.id("block/disk/ink_disk");
            for (InkStorageVariant variant : InkStorageVariant.values()) {
                RefinedStorageClientApi.INSTANCE.registerDiskModel(ModItems.getInkStorageDisk(variant), diskModel);
            }
        });
    }

    public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.getInkStorageBlock(), new MenuScreens.ScreenConstructor<AbstractContainerMenu, AbstractContainerScreen<AbstractContainerMenu>>() {
            @Override
            public AbstractContainerScreen<AbstractContainerMenu> create(AbstractContainerMenu menu, Inventory inventory, Component title) {
                return RefinedStorageClientApi.INSTANCE.createStorageBlockScreen(menu, inventory, title, InkResource.class);
            }
        });
        event.register(ModMenus.getInkCharger(), InkChargerScreen::new);
    }
}
