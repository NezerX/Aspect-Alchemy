package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class PlacedBottlesPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "placed_bottles_page");
    public static final MapCodec<PlacedBottlesPage> CODEC = makeCodec(PlacedBottlesPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, PlacedBottlesPage> STREAM_CODEC = makeStreamCodec(PlacedBottlesPage::new);
    public static BookPageType<PlacedBottlesPage> PAGE_TYPE;

    public PlacedBottlesPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
