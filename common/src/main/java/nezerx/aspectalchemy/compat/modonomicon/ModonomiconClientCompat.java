package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.gui.BookGuiManager;
import com.klikli_dev.modonomicon.client.render.page.PageRendererRegistry;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.ClientGuideState;
import nezerx.aspectalchemy.item.GuideBookmark;
import org.jetbrains.annotations.Nullable;

/**
 * Client-only isolated wrapper for Modonomicon 1.79.3 GUI and page renderer registration.
 * Must only be invoked on the client when {@code Platform.isModLoaded("modonomicon")} is true.
 */
public final class ModonomiconClientCompat {
    private ModonomiconClientCompat() {}

    public static void registerPageRenderers() {
        PageRendererRegistry.registerPageRenderer(AspectCatalogPage.TYPE, p -> new AspectCatalogPageRenderer((AspectCatalogPage) p));
        PageRendererRegistry.registerPageRenderer(EffectCatalogPage.TYPE, p -> new EffectCatalogPageRenderer((EffectCatalogPage) p));
        PageRendererRegistry.registerPageRenderer(CauldronBasicsPage.TYPE, p -> new CauldronBasicsPageRenderer((CauldronBasicsPage) p));
        PageRendererRegistry.registerPageRenderer(ResonanceExamplesPage.TYPE, p -> new ResonanceExamplesPageRenderer((ResonanceExamplesPage) p));
        PageRendererRegistry.registerPageRenderer(DiscoveryPage.TYPE, p -> new DiscoveryPageRenderer((DiscoveryPage) p));
        PageRendererRegistry.registerPageRenderer(TippedArrowsFlowPage.TYPE, p -> new TippedArrowsFlowPageRenderer((TippedArrowsFlowPage) p));
        PageRendererRegistry.registerPageRenderer(TippedArrowsRulesPage.TYPE, p -> new TippedArrowsRulesPageRenderer((TippedArrowsRulesPage) p));
        PageRendererRegistry.registerPageRenderer(ArmorInfusionFlowPage.TYPE, p -> new ArmorInfusionFlowPageRenderer((ArmorInfusionFlowPage) p));
        PageRendererRegistry.registerPageRenderer(ArmorInfusionRulesPage.TYPE, p -> new ArmorInfusionRulesPageRenderer((ArmorInfusionRulesPage) p));
        PageRendererRegistry.registerPageRenderer(HoneyBlockCraftPage.TYPE, p -> new HoneyBlockCraftPageRenderer((HoneyBlockCraftPage) p));
        PageRendererRegistry.registerPageRenderer(FluidUsesPage.TYPE, p -> new FluidUsesPageRenderer((FluidUsesPage) p));
        PageRendererRegistry.registerPageRenderer(BathingPage.TYPE, p -> new BathingPageRenderer((BathingPage) p));
        PageRendererRegistry.registerPageRenderer(DyeingPage.TYPE, p -> new DyeingPageRenderer((DyeingPage) p));
        PageRendererRegistry.registerPageRenderer(NeutralizerRulesPage.TYPE, p -> new NeutralizerRulesPageRenderer((NeutralizerRulesPage) p));
        PageRendererRegistry.registerPageRenderer(OpposingPairsPage.TYPE, p -> new OpposingPairsPageRenderer((OpposingPairsPage) p));
        PageRendererRegistry.registerPageRenderer(DispenserRulesPage.TYPE, p -> new DispenserRulesPageRenderer((DispenserRulesPage) p));
        PageRendererRegistry.registerPageRenderer(HoppersPistonsPage.TYPE, p -> new HoppersPistonsPageRenderer((HoppersPistonsPage) p));
        PageRendererRegistry.registerPageRenderer(ModonomiconCompat.BATTLE_OIL_FLOW_PAGE, p -> new BattleOilFlowPageRenderer((SimpleTitledPage) p));
        PageRendererRegistry.registerPageRenderer(ModonomiconCompat.BATTLE_OIL_RULES_PAGE, p -> new BattleOilRulesPageRenderer((SimpleTitledPage) p));
        PageRendererRegistry.registerPageRenderer(ModonomiconCompat.WORLD_HEAT_PAGE, p -> new WorldHeatPageRenderer((SimpleTitledPage) p));
        PageRendererRegistry.registerPageRenderer(ModonomiconCompat.INSIGHT_PAGE, p -> new InsightPageRenderer((SimpleTitledPage) p));
        PageRendererRegistry.registerPageRenderer(ModonomiconCompat.TIPPED_ARROWS_MELEE_PAGE, p -> new TippedArrowsMeleePageRenderer((SimpleTitledPage) p));
        PageRendererRegistry.registerPageRenderer(ModonomiconCompat.BOTTLE_ENCHANTS_PAGE, p -> new BottleEnchantsPageRenderer((SimpleTitledPage) p));
        PageRendererRegistry.registerPageRenderer(ModonomiconCompat.PLACED_BOTTLES_PAGE, p -> new PlacedBottlesPageRenderer((SimpleTitledPage) p));
        ClientGuideState.registerSpreadBakery(new GuideSpreadBakery());
    }

    public static void openGuide() {
        openGuideAtBookmark(null);
    }

    public static void openGuideAtBookmark(@Nullable GuideBookmark bookmark) {
        try {
            if (bookmark != null && bookmark.entryId() != null) {
                BookGuiManager.get().openEntry(ModonomiconCompat.GUIDE_BOOK_ID, bookmark.entryId(), Math.max(0, bookmark.pageIndex()));
            } else {
                BookGuiManager.get().openBook(ModonomiconCompat.GUIDE_BOOK_ID);
            }
        } catch (Throwable t) {
            AspectAlchemyMod.LOGGER.error("Failed to open Modonomicon guide book {}", ModonomiconCompat.GUIDE_BOOK_ID, t);
        }
    }
}
