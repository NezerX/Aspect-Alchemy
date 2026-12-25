package nezerx.aspectalchemy.alchemy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.ArrayList;
import java.util.List;

/**
 * Immutable battle oil coating stored on {@code #aspectalchemy:coatable_weapons}.
 */
public record CoatedOilData(
        List<MobEffectInstance> effects,
        int charges,
        int maxCharges,
        int chargesPerSip,
        int color
) {
    public CoatedOilData {
        List<MobEffectInstance> copied = new ArrayList<>(effects.size());
        for (MobEffectInstance eff : effects) {
            copied.add(new MobEffectInstance(eff));
        }
        effects = List.copyOf(copied);
        chargesPerSip = Math.max(1, chargesPerSip);
        maxCharges = Math.max(chargesPerSip, maxCharges);
        charges = Math.clamp(charges, 0, maxCharges);
        color = color & 0x00FFFFFF;
    }

    public CoatedOilData withCharges(int nextCharges) {
        return new CoatedOilData(effects, nextCharges, maxCharges, chargesPerSip, color);
    }

    public boolean hasInstantEffect() {
        for (MobEffectInstance eff : effects) {
            if (eff.getEffect().value().isInstantaneous()) {
                return true;
            }
        }
        return false;
    }

    public static final Codec<CoatedOilData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    MobEffectInstance.CODEC.listOf().fieldOf("effects").forGetter(CoatedOilData::effects),
                    Codec.INT.fieldOf("charges").forGetter(CoatedOilData::charges),
                    Codec.INT.fieldOf("max_charges").forGetter(CoatedOilData::maxCharges),
                    Codec.INT.fieldOf("charges_per_sip").forGetter(CoatedOilData::chargesPerSip),
                    Codec.INT.fieldOf("color").forGetter(CoatedOilData::color)
            ).apply(instance, CoatedOilData::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, CoatedOilData> STREAM_CODEC =
            StreamCodec.composite(
                    MobEffectInstance.STREAM_CODEC.apply(ByteBufCodecs.list()), CoatedOilData::effects,
                    ByteBufCodecs.VAR_INT, CoatedOilData::charges,
                    ByteBufCodecs.VAR_INT, CoatedOilData::maxCharges,
                    ByteBufCodecs.VAR_INT, CoatedOilData::chargesPerSip,
                    ByteBufCodecs.VAR_INT, CoatedOilData::color,
                    CoatedOilData::new
            );
}
