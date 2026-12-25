package nezerx.aspectalchemy.compat.modonomicon;

import com.google.gson.JsonObject;
import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;

public class PlacedBottlesPage extends SimpleTitledPage {
    public static final ResourceLocation TYPE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "placed_bottles_page");

    public PlacedBottlesPage(BookTextHolder title, String anchor, BookCondition condition) {
        super(title, anchor, condition);
    }

    public static PlacedBottlesPage fromJson(ResourceLocation bookId, JsonObject json, HolderLookup.Provider provider) {
        return loadFromJson(bookId, json, provider, PlacedBottlesPage::new);
    }

    public static PlacedBottlesPage fromNetwork(RegistryFriendlyByteBuf buf) {
        return loadFromNetwork(buf, PlacedBottlesPage::new);
    }

    @Override
    public ResourceLocation getType() {
        return TYPE;
    }
}
