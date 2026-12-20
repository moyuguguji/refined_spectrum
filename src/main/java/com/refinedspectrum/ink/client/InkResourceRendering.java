package com.refinedspectrum.ink.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.common.api.support.resource.ResourceRendering;
import com.refinedspectrum.ink.InkAmountFormatter;
import com.refinedspectrum.ink.InkResource;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

public final class InkResourceRendering implements ResourceRendering {
    @Override
    public String formatAmount(long amount, boolean withUnits) {
        return withUnits ? InkAmountFormatter.formatWithUnits(amount) : InkAmountFormatter.format(amount);
    }

    @Override
    public Component getDisplayName(ResourceKey resourceKey) {
        if (resourceKey instanceof InkResource inkResource) {
            return inkResource.color().getColoredInkName();
        }
        return Component.empty();
    }

    @Override
    public List<Component> getTooltip(ResourceKey resourceKey) {
        if (resourceKey instanceof InkResource inkResource) {
            return List.of(inkResource.color().getColoredInkName());
        }
        return Collections.emptyList();
    }

    @Override
    public void render(ResourceKey resourceKey, GuiGraphics graphics, int x, int y) {
        if (resourceKey instanceof InkResource inkResource) {
            InkRenderer.render(graphics.pose(), x, y, inkResource.color());
        }
    }

    @Override
    public void render(ResourceKey resourceKey, PoseStack poseStack, MultiBufferSource multiBufferSource, int light, Level level) {
        if (resourceKey instanceof InkResource inkResource) {
            InkRenderer.render(poseStack, multiBufferSource, light, inkResource.color());
        }
    }
}
