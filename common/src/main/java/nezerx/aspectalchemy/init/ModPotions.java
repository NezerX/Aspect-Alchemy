package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.config.AlchemyConfig;

public final class ModPotions {
    public static final ResourceLocation INSIGHT_ID =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "insight");

    public static final DeferredRegister<Potion> POTIONS =
            DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.POTION);

    public static final RegistrySupplier<Potion> INSIGHT = POTIONS.register("insight", () -> {
        int duration = AlchemyConfig.get().baseEffectDuration;
        return new Potion("insight", new MobEffectInstance(ModEffects.INSIGHT.get(), duration, 0, false, true, true));
    });

    private ModPotions() {}

    public static void register() {
        POTIONS.register();
    }
}
