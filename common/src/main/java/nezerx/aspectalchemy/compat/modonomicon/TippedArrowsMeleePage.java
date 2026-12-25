package nezerx.aspectalchemy.compat.modonomicon;

import com.google.gson.JsonObject;
import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class TippedArrowsMeleePage extends SimpleTitledPage {
    public static final ResourceLocation TYPE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "tipped_arrows_melee_page");

    public TippedArrowsMeleePage(BookTextHolder title, String anchor, BookCondition condition) {
        super(title, anchor, condition);
    }

    public static TippedArrowsMeleePage fromJson(ResourceLocation bookId, JsonObject json, HolderLookup.Provider provider) {
        return loadFromJson(bookId, json, provider, TippedArrowsMeleePage::new);
    }

    public static TippedArrowsMeleePage fromNetwork(RegistryFriendlyByteBuf buf) {
        return loadFromNetwork(buf, TippedArrowsMeleePage::new);
    }

    @Override
    public ResourceLocation getType() {
        return TYPE;
    }
}
