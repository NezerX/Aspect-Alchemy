package nezerx.aspectalchemy.compat.emi;

import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import nezerx.aspectalchemy.compat.viewer.RecipeViewerDataHelper;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

public final class AspectEmiStack extends EmiStack {
    private final @Nullable Holder<MobEffect> effect;
    private final ResourceLocation id;
    private final boolean masked;

    private AspectEmiStack(@Nullable Holder<MobEffect> effect, ResourceLocation id, boolean masked, long amount) {
        this.effect = effect;
        this.id = id;
        this.masked = masked;
        this.amount = Math.max(1L, amount);
    }

    public static AspectEmiStack of(Holder<MobEffect> effect, int power) {
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect.value());
        return new AspectEmiStack(effect, id != null ? id : RecipeViewerDataHelper.UNKNOWN_ASPECT_ID, false, power);
    }

    public static AspectEmiStack masked(int power) {
        return new AspectEmiStack(null, RecipeViewerDataHelper.UNKNOWN_ASPECT_ID, true, power);
    }

    public boolean isMasked() {
        return masked;
    }

    @Override
    public EmiStack copy() {
        AspectEmiStack copy = new AspectEmiStack(effect, id, masked, amount);
        copy.setChance(this.chance);
        copy.comparison = this.comparison;
        return copy;
    }

    @Override
    public boolean isEmpty() {
        return false;
    }

    @Override
    public DataComponentPatch getComponentChanges() {
        return DataComponentPatch.EMPTY;
    }

    @Override
    public Object getKey() {
        return masked ? RecipeViewerDataHelper.UNKNOWN_ASPECT_ID : id;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public void render(GuiGraphics draw, int x, int y, float delta, int flags) {
        RecipeViewerDataHelper.renderAspectSprite(draw, effect, masked, x, y, 16, (int) amount);
    }

    @Override
    public List<Component> getTooltipText() {
        return RecipeViewerDataHelper.buildAspectTooltip(effect, masked, (int) amount);
    }

    @Override
    public Component getName() {
        if (masked || effect == null) {
            return Component.literal("???");
        }
        return effect.value().getDisplayName();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof AspectEmiStack other)) return false;
        return this.masked == other.masked && Objects.equals(this.id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(masked, id);
    }
}
