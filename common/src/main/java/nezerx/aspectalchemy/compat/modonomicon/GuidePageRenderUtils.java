package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.util.RomanNumerals;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared client-side drawing helpers for custom Modonomicon 1.79.3 guidebook pages (Minecraft 1.20.1).
 */
final class GuidePageRenderUtils {
    static final int INK_COLOR = 0xFF3A2E1F;
    static final int MUTED_INK_COLOR = 0xFF6E5B43;
    static final int GOLD_LABEL_COLOR = 0xFF8A5A00;
    static final int CHECK_COLOR = 0xFF2D7A32;
    static final int CROSS_COLOR = 0xFFA32626;
    static final int GOLD_BORDER = 0xFFE6B422;
    static final int GOLD_FILL = 0x33FFD54A;
    static final int CARD_FILL = 0x1A8B6F47;
    static final int CARD_BORDER = 0x456B5030;
    static final int SLOT_FILL = 0x1E8B6F47;
    static final int SLOT_FILL_HOVER = 0x488B6F47;
    static final int SLOT_BORDER = 0x486B5030;
    static final int SLOT_BORDER_HOVER = 0x886B5030;

    private static final ResourceLocation WATER_STILL_SPRITE =
            new ResourceLocation("minecraft", "block/water_still");
    private static final ResourceLocation LAVA_STILL_SPRITE =
            new ResourceLocation("minecraft", "block/lava_still");

    private GuidePageRenderUtils() {}

    static BookTextHolder resolveTitleHolder(BookTextHolder raw, int defaultColor) {
        if (raw == null) {
            return BookTextHolder.EMPTY;
        }
        if (raw.hasComponent() || raw.isEmpty()) {
            return raw;
        }
        String key = raw.getKey();
        if (key == null || key.isEmpty()) {
            return raw;
        }
        return new BookTextHolder(
                Component.translatable(key).withStyle(
                        Style.EMPTY.withBold(true).withColor(defaultColor)
                )
        );
    }

