package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class CauldronBasicsPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "cauldron_basics_page");
    public static final MapCodec<CauldronBasicsPage> CODEC = makeCodec(CauldronBasicsPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, CauldronBasicsPage> STREAM_CODEC = makeStreamCodec(CauldronBasicsPage::new);
    public static BookPageType<CauldronBasicsPage> PAGE_TYPE;

    public CauldronBasicsPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
