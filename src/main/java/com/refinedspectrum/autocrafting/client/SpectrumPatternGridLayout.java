package com.refinedspectrum.autocrafting.client;

import com.refinedmods.refinedstorage.common.autocrafting.patterngrid.PatternGridContainerMenu;
import com.refinedmods.refinedstorage.common.grid.AutocraftableResourceHint;
import com.refinedmods.refinedstorage.common.grid.screen.AbstractGridScreen;
import com.refinedmods.refinedstorage.common.support.ResourceSlotRendering;
import com.refinedmods.refinedstorage.common.support.containermenu.ResourceSlot;
import com.refinedspectrum.autocrafting.SpectrumPatternMode;
import com.refinedspectrum.mixin.SlotAccessor;
import de.dafuqs.spectrum.SpectrumCommon;
import de.dafuqs.spectrum.inventories.PedestalScreen;
import de.dafuqs.spectrum.items.magic_items.KnowledgeGemItem;
import de.dafuqs.spectrum.registries.SpectrumBlocks;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Renders Spectrum's authentic EMI recipe displays directly inside RS2's 138x71 Pattern Grid inset
 * using Spectrum's real GUI textures ({@code pedestal4.png}, {@code enchanter.png},
 * {@code potion_workshop_3_slots.png}) and Spectrum's real workstation/bowl/XP icons.
 */
public final class SpectrumPatternGridLayout {
    public static final int INSET_WIDTH = 138;
    public static final int INSET_HEIGHT = 71;
    private static final int HIDDEN_Y = -2000;
    private static final int INPUT_SLOT_COUNT = 81;

    private static final ResourceLocation PEDESTAL_TEX = PedestalScreen.BACKGROUND4;
    private static final ResourceLocation ENCHANTER_TEX = SpectrumCommon.locate("textures/gui/container/enchanter.png");
    private static final ResourceLocation POTION_WORKSHOP_TEX = SpectrumCommon.locate("textures/gui/container/potion_workshop_3_slots.png");

    public record SlotSpec(int containerSlot, boolean input, int rx, int ry, boolean drawBack, boolean largeOutput) {
    }

    public record IconDeco(int rx, int ry, Supplier<ItemStack> iconSupplier) {
    }

    public record ArrowSpec(int rx, int ry) {
    }

    public record ModeLayout(
        List<SlotSpec> slots,
        List<IconDeco> icons,
        ArrowSpec arrow,
        int statusX,
        int statusY,
        int clearX,
        int clearY
    ) {
    }

    private static final Map<SpectrumPatternMode, ModeLayout> LAYOUTS = new EnumMap<>(SpectrumPatternMode.class);

