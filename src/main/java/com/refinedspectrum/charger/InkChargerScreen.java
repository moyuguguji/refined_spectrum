package com.refinedspectrum.charger;

import com.refinedmods.refinedstorage.common.support.containermenu.PropertyTypes;
import com.refinedmods.refinedstorage.common.support.widget.RedstoneModeSideButtonWidget;
import com.refinedspectrum.ink.RsNetworkInkCapability.TransferMode;
import com.refinedspectrum.network.InkChargerConfigPayload;
import de.dafuqs.revelationary.api.advancements.AdvancementHelper;
import de.dafuqs.spectrum.SpectrumCommon;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import de.dafuqs.spectrum.api.ink.color.InkColors;
import de.dafuqs.spectrum.helpers.RenderHelper;
import de.dafuqs.spectrum.inventories.widgets.ink.InkPieWidget;
import de.dafuqs.spectrum.inventories.widgets.ink.StackedInkBarWidget;
import de.dafuqs.spectrum.registries.SpectrumSoundEvents;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Authentic Spectrum Color Picker UI for the RS Ink Accessor.
 * Uses Spectrum's {@code color_picker.png}, {@link InkPieWidget}, {@link StackedInkBarWidget},
 * 16-color selection palette, pigment conversion slot, and Ink item slot, reading &amp; writing
 * directly from the connected RS network.
 */
public final class InkChargerScreen extends AbstractContainerScreen<InkChargerContainerMenu> {
    private static final ResourceLocation BACKGROUND = SpectrumCommon.locate("textures/gui/container/color_picker.png");
    private static final ResourceLocation COLOR_SELECTION_16 = SpectrumCommon.locate("widget/color_selection_16");
    private static final ResourceLocation COLOR_SELECTION_1 = SpectrumCommon.locate("widget/color_selection_1");

    private InkPieWidget inkPieWidget;
    private StackedInkBarWidget stackedInkBarWidget;
    private RsColorSelectionWidget colorSelectionWidget;
    private Button modeButton;

