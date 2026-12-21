package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class HoppersPistonsPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "hoppers_pistons_page");
    public static final MapCodec<HoppersPistonsPage> CODEC = makeCodec(HoppersPistonsPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, HoppersPistonsPage> STREAM_CODEC = makeStreamCodec(HoppersPistonsPage::new);
    public static BookPageType<HoppersPistonsPage> PAGE_TYPE;

    public HoppersPistonsPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
