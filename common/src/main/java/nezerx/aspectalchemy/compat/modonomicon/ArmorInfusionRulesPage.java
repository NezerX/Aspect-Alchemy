package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class ArmorInfusionRulesPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "armor_infusion_rules_page");
    public static final MapCodec<ArmorInfusionRulesPage> CODEC = makeCodec(ArmorInfusionRulesPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, ArmorInfusionRulesPage> STREAM_CODEC = makeStreamCodec(ArmorInfusionRulesPage::new);
    public static BookPageType<ArmorInfusionRulesPage> PAGE_TYPE;

    public ArmorInfusionRulesPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
