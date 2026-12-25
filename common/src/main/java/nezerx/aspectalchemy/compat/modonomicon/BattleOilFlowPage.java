package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class BattleOilFlowPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "battle_oil_flow_page");
    public static final MapCodec<BattleOilFlowPage> CODEC = makeCodec(BattleOilFlowPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, BattleOilFlowPage> STREAM_CODEC = makeStreamCodec(BattleOilFlowPage::new);
    public static BookPageType<BattleOilFlowPage> PAGE_TYPE;

    public BattleOilFlowPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