    public InkChargerScreen(InkChargerContainerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void init() {
        super.init();
        // Exact Spectrum ColorPickerScreen widget positions
        this.inkPieWidget = new InkPieWidget(
            this.leftPos + 54,
            this.topPos + 20,
            this.menu::getClientDisplayCapability
        );
        this.addRenderableWidget(this.inkPieWidget);

        this.stackedInkBarWidget = new StackedInkBarWidget(
            this.leftPos + 99,
            this.topPos + 20,
            this.menu::getClientDisplayCapability
        );
        this.addRenderableWidget(this.stackedInkBarWidget);

        this.colorSelectionWidget = new RsColorSelectionWidget(
            this.leftPos + 113,
            this.topPos + 55,
            this.leftPos + 139,
            this.topPos + 25
        );
        this.addRenderableWidget(this.colorSelectionWidget);

        // Mode toggle button cleanly aligned below the left pigment slot (symmetric with color palette)
        this.modeButton = Button.builder(this.getModeLabel(), btn -> this.cycleMode())
            .bounds(this.leftPos + 16, this.topPos + 54, 36, 16)
            .tooltip(Tooltip.create(this.getModeTooltip()))
            .build();
        this.addRenderableWidget(this.modeButton);

        RedstoneModeSideButtonWidget redstoneButton = new RedstoneModeSideButtonWidget(
            this.menu.getProperty(PropertyTypes.REDSTONE_MODE)
        );
        redstoneButton.setPosition(this.leftPos - 18 - 4, this.topPos + 6);
        this.addRenderableWidget(redstoneButton);
    }

    private void cycleMode() {
        TransferMode next = this.menu.getTransferMode().next();
        this.menu.setTransferModeFromClient(next.id());
        PacketDistributor.sendToServer(new InkChargerConfigPayload(
            this.menu.containerId,
            false,
            Optional.empty(),
            true,
            next.id()
        ));
        this.refreshModeButton();
    }

    private void selectColor(Optional<InkColor> color) {
        this.menu.setSelectedColorFromClient(color);
        PacketDistributor.sendToServer(new InkChargerConfigPayload(
            this.menu.containerId,
            true,
            color,
            false,
            0
        ));
    }

    private void refreshModeButton() {
        if (this.modeButton != null) {
            this.modeButton.setMessage(this.getModeLabel());
            this.modeButton.setTooltip(Tooltip.create(this.getModeTooltip()));
        }
    }

    private Component getModeLabel() {
        return Component.translatable("gui.refined_spectrum.ink_charger.mode." + this.menu.getTransferMode().serializedName());
    }

    private Component getModeTooltip() {
        return Component.translatable("gui.refined_spectrum.ink_charger.mode." + this.menu.getTransferMode().serializedName() + ".help");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.refreshModeButton();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        int titleX = (this.imageWidth - this.font.width(this.title)) / 2;
        graphics.drawString(this.font, this.title, titleX, 6, 3289650, false);
        graphics.drawString(this.font, this.playerInventoryTitle, 8, 74, 3289650, false);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        // Spectrum BaseInkScreen pie ring frame overlay
        graphics.blit(BACKGROUND, this.leftPos + 52, this.topPos + 18, 176, 0, 46, 46);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int x, int y) {
        super.renderTooltip(graphics, x, y);
        if (this.inkPieWidget != null && this.inkPieWidget.isHoveredOrFocused()) {
            Tooltip tt = this.inkPieWidget.getTooltip();
            if (tt != null) {
                graphics.renderTooltip(this.font, tt.toCharSequence(this.minecraft), x, y);
            }
        }
        if (this.stackedInkBarWidget != null && this.stackedInkBarWidget.isHoveredOrFocused()) {
            Tooltip tt = this.stackedInkBarWidget.getTooltip();
            if (tt != null) {
                graphics.renderTooltip(this.font, tt.toCharSequence(this.minecraft), x, y);
            }
        }
        if (this.colorSelectionWidget != null && this.colorSelectionWidget.isMouseOver(x, y)) {
            this.colorSelectionWidget.drawMouseoverTooltip(graphics, x, y);
        }
    }

    private final class RsColorSelectionWidget extends AbstractWidget {
        private final List<InkColor> usableColors;
        private final int selectedIndexX;
        private final int selectedIndexY;

        private RsColorSelectionWidget(int x, int y, int selectedIndexX, int selectedIndexY) {
            super(x, y, 56, 14, Component.empty());
            this.selectedIndexX = selectedIndexX;
            this.selectedIndexY = selectedIndexY;
            this.usableColors = InkColors.ordered(
                holder -> AdvancementHelper.hasAdvancementClient(holder.value().getRequiredAdvancement())
            );
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return super.isMouseOver(mouseX, mouseY) || (this.active && this.visible && this.isUnselection(mouseX, mouseY));
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            graphics.blitSprite(COLOR_SELECTION_16, this.getX(), this.getY(), 56, 14);
            graphics.blitSprite(COLOR_SELECTION_1, this.selectedIndexX - 1, this.selectedIndexY - 1, 6, 6);
            int i = -1;
            int currentX = this.getX() + 1;
            int currentY = this.getY() + 1;
            for (InkColor color : this.usableColors) {
                RenderHelper.fillQuad(graphics.pose(), currentX, currentY, 5, 5, color.getColorVec());
                i++;
                currentX += 7;
                if (i == 7) {
                    currentY += 7;
                    currentX = this.getX() + 1;
                }
            }
            InkChargerScreen.this.menu.getSelectedColor().ifPresent(
                color -> RenderHelper.fillQuad(graphics.pose(), this.selectedIndexX, this.selectedIndexY, 4, 4, color.getColorVec())
            );
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            Minecraft client = Minecraft.getInstance();
            if (this.isUnselection(mouseX, mouseY)) {
                if (client.player != null) {
                    client.player.playSound(SpectrumSoundEvents.BUTTON_CLICK, 1.0F, 1.0F);
                }
                InkChargerScreen.this.selectColor(Optional.empty());
                return true;
            }
            boolean overPalette = mouseX >= this.getX() && mouseX < this.getX() + this.width
                && mouseY >= this.getY() && mouseY < this.getY() + this.height;
            if (overPalette && button == 0) {
                int xOffset = Mth.floor(mouseX) - this.getX();
                int yOffset = Mth.floor(mouseY) - this.getY();
                int idx = (xOffset / 7) + (yOffset / 7) * 8;
                if (idx >= 0 && idx < this.usableColors.size()) {
                    if (client.player != null) {
                        client.player.playSound(SpectrumSoundEvents.BUTTON_CLICK, 1.0F, 1.0F);
                    }
                    InkChargerScreen.this.selectColor(Optional.of(this.usableColors.get(idx)));
                    return true;
                }
            }
            return false;
        }

        private boolean isUnselection(double mouseX, double mouseY) {
            return mouseX >= this.selectedIndexX && mouseX < this.selectedIndexX + 4
                && mouseY >= this.selectedIndexY && mouseY < this.selectedIndexY + 4;
        }

        private void drawMouseoverTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
            if (this.isUnselection(mouseX, mouseY)) {
                graphics.renderTooltip(
                    InkChargerScreen.this.font,
                    List.of(Component.translatable("spectrum.tooltip.ink_powered.unselect_color")),
                    Optional.empty(),
                    mouseX,
                    mouseY
                );
                return;
            }
            int idx = ((Mth.floor((float) mouseX) - this.getX()) / 7) + ((Mth.floor((float) mouseY) - this.getY()) / 7) * 8;
            if (idx >= 0 && idx < this.usableColors.size()) {
                graphics.renderTooltip(
                    InkChargerScreen.this.font,
                    List.of(this.usableColors.get(idx).getName()),
                    Optional.empty(),
                    mouseX,
                    mouseY
                );
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }
}