    static {
        // 1. Pedestal (mirrors PedestalCraftingEmiRecipeGated: pedestal4.png 3x3 stone grid + 5 gemstone powder row + stone output)
        LAYOUTS.put(SpectrumPatternMode.PEDESTAL, new ModeLayout(
            List.of(
                // 3x3 crafting grid (0..8) over pedestal4.png (29, 18, 54x54) drawn at (ix + 5, iy - 1)
                new SlotSpec(0, true, 6, 0, false, false),
                new SlotSpec(1, true, 24, 0, false, false),
                new SlotSpec(2, true, 42, 0, false, false),
                new SlotSpec(3, true, 6, 18, false, false),
                new SlotSpec(4, true, 24, 18, false, false),
                new SlotSpec(5, true, 42, 18, false, false),
                new SlotSpec(6, true, 6, 36, false, false),
                new SlotSpec(7, true, 24, 36, false, false),
                new SlotSpec(8, true, 42, 36, false, false),
                // 5 gemstone powder slots (9..13) over pedestal4.png (43, 76, 90x18) drawn at (ix + 24, iy + 53)
                new SlotSpec(9, true, 25, 54, false, false),
                new SlotSpec(10, true, 43, 54, false, false),
                new SlotSpec(11, true, 61, 54, false, false),
                new SlotSpec(12, true, 79, 54, false, false),
                new SlotSpec(13, true, 97, 54, false, false),
                // Stone large output slot over pedestal4.png (122, 32, 26x26) drawn at (ix + 99, iy + 13)
                new SlotSpec(0, false, 104, 18, false, true)
            ),
            List.of(),
            new ArrowSpec(67, 19),
            67, 3,
            129, 2
        ));

        // 2. Fusion Shrine (8 item slots across top 0..7 + shrine icon + fluid slot 8 below + arrow + output)
        LAYOUTS.put(SpectrumPatternMode.FUSION_SHRINE, new ModeLayout(
            List.of(
                new SlotSpec(0, true, 2, 4, false, false),
                new SlotSpec(1, true, 19, 4, false, false),
                new SlotSpec(2, true, 36, 4, false, false),
                new SlotSpec(3, true, 53, 4, false, false),
                new SlotSpec(4, true, 70, 4, false, false),
                new SlotSpec(5, true, 87, 4, false, false),
                new SlotSpec(6, true, 104, 4, false, false),
                new SlotSpec(7, true, 121, 4, false, false),
                // Fluid input slot next to Fusion Shrine icon (slot index 8)
                new SlotSpec(8, true, 38, 35, true, false),
                // Large output slot
                new SlotSpec(0, false, 98, 35, true, true)
            ),
            List.of(
                new IconDeco(16, 35, () -> new ItemStack(SpectrumBlocks.FUSION_SHRINE_BASALT.get()))
            ),
            new ArrowSpec(64, 36),
            6, 59,
            129, 61
        ));

        // 3. Enchanter (mirrors EnchanterEmiRecipeGated: enchanter.png 54x54 multiblock floor + center + 8 bowl ring + XP orb + Enchanter icon)
        LAYOUTS.put(SpectrumPatternMode.ENCHANTER, new ModeLayout(
            List.of(
                // Center enchanter slot
                new SlotSpec(0, true, 30, 27, true, false),
                // 8 surrounding item bowl slots in Spectrum's octagon ring
                new SlotSpec(1, true, 19, 1, true, false),
                new SlotSpec(2, true, 41, 1, true, false),
                new SlotSpec(3, true, 59, 17, true, false),
                new SlotSpec(4, true, 59, 37, true, false),
                new SlotSpec(5, true, 41, 53, true, false),
                new SlotSpec(6, true, 19, 53, true, false),
                new SlotSpec(7, true, 1, 37, true, false),
                new SlotSpec(8, true, 1, 17, true, false),
                // Large output slot
                new SlotSpec(0, false, 110, 27, true, true)
            ),
            List.of(
                new IconDeco(110, 3, () -> KnowledgeGemItem.getKnowledgeDropStackWithXP(100, true)),
                new IconDeco(110, 52, () -> new ItemStack(SpectrumBlocks.ENCHANTER.get()))
            ),
            new ArrowSpec(81, 28),
            78, 59,
            129, 2
        ));

        // 4. Spirit Instiller (mirrors SpiritInstillingEmiRecipeGated: 3 top slots over [Bowl] [Instiller] [Bowl] icons + arrow + output)
        LAYOUTS.put(SpectrumPatternMode.SPIRIT_INSTILLER, new ModeLayout(
            List.of(
                new SlotSpec(1, true, 8, 12, true, false),
                new SlotSpec(0, true, 28, 12, true, false),
                new SlotSpec(2, true, 48, 12, true, false),
                new SlotSpec(0, false, 105, 19, true, true)
            ),
            List.of(
                new IconDeco(8, 31, () -> new ItemStack(SpectrumBlocks.ITEM_BOWL_CALCITE.get())),
                new IconDeco(28, 31, () -> new ItemStack(SpectrumBlocks.SPIRIT_INSTILLER.get())),
                new IconDeco(48, 31, () -> new ItemStack(SpectrumBlocks.ITEM_BOWL_CALCITE.get()))
            ),
            new ArrowSpec(72, 20),
            6, 59,
            129, 2
        ));

        // 5. Cinderhearth (mirrors CinderhearthEmiRecipeGated: input + ink fuel + arrow + 3 large output slots)
        LAYOUTS.put(SpectrumPatternMode.CINDERHEARTH, new ModeLayout(
            List.of(
                new SlotSpec(0, true, 7, 10, true, false),
                new SlotSpec(1, true, 7, 36, true, false),
                new SlotSpec(0, false, 59, 21, true, true),
                new SlotSpec(1, false, 86, 21, true, true),
                new SlotSpec(2, false, 113, 21, true, true)
            ),
            List.of(
                new IconDeco(31, 38, () -> new ItemStack(SpectrumBlocks.CINDERHEARTH.get()))
            ),
            new ArrowSpec(29, 21),
            6, 59,
            129, 2
        ));

        // 6. Potion Workshop (mirrors PotionWorkshopEmiRecipeGated + potion_workshop_3_slots.png real slot silhouettes & brewing tubes)
        LAYOUTS.put(SpectrumPatternMode.POTION_WORKSHOP, new ModeLayout(
            List.of(
                // Slot 0: Mermaid's Gem (bottom center over UV 25, 84 silhouette)
                new SlotSpec(0, true, 22, 50, false, false),
                // Slot 1: Base Bottle/Arrow (above arrow over UV 133, 40 silhouette)
                new SlotSpec(1, true, 69, 4, false, false),
                // Slots 2, 3, 4: 3 brewing ingredients (top, left, right over stone slots UV 25, 22)
                new SlotSpec(2, true, 22, 2, false, false),
                new SlotSpec(3, true, 3, 26, false, false),
                new SlotSpec(4, true, 41, 26, false, false),
                // Output slot
                new SlotSpec(0, false, 106, 26, true, true)
            ),
            List.of(
                new IconDeco(106, 52, () -> new ItemStack(SpectrumBlocks.POTION_WORKSHOP.get()))
            ),
            new ArrowSpec(67, 27),
            56, 59,
            129, 2
        ));

        // 7. Color Picker (mirrors InkConvertingEmiRecipeGated: pigment input over Color Picker icon + arrow + large Ink output)
        LAYOUTS.put(SpectrumPatternMode.COLOR_PICKER, new ModeLayout(
            List.of(
                new SlotSpec(0, true, 20, 14, true, false),
                new SlotSpec(0, false, 92, 23, true, true)
            ),
            List.of(
                new IconDeco(20, 34, () -> new ItemStack(SpectrumBlocks.COLOR_PICKER.get()))
            ),
            new ArrowSpec(52, 24),
            6, 59,
            129, 2
        ));
    }

