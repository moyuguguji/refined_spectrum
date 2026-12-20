package com.refinedspectrum.content;

import com.refinedspectrum.charger.InkChargerContainerMenu;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

public final class ModMenus {
    private static Supplier<MenuType<AbstractContainerMenu>> inkStorageBlock;
    private static Supplier<MenuType<InkChargerContainerMenu>> inkCharger;

    private ModMenus() {
    }

    public static void setInkStorageBlock(Supplier<MenuType<AbstractContainerMenu>> supplier) {
        inkStorageBlock = supplier;
    }

    public static MenuType<AbstractContainerMenu> getInkStorageBlock() {
        return Objects.requireNonNull(inkStorageBlock).get();
    }

    public static void setInkCharger(Supplier<MenuType<InkChargerContainerMenu>> supplier) {
        inkCharger = supplier;
    }

    public static MenuType<InkChargerContainerMenu> getInkCharger() {
        return Objects.requireNonNull(inkCharger).get();
    }
}
