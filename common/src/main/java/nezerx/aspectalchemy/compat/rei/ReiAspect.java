package nezerx.aspectalchemy.compat.rei;

import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.entry.renderer.EntryRenderer;
import me.shedaniel.rei.api.client.gui.widgets.Tooltip;
import me.shedaniel.rei.api.client.gui.widgets.TooltipContext;
import me.shedaniel.rei.api.common.entry.EntrySerializer;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.comparison.ComparisonContext;
import me.shedaniel.rei.api.common.entry.type.EntryDefinition;
import me.shedaniel.rei.api.common.entry.type.EntryType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.compat.viewer.RecipeViewerDataHelper;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.stream.Stream;

public record ReiAspect(@Nullable Holder<MobEffect> effect, int power, boolean masked) {
    public static final ResourceLocation TYPE_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "aspect");
    public static final EntryType<ReiAspect> TYPE = EntryType.deferred(TYPE_ID);
    public static final Definition DEFINITION = new Definition();

    public static ReiAspect of(Holder<MobEffect> effect, int power) {
        return new ReiAspect(effect, Math.max(1, power), false);
    }

    public static ReiAspect masked(int power) {
        return new ReiAspect(null, Math.max(1, power), true);
    }

    public ResourceLocation id() {
        if (masked || effect == null) {
            return RecipeViewerDataHelper.UNKNOWN_ASPECT_ID;
        }
        ResourceLocation key = BuiltInRegistries.MOB_EFFECT.getKey(effect.value());
        return key != null ? key : RecipeViewerDataHelper.UNKNOWN_ASPECT_ID;
    }

    public static final class Definition implements EntryDefinition<ReiAspect> {
        private final Renderer renderer = new Renderer();

        @Override
        public Class<ReiAspect> getValueType() {
            return ReiAspect.class;
        }

        @Override
        public EntryType<ReiAspect> getType() {
            return TYPE;
        }

        @Override
        public EntryRenderer<ReiAspect> getRenderer() {
            return renderer;
        }

        @Override
        public ResourceLocation getIdentifier(EntryStack<ReiAspect> entry, ReiAspect value) {
            return value.id();
        }

        @Override
        public boolean isEmpty(EntryStack<ReiAspect> entry, ReiAspect value) {
            return value == null;
        }

        @Override
        public ReiAspect copy(EntryStack<ReiAspect> entry, ReiAspect value) {
            return value;
        }

        @Override
        public ReiAspect normalize(EntryStack<ReiAspect> entry, ReiAspect value) {
            return value;
        }

        @Override
        public ReiAspect wildcard(EntryStack<ReiAspect> entry, ReiAspect value) {
            return value;
        }

        @Override
        public long hash(EntryStack<ReiAspect> entry, ReiAspect value, ComparisonContext context) {
            return Objects.hash(value.masked(), value.id());
        }

        @Override
        public boolean equals(ReiAspect o1, ReiAspect o2, ComparisonContext context) {
            if (o1 == o2) return true;
            if (o1 == null || o2 == null) return false;
            return o1.masked() == o2.masked() && Objects.equals(o1.id(), o2.id());
        }

        @Override
        public @Nullable EntrySerializer<ReiAspect> getSerializer() {
            return null;
        }

        @Override
        public Component asFormattedText(EntryStack<ReiAspect> entry, ReiAspect value) {
            if (value.masked() || value.effect() == null) {
                return Component.literal("???");
            }
            return value.effect().value().getDisplayName();
        }

        @Override
        public Stream<? extends TagKey<?>> getTagsFor(EntryStack<ReiAspect> entry, ReiAspect value) {
            return Stream.empty();
        }
    }

    public static final class Renderer implements EntryRenderer<ReiAspect> {
        @Override
        public void render(EntryStack<ReiAspect> entry, GuiGraphics graphics, Rectangle bounds, int mouseX, int mouseY, float delta) {
            ReiAspect val = entry.getValue();
            if (val == null) {
                return;
            }
            RecipeViewerDataHelper.renderAspectSprite(
                    graphics,
                    val.effect(),
                    val.masked(),
                    bounds.x,
                    bounds.y,
                    Math.min(bounds.width, bounds.height),
                    val.power()
            );
        }

        @Override
        public @Nullable Tooltip getTooltip(EntryStack<ReiAspect> entry, TooltipContext context) {
            ReiAspect val = entry.getValue();
            if (val == null) {
                return null;
            }
            return Tooltip.create(
                    context.getPoint(),
                    RecipeViewerDataHelper.buildAspectTooltip(val.effect(), val.masked(), val.power())
            );
        }
    }
}
