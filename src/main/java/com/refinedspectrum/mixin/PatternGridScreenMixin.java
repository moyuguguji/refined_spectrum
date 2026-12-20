package com.refinedspectrum.mixin;

import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridContainerMenu;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridScreen;
import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternType;
import com.refinedmods.refinedstorage.common.support.containermenu.ResourceSlot;
import com.refinedmods.refinedstorage.common.support.widget.ScrollbarWidget;
import com.refinedspectrum.autocrafting.PatternGridSpectrumAccess;
import com.refinedspectrum.autocrafting.SpectrumPatternMode;
import com.refinedspectrum.autocrafting.client.PatternGridSpectrumScreenAccess;
import com.refinedspectrum.autocrafting.client.SpectrumPatternGridLayout;
import com.refinedspectrum.autocrafting.client.SpectrumPatternModeButton;
import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PatternGridScreen.class, remap = false)
public abstract class PatternGridScreenMixin extends AbstractContainerScreen<PatternGridContainerMenu> implements PatternGridSpectrumScreenAccess {
    @Shadow
    @Nullable
    private Button clearButton;

    @Shadow
    @Final
    private Map<PatternType, ?> patternTypeButtons;

    @Unique
    @Nullable
    private static Method refinedSpectrum$setSelectedMethod;

    @Unique
    private final Map<SpectrumPatternMode, SpectrumPatternModeButton> refinedSpectrum$modeButtons = new EnumMap<>(SpectrumPatternMode.class);

    @Unique
    private final Map<ResourceSlot, int[]> refinedSpectrum$savedSlotPositions = new IdentityHashMap<>();

    @Unique
    private SpectrumPatternMode refinedSpectrum$lastAppliedMode = SpectrumPatternMode.NONE;

    @Unique
    private int refinedSpectrum$savedClearX = Integer.MIN_VALUE;

    @Unique
    private int refinedSpectrum$savedClearY = Integer.MIN_VALUE;

