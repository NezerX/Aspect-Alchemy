package nezerx.aspectalchemy.compat.modonomicon;

import com.google.gson.JsonObject;
import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class BattleOilRulesPage extends SimpleTitledPage {
    public static final ResourceLocation TYPE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "battle_oil_rules_page");

    public BattleOilRulesPage(BookTextHolder title, String anchor, BookCondition condition) {
        super(title, anchor, condition);
    }

    public static BattleOilRulesPage fromJson(ResourceLocation bookId, JsonObject json, HolderLookup.Provider provider) {
        return loadFromJson(bookId, json, provider, BattleOilRulesPage::new);
    }

    public static BattleOilRulesPage fromNetwork(RegistryFriendlyByteBuf buf) {
        return loadFromNetwork(buf, BattleOilRulesPage::new);
    }

    @Override
    public ResourceLocation getType() {
        return TYPE;
    }
}
