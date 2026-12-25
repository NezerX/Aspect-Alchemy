package nezerx.aspectalchemy.compat.modonomicon;

import com.google.gson.JsonObject;
import com.klikli_dev.modonomicon.book.BookTextHolder;
import com.klikli_dev.modonomicon.book.conditions.BookCondition;
import com.klikli_dev.modonomicon.book.conditions.BookNoneCondition;
import com.klikli_dev.modonomicon.book.page.BookPage;
import com.klikli_dev.modonomicon.client.gui.book.markdown.BookTextRenderer;
import com.klikli_dev.modonomicon.util.BookGsonHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.data.AspectAlchemyData;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Custom Modonomicon book page for reverse-lookup browsing: discovered {@link MobEffect} icons
 * on the left 5x5 grid and matching discovered ingredient {@link Item} stacks on the right 5x5 grid.
 */
public class EffectCatalogPage extends BookPage {
    public static final ResourceLocation TYPE =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "effect_catalog");

    protected BookTextHolder title;
    protected final String side;

    public EffectCatalogPage(BookTextHolder title, String side, String anchor, BookCondition condition) {
        super(anchor, condition);
        this.title = title != null ? title : BookTextHolder.EMPTY;
        this.side = "right".equalsIgnoreCase(side) ? "right" : "left";
    }

    public static EffectCatalogPage fromJson(ResourceLocation bookId, JsonObject json, HolderLookup.Provider provider) {
        BookTextHolder title = BookGsonHelper.getAsBookTextHolder(json, "title", BookTextHolder.EMPTY, provider);
        String side = GsonHelper.getAsString(json, "side", "left");
        String anchor = GsonHelper.getAsString(json, "anchor", "");
        BookCondition condition = json.has("condition")
                ? BookCondition.fromJson(bookId, json.getAsJsonObject("condition"), provider)
                : new BookNoneCondition();
        return new EffectCatalogPage(title, side, anchor, condition);
    }

    public static EffectCatalogPage fromNetwork(RegistryFriendlyByteBuf buf) {
        BookTextHolder title = BookTextHolder.fromNetwork(buf);
        String side = buf.readUtf();
        String anchor = buf.readUtf();
        BookCondition condition = BookCondition.fromNetwork(buf);
        return new EffectCatalogPage(title, side, anchor, condition);
    }

    @Override
    public void toNetwork(RegistryFriendlyByteBuf buf) {
        this.title.toNetwork(buf);
        buf.writeUtf(this.side);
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

    public boolean isRightHalf() {
        return "right".equals(this.side);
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
        if (this.hasTitle() && this.title.getString().toLowerCase(Locale.ROOT).contains(lower)) {
            return true;
        }
        for (Map.Entry<Item, List<Holder<MobEffect>>> entry : AspectAlchemyData.getAspectMap().entrySet()) {
            if (entry.getKey().getDescription().getString().toLowerCase(Locale.ROOT).contains(lower)) {
                return true;
            }
            for (Holder<MobEffect> eff : entry.getValue()) {
                if (eff.value().getDisplayName().getString().toLowerCase(Locale.ROOT).contains(lower)) {
                    return true;
                }
            }
        }
        return false;
    }
}
