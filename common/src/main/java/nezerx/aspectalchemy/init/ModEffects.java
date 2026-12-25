package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import nezerx.aspectalchemy.AspectAlchemyMod;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class ModEffects {
    public static final ResourceLocation INSIGHT_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "insight");

    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.MOB_EFFECT);

    public static final RegistrySupplier<MobEffect> INSIGHT = MOB_EFFECTS.register("insight",
            () -> new InsightMobEffect(MobEffectCategory.BENEFICIAL, 0x64D4EC));

    private ModEffects() {}

    public static void register() {
        MOB_EFFECTS.register();
    }

    public static Optional<Holder.Reference<MobEffect>> getInsightHolder() {
        return BuiltInRegistries.MOB_EFFECT.getHolder(INSIGHT_ID);
    }

    public static boolean hasInsight(@Nullable LivingEntity entity) {
        return getInsightLevel(entity) > 0;
    }

    public static int getInsightLevel(@Nullable LivingEntity entity) {
        if (entity == null) {
            return 0;
        }
        return getInsightHolder()
                .map(entity::getEffect)
                .map(inst -> inst.getAmplifier() + 1)
                .orElse(0);
    }

    private static final class InsightMobEffect extends MobEffect {
        private InsightMobEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}
