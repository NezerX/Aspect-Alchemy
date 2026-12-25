package nezerx.aspectalchemy.compat.jei;

import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.TooltipFlag;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.compat.viewer.RecipeViewerDataHelper;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public record JeiAspect(@Nullable Holder<MobEffect> effect, int power, boolean masked) {
    public static final IIngredientType<JeiAspect> TYPE = () -> JeiAspect.class;

    public static JeiAspect of(Holder<MobEffect> effect, int power) {
        return new JeiAspect(effect, Math.max(1, power), false);
    }

    public static JeiAspect masked(int power) {
        return new JeiAspect(null, Math.max(1, power), true);
    }

    public ResourceLocation id() {
        if (masked || effect == null) {
            return RecipeViewerDataHelper.UNKNOWN_ASPECT_ID;
        }
        ResourceLocation key = BuiltInRegistries.MOB_EFFECT.getKey(effect.value());
        return key != null ? key : RecipeViewerDataHelper.UNKNOWN_ASPECT_ID;
    }

    public static final class Helper implements IIngredientHelper<JeiAspect> {
        @Override
        public IIngredientType<JeiAspect> getIngredientType() {
            return TYPE;
        }

        @Override
        public String getDisplayName(JeiAspect ingredient) {
            return ingredient.masked() || ingredient.effect() == null
                    ? "???"
                    : ingredient.effect().value().getDisplayName().getString();
        }

        @Override
        public String getUniqueId(JeiAspect ingredient, UidContext context) {
            return ingredient.id().toString();
        }

        @Override
        public ResourceLocation getResourceLocation(JeiAspect ingredient) {
            return ingredient.id();
        }

        @Override
        public String getDisplayModId(JeiAspect ingredient) {
            return AspectAlchemyMod.MOD_ID;
        }

        @Override
        public JeiAspect copyIngredient(JeiAspect ingredient) {
            return ingredient;
        }

        @Override
        public String getErrorInfo(@Nullable JeiAspect ingredient) {
            return ingredient == null ? "null" : ingredient.id().toString();
        }
    }

    public static final class Renderer implements IIngredientRenderer<JeiAspect> {
        @Override
        public void render(GuiGraphics guiGraphics, JeiAspect ingredient) {
            render(guiGraphics, ingredient, 0, 0);
        }

        @Override
        public void render(GuiGraphics guiGraphics, JeiAspect ingredient, int posX, int posY) {
            RecipeViewerDataHelper.renderAspectSprite(
                    guiGraphics,
                    ingredient.effect(),
                    ingredient.masked(),
                    posX,
                    posY,
                    16,
                    ingredient.power()
            );
        }

        @Override
        public List<Component> getTooltip(JeiAspect ingredient, TooltipFlag tooltipFlag) {
            return RecipeViewerDataHelper.buildAspectTooltip(
                    ingredient.effect(),
                    ingredient.masked(),
                    ingredient.power()
            );
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, JeiAspect ingredient, TooltipFlag tooltipFlag) {
            tooltip.addAll(getTooltip(ingredient, tooltipFlag));
        }
    }
}
