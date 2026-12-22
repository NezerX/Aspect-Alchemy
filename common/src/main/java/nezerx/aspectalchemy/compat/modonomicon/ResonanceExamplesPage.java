package nezerx.aspectalchemy.compat.modonomicon;

import com.google.gson.JsonObject;
import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.book.conditions.BookNoneCondition;
import com.klikli_dev.modonomicon.book.page.BookPage;
import com.klikli_dev.modonomicon.client.gui.book.markdown.BookTextRenderer;
import com.klikli_dev.modonomicon.util.BookGsonHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import nezerx.aspectalchemy.AspectAlchemyMod;

import java.util.Locale;

/**
 * Custom Modonomicon page rendering Tier I–III brewing examples from {@code GuideExampleRecipes}.
 */
public class ResonanceExamplesPage extends BookPage {
    public static final ResourceLocation TYPE =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "resonance_examples_page");

    protected BookTextHolder title;

    public ResonanceExamplesPage(BookTextHolder title, String anchor, BookCondition condition) {
        super(anchor, condition);
        this.title = title != null ? title : BookTextHolder.EMPTY;
    }

    public static ResonanceExamplesPage fromJson(JsonObject json) {
        BookTextHolder title = BookGsonHelper.getAsBookTextHolder(json, "title", BookTextHolder.EMPTY);
        String anchor = GsonHelper.getAsString(json, "anchor", "");
        BookCondition condition = json.has("condition")
                ? BookCondition.fromJson(json.getAsJsonObject("condition"))
                : new BookNoneCondition();
        return new ResonanceExamplesPage(title, anchor, condition);
    }

    public static ResonanceExamplesPage fromNetwork(FriendlyByteBuf buf) {
        BookTextHolder title = BookTextHolder.fromNetwork(buf);
        String anchor = buf.readUtf();
        BookCondition condition = BookCondition.fromNetwork(buf);
        return new ResonanceExamplesPage(title, anchor, condition);
    }

    @Override
    public void toNetwork(FriendlyByteBuf buf) {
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
