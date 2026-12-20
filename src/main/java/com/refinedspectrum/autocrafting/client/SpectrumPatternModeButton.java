package com.refinedspectrum.autocrafting.client;

import com.refinedmods.refinedstorage.common.support.widget.CustomButton;
import com.refinedmods.refinedstorage.common.util.IdentifierUtil;
import com.refinedspectrum.autocrafting.SpectrumPatternMode;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.resources.ResourceLocation;

public final class SpectrumPatternModeButton extends CustomButton {
    private static final WidgetSprites SMALL_BUTTON_SPRITES = new WidgetSprites(
        IdentifierUtil.createIdentifier("widget/generic_small_button"),
        IdentifierUtil.createIdentifier("widget/generic_small_button_disabled"),
        IdentifierUtil.createIdentifier("widget/generic_small_button_focused"),
        IdentifierUtil.createIdentifier("widget/generic_small_button_disabled")
    );

    private final SpectrumPatternMode mode;
    private boolean selected;

    public SpectrumPatternModeButton(
        int x,
        int y,
        SpectrumPatternMode mode,
        boolean selected,
        Consumer<CustomButton> onPress
    ) {
        super(x, y, 16, 16, SMALL_BUTTON_SPRITES, onPress, mode.getDisplayName());
        this.mode = mode;
        this.selected = selected;
        this.setTooltip(Tooltip.create(mode.getDisplayName()));
    }

    public SpectrumPatternMode getMode() {
        return this.mode;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        ResourceLocation sprite = this.sprites.get(this.isActive(), this.isHovered() || this.selected);
        graphics.blitSprite(sprite, this.getX(), this.getY(), this.width, this.height);
        graphics.renderItem(this.mode.getIcon(), this.getX(), this.getY());
        if (this.selected) {
            int x = this.getX();
            int y = this.getY();
            int c = 0xFF66E0FF;
            graphics.fill(x - 1, y - 1, x + this.width + 1, y, c);
            graphics.fill(x - 1, y + this.height, x + this.width + 1, y + this.height + 1, c);
            graphics.fill(x - 1, y, x, y + this.height, c);
            graphics.fill(x + this.width, y, x + this.width + 1, y + this.height, c);
        }
    }
}