    private SpectrumPatternGridLayout() {
    }

    public static ModeLayout getLayout(SpectrumPatternMode mode) {
        return LAYOUTS.get(mode);
    }

    public static void applySlotPositions(
        PatternGridContainerMenu menu,
        SpectrumPatternMode mode,
        int leftPos,
        int topPos,
        int insetX,
        int insetY,
        Map<ResourceSlot, int[]> savedOriginalPositions
    ) {
        List<ResourceSlot> resourceSlots = menu.getResourceSlots();
        if (savedOriginalPositions.isEmpty()) {
            for (ResourceSlot slot : resourceSlots) {
                savedOriginalPositions.put(slot, new int[]{slot.x, slot.y});
            }
        }

        if (!mode.isActive()) {
            for (ResourceSlot slot : resourceSlots) {
                int[] orig = savedOriginalPositions.get(slot);
                if (orig != null) {
                    ((SlotAccessor) slot).refinedSpectrum$setX(orig[0]);
                    ((SlotAccessor) slot).refinedSpectrum$setY(orig[1]);
                }
            }
            return;
        }

        ModeLayout layout = LAYOUTS.get(mode);
        if (layout == null) {
            return;
        }

        for (ResourceSlot slot : resourceSlots) {
            ((SlotAccessor) slot).refinedSpectrum$setX(-2000);
            ((SlotAccessor) slot).refinedSpectrum$setY(HIDDEN_Y);
        }

        int relInsetX = insetX - leftPos;
        int relInsetY = insetY - topPos;
        for (SlotSpec spec : layout.slots()) {
            ResourceSlot slot = findSlot(resourceSlots, spec.input(), spec.containerSlot());
            if (slot != null) {
                ((SlotAccessor) slot).refinedSpectrum$setX(relInsetX + spec.rx());
                ((SlotAccessor) slot).refinedSpectrum$setY(relInsetY + spec.ry());
            }
        }
    }

    public static boolean isSlotInActiveMode(PatternGridContainerMenu menu, SpectrumPatternMode mode, ResourceSlot target) {
        ModeLayout layout = LAYOUTS.get(mode);
        if (layout == null) {
            return false;
        }
        List<ResourceSlot> resourceSlots = menu.getResourceSlots();
        for (SlotSpec spec : layout.slots()) {
            if (findSlot(resourceSlots, spec.input(), spec.containerSlot()) == target) {
                return true;
            }
        }
        return false;
    }

