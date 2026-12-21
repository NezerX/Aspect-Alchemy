package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.client.render.page.PageRendererRegistry;

/**
 * Client-only isolated wrapper for registering Modonomicon custom page renderers.
 * Must only be called on the client when {@code Platform.isModLoaded("modonomicon")} is true.
 */
public final class ModonomiconClientCompat {
    private ModonomiconClientCompat() {}

    public static void registerPageRenderers() {
        PageRendererRegistry.registerPageRenderer(
                AspectCatalogPage.TYPE,
                page -> new AspectCatalogPageRenderer((AspectCatalogPage) page)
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
    }
}
