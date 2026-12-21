package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class ResonanceExamplesPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "resonance_examples_page");
    public static final MapCodec<ResonanceExamplesPage> CODEC = makeCodec(ResonanceExamplesPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, ResonanceExamplesPage> STREAM_CODEC = makeStreamCodec(ResonanceExamplesPage::new);
    public static BookPageType<ResonanceExamplesPage> PAGE_TYPE;

    public ResonanceExamplesPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