    protected PatternGridScreenMixin(PatternGridContainerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Shadow
    abstract int getInsetX();

    @Shadow
    abstract int getInsetY();

    @Override
    public Rect2i refinedSpectrum$getPanelBounds() {
        return new Rect2i(this.leftPos + 193, this.getInsetY() - 5, 44, 84);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void refinedSpectrum$addSpectrumModeButtons(CallbackInfo ci) {
        this.refinedSpectrum$modeButtons.clear();
        this.refinedSpectrum$savedSlotPositions.clear();
        this.refinedSpectrum$lastAppliedMode = SpectrumPatternMode.NONE;
        if (this.clearButton != null) {
            this.refinedSpectrum$savedClearX = this.clearButton.getX();
            this.refinedSpectrum$savedClearY = this.clearButton.getY();
        }
        SpectrumPatternMode current = this.refinedSpectrum$currentMode();
        int baseX = this.leftPos + 196;
        int baseY = this.getInsetY() - 1;
        SpectrumPatternMode[] modes = SpectrumPatternMode.SPECTRUM_MODES;
        for (int i = 0; i < modes.length; i++) {
            SpectrumPatternMode mode = modes[i];
            int col = i / 4;
            int row = i % 4;
            int bx = baseX + col * 19;
            int by = baseY + row * 19;
            SpectrumPatternModeButton button = new SpectrumPatternModeButton(
                bx,
                by,
                mode,
                mode == current,
                btn -> this.refinedSpectrum$selectMode(mode)
            );
            this.refinedSpectrum$modeButtons.put(mode, button);
            this.addRenderableWidget(button);
        }
        this.refinedSpectrum$refreshButtonSelection();
        this.refinedSpectrum$syncLayoutIfNeeded(true);
    }

    @Unique
    private void refinedSpectrum$selectMode(SpectrumPatternMode mode) {
        if (this.menu instanceof PatternGridSpectrumAccess access) {
            access.refinedSpectrum$setSpectrumMode(mode);
            this.refinedSpectrum$refreshButtonSelection();
            this.refinedSpectrum$syncLayoutIfNeeded(true);
        }
    }

    @Unique
    private SpectrumPatternMode refinedSpectrum$currentMode() {
        return this.menu instanceof PatternGridSpectrumAccess access
            ? access.refinedSpectrum$getSpectrumMode()
            : SpectrumPatternMode.NONE;
    }

    @Unique
    private boolean refinedSpectrum$isRecipeMatched() {
        return this.menu instanceof PatternGridSpectrumAccess access && access.refinedSpectrum$isSpectrumRecipeMatched();
    }

    @Unique
    private void refinedSpectrum$refreshButtonSelection() {
        SpectrumPatternMode active = this.refinedSpectrum$currentMode();
        for (Map.Entry<SpectrumPatternMode, SpectrumPatternModeButton> entry : this.refinedSpectrum$modeButtons.entrySet()) {
            entry.getValue().setSelected(entry.getKey() == active);
        }
        // Deselect all 4 vanilla RS PatternType buttons on the left whenever a Spectrum mode is active;
        // restore vanilla selection when returning to standard RS modes.
        PatternType vanillaType = this.menu instanceof PatternGridSpectrumAccess access
            ? access.refinedSpectrum$getCurrentPatternType()
            : null;
        for (Map.Entry<PatternType, ?> entry : this.patternTypeButtons.entrySet()) {
            Object btn = entry.getValue();
            if (btn != null) {
                boolean selected = !active.isActive() && entry.getKey() == vanillaType;
                refinedSpectrum$invokeSetSelected(btn, selected);
            }
        }
    }

    @Unique
    private static void refinedSpectrum$invokeSetSelected(Object button, boolean selected) {
        try {
            if (refinedSpectrum$setSelectedMethod == null) {
                Method m = button.getClass().getDeclaredMethod("setSelected", boolean.class);
                m.setAccessible(true);
                refinedSpectrum$setSelectedMethod = m;
            }
            refinedSpectrum$setSelectedMethod.invoke(button, selected);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    @Unique
    private void refinedSpectrum$syncLayoutIfNeeded(boolean force) {
        SpectrumPatternMode current = this.refinedSpectrum$currentMode();
        if (!force && current == this.refinedSpectrum$lastAppliedMode) {
            return;
        }
        this.refinedSpectrum$lastAppliedMode = current;
        SpectrumPatternGridLayout.applySlotPositions(
            this.menu,
            current,
            this.leftPos,
            this.topPos,
            this.getInsetX(),
            this.getInsetY(),
            this.refinedSpectrum$savedSlotPositions
        );
        if (this.clearButton != null) {
            if (current.isActive()) {
                var layout = SpectrumPatternGridLayout.getLayout(current);
                if (layout != null) {
                    this.clearButton.setPosition(this.getInsetX() + layout.clearX(), this.getInsetY() + layout.clearY());
                }
            } else if (this.refinedSpectrum$savedClearX != Integer.MIN_VALUE) {
                this.clearButton.setPosition(this.refinedSpectrum$savedClearX, this.refinedSpectrum$savedClearY);
            }
        }
        int ix = this.getInsetX();
        int iy = this.getInsetY();
        for (var child : this.children()) {
            if (child instanceof ScrollbarWidget scrollbar
                && scrollbar.getX() >= ix && scrollbar.getX() < ix + SpectrumPatternGridLayout.INSET_WIDTH
                && scrollbar.getY() >= iy && scrollbar.getY() < iy + SpectrumPatternGridLayout.INSET_HEIGHT) {
                boolean isProcessing = this.menu instanceof PatternGridSpectrumAccess access && access.refinedSpectrum$isProcessingPatternType();
                boolean showVanillaProcessingBar = !current.isActive() && isProcessing;
                scrollbar.visible = showVanillaProcessingBar;
                scrollbar.active = showVanillaProcessingBar;
            }
        }
    }

    @Inject(method = "containerTick", at = @At("TAIL"))
    private void refinedSpectrum$tickButtons(CallbackInfo ci) {
        this.refinedSpectrum$refreshButtonSelection();
        this.refinedSpectrum$syncLayoutIfNeeded(false);
    }

    @Inject(method = "patternTypeChanged", at = @At("TAIL"))
    private void refinedSpectrum$onPatternTypeChanged(PatternType newType, CallbackInfo ci) {
        if (this.clearButton != null && !this.refinedSpectrum$currentMode().isActive()) {
            this.refinedSpectrum$savedClearX = this.clearButton.getX();
            this.refinedSpectrum$savedClearY = this.clearButton.getY();
        }
        this.refinedSpectrum$refreshButtonSelection();
        this.refinedSpectrum$syncLayoutIfNeeded(true);
    }

    // Suppress RS2 ProcessingPatternGridRenderer scrollbar overlay when in a Spectrum crafting layout
    @Inject(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Lcom/refinedmods/refinedstorage/common/autocrafting/patterngrid/PatternGridRenderer;render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"
        ),
        cancellable = true
    )
    private void refinedSpectrum$suppressProcessingScrollbarRender(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (this.refinedSpectrum$currentMode().isActive()) {
            ci.cancel();
        }
    }

    // Replace RS2 ProcessingPatternGridRenderer background with dedicated EMI-style Spectrum layout
    @Inject(
        method = "renderBg",
        at = @At(
            value = "INVOKE",
            target = "Lcom/refinedmods/refinedstorage/common/autocrafting/patterngrid/PatternGridRenderer;renderBackground(Lnet/minecraft/client/gui/GuiGraphics;FII)V"
        ),
        cancellable = true
    )
    private void refinedSpectrum$renderSpectrumInsetOrSkip(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY, CallbackInfo ci) {
        this.refinedSpectrum$renderRightTabPanel(graphics);
        SpectrumPatternMode mode = this.refinedSpectrum$currentMode();
        if (mode.isActive()) {
            this.refinedSpectrum$syncLayoutIfNeeded(false);
            SpectrumPatternGridLayout.renderBackgroundAndSlots(
                graphics,
                this.menu,
                mode,
                this.leftPos,
                this.topPos,
                this.getInsetX(),
                this.getInsetY(),
                mouseX,
                mouseY
            );
            ci.cancel();
        }
    }

    @Unique
    private void refinedSpectrum$renderRightTabPanel(GuiGraphics graphics) {
        Rect2i bounds = this.refinedSpectrum$getPanelBounds();
        int x0 = bounds.getX();
        int y0 = bounds.getY();
        int x1 = x0 + bounds.getWidth() - 2;
        int y1 = y0 + bounds.getHeight() - 2;
        graphics.fill(x0, y0, x1, y1, 0xFFC6C6C6);
        graphics.fill(x0, y0, x1, y0 + 1, 0xFFFFFFFF);
        graphics.fill(x1 - 1, y0, x1, y1, 0xFF555555);
        graphics.fill(x0, y1 - 1, x1, y1, 0xFF555555);
    }

    // Replace RS2 Processing "Inputs / Outputs" labels with Spectrum machine title + recognized badge
    @Inject(
        method = "renderLabels",
        at = @At(
            value = "INVOKE",
            target = "Lcom/refinedmods/refinedstorage/common/autocrafting/patterngrid/PatternGridRenderer;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;II)V"
        ),
        cancellable = true
    )
    private void refinedSpectrum$renderSpectrumLabels(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        SpectrumPatternMode mode = this.refinedSpectrum$currentMode();
        if (mode.isActive()) {
            SpectrumPatternGridLayout.renderLabels(
                graphics,
                this.font,
                mode,
                this.refinedSpectrum$isRecipeMatched(),
                this.getInsetX() - this.leftPos,
                this.getInsetY() - this.topPos
            );
            ci.cancel();
        }
    }

    @Inject(method = "canInteractWithResourceSlot", at = @At("HEAD"), cancellable = true)
    private void refinedSpectrum$allowSpectrumSlotInteraction(ResourceSlot resourceSlot, double mouseX, double mouseY, CallbackInfoReturnable<Boolean> cir) {
        SpectrumPatternMode mode = this.refinedSpectrum$currentMode();
        if (mode.isActive()) {
            int ix = this.getInsetX();
            int iy = this.getInsetY();
            boolean insideInset = mouseX >= ix && mouseX < ix + SpectrumPatternGridLayout.INSET_WIDTH
                && mouseY >= iy && mouseY < iy + SpectrumPatternGridLayout.INSET_HEIGHT;
            cir.setReturnValue(insideInset && SpectrumPatternGridLayout.isSlotInActiveMode(this.menu, mode, resourceSlot));
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void refinedSpectrum$disableProcessingScrollInSpectrumMode(double x, double y, double scrollX, double scrollY, CallbackInfoReturnable<Boolean> cir) {
        if (this.refinedSpectrum$currentMode().isActive()) {
            int ix = this.getInsetX();
            int iy = this.getInsetY();
            if (x >= ix && x < ix + SpectrumPatternGridLayout.INSET_WIDTH && y >= iy && y < iy + SpectrumPatternGridLayout.INSET_HEIGHT) {
                cir.setReturnValue(false);
            }
        }
    }
}
