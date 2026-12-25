package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class InsightPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "insight_page");
    public static final MapCodec<InsightPage> CODEC = makeCodec(InsightPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, InsightPage> STREAM_CODEC = makeStreamCodec(InsightPage::new);
    public static BookPageType<InsightPage> PAGE_TYPE;

    public InsightPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
