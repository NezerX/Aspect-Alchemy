package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class TippedArrowsMeleePage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "tipped_arrows_melee_page");
    public static final MapCodec<TippedArrowsMeleePage> CODEC = makeCodec(TippedArrowsMeleePage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, TippedArrowsMeleePage> STREAM_CODEC = makeStreamCodec(TippedArrowsMeleePage::new);
    public static BookPageType<TippedArrowsMeleePage> PAGE_TYPE;

    public TippedArrowsMeleePage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
