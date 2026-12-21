package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class HoneyBlockCraftPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "honey_block_craft_page");
    public static final MapCodec<HoneyBlockCraftPage> CODEC = makeCodec(HoneyBlockCraftPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, HoneyBlockCraftPage> STREAM_CODEC = makeStreamCodec(HoneyBlockCraftPage::new);
    public static BookPageType<HoneyBlockCraftPage> PAGE_TYPE;

    public HoneyBlockCraftPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
