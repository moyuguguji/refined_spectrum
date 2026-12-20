package com.refinedspectrum.compat.emi;

import com.refinedmods.refinedstorage.common.api.RefinedStorageClientApi;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceRendering;
import com.refinedspectrum.RefinedSpectrumMod;
import com.refinedspectrum.ink.InkResource;
import com.refinedspectrum.ink.client.InkRenderer;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import dev.emi.emi.api.render.EmiTooltipComponents;
import dev.emi.emi.api.stack.EmiStack;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class InkEmiStack extends EmiStack {
    private final InkColor color;
    private final InkResource resource;

    public InkEmiStack(InkColor color, long amount) {
        this.color = color;
        this.resource = new InkResource(color);
        this.amount = amount;
    }

    public InkColor getColor() {
        return this.color;
    }

    public InkResource getResource() {
        return this.resource;
    }

    @Override
    public EmiStack copy() {
        return new InkEmiStack(this.color, this.amount);
    }

    @Override
    public void render(GuiGraphics graphics, int x, int y, float delta, int flags) {
        InkRenderer.render(graphics.pose(), x, y, this.color);
    }

    @Override
    public boolean isEmpty() {
        return this.amount <= 0L;
    }

    @Override
    public DataComponentPatch getComponentChanges() {
        return DataComponentPatch.EMPTY;
    }

    @Override
    public Object getKey() {
        return this.color;
    }

    @Override
    public ResourceLocation getId() {
        ResourceLocation colorId = this.color.getID();
        return colorId != null ? colorId : RefinedSpectrumMod.id("ink");
    }

    @Override
    public List<Component> getTooltipText() {
        return this.isEmpty() ? Collections.emptyList() : List.of(this.getName());
    }

    @Override
    public List<ClientTooltipComponent> getTooltip() {
        List<ClientTooltipComponent> tooltips = new ArrayList<>();
        for (Component line : this.getTooltipText()) {
            tooltips.add(EmiTooltipComponents.of(line));
        }
        if (this.amount > 1L) {
            ResourceRendering rendering = RefinedStorageClientApi.INSTANCE.getResourceRendering(InkResource.class);
            tooltips.add(EmiTooltipComponents.of(Component.literal(rendering.formatAmount(this.amount))));
        }
        EmiTooltipComponents.appendModName(tooltips, "spectrum");
        tooltips.addAll(super.getTooltip());
        return tooltips;
    }

    @Override
    public Component getName() {
        return this.color.getColoredInkName();
    }
}
