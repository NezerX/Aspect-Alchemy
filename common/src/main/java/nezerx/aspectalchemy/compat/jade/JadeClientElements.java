package nezerx.aspectalchemy.compat.jade;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.Level;
import nezerx.aspectalchemy.alchemy.AlchemyConstants;
import nezerx.aspectalchemy.alchemy.CauldronVisualState;
import nezerx.aspectalchemy.client.ClientCauldronCache;
import snownee.jade.api.ui.Element;
import snownee.jade.api.ui.JadeUI;

public final class JadeClientElements {
    private static final SpriteId WATER_STILL_SPRITE =
            new SpriteId(TextureAtlas.LOCATION_BLOCKS, Identifier.withDefaultNamespace("block/water_still"));

    private JadeClientElements() {}

    public static Element mobEffect(Holder<MobEffect> effect, int size) {
        Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey(effect.value());
        Identifier spriteId = effectId != null
                ? Identifier.fromNamespaceAndPath(effectId.getNamespace(), "mob_effect/" + effectId.getPath())
                : Identifier.withDefaultNamespace("mob_effect/speed");
        return JadeUI.sprite(spriteId, size, size);
    }

    public static Element potionFluidBar(
            float fillRatio,
            Component label,
            int fallbackRgb,
            Level level,
            BlockPos pos
    ) {
        int rgb = fallbackRgb & 0x00FFFFFF;
        if (level != null && pos != null) {
            Identifier dim = level.dimension().identifier();
            CauldronVisualState visual = ClientCauldronCache.get(dim, pos);
            if (visual != null && visual.hasCustomColor()) {
                int biomeColor = level instanceof BlockAndTintGetter tintGetter
                        ? BiomeColors.getAverageWaterColor(tintGetter, pos)
                        : AlchemyConstants.DEFAULT_WATER_COLOR;
                int base = (biomeColor & 0x00FFFFFF) != 0 ? (biomeColor & 0x00FFFFFF) : AlchemyConstants.DEFAULT_WATER_COLOR;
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
            this.fillRatio = Math.clamp(fillRatio, 0.0F, 1.0F);
            this.label = label;
            this.rgb = rgb & 0x00FFFFFF;
            Font font = Minecraft.getInstance().font;
            this.width = Math.max(MIN_WIDTH, font.width(label) + 12);
            this.height = BAR_HEIGHT;
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            Font font = mc.font;
            int bx = getX();
            int by = getY();
            int w = Math.max(MIN_WIDTH, Math.max(getWidth(), font.width(label) + 12));
            int innerWidth = Math.max(0, w - 2);
            int innerHeight = BAR_HEIGHT - 2;

            // Standard Jade dark border & background
            extractor.fill(bx, by, bx + w, by + BAR_HEIGHT, BORDER_COLOR);
            extractor.fill(bx + 1, by + 1, bx + w - 1, by + BAR_HEIGHT - 1, BG_COLOR);

            // Animated water_still sprite tinted to the cauldron's interpolated RGB color
            int fillWidth = Math.round(innerWidth * fillRatio);
            if (fillWidth > 0) {
                TextureAtlasSprite sprite = extractor.getSprite(WATER_STILL_SPRITE);
                if (sprite != null) {
                    int argb = 0xFF000000 | rgb;
                    extractor.enableScissor(bx + 1, by + 1, bx + 1 + fillWidth, by + 1 + innerHeight);
                    try {
                        for (int offset = 0; offset < fillWidth; offset += TILE_SIZE) {
                            extractor.blitSprite(GuiPipeline.TEXTURED, sprite, bx + 1 + offset, by + 1, TILE_SIZE, TILE_SIZE, argb);
                        }
                    } finally {
                        extractor.disableScissor();
                    }
                } else {
                    extractor.fill(bx + 1, by + 1, bx + 1 + fillWidth, by + 1 + innerHeight, 0xFF000000 | rgb);
                }
            }

            // Crisp white shadowed label + volume on top
            int textY = by + (BAR_HEIGHT - font.lineHeight) / 2 + 1;
            extractor.text(font, label, bx + 5, textY, 0xFFFFFFFF, true);
        }

        @Override
        public Component getNarration() {
            return label;
        }
    }
}
