package com.refinedspectrum.compat.emi;

import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridScreen;
import com.refinedmods.refinedstorage.common.content.Menus;
import com.refinedspectrum.autocrafting.client.PatternGridSpectrumScreenAccess;
import com.refinedspectrum.content.ModBlocks;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.compat.emi.SpectrumEmiRecipeCategories;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import net.minecraft.client.renderer.Rect2i;

@EmiEntrypoint
public final class RefinedSpectrumEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        for (InkColor color : InkColors.ordered()) {
            registry.addEmiStack(new InkEmiStack(color, 1L));
        }
        registry.addRecipeHandler(Menus.INSTANCE.getPatternGrid(), new SpectrumPatternGridEmiHandler());

        // Prevent EMI sidebar from overlapping the Spectrum crafting mode tab panel beside PatternGridScreen
        registry.addExclusionArea(PatternGridScreen.class, (screen, consumer) -> {
            if (screen instanceof PatternGridSpectrumScreenAccess access) {
                Rect2i bounds = access.refinedSpectrum$getPanelBounds();
                consumer.accept(new Bounds(bounds.getX(), bounds.getY(), bounds.getWidth(), bounds.getHeight()));
            }
        });

        // RS Ink Accessor supports all vanilla Color Picker ink-converting recipes directly into RS storage
        registry.addWorkstation(SpectrumEmiRecipeCategories.INK_CONVERTING, EmiStack.of(ModBlocks.getInkCharger()));
    }
}
