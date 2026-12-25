package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.BookGuiManager;
import com.klikli_dev.modonomicon.client.gui.book.BookAddress;
import com.klikli_dev.modonomicon.client.render.page.PageRendererRegistry;
import net.minecraft.resources.Identifier;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientGuideState;

/**
 * Client-only isolated wrapper for registering Modonomicon 26.4 custom page renderers,
 * the offscreen spread bakery, and lectern open helpers.
 * Must only be called on the client when {@code Platform.isModLoaded("modonomicon")} is true.
 */
public final class ModonomiconClientCompat {
    private static final Identifier GUIDE_BOOK_ID =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "alchemists_guide");

    private ModonomiconClientCompat() {}

    public static void registerPageRenderers() {
        PageRendererRegistry.registerPageRenderer(AspectCatalogPage.TYPE, page -> new AspectCatalogPageRenderer((AspectCatalogPage) page));
        PageRendererRegistry.registerPageRenderer(CauldronBasicsPage.TYPE, page -> new CauldronBasicsPageRenderer((CauldronBasicsPage) page));
        PageRendererRegistry.registerPageRenderer(ResonanceExamplesPage.TYPE, page -> new ResonanceExamplesPageRenderer((ResonanceExamplesPage) page));
        PageRendererRegistry.registerPageRenderer(DiscoveryPage.TYPE, page -> new DiscoveryPageRenderer((DiscoveryPage) page));
        PageRendererRegistry.registerPageRenderer(TippedArrowsFlowPage.TYPE, page -> new TippedArrowsFlowPageRenderer((TippedArrowsFlowPage) page));
        PageRendererRegistry.registerPageRenderer(TippedArrowsRulesPage.TYPE, page -> new TippedArrowsRulesPageRenderer((TippedArrowsRulesPage) page));
        PageRendererRegistry.registerPageRenderer(ArmorInfusionFlowPage.TYPE, page -> new ArmorInfusionFlowPageRenderer((ArmorInfusionFlowPage) page));
        PageRendererRegistry.registerPageRenderer(ArmorInfusionRulesPage.TYPE, page -> new ArmorInfusionRulesPageRenderer((ArmorInfusionRulesPage) page));
        PageRendererRegistry.registerPageRenderer(HoneyBlockCraftPage.TYPE, page -> new HoneyBlockCraftPageRenderer((HoneyBlockCraftPage) page));
        PageRendererRegistry.registerPageRenderer(FluidUsesPage.TYPE, page -> new FluidUsesPageRenderer((FluidUsesPage) page));
        PageRendererRegistry.registerPageRenderer(BathingPage.TYPE, page -> new BathingPageRenderer((BathingPage) page));
        PageRendererRegistry.registerPageRenderer(DyeingPage.TYPE, page -> new DyeingPageRenderer((DyeingPage) page));
        PageRendererRegistry.registerPageRenderer(NeutralizerRulesPage.TYPE, page -> new NeutralizerRulesPageRenderer((NeutralizerRulesPage) page));
        PageRendererRegistry.registerPageRenderer(OpposingPairsPage.TYPE, page -> new OpposingPairsPageRenderer((OpposingPairsPage) page));
        PageRendererRegistry.registerPageRenderer(DispenserRulesPage.TYPE, page -> new DispenserRulesPageRenderer((DispenserRulesPage) page));
        PageRendererRegistry.registerPageRenderer(HoppersPistonsPage.TYPE, page -> new HoppersPistonsPageRenderer((HoppersPistonsPage) page));
        PageRendererRegistry.registerPageRenderer(BattleOilFlowPage.TYPE, page -> new BattleOilFlowPageRenderer((BattleOilFlowPage) page));
        PageRendererRegistry.registerPageRenderer(BattleOilRulesPage.TYPE, page -> new BattleOilRulesPageRenderer((BattleOilRulesPage) page));
        PageRendererRegistry.registerPageRenderer(BottleEnchantsPage.TYPE, page -> new BottleEnchantsPageRenderer((BottleEnchantsPage) page));
        PageRendererRegistry.registerPageRenderer(PlacedBottlesPage.TYPE, page -> new PlacedBottlesPageRenderer((PlacedBottlesPage) page));
        PageRendererRegistry.registerPageRenderer(InsightPage.TYPE, page -> new InsightPageRenderer((InsightPage) page));
        PageRendererRegistry.registerPageRenderer(TippedArrowsMeleePage.TYPE, page -> new TippedArrowsMeleePageRenderer((TippedArrowsMeleePage) page));
        PageRendererRegistry.registerPageRenderer(WorldHeatPage.TYPE, page -> new WorldHeatPageRenderer((WorldHeatPage) page));
        PageRendererRegistry.registerPageRenderer(EffectCatalogPage.TYPE, page -> new EffectCatalogPageRenderer((EffectCatalogPage) page));

        ClientGuideState.registerSpreadBakery(new GuideSpreadBakery());
    }

    public static void openGuideEntry(Identifier entryId, int pageIndex) {
        try {
            BookGuiManager.get().openEntry(GUIDE_BOOK_ID, entryId, Math.max(0, pageIndex));
        } catch (Throwable t) {
            AspectAlchemyMod.LOGGER.warn("Failed to open guide entry {} page {}: {}", entryId, pageIndex, t.getMessage());
            openGuideRoot();
        }
    }

    public static void openGuideRoot() {
        try {
            BookGuiManager.get().openBook(BookAddress.defaultFor(GUIDE_BOOK_ID));
        } catch (Throwable t) {
            AspectAlchemyMod.LOGGER.warn("Failed to open guide book root: {}", t.getMessage());
        }
    }
}
