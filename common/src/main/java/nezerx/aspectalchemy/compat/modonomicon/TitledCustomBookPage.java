package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.book.conditions.BookNoneCondition;
import com.klikli_dev.modonomicon.book.page.BookPage;
import com.klikli_dev.modonomicon.client.gui.book.markdown.BookTextRenderer;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.Level;

import java.util.Locale;

/**
 * Shared base class for Aspect Alchemy's custom titled Modonomicon 26.4 pages.
 * Uses the safe title-holder resolution pattern so key-based titles never trigger null NPEs.
 */
public abstract class TitledCustomBookPage extends BookPage {
    @FunctionalInterface
    public interface PageFactory<T extends TitledCustomBookPage> {
        T create(BookTextHolder title, String id, BookCondition condition);
    }

    protected BookTextHolder title;

    protected TitledCustomBookPage(BookTextHolder title, String id, BookCondition condition) {
        super(id != null ? id : "", condition != null ? condition : new BookNoneCondition());
        this.title = title != null ? title : BookTextHolder.EMPTY;
    }

    public static <T extends TitledCustomBookPage> MapCodec<T> makeCodec(PageFactory<T> factory) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                BookTextHolder.CODEC.optionalFieldOf("title", BookTextHolder.EMPTY).forGetter(TitledCustomBookPage::getTitle),
                Codec.STRING.optionalFieldOf("id", "").forGetter(BookPage::getId),
                BookCondition.CODEC.optionalFieldOf("condition", new BookNoneCondition()).forGetter(BookPage::getCondition)
        ).apply(instance, factory::create));
    }

    public static <T extends TitledCustomBookPage> StreamCodec<RegistryFriendlyByteBuf, T> makeStreamCodec(PageFactory<T> factory) {
        return StreamCodec.composite(
                BookTextHolder.STREAM_CODEC, TitledCustomBookPage::getTitle,
                ByteBufCodecs.STRING_UTF8, BookPage::getId,
                BookCondition.STREAM_CODEC, BookPage::getCondition,
                factory::create
        );
    }

    public BookTextHolder getTitle() {
        return this.title;
    }

    public boolean hasTitle() {
        return this.title != null && !this.title.isEmpty();
    }

    @Override
    public void prerenderMarkdown(BookTextRenderer textRenderer) {
        super.prerenderMarkdown(textRenderer);
        if (this.title == null) {
            this.title = BookTextHolder.EMPTY;
            return;
        }
        if (!this.title.hasComponent() && !this.title.isEmpty()) {
            String key = this.title.getKey();
            if (key != null && !key.isEmpty()) {
                this.title = new BookTextHolder(
                        Component.translatable(key).withStyle(
                                Style.EMPTY
                                        .withBold(true)
                                        .withColor(0x3A2E1F)
                        )
                );
            }
        }
    }

    @Override
    public boolean matchesQuery(String query, Level level) {
        if (query == null || query.isBlank()) {
            return true;
        }
        if (!this.hasTitle()) {
            return false;
        }
        String text = this.title.hasComponent() ? this.title.getComponent().getString() : this.title.getString();
        return text != null && text.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT));
    }
}
