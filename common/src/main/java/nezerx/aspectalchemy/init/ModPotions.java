package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.config.AlchemyConfig;

import java.util.Optional;

public final class ModPotions {
    public static final ResourceLocation INSIGHT_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "insight");

    public static final DeferredRegister<Potion> POTIONS =
            DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.POTION);

    public static final RegistrySupplier<Potion> INSIGHT = POTIONS.register("insight", () -> {
        Holder<MobEffect> insight = ModEffects.getInsightHolder()
                .orElseThrow(() -> new IllegalStateException("aspectalchemy:insight mob effect must be registered before potions"));
        int duration = AlchemyConfig.get().baseEffectDuration;
        return new Potion("insight", new MobEffectInstance(insight, duration, 0, false, true, true));
    });

    private ModPotions() {}

    public static void register() {
        POTIONS.register();
    }

    public static Optional<Holder.Reference<Potion>> getInsightHolder() {
        return BuiltInRegistries.POTION.getHolder(INSIGHT_ID);
    }
}
