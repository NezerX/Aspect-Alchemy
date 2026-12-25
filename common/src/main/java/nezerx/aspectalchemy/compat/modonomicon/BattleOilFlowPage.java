package nezerx.aspectalchemy.compat.modonomicon;

import com.google.gson.JsonObject;
import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class BattleOilFlowPage extends SimpleTitledPage {
    public static final ResourceLocation TYPE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "battle_oil_flow_page");

    public BattleOilFlowPage(BookTextHolder title, String anchor, BookCondition condition) {
        super(title, anchor, condition);
    }

    public static BattleOilFlowPage fromJson(ResourceLocation bookId, JsonObject json, HolderLookup.Provider provider) {
        return loadFromJson(bookId, json, provider, BattleOilFlowPage::new);
    }

    public static BattleOilFlowPage fromNetwork(RegistryFriendlyByteBuf buf) {
        return loadFromNetwork(buf, BattleOilFlowPage::new);
    }

    @Override
    public ResourceLocation getType() {
        return TYPE;
    }
}
