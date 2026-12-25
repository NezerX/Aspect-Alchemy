package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.book.Book;
import com.klikli_dev.modonomicon.client.gui.BookGuiManager;
import com.klikli_dev.modonomicon.client.gui.book.BookAddress;
import com.klikli_dev.modonomicon.client.render.page.PageRendererRegistry;
import com.klikli_dev.modonomicon.data.BookDataManager;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.item.GuideBookmark;
import org.jetbrains.annotations.Nullable;

/**
 * Client-only isolated wrapper for registering Modonomicon custom page renderers and opening
 * {@code Biblos Alchemeia} at a saved lectern bookmark.
 * Must only be called on the client when {@code Platform.isModLoaded("modonomicon")} is true.
 */
public final class ModonomiconClientCompat {
    private static final ResourceLocation GUIDE_BOOK_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "alchemists_guide");

    private ModonomiconClientCompat() {}

    public static void openGuideAtBookmark(@Nullable GuideBookmark bookmark) {
        if (bookmark != null && bookmark.entryId() != null) {
            Book book = BookDataManager.get().getBook(GUIDE_BOOK_ID);
            if (book != null && book.getEntry(bookmark.entryId()) != null) {
                BookGuiManager.get().openEntry(GUIDE_BOOK_ID, bookmark.entryId(), Math.max(0, bookmark.pageIndex()));
                return;
            }
        }
        BookGuiManager.get().openBook(BookAddress.defaultFor(GUIDE_BOOK_ID));
    }

    public static void registerPageRenderers() {
        PageRendererRegistry.registerPageRenderer(
                AspectCatalogPage.TYPE,
                page -> new AspectCatalogPageRenderer((AspectCatalogPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                EffectCatalogPage.TYPE,
                page -> new EffectCatalogPageRenderer((EffectCatalogPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                CauldronBasicsPage.TYPE,
                page -> new CauldronBasicsPageRenderer((CauldronBasicsPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                ResonanceExamplesPage.TYPE,
                page -> new ResonanceExamplesPageRenderer((ResonanceExamplesPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                NeutralizerRulesPage.TYPE,
                page -> new NeutralizerRulesPageRenderer((NeutralizerRulesPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                OpposingPairsPage.TYPE,
                page -> new OpposingPairsPageRenderer((OpposingPairsPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                BathingPage.TYPE,
                page -> new BathingPageRenderer((BathingPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                DyeingPage.TYPE,
                page -> new DyeingPageRenderer((DyeingPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                TippedArrowsFlowPage.TYPE,
                page -> new TippedArrowsFlowPageRenderer((TippedArrowsFlowPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                TippedArrowsRulesPage.TYPE,
                page -> new TippedArrowsRulesPageRenderer((TippedArrowsRulesPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                ArmorInfusionFlowPage.TYPE,
                page -> new ArmorInfusionFlowPageRenderer((ArmorInfusionFlowPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                ArmorInfusionRulesPage.TYPE,
                page -> new ArmorInfusionRulesPageRenderer((ArmorInfusionRulesPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                HoneyBlockCraftPage.TYPE,
                page -> new HoneyBlockCraftPageRenderer((HoneyBlockCraftPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                FluidUsesPage.TYPE,
                page -> new FluidUsesPageRenderer((FluidUsesPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                DispenserRulesPage.TYPE,
                page -> new DispenserRulesPageRenderer((DispenserRulesPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                HoppersPistonsPage.TYPE,
                page -> new HoppersPistonsPageRenderer((HoppersPistonsPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                DiscoveryPage.TYPE,
                page -> new DiscoveryPageRenderer((DiscoveryPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                BattleOilFlowPage.TYPE,
                page -> new BattleOilFlowPageRenderer((BattleOilFlowPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                BattleOilRulesPage.TYPE,
                page -> new BattleOilRulesPageRenderer((BattleOilRulesPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                WorldHeatPage.TYPE,
                page -> new WorldHeatPageRenderer((WorldHeatPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                InsightPage.TYPE,
                page -> new InsightPageRenderer((InsightPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                TippedArrowsMeleePage.TYPE,
                page -> new TippedArrowsMeleePageRenderer((TippedArrowsMeleePage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                BottleEnchantsPage.TYPE,
                page -> new BottleEnchantsPageRenderer((BottleEnchantsPage) page)
        );
        PageRendererRegistry.registerPageRenderer(
                PlacedBottlesPage.TYPE,
                page -> new PlacedBottlesPageRenderer((PlacedBottlesPage) page)
        );
        ClientGuideState.registerSpreadBakery(new GuideSpreadBakery());
    }
}
