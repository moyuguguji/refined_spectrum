package com.refinedspectrum.ink.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.refinedspectrum.RefinedSpectrumMod;
import de.dafuqs.spectrum.api.ink.color.InkColor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;

/**
 * Renders Spectrum Ink inside Refined Storage GUIs (Grid, Pattern Grid, Filters, Storage Monitor)
 * as a clean solid colored square block matching each {@link InkColor} (e.g. Black Ink as a solid black square).
 */
public final class InkRenderer {
    public static final ResourceLocation INK_ICON = RefinedSpectrumMod.id("types/ink");

    private InkRenderer() {
    }

    public static void render(PoseStack poseStack, int x, int y, InkColor color) {
        int rgb = color.getColorRGB();
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        float x0 = (float) x;
        float y0 = (float) y;
        float x1 = (float) x + 16.0F;
        float y1 = (float) y + 16.0F;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buffer = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Matrix4f matrix = poseStack.last().pose();
        buffer.addVertex(matrix, x0, y1, 0.0F).setColor(r, g, b, 255);
        buffer.addVertex(matrix, x1, y1, 0.0F).setColor(r, g, b, 255);
        buffer.addVertex(matrix, x1, y0, 0.0F).setColor(r, g, b, 255);
        buffer.addVertex(matrix, x0, y0, 0.0F).setColor(r, g, b, 255);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.disableBlend();
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, int light, InkColor color) {
        int rgb = color.getColorRGB();
        int argb = 0xFF000000 | (rgb & 0x00FFFFFF);
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(INK_ICON);
        VertexConsumer consumer = buffers.getBuffer(RenderType.solid());
        Matrix4f transform = poseStack.last().pose();
        consumer.addVertex(transform, -0.15F, -0.15F, 0.0F)
            .setColor(argb)
            .setUv(sprite.getU0(), sprite.getV1())
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(0.0F, 0.0F, 1.0F);
        consumer.addVertex(transform, 0.15F, -0.15F, 0.0F)
            .setColor(argb)
            .setUv(sprite.getU1(), sprite.getV1())
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(0.0F, 0.0F, 1.0F);
        consumer.addVertex(transform, 0.15F, 0.15F, 0.0F)
            .setColor(argb)
            .setUv(sprite.getU1(), sprite.getV0())
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(0.0F, 0.0F, 1.0F);
        consumer.addVertex(transform, -0.15F, 0.15F, 0.0F)
            .setColor(argb)
            .setUv(sprite.getU0(), sprite.getV0())
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(0.0F, 0.0F, 1.0F);
    }
}
