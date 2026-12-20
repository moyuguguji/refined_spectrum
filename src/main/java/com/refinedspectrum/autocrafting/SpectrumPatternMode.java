package com.refinedspectrum.autocrafting;

import de.dafuqs.spectrum.blocks.enchanter.EnchanterBlockEntity;
import de.dafuqs.spectrum.blocks.fusion_shrine.FusionShrineBlockEntity;
import de.dafuqs.spectrum.blocks.ink.gen.ColorPickerBlockEntity;
import de.dafuqs.spectrum.blocks.ink.sink.CinderhearthBlockEntity;
import de.dafuqs.spectrum.blocks.pedestal.PedestalBlockEntity;
import de.dafuqs.spectrum.blocks.potion_workshop.PotionWorkshopBlockEntity;
import de.dafuqs.spectrum.blocks.spirit_instiller.SpiritInstillerBlockEntity;
import de.dafuqs.spectrum.registries.SpectrumBlocks;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public enum SpectrumPatternMode {
    NONE(0, "none", "gui.refined_spectrum.pattern_grid.mode.none", null),
    PEDESTAL(1, "pedestal", "block.spectrum.pedestal_basic_amethyst", () -> new ItemStack(SpectrumBlocks.PEDESTAL_BASIC_AMETHYST.get())),
    FUSION_SHRINE(2, "fusion_shrine", "block.spectrum.fusion_shrine_basalt", () -> new ItemStack(SpectrumBlocks.FUSION_SHRINE_BASALT.get())),
    ENCHANTER(3, "enchanter", "block.spectrum.enchanter", () -> new ItemStack(SpectrumBlocks.ENCHANTER.get())),
    SPIRIT_INSTILLER(4, "spirit_instiller", "block.spectrum.spirit_instiller", () -> new ItemStack(SpectrumBlocks.SPIRIT_INSTILLER.get())),
    CINDERHEARTH(5, "cinderhearth", "block.spectrum.cinderhearth", () -> new ItemStack(SpectrumBlocks.CINDERHEARTH.get())),
    POTION_WORKSHOP(6, "potion_workshop", "block.spectrum.potion_workshop", () -> new ItemStack(SpectrumBlocks.POTION_WORKSHOP.get())),
    COLOR_PICKER(7, "color_picker", "block.spectrum.color_picker", () -> new ItemStack(SpectrumBlocks.COLOR_PICKER.get()));

    public static final SpectrumPatternMode[] SPECTRUM_MODES = new SpectrumPatternMode[]{
        PEDESTAL,
        FUSION_SHRINE,
        ENCHANTER,
        SPIRIT_INSTILLER,
        CINDERHEARTH,
        POTION_WORKSHOP,
        COLOR_PICKER
    };

    private final int id;
    private final String serializedName;
    private final String translationKey;
    @Nullable
    private final Supplier<ItemStack> iconSupplier;

    SpectrumPatternMode(int id, String serializedName, String translationKey, @Nullable Supplier<ItemStack> iconSupplier) {
        this.id = id;
        this.serializedName = serializedName;
        this.translationKey = translationKey;
        this.iconSupplier = iconSupplier;
    }

    public int id() {
        return this.id;
    }

    public String serializedName() {
        return this.serializedName;
    }

    public String translationKey() {
        return this.translationKey;
    }

    public boolean isActive() {
        return this != NONE;
    }

    public ItemStack getIcon() {
        return this.iconSupplier == null ? ItemStack.EMPTY : this.iconSupplier.get();
    }

    public Component getDisplayName() {
        return Component.translatable(this.translationKey);
    }

    public boolean matchesBlockEntity(@Nullable BlockEntity be) {
        return switch (this) {
            case NONE -> true;
            case PEDESTAL -> be instanceof PedestalBlockEntity;
            case FUSION_SHRINE -> be instanceof FusionShrineBlockEntity;
            case ENCHANTER -> be instanceof EnchanterBlockEntity;
            case SPIRIT_INSTILLER -> be instanceof SpiritInstillerBlockEntity;
            case CINDERHEARTH -> be instanceof CinderhearthBlockEntity;
            case POTION_WORKSHOP -> be instanceof PotionWorkshopBlockEntity;
            case COLOR_PICKER -> be instanceof ColorPickerBlockEntity;
        };
    }

    public static SpectrumPatternMode byId(int id) {
        for (SpectrumPatternMode mode : values()) {
            if (mode.id == id) {
                return mode;
            }
        }
        return NONE;
    }

    public static SpectrumPatternMode byName(@Nullable String name) {
        if (name == null || name.isEmpty()) {
            return NONE;
        }
        for (SpectrumPatternMode mode : values()) {
            if (mode.serializedName.equals(name)) {
                return mode;
            }
        }
        return NONE;
    }
}
