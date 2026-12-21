package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class NeutralizerRulesPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "neutralizer_rules_page");
    public static final MapCodec<NeutralizerRulesPage> CODEC = makeCodec(NeutralizerRulesPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, NeutralizerRulesPage> STREAM_CODEC = makeStreamCodec(NeutralizerRulesPage::new);
    public static BookPageType<NeutralizerRulesPage> PAGE_TYPE;

    public NeutralizerRulesPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
