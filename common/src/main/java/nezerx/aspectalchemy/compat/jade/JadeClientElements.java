package nezerx.aspectalchemy.compat.jade;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.client.ClientCauldronCache;
import org.joml.Matrix4f;
import snownee.jade.api.ui.Element;
import snownee.jade.api.ui.IElement;

public final class JadeClientElements {
    private static final ResourceLocation WATER_STILL_ID = new ResourceLocation("minecraft", "block/water_still");

    private JadeClientElements() {}

    public static IElement mobEffect(MobEffect effect, int size) {
        return new MobEffectSpriteElement(effect, size);
    }

    public static IElement potionFluidBar(
            float fillRatio,
            Component label,
            int fallbackRgb,
            Level level,
            BlockPos pos
    ) {
        int rgb = fallbackRgb & 0x00FFFFFF;
        if (level != null && pos != null) {
            ResourceLocation dim = level.dimension().location();
            CauldronVisualState visual = ClientCauldronCache.get(dim, pos);
            if (visual != null && visual.hasCustomColor()) {
                int biomeColor = BiomeColors.getAverageWaterColor(level, pos);
                int base = biomeColor >= 0 ? biomeColor : AlchemyConstants.DEFAULT_WATER_COLOR;
                if (visual.hasLoadedDye()) {
                    rgb = ClientCauldronCache.resolveDyeColor(dim, pos, visual.waterColor(), base, level.getGameTime());
                } else {
                    rgb = visual.resolveWaterColor(base);
                }
            }
        }
        return new WaterFluidBarElement(fillRatio, label, rgb);
    }

    private static final class WaterFluidBarElement extends Element {
        private static final int MIN_WIDTH = 90;
        private static final int BAR_HEIGHT = 13;
        private static final int BORDER_COLOR = 0xFF333333;
        private static final int BG_COLOR = 0xC0101010;
        private static final int TILE_SIZE = 16;

        private final float fillRatio;
        private final Component label;
        private final int rgb;

        private WaterFluidBarElement(float fillRatio, Component label, int rgb) {
            this.fillRatio = Math.max(0.0F, Math.min(1.0F, fillRatio));
            this.label = label;
            this.rgb = rgb & 0x00FFFFFF;
        }

        @Override
        public Vec2 getSize() {
            Font font = Minecraft.getInstance().font;
            int width = Math.max(MIN_WIDTH, font.width(label) + 12);
            return new Vec2(width, BAR_HEIGHT);
        }

        @Override
        public void render(GuiGraphics guiGraphics, float x, float y, float maxX, float maxY) {
            Minecraft mc = Minecraft.getInstance();
            Font font = mc.font;
            int bx = Math.round(x);
            int by = Math.round(y);
            int width = Math.max(MIN_WIDTH, Math.max(Math.round(maxX - x), font.width(label) + 12));
            int innerWidth = Math.max(0, width - 2);
            int innerHeight = BAR_HEIGHT - 2;

            // Standard Jade dark border & background
            guiGraphics.fill(bx, by, bx + width, by + BAR_HEIGHT, BORDER_COLOR);
            guiGraphics.fill(bx + 1, by + 1, bx + width - 1, by + BAR_HEIGHT - 1, BG_COLOR);

            // Animated water_still sprite tinted to the cauldron's interpolated RGB color
            // Uses pose-transformed UV-clipped quads instead of GuiGraphics.enableScissor (which ignores poseStack).
            int fillWidth = Math.round(innerWidth * fillRatio);
            if (fillWidth > 0) {
                TextureAtlasSprite sprite = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WATER_STILL_ID);
                float r = ((rgb >> 16) & 0xFF) / 255.0F;
                float g = ((rgb >> 8) & 0xFF) / 255.0F;
                float b = (rgb & 0xFF) / 255.0F;
                float u0 = sprite.getU0();
                float uMax = sprite.getU1();
                float v0 = sprite.getV0();
                float v1 = v0 + (sprite.getV1() - v0) * ((float) innerHeight / TILE_SIZE);
                float y0 = by + 1;
                float y1 = y0 + innerHeight;
                Matrix4f pose = guiGraphics.pose().last().pose();

                RenderSystem.setShaderTexture(0, sprite.atlasLocation());
                RenderSystem.setShader(GameRenderer::getPositionTexShader);
                RenderSystem.enableBlend();
                RenderSystem.setShaderColor(r, g, b, 1.0F);
                try {
                    BufferBuilder builder = Tesselator.getInstance().getBuilder();
                    builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
                    for (int offset = 0; offset < fillWidth; offset += TILE_SIZE) {
                        int tileW = Math.min(TILE_SIZE, fillWidth - offset);
                        float x0 = bx + 1 + offset;
                        float x1 = x0 + tileW;
                        float u1 = u0 + (uMax - u0) * ((float) tileW / TILE_SIZE);
                        builder.vertex(pose, x0, y1, 0.0F).uv(u0, v1).endVertex();
                        builder.vertex(pose, x1, y1, 0.0F).uv(u1, v1).endVertex();
                        builder.vertex(pose, x1, y0, 0.0F).uv(u1, v0).endVertex();
                        builder.vertex(pose, x0, y0, 0.0F).uv(u0, v0).endVertex();
                    }
                    BufferUploader.drawWithShader(builder.end());
                } finally {
                    RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                }
            }

            // Crisp white shadowed label + volume on top
            int textY = by + (BAR_HEIGHT - font.lineHeight) / 2 + 1;
            guiGraphics.drawString(font, label, bx + 5, textY, 0xFFFFFFFF, true);
        }

        @Override
        public String getMessage() {
            return label.getString();
        }
    }

    private static final class MobEffectSpriteElement extends Element {
        private final MobEffect effect;
        private final int size;

        private MobEffectSpriteElement(MobEffect effect, int size) {
            this.effect = effect;
            this.size = size;
        }

        @Override
        public Vec2 getSize() {
            return new Vec2(size, size);
        }

        @Override
        public void render(GuiGraphics guiGraphics, float x, float y, float maxX, float maxY) {
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            TextureAtlasSprite sprite = Minecraft.getInstance().getMobEffectTextures().get(effect);
            guiGraphics.blit(Math.round(x), Math.round(y), 0, size, size, sprite);
        }
    }
}
