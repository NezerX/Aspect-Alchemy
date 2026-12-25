package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.book.conditions.BookNoneCondition;
import com.klikli_dev.modonomicon.book.page.BookPage;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.data.AspectAlchemyData;

import java.util.Locale;

/**
 * Custom Modonomicon 26.4 page displaying one half (left: discovered effects grid, right:
 * discovered ingredients carrying the selected effect) of the reverse-lookup Effects Catalog.
 */
public class EffectCatalogPage extends TitledCustomBookPage {
    public static final Identifier TYPE =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "effect_catalog");

    public static final MapCodec<EffectCatalogPage> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BookTextHolder.CODEC.optionalFieldOf("title", BookTextHolder.EMPTY).forGetter(TitledCustomBookPage::getTitle),
            Codec.STRING.optionalFieldOf("side", "left").forGetter(EffectCatalogPage::getSide),
            Codec.STRING.optionalFieldOf("id", "").forGetter(BookPage::getId),
            BookCondition.CODEC.optionalFieldOf("condition", new BookNoneCondition()).forGetter(BookPage::getCondition)
    ).apply(instance, EffectCatalogPage::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, EffectCatalogPage> STREAM_CODEC = StreamCodec.composite(
            BookTextHolder.STREAM_CODEC, TitledCustomBookPage::getTitle,
            ByteBufCodecs.STRING_UTF8, EffectCatalogPage::getSide,
            ByteBufCodecs.STRING_UTF8, BookPage::getId,
            BookCondition.STREAM_CODEC, BookPage::getCondition,
            EffectCatalogPage::new
    );

    public static BookPageType<EffectCatalogPage> PAGE_TYPE;

    private final String side;

    public EffectCatalogPage(BookTextHolder title, String side, String id, BookCondition condition) {
        super(title, id, condition);
        this.side = "right".equalsIgnoreCase(side) ? "right" : "left";
    }

    public String getSide() {
        return this.side;
    }

    public boolean isRightHalf() {
        return "right".equals(this.side);
    }

    @Override
    public BookPageType<?> type() {
        return PAGE_TYPE;
    }

    @Override
    public boolean matchesQuery(String query, Level level) {
        if (super.matchesQuery(query, level)) {
            return true;
        }
        String lower = query.toLowerCase(Locale.ROOT);
        for (var entries : AspectAlchemyData.getAspectMap().values()) {
            for (var effect : entries) {
                if (effect.value().getDisplayName().getString().toLowerCase(Locale.ROOT).contains(lower)) {
                    return true;
                }
            }
        }
        return false;
    }
}
