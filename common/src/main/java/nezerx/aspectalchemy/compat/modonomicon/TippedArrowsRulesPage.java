package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class TippedArrowsRulesPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "tipped_arrows_rules_page");
    public static final MapCodec<TippedArrowsRulesPage> CODEC = makeCodec(TippedArrowsRulesPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, TippedArrowsRulesPage> STREAM_CODEC = makeStreamCodec(TippedArrowsRulesPage::new);
    public static BookPageType<TippedArrowsRulesPage> PAGE_TYPE;

    public TippedArrowsRulesPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