    private static ResourceSlot findSlot(List<ResourceSlot> resourceSlots, boolean input, int containerSlot) {
        int listIndex = input ? containerSlot : INPUT_SLOT_COUNT + containerSlot;
        if (listIndex >= 0 && listIndex < resourceSlots.size()) {
            return resourceSlots.get(listIndex);
        }
        return null;
    }

    public static void renderBackgroundAndSlots(
        GuiGraphics graphics,
        PatternGridContainerMenu menu,
        SpectrumPatternMode mode,
        int leftPos,
        int topPos,
        int insetX,
        int insetY,
        int mouseX,
        int mouseY
    ) {
        ModeLayout layout = LAYOUTS.get(mode);
        if (layout == null) {
            return;
        }

        // Clean EMI-matched neutral background inside the Pattern Grid inset
        graphics.fill(insetX + 1, insetY + 1, insetX + INSET_WIDTH - 1, insetY + INSET_HEIGHT - 1, 0xFFC6C6C6);

        // 1. Render authentic Spectrum EMI background textures
        renderSpectrumTextures(graphics, mode, insetX, insetY);

        // 2. Render EMI-style animated filling arrow
        renderEmiArrow(graphics, insetX + layout.arrow().rx(), insetY + layout.arrow().ry());

        // 3. Render decorative Spectrum machine / bowl / XP icons (exact EMI visuals)
        for (IconDeco icon : layout.icons()) {
            if (mode == SpectrumPatternMode.ENCHANTER && icon.ry() < 10) {
                // Enchanter EMI puts the green XP orb inside a classic 18x18 slot frame
                drawSlotFrame(graphics, insetX + icon.rx() - 1, insetY + icon.ry() - 1);
            }
            graphics.renderItem(icon.iconSupplier().get(), insetX + icon.rx(), insetY + icon.ry());
        }

        // 4. Render slot frames + resource contents + sticky hint + hover highlight
        List<ResourceSlot> resourceSlots = menu.getResourceSlots();
        for (SlotSpec spec : layout.slots()) {
            int sx = insetX + spec.rx();
            int sy = insetY + spec.ry();
            if (spec.drawBack()) {
                if (spec.largeOutput()) {
                    drawLargeSlotFrame(graphics, sx - 5, sy - 5);
                } else {
                    drawSlotFrame(graphics, sx - 1, sy - 1);
                }
            }

            ResourceSlot slot = findSlot(resourceSlots, spec.input(), spec.containerSlot());
            if (slot != null) {
                if (slot.getResource() != null && menu.getRepository().isSticky(slot.getResource())) {
                    AbstractGridScreen.renderSlotBackground(
                        graphics,
                        leftPos + slot.x,
                        topPos + slot.y,
                        false,
                        AutocraftableResourceHint.AUTOCRAFTABLE.getColor()
                    );
                }
                ResourceSlotRendering.render(graphics, slot, leftPos, topPos);
                if (mouseX >= sx && mouseX < sx + 16 && mouseY >= sy && mouseY < sy + 16) {
                    AbstractContainerScreen.renderSlotHighlight(graphics, sx, sy, 0);
                }
            }
        }
    }

    public static void renderLabels(
        GuiGraphics graphics,
        Font font,
        SpectrumPatternMode mode,
        boolean recipeMatched,
        int relInsetX,
        int relInsetY
    ) {
        ModeLayout layout = LAYOUTS.get(mode);
        if (layout == null) {
            return;
        }
        if (recipeMatched) {
            Component ok = Component.translatable("gui.refined_spectrum.pattern_grid.recognized");
            graphics.drawString(font, ok, relInsetX + layout.statusX(), relInsetY + layout.statusY(), 0x1E8F3E, false);
        }
    }