    static void drawCard(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, CARD_FILL);
        drawBorder(graphics, x, y, width, height, CARD_BORDER);
    }

    static void drawSlot(GuiGraphics graphics, int x, int y, int size, boolean hovered, boolean goldHighlight) {
        int fill = goldHighlight ? (hovered ? 0x55FFD54A : GOLD_FILL) : (hovered ? SLOT_FILL_HOVER : SLOT_FILL);
        int border = goldHighlight ? GOLD_BORDER : (hovered ? SLOT_BORDER_HOVER : SLOT_BORDER);
        graphics.fill(x, y, x + size, y + size, fill);
        drawBorder(graphics, x, y, size, size, border);
    }

    static void drawBorder(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y, x + 1, y + height, color);
        graphics.fill(x + width - 1, y, x + width, y + height, color);
    }

    static void drawScaledItem(GuiGraphics graphics, ItemStack stack, int slotX, int slotY, int slotSize, float scale) {
        if (stack.isEmpty()) {
            return;
        }
        float itemPx = 16.0f * scale;
        float drawX = slotX + (slotSize - itemPx) / 2.0f;
        float drawY = slotY + (slotSize - itemPx) / 2.0f;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(drawX, drawY, 0.0f);
        pose.scale(scale, scale, 1.0f);
        graphics.renderItem(stack, 0, 0);
        pose.popPose();
    }

    static void drawArrow(GuiGraphics graphics, int x, int y, int color) {
        // Crisp 7x5 pixel right arrow independent of font glyphs
        graphics.fill(x, y + 2, x + 6, y + 3, color);
        graphics.fill(x + 4, y + 1, x + 5, y + 4, color);
        graphics.fill(x + 3, y, x + 4, y + 1, color);
        graphics.fill(x + 3, y + 4, x + 4, y + 5, color);
        graphics.fill(x + 5, y + 2, x + 7, y + 3, color);
    }

    static void drawPlus(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x + 2, y, x + 3, y + 5, color);
        graphics.fill(x, y + 2, x + 5, y + 3, color);
    }

    static void drawDoubleArrow(GuiGraphics graphics, int x, int y, int color) {
        // Crisp 9x5 pixel <-> double-headed arrow independent of font glyphs
        graphics.fill(x + 1, y + 2, x + 8, y + 3, color);
        graphics.fill(x, y + 2, x + 1, y + 3, color);
        graphics.fill(x + 1, y + 1, x + 2, y + 4, color);
        graphics.fill(x + 2, y, x + 3, y + 1, color);
        graphics.fill(x + 2, y + 4, x + 3, y + 5, color);
        graphics.fill(x + 8, y + 2, x + 9, y + 3, color);
        graphics.fill(x + 7, y + 1, x + 8, y + 4, color);
        graphics.fill(x + 6, y, x + 7, y + 1, color);
        graphics.fill(x + 6, y + 4, x + 7, y + 5, color);
    }

    static void drawDownArrow(GuiGraphics graphics, int x, int y, int color) {
        // Crisp 5x7 pixel down arrow
        graphics.fill(x + 2, y, x + 3, y + 6, color);
        graphics.fill(x + 1, y + 4, x + 4, y + 5, color);
        graphics.fill(x, y + 3, x + 1, y + 4, color);
        graphics.fill(x + 4, y + 3, x + 5, y + 4, color);
        graphics.fill(x + 2, y + 5, x + 3, y + 7, color);
    }

    static void drawCheck(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x, y + 3, x + 1, y + 4, color);
        graphics.fill(x + 1, y + 4, x + 2, y + 5, color);
        graphics.fill(x + 2, y + 5, x + 3, y + 6, color);
        graphics.fill(x + 3, y + 4, x + 4, y + 5, color);
        graphics.fill(x + 4, y + 3, x + 5, y + 4, color);
        graphics.fill(x + 5, y + 2, x + 6, y + 3, color);
        graphics.fill(x + 6, y + 1, x + 7, y + 2, color);
        graphics.fill(x + 2, y + 4, x + 3, y + 5, color);
        graphics.fill(x + 3, y + 3, x + 4, y + 4, color);
        graphics.fill(x + 4, y + 2, x + 5, y + 3, color);
        graphics.fill(x + 5, y + 1, x + 6, y + 2, color);
    }

    static void drawCross(GuiGraphics graphics, int x, int y, int color) {
        for (int i = 0; i < 5; i++) {
            graphics.fill(x + i, y + i, x + i + 1, y + i + 1, color);
            graphics.fill(x + (4 - i), y + i, x + (5 - i), y + i + 1, color);
        }
    }

    static void drawDivider(GuiGraphics graphics, int x, int y, int width) {
        graphics.fill(x, y, x + width, y + 1, CARD_BORDER);
    }

    static void drawMinus(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x, y + 2, x + 7, y + 3, color);
    }

    static void drawEquals(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x, y + 1, x + 7, y + 2, color);
        graphics.fill(x, y + 3, x + 7, y + 4, color);
    }

    /**
     * Renders a real 3D isometric cauldron shell with a dynamically tinted water_still
     * surface inside its basin using {@link InventoryMenu#BLOCK_ATLAS} and
     * {@link RenderType#entityTranslucent(ResourceLocation)}.
     */
    static void drawTintedCauldron3D(
            GuiGraphics graphics,
            int centerX,
            int centerY,
            int sizePx,
            int argbColor,
            float yawDeg,
            float pitchDeg,
            boolean showEmpty
    ) {
        Minecraft mc = Minecraft.getInstance();
        float scale = sizePx / 1.55f;

        graphics.flush();

        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        Lighting.setupFor3DItems();

        PoseStack ps = graphics.pose();
        ps.pushPose();
        ps.translate(centerX, centerY, 150.0f);
        ps.scale(-scale, -scale, -scale);
        ps.mulPose(Axis.XP.rotationDegrees(pitchDeg));
        ps.mulPose(Axis.YP.rotationDegrees(yawDeg));
        ps.translate(-0.5f, -0.5f, -0.5f);

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType blockLayer = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer blockVc = buffers.getBuffer(blockLayer);
        BakedModel cauldronModel = mc.getBlockRenderer().getBlockModel(Blocks.CAULDRON.defaultBlockState());
        mc.getBlockRenderer().getModelRenderer().renderModel(
                ps.last(),
                blockVc,
                Blocks.CAULDRON.defaultBlockState(),
                cauldronModel,
                1.0F, 1.0F, 1.0F,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY
        );
        buffers.endBatch(blockLayer);

        if (!showEmpty) {
            TextureAtlasSprite sprite = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WATER_STILL_SPRITE);
            float u0 = sprite.getU0();
            float u1 = sprite.getU1();
            float v0 = sprite.getV0();
            float v1 = sprite.getV1();
            int r = (argbColor >> 16) & 0xFF;
            int g = (argbColor >> 8) & 0xFF;
            int b = argbColor & 0xFF;
            int a = ((argbColor >> 24) & 0xFF) == 0 ? 235 : ((argbColor >> 24) & 0xFF);

            float y = 14.5f / 16.0f;
            float min = 2.0f / 16.0f;
            float max = 14.0f / 16.0f;

            PoseStack.Pose pose = ps.last();
            RenderType liquidLayer = RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS);
            VertexConsumer vc = buffers.getBuffer(liquidLayer);
            vc.vertex(pose.pose(), min, y, min).color(r, g, b, a).uv(u0, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0.0f, 1.0f, 0.0f).endVertex();
            vc.vertex(pose.pose(), min, y, max).color(r, g, b, a).uv(u0, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0.0f, 1.0f, 0.0f).endVertex();
            vc.vertex(pose.pose(), max, y, max).color(r, g, b, a).uv(u1, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0.0f, 1.0f, 0.0f).endVertex();
            vc.vertex(pose.pose(), max, y, min).color(r, g, b, a).uv(u1, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0.0f, 1.0f, 0.0f).endVertex();
            buffers.endBatch(liquidLayer);
        }

        ps.popPose();

        RenderSystem.enableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
    }

    static void drawLavaCauldron3D(GuiGraphics graphics, int centerX, int centerY, int sizePx) {
        drawLavaCauldron3D(graphics, centerX, centerY, sizePx, 40.0f, -28.0f);
    }

    static void drawLavaCauldron3D(GuiGraphics graphics, int centerX, int centerY, int sizePx, float yawDeg, float pitchDeg) {
        Minecraft mc = Minecraft.getInstance();
        float scale = sizePx / 1.55f;

        // Flush pending 2D GUI quads (e.g. slot background) before enabling depth testing.
        graphics.flush();

        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        Lighting.setupFor3DItems();

        PoseStack ps = graphics.pose();
        ps.pushPose();
        ps.translate(centerX, centerY, 150.0f);
        ps.scale(-scale, -scale, -scale);
        ps.mulPose(Axis.XP.rotationDegrees(pitchDeg));
        ps.mulPose(Axis.YP.rotationDegrees(yawDeg));
        ps.translate(-0.5f, -0.5f, -0.5f);

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType blockLayer = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer blockVc = buffers.getBuffer(blockLayer);

        // Render the 3D cauldron shell directly with entityCutoutNoCull so it never disappears
        // or gets backface-culled under GUI PoseStack scaling on Fabric or Forge.
        BakedModel cauldronModel = mc.getBlockRenderer().getBlockModel(Blocks.CAULDRON.defaultBlockState());
        mc.getBlockRenderer().getModelRenderer().renderModel(
                ps.last(),
                blockVc,
                Blocks.CAULDRON.defaultBlockState(),
                cauldronModel,
                1.0F, 1.0F, 1.0F,
                LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY
        );

        // Overlay the animated full-bright lava_still sprite inside the cauldron basin.
        TextureAtlasSprite sprite = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(LAVA_STILL_SPRITE);
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        float y = 14.5f / 16.0f;
        float min = 2.0f / 16.0f;
        float max = 14.0f / 16.0f;

        PoseStack.Pose pose = ps.last();
        blockVc.vertex(pose.pose(), min, y, min).color(255, 255, 255, 255).uv(u0, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0.0f, 1.0f, 0.0f).endVertex();
        blockVc.vertex(pose.pose(), min, y, max).color(255, 255, 255, 255).uv(u0, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0.0f, 1.0f, 0.0f).endVertex();
        blockVc.vertex(pose.pose(), max, y, max).color(255, 255, 255, 255).uv(u1, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0.0f, 1.0f, 0.0f).endVertex();
        blockVc.vertex(pose.pose(), max, y, min).color(255, 255, 255, 255).uv(u1, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), 0.0f, 1.0f, 0.0f).endVertex();

        buffers.endBatch(blockLayer);
        ps.popPose();

        RenderSystem.enableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
    }

    static void drawScaledCenteredText(GuiGraphics graphics, Font font, Component text, int centerX, int y, float scale, int color) {
        int width = font.width(text);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(centerX - (width * scale) / 2.0f, y, 0.0f);
        pose.scale(scale, scale, 1.0f);
        graphics.drawString(font, text, 0, 0, color, false);
        pose.popPose();
    }

    static void drawScaledText(GuiGraphics graphics, Font font, Component text, int x, int y, float scale, int color) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0f);
        pose.scale(scale, scale, 1.0f);
        graphics.drawString(font, text, 0, 0, color, false);
        pose.popPose();
    }

    static void drawWrappedCenteredText(GuiGraphics graphics, Font font, Component text, int centerX, int startY, int maxWidth, int color) {
        var lines = font.split(text, maxWidth);
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            int lw = font.width(line);
            graphics.drawString(font, line, centerX - lw / 2, startY + i * 10, color, false);
        }
    }

    static void drawMobEffectIcon(GuiGraphics graphics, MobEffect effect, int x, int y, int size, boolean sharedHighlight) {
        if (sharedHighlight) {
            graphics.fill(x - 1, y - 1, x + size + 1, y + size + 1, GOLD_FILL);
            drawBorder(graphics, x - 1, y - 1, size + 2, size + 2, GOLD_BORDER);
        }
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
        if (id == null) {
            return;
        }
        ResourceLocation texture = new ResourceLocation(
                id.getNamespace(),
                "textures/mob_effect/" + id.getPath() + ".png"
        );
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blit(texture, x, y, 0, 0, size, size, size, size);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    static boolean isHovered(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    static List<Component> buildUnfoggedAspectTooltip(Item item) {
        ItemStack stack = new ItemStack(item);
        List<Component> lines = new ArrayList<>();
        lines.add(stack.getHoverName().copy().withStyle(s -> s.withColor(0xFFAA00)));
        for (AspectAlchemyData.AspectEntry entry : AspectAlchemyData.getGroupedAspects(item)) {
            String power = entry.power() > 1 ? " (" + RomanNumerals.format(entry.power()) + ")" : "";
            lines.add(Component.literal("- ")
                    .append(entry.effect().getDisplayName())
                    .append(power)
                    .withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
