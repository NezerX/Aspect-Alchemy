package nezerx.aspectalchemy.compat.modonomicon;

import com.google.gson.JsonObject;
import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.book.conditions.BookNoneCondition;
import com.klikli_dev.modonomicon.book.page.BookPage;
import com.klikli_dev.modonomicon.client.gui.book.markdown.BookTextRenderer;
import com.klikli_dev.modonomicon.util.BookGsonHelper;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import nezerx.aspectalchemy.AspectAlchemyMod;

import java.util.Locale;

/**
 * Custom Modonomicon page rendering the animated Tipped Arrows coating flow left page.
 */
public class TippedArrowsFlowPage extends BookPage {
    public static final ResourceLocation TYPE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "tipped_arrows_flow_page");

    protected BookTextHolder title;

    public TippedArrowsFlowPage(BookTextHolder title, String anchor, BookCondition condition) {
        super(anchor, condition);
        this.title = title != null ? title : BookTextHolder.EMPTY;
    }

    public static TippedArrowsFlowPage fromJson(ResourceLocation bookId, JsonObject json, HolderLookup.Provider provider) {
        BookTextHolder title = BookGsonHelper.getAsBookTextHolder(json, "title", BookTextHolder.EMPTY, provider);
        String anchor = GsonHelper.getAsString(json, "anchor", "");
        BookCondition condition = json.has("condition")
                ? BookCondition.fromJson(bookId, json.getAsJsonObject("condition"), provider)
                : new BookNoneCondition();
        return new TippedArrowsFlowPage(title, anchor, condition);
    }

    public static TippedArrowsFlowPage fromNetwork(RegistryFriendlyByteBuf buf) {
        BookTextHolder title = BookTextHolder.fromNetwork(buf);
        String anchor = buf.readUtf();
        BookCondition condition = BookCondition.fromNetwork(buf);
        return new TippedArrowsFlowPage(title, anchor, condition);
    }

    @Override
    public void toNetwork(RegistryFriendlyByteBuf buf) {
        this.title.toNetwork(buf);
        super.toNetwork(buf);
    }

    @Override
    public ResourceLocation getType() {
        return TYPE;
    }

    public BookTextHolder getTitle() {
        return this.title;
    }

    public boolean hasTitle() {
        return this.title != null && !this.title.isEmpty();
    }

    @Override
    public void prerenderMarkdown(BookTextRenderer textRenderer) {
        super.prerenderMarkdown(textRenderer);
        if (this.title == null) {
            this.title = BookTextHolder.EMPTY;
            return;
        }
        if (!this.title.hasComponent() && !this.title.isEmpty()) {
            String key = this.title.getKey();
            if (key != null && !key.isEmpty()) {
                this.title = new BookTextHolder(
                        Component.translatable(key).withStyle(
                                Style.EMPTY
                                        .withBold(true)
                                        .withColor(this.getParentEntry().getCategory().getBook().getDefaultTitleColor())
                        )
                );
            }
        }
    }

    @Override
    public boolean matchesQuery(String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String lower = query.toLowerCase(Locale.ROOT);
        return this.hasTitle() && this.title.getString().toLowerCase(Locale.ROOT).contains(lower);
    }
}
