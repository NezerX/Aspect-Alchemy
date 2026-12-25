package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.data.BookPageType;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class WorldHeatPage extends TitledCustomBookPage {
    public static final Identifier TYPE = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "world_heat_page");
    public static final MapCodec<WorldHeatPage> CODEC = makeCodec(WorldHeatPage::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, WorldHeatPage> STREAM_CODEC = makeStreamCodec(WorldHeatPage::new);
    public static BookPageType<WorldHeatPage> PAGE_TYPE;

    public WorldHeatPage(BookTextHolder title, String id, BookCondition condition) { super(title, id, condition); }
    @Override public BookPageType<?> type() { return PAGE_TYPE; }
}
