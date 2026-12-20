package com.refinedspectrum.compat.jei;

import com.refinedmods.refinedstorage.common.api.RefinedStorageClientApi;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridScreen;
import com.refinedspectrum.RefinedSpectrumMod;
import com.refinedspectrum.autocrafting.client.PatternGridSpectrumScreenAccess;
import com.refinedspectrum.ink.InkResource;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import java.util.List;
import javax.annotation.Nullable;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IModIngredientRegistration;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.TooltipFlag;

@JeiPlugin
public final class RefinedSpectrumJeiPlugin implements IModPlugin {
    public static final IIngredientType<InkStack> INK_TYPE = () -> InkStack.class;
    private static final ResourceLocation UID = RefinedSpectrumMod.id("jei_plugin");

    private static final IIngredientHelper<InkStack> HELPER = new IIngredientHelper<>() {
        @Override
        public IIngredientType<InkStack> getIngredientType() {
            return INK_TYPE;
        }

        @Override
        public String getDisplayName(InkStack ingredient) {
            return ingredient.color().getColoredInkName().getString();
        }

        @Override
        public String getUniqueId(InkStack ingredient, UidContext context) {
            ResourceLocation id = ingredient.color().getID();
            return id != null ? id.toString() : "spectrum:ink";
        }

        @Override
        public ResourceLocation getResourceLocation(InkStack ingredient) {
            ResourceLocation id = ingredient.color().getID();
            return id != null ? id : RefinedSpectrumMod.id("ink");
        }

        @Override
        public InkStack copyIngredient(InkStack ingredient) {
            return new InkStack(ingredient.color(), ingredient.amount());
        }

        @Override
        public String getErrorInfo(@Nullable InkStack ingredient) {
            return ingredient != null ? ingredient.color().toString() : "null";
        }
    };

    private static final IIngredientRenderer<InkStack> RENDERER = new IIngredientRenderer<>() {
        @Override
        public void render(GuiGraphics graphics, InkStack ingredient) {
            RefinedStorageClientApi.INSTANCE.getResourceRendering(InkResource.class)
                .render(new InkResource(ingredient.color()), graphics, 0, 0);
        }

        @Override
        public List<Component> getTooltip(InkStack ingredient, TooltipFlag tooltipFlag) {
            return List.of(ingredient.color().getColoredInkName());
        }
    };

    @Override
    public void registerIngredients(IModIngredientRegistration registration) {
        java.util.List<InkStack> stacks = new java.util.ArrayList<>();
        for (var color : InkColors.ordered()) {
            stacks.add(new InkStack(color, 100L));
        }
        registration.register(INK_TYPE, stacks, HELPER, RENDERER, InkStack.CODEC);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(PatternGridScreen.class, new IGuiContainerHandler<>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(PatternGridScreen screen) {
                if (screen instanceof PatternGridSpectrumScreenAccess access) {
                    return List.of(access.refinedSpectrum$getPanelBounds());
                }
                return List.of();
            }
        });
    }

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }
}
