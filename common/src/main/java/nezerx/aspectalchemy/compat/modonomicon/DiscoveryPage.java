package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class DiscoveryPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "discovery_page");
    public static final MapCodec<DiscoveryPage> CODEC = makeCodec(DiscoveryPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, DiscoveryPage> STREAM_CODEC = makeStreamCodec(DiscoveryPage::new);
    public static BookPageType<DiscoveryPage> PAGE_TYPE;

    public DiscoveryPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
