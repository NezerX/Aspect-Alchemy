package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class DispenserRulesPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "dispenser_rules_page");
    public static final MapCodec<DispenserRulesPage> CODEC = makeCodec(DispenserRulesPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, DispenserRulesPage> STREAM_CODEC = makeStreamCodec(DispenserRulesPage::new);
    public static BookPageType<DispenserRulesPage> PAGE_TYPE;

    public DispenserRulesPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
