package nezerx.aspectalchemy.compat.jade;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.phys.Vec2;
import snownee.jade.api.ui.Element;
import snownee.jade.api.ui.IElement;

public final class JadeClientElements {
    private JadeClientElements() {}

    public static IElement mobEffect(Holder<MobEffect> effect, int size) {
        return new MobEffectSpriteElement(effect, size);
    }

    private static final class MobEffectSpriteElement extends Element {
        private final Holder<MobEffect> effect;
        private final int size;

        private MobEffectSpriteElement(Holder<MobEffect> effect, int size) {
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
