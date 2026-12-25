package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.data.BookPageJsonLoader;
import com.klikli_dev.modonomicon.data.LoaderRegistry;
import com.klikli_dev.modonomicon.networking.OpenBookOnClientMessage;
import com.klikli_dev.modonomicon.platform.Services;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import nezerx.aspectalchemy.AspectAlchemyMod;

/**
 * Server-safe isolated wrapper for Modonomicon API calls so no Modonomicon classes are loaded
 * when Modonomicon is not installed at runtime.
 */
public final class ModonomiconCompat {
    public static final ResourceLocation GUIDE_BOOK_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "alchemists_guide");

    private ModonomiconCompat() {}

    /**
     * Registers custom Modonomicon page loaders.
     * Must only be called when {@code Platform.isModLoaded("modonomicon")} is true.
     */
    public static void registerLoaders() {
        LoaderRegistry.registerPageLoader(
                AspectCatalogPage.TYPE,
                (BookPageJsonLoader<AspectCatalogPage>) AspectCatalogPage::fromJson,
                AspectCatalogPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                EffectCatalogPage.TYPE,
                (BookPageJsonLoader<EffectCatalogPage>) EffectCatalogPage::fromJson,
                EffectCatalogPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                CauldronBasicsPage.TYPE,
                (BookPageJsonLoader<CauldronBasicsPage>) CauldronBasicsPage::fromJson,
                CauldronBasicsPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                ResonanceExamplesPage.TYPE,
                (BookPageJsonLoader<ResonanceExamplesPage>) ResonanceExamplesPage::fromJson,
                ResonanceExamplesPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                NeutralizerRulesPage.TYPE,
                (BookPageJsonLoader<NeutralizerRulesPage>) NeutralizerRulesPage::fromJson,
                NeutralizerRulesPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                OpposingPairsPage.TYPE,
                (BookPageJsonLoader<OpposingPairsPage>) OpposingPairsPage::fromJson,
                OpposingPairsPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                BathingPage.TYPE,
                (BookPageJsonLoader<BathingPage>) BathingPage::fromJson,
                BathingPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                DyeingPage.TYPE,
                (BookPageJsonLoader<DyeingPage>) DyeingPage::fromJson,
                DyeingPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                TippedArrowsFlowPage.TYPE,
                (BookPageJsonLoader<TippedArrowsFlowPage>) TippedArrowsFlowPage::fromJson,
                TippedArrowsFlowPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                TippedArrowsRulesPage.TYPE,
                (BookPageJsonLoader<TippedArrowsRulesPage>) TippedArrowsRulesPage::fromJson,
                TippedArrowsRulesPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                ArmorInfusionFlowPage.TYPE,
                (BookPageJsonLoader<ArmorInfusionFlowPage>) ArmorInfusionFlowPage::fromJson,
                ArmorInfusionFlowPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                ArmorInfusionRulesPage.TYPE,
                (BookPageJsonLoader<ArmorInfusionRulesPage>) ArmorInfusionRulesPage::fromJson,
                ArmorInfusionRulesPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                HoneyBlockCraftPage.TYPE,
                (BookPageJsonLoader<HoneyBlockCraftPage>) HoneyBlockCraftPage::fromJson,
                HoneyBlockCraftPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                FluidUsesPage.TYPE,
                (BookPageJsonLoader<FluidUsesPage>) FluidUsesPage::fromJson,
                FluidUsesPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                DispenserRulesPage.TYPE,
                (BookPageJsonLoader<DispenserRulesPage>) DispenserRulesPage::fromJson,
                DispenserRulesPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                HoppersPistonsPage.TYPE,
                (BookPageJsonLoader<HoppersPistonsPage>) HoppersPistonsPage::fromJson,
                HoppersPistonsPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                DiscoveryPage.TYPE,
                (BookPageJsonLoader<DiscoveryPage>) DiscoveryPage::fromJson,
                DiscoveryPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                BattleOilFlowPage.TYPE,
                (BookPageJsonLoader<BattleOilFlowPage>) BattleOilFlowPage::fromJson,
                BattleOilFlowPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                BattleOilRulesPage.TYPE,
                (BookPageJsonLoader<BattleOilRulesPage>) BattleOilRulesPage::fromJson,
                BattleOilRulesPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                WorldHeatPage.TYPE,
                (BookPageJsonLoader<WorldHeatPage>) WorldHeatPage::fromJson,
                WorldHeatPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                InsightPage.TYPE,
                (BookPageJsonLoader<InsightPage>) InsightPage::fromJson,
                InsightPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                TippedArrowsMeleePage.TYPE,
                (BookPageJsonLoader<TippedArrowsMeleePage>) TippedArrowsMeleePage::fromJson,
                TippedArrowsMeleePage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                BottleEnchantsPage.TYPE,
                (BookPageJsonLoader<BottleEnchantsPage>) BottleEnchantsPage::fromJson,
                BottleEnchantsPage::fromNetwork
        );
        LoaderRegistry.registerPageLoader(
                PlacedBottlesPage.TYPE,
                (BookPageJsonLoader<PlacedBottlesPage>) PlacedBottlesPage::fromJson,
                PlacedBottlesPage::fromNetwork
        );
    }

    /**
     * Instructs the client of {@code player} to open the Alchemist's Guide in Modonomicon.
     * Must only be called when {@code Platform.isModLoaded("modonomicon")} is true.
     */
    public static void openGuide(ServerPlayer player) {
        openBook(player, GUIDE_BOOK_ID);
    }

    /**
     * Instructs the client of {@code player} to open the given Modonomicon book ID.
     * Must only be called when {@code Platform.isModLoaded("modonomicon")} is true.
     */
    public static void openBook(ServerPlayer player, ResourceLocation bookId) {
        try {
            Services.NETWORK.sendTo(player, new OpenBookOnClientMessage(bookId));
        } catch (Throwable t) {
            AspectAlchemyMod.LOGGER.error("Failed to open Modonomicon guide book {}", bookId, t);
        }
    }
}
