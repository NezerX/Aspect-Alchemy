package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.book.conditions.context.BookConditionContext;
import com.klikli_dev.modonomicon.data.BookConditionType;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.data.GuideAdvancements;

import java.util.Optional;

/**
 * Custom Modonomicon 26.4 book condition restoring advancement-gated entry unlocking
 * after Modonomicon 2.29.0 removed the built-in {@code modonomicon:advancement} condition.
 */
public class AdvancementBookCondition extends BookCondition {
    public static final Identifier TYPE =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "advancement");

    public static final MapCodec<AdvancementBookCondition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ComponentSerialization.CODEC.optionalFieldOf("tooltip").forGetter(c -> Optional.ofNullable(c.tooltip)),
            Identifier.CODEC.fieldOf("advancement_id").forGetter(AdvancementBookCondition::advancementId)
    ).apply(instance, (tooltip, advId) -> new AdvancementBookCondition(tooltip.orElse(null), advId)));

    public static final StreamCodec<RegistryFriendlyByteBuf, AdvancementBookCondition> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(ComponentSerialization.STREAM_CODEC), c -> Optional.ofNullable(c.tooltip),
            Identifier.STREAM_CODEC, AdvancementBookCondition::advancementId,
            (tooltip, advId) -> new AdvancementBookCondition(tooltip.orElse(null), advId)
    );

    public static BookConditionType<AdvancementBookCondition> CONDITION_TYPE;

    private final Identifier advancementId;

    public AdvancementBookCondition(Component tooltip, Identifier advancementId) {
        super(tooltip);
        this.advancementId = advancementId;
    }

    public Identifier advancementId() {
        return this.advancementId;
    }

    @Override
    public BookConditionType<?> type() {
        return CONDITION_TYPE;
    }

    @Override
    public boolean test(BookConditionContext context, Player player) {
        if (player == null) {
            return false;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            return GuideAdvancements.isDone(serverPlayer, this.advancementId);
        }
        if (player.level().isClientSide()) {
            return ClientAdvancementCheck.isDone(this.advancementId);
        }
        return false;
    }
}
