package nezerx.aspectalchemy.compat.modonomicon;

import com.google.gson.JsonObject;
import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class BottleEnchantsPage extends SimpleTitledPage {
    public static final ResourceLocation TYPE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "bottle_enchants_page");

    public BottleEnchantsPage(BookTextHolder title, String anchor, BookCondition condition) {
        super(title, anchor, condition);
    }

    public static BottleEnchantsPage fromJson(ResourceLocation bookId, JsonObject json, HolderLookup.Provider provider) {
        return loadFromJson(bookId, json, provider, BottleEnchantsPage::new);
    }

    public static BottleEnchantsPage fromNetwork(RegistryFriendlyByteBuf buf) {
        return loadFromNetwork(buf, BottleEnchantsPage::new);
    }

    @Override
    public ResourceLocation getType() {
        return TYPE;
    }
}
