package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class OpposingPairsPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "opposing_pairs_page");
    public static final MapCodec<OpposingPairsPage> CODEC = makeCodec(OpposingPairsPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, OpposingPairsPage> STREAM_CODEC = makeStreamCodec(OpposingPairsPage::new);
    public static BookPageType<OpposingPairsPage> PAGE_TYPE;

    public OpposingPairsPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
