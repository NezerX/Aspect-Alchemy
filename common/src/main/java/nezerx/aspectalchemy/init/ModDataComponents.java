package nezerx.aspectalchemy.init;

import com.mojang.serialization.Codec;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.effect.MobEffectInstance;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.alchemy.CoatedOilData;
import nezerx.aspectalchemy.item.GuideBookmark;

import java.util.List;

public class ModDataComponents {
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.DATA_COMPONENT_TYPE);

    public static final RegistrySupplier<DataComponentType<Integer>> SIPS_LEFT =
            DATA_COMPONENTS.register("sips_left", () ->
                    DataComponentType.<Integer>builder()
                            .persistent(Codec.INT)
                            .networkSynchronized(ByteBufCodecs.VAR_INT)
                            .build()
            );

    public static final RegistrySupplier<DataComponentType<List<MobEffectInstance>>> INFUSED_EFFECTS =
            DATA_COMPONENTS.register("infused_effects", () ->
                    DataComponentType.<List<MobEffectInstance>>builder()
                            .persistent(MobEffectInstance.CODEC.listOf())
                            .networkSynchronized(MobEffectInstance.STREAM_CODEC.apply(ByteBufCodecs.list()))
                            .build()
            );

    public static final RegistrySupplier<DataComponentType<CoatedOilData>> COATED_OIL =
            DATA_COMPONENTS.register("coated_oil", () ->
                    DataComponentType.<CoatedOilData>builder()
                            .persistent(CoatedOilData.CODEC)
                            .networkSynchronized(CoatedOilData.STREAM_CODEC)
                            .build()
            );

    public static final RegistrySupplier<DataComponentType<GuideBookmark>> GUIDE_BOOKMARK =
            DATA_COMPONENTS.register("guide_bookmark", () ->
                    DataComponentType.<GuideBookmark>builder()
                            .persistent(GuideBookmark.CODEC)
                            .networkSynchronized(GuideBookmark.STREAM_CODEC)
                            .build()
            );

    public static void register() {
        DATA_COMPONENTS.register();
    }
}
