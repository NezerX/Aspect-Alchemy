package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class ArmorInfusionFlowPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "armor_infusion_flow_page");
    public static final MapCodec<ArmorInfusionFlowPage> CODEC = makeCodec(ArmorInfusionFlowPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmorInfusionFlowPage> STREAM_CODEC = makeStreamCodec(ArmorInfusionFlowPage::new);
    public static BookPageType<ArmorInfusionFlowPage> PAGE_TYPE;

    public ArmorInfusionFlowPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