    private static void renderSpectrumTextures(GuiGraphics graphics, SpectrumPatternMode mode, int ix, int iy) {
        switch (mode) {
            case PEDESTAL -> {
                // Exact blits from Spectrum's PedestalCraftingEmiRecipeGated.java (pedestal4.png 256x256)
                // 3x3 stone crafting slots (54x54 at UV 29, 18)
                graphics.blit(PEDESTAL_TEX, ix + 5, iy - 1, 29, 18, 54, 54);
                // 5 gemstone powder slots (Topaz/Amethyst/Citrine/Onyx/Moonstone with powder silhouettes, 90x18 at UV 43, 76)
                graphics.blit(PEDESTAL_TEX, ix + 24, iy + 53, 43, 76, 90, 18);
                // Stone large output slot (26x26 at UV 122, 32)
                graphics.blit(PEDESTAL_TEX, ix + 99, iy + 13, 122, 32, 26, 26);
                // Pedestal decorative bottom flourish (40x16 at UV 200, 0)
                graphics.blit(PEDESTAL_TEX, ix + 92, iy + 37, 200, 0, 40, 16);
            }
            case FUSION_SHRINE -> {
                // Crisp 8-slot shared-border recessed bar across the top of the 138px inset (slots at rx = 2 + i * 17, ry = 4)
                graphics.fill(ix + 1, iy + 3, ix + 137, iy + 21, 0xFF8B8B8B);
                graphics.fill(ix + 1, iy + 3, ix + 137, iy + 4, 0xFF373737);
                graphics.fill(ix + 1, iy + 20, ix + 137, iy + 21, 0xFFFFFFFF);
                graphics.fill(ix + 1, iy + 3, ix + 2, iy + 20, 0xFF373737);
                for (int i = 1; i < 8; i++) {
                    int divX = ix + 1 + i * 17;
                    graphics.fill(divX, iy + 4, divX + 1, iy + 20, 0xFF373737);
                }
            }
            case ENCHANTER -> {
                // Exact blit from Spectrum's EnchanterEmiRecipeGated.java (enchanter.png 54x54 multiblock floor at UV 0, 0)
                graphics.blit(ENCHANTER_TEX, ix + 11, iy + 8, 0, 0, 54, 54);
            }
            case POTION_WORKSHOP -> {
                // Real stone slot textures + silhouettes from potion_workshop_3_slots.png (256x256):
                // 3 brewing ingredient slots (top, left, right)
                graphics.blit(POTION_WORKSHOP_TEX, ix + 21, iy + 1, 25, 22, 18, 18);
                graphics.blit(POTION_WORKSHOP_TEX, ix + 2, iy + 25, 10, 41, 18, 18);
                graphics.blit(POTION_WORKSHOP_TEX, ix + 40, iy + 25, 40, 41, 18, 18);
                // Mermaid's Gem slot silhouette (bottom center, UV 25, 84)
                graphics.blit(POTION_WORKSHOP_TEX, ix + 21, iy + 49, 25, 84, 18, 18);
                // Rising bubbles column cleanly centered between top ingredient & bottom Mermaid's Gem (UV 176, 0, 11x27)
                graphics.blit(POTION_WORKSHOP_TEX, ix + 25, iy + 20, 176, 0, 11, 27);
                // Base Potion Bottle / Arrow slot silhouette (above arrow, UV 133, 40)
                graphics.blit(POTION_WORKSHOP_TEX, ix + 68, iy + 3, 133, 40, 18, 18);
            }
            default -> {
            }
        }
    }

    private static void drawSlotFrame(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 18, y + 18, 0xFF8B8B8B);
        graphics.fill(x, y, x + 17, y + 1, 0xFF373737);
        graphics.fill(x, y, x + 1, y + 17, 0xFF373737);
        graphics.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF);
        graphics.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF);
    }

    private static void drawLargeSlotFrame(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 26, y + 26, 0xFF8B8B8B);
        graphics.fill(x, y, x + 25, y + 1, 0xFF373737);
        graphics.fill(x, y, x + 1, y + 25, 0xFF373737);
        graphics.fill(x + 1, y + 25, x + 26, y + 26, 0xFFFFFFFF);
        graphics.fill(x + 25, y + 1, x + 26, y + 26, 0xFFFFFFFF);
    }

    /**
     * Renders a crisp static 22x15 arrow (matching RS2's static recipe arrows without distracting animation).
     */
    private static void renderEmiArrow(GuiGraphics graphics, int x, int y) {
        drawArrowMask(graphics, x, y, 22, 0xFF8B8B8B);
    }

    private static void drawArrowMask(GuiGraphics graphics, int x, int y, int maxCol, int color) {
        // Shaft cols 0..14 (rows 6..8 -> 3px thick)
        int shaftEnd = Math.min(15, maxCol);
        if (shaftEnd > 0) {
            graphics.fill(x, y + 6, x + shaftEnd, y + 9, color);
        }
        // Arrow head cols 15..21 (centered at row 7)
        for (int col = 15; col < Math.min(22, maxCol); col++) {
            int halfHeight = 21 - col;
            graphics.fill(x + col, y + 7 - halfHeight, x + col + 1, y + 8 + halfHeight, color);
        }
    }
}
