package nezerx.aspectalchemy.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * Persists the last opened chapter entry and page index on a {@code Biblos Alchemeia} stack
 * (carried between player hands and vanilla lecterns).
 */
public record GuideBookmark(ResourceLocation entryId, int pageIndex) {
    public static final Codec<GuideBookmark> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    ResourceLocation.CODEC.fieldOf("entry_id").forGetter(GuideBookmark::entryId),
                    Codec.INT.optionalFieldOf("page_index", 0).forGetter(GuideBookmark::pageIndex)
            ).apply(instance, GuideBookmark::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, GuideBookmark> STREAM_CODEC =
            StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC, GuideBookmark::entryId,
                    ByteBufCodecs.VAR_INT, GuideBookmark::pageIndex,
                    GuideBookmark::new
            );
}
