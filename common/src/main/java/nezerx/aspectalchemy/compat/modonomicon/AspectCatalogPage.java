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
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.data.AspectAlchemyData;

import java.util.Locale;

/**
 * Custom Modonomicon page displaying one half (left or right 5x5 grid) of the
 * full-spread Aspect Catalog (50 reagents per spread).
 */
public class AspectCatalogPage extends TitledCustomBookPage {
    public static final Identifier TYPE =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "aspect_catalog");

    public static final MapCodec<AspectCatalogPage> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BookTextHolder.CODEC.optionalFieldOf("title", BookTextHolder.EMPTY).forGetter(TitledCustomBookPage::getTitle),
            Codec.STRING.optionalFieldOf("side", "left").forGetter(AspectCatalogPage::getSide),
            Codec.STRING.optionalFieldOf("id", "").forGetter(BookPage::getId),
            BookCondition.CODEC.optionalFieldOf("condition", new BookNoneCondition()).forGetter(BookPage::getCondition)
    ).apply(instance, AspectCatalogPage::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, AspectCatalogPage> STREAM_CODEC = StreamCodec.composite(
            BookTextHolder.STREAM_CODEC, TitledCustomBookPage::getTitle,
            ByteBufCodecs.STRING_UTF8, AspectCatalogPage::getSide,
            ByteBufCodecs.STRING_UTF8, BookPage::getId,
            BookCondition.STREAM_CODEC, BookPage::getCondition,
            AspectCatalogPage::new
    );

    public static BookPageType<AspectCatalogPage> PAGE_TYPE;

    private final String side;

    public AspectCatalogPage(BookTextHolder title, String side, String id, BookCondition condition) {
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
        for (Item item : AspectAlchemyData.getAspectMap().keySet()) {
            if (item.getName(item.getDefaultInstance()).getString().toLowerCase(Locale.ROOT).contains(lower)) {
                return true;
            }
        }
        return false;
    }
}
