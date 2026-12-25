package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import nezerx.aspectalchemy.AspectAlchemyMod;
import org.jetbrains.annotations.Nullable;

public final class ModEffects {
    public static final ResourceLocation INSIGHT_ID =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "insight");

    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.MOB_EFFECT);

    public static final RegistrySupplier<MobEffect> INSIGHT = MOB_EFFECTS.register("insight",
            () -> new InsightMobEffect(MobEffectCategory.BENEFICIAL, 0x64D4EC));

    private ModEffects() {}

    public static void register() {
        MOB_EFFECTS.register();
    }

    public static boolean hasInsight(@Nullable LivingEntity entity) {
        return entity != null && entity.hasEffect(INSIGHT.get());
    }

    public static int getInsightLevel(@Nullable LivingEntity entity) {
        if (entity == null) {
            return 0;
        }
        MobEffectInstance instance = entity.getEffect(INSIGHT.get());
        return instance != null ? instance.getAmplifier() + 1 : 0;
    }

    private static final class InsightMobEffect extends MobEffect {
        private InsightMobEffect(MobEffectCategory category, int color) {
            super(category, color);
        }
    }
}
