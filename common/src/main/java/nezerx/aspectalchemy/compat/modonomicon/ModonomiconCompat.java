package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.networking.OpenBookOnClientMessage;
import com.klikli_dev.modonomicon.platform.Services;
import com.klikli_dev.modonomicon.registry.BookConditionTypeRegistry;
import com.klikli_dev.modonomicon.registry.BookPageTypeRegistry;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import nezerx.aspectalchemy.AspectAlchemyMod;

/**
 * Server-safe isolated wrapper for Modonomicon 26.4 API calls so no Modonomicon classes are loaded
 * when Modonomicon is not installed at runtime.
 */
public final class ModonomiconCompat {
    public static final Identifier GUIDE_BOOK_ID =
            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "alchemists_guide");

    private static boolean loadersRegistered = false;

    private ModonomiconCompat() {}

    /**
     * Registers custom Modonomicon 26.4 codec-backed page types via {@link BookPageTypeRegistry}.
     * Must only be called when {@code Platform.isModLoaded("modonomicon")} is true.
     */
    public static synchronized void registerLoaders() {
        if (loadersRegistered) {
            return;
        }
        loadersRegistered = true;

        AdvancementBookCondition.CONDITION_TYPE = BookConditionTypeRegistry.register(
                AdvancementBookCondition.TYPE,
                AdvancementBookCondition.CODEC,
                AdvancementBookCondition.STREAM_CODEC
        );

        AspectCatalogPage.PAGE_TYPE = BookPageTypeRegistry.register(AspectCatalogPage.TYPE, AspectCatalogPage.CODEC, AspectCatalogPage.STREAM_CODEC);
        CauldronBasicsPage.PAGE_TYPE = BookPageTypeRegistry.register(CauldronBasicsPage.TYPE, CauldronBasicsPage.CODEC, CauldronBasicsPage.STREAM_CODEC);
        ResonanceExamplesPage.PAGE_TYPE = BookPageTypeRegistry.register(ResonanceExamplesPage.TYPE, ResonanceExamplesPage.CODEC, ResonanceExamplesPage.STREAM_CODEC);
        DiscoveryPage.PAGE_TYPE = BookPageTypeRegistry.register(DiscoveryPage.TYPE, DiscoveryPage.CODEC, DiscoveryPage.STREAM_CODEC);
        TippedArrowsFlowPage.PAGE_TYPE = BookPageTypeRegistry.register(TippedArrowsFlowPage.TYPE, TippedArrowsFlowPage.CODEC, TippedArrowsFlowPage.STREAM_CODEC);
        TippedArrowsRulesPage.PAGE_TYPE = BookPageTypeRegistry.register(TippedArrowsRulesPage.TYPE, TippedArrowsRulesPage.CODEC, TippedArrowsRulesPage.STREAM_CODEC);
        ArmorInfusionFlowPage.PAGE_TYPE = BookPageTypeRegistry.register(ArmorInfusionFlowPage.TYPE, ArmorInfusionFlowPage.CODEC, ArmorInfusionFlowPage.STREAM_CODEC);
        ArmorInfusionRulesPage.PAGE_TYPE = BookPageTypeRegistry.register(ArmorInfusionRulesPage.TYPE, ArmorInfusionRulesPage.CODEC, ArmorInfusionRulesPage.STREAM_CODEC);
        HoneyBlockCraftPage.PAGE_TYPE = BookPageTypeRegistry.register(HoneyBlockCraftPage.TYPE, HoneyBlockCraftPage.CODEC, HoneyBlockCraftPage.STREAM_CODEC);
        FluidUsesPage.PAGE_TYPE = BookPageTypeRegistry.register(FluidUsesPage.TYPE, FluidUsesPage.CODEC, FluidUsesPage.STREAM_CODEC);
        BathingPage.PAGE_TYPE = BookPageTypeRegistry.register(BathingPage.TYPE, BathingPage.CODEC, BathingPage.STREAM_CODEC);
        DyeingPage.PAGE_TYPE = BookPageTypeRegistry.register(DyeingPage.TYPE, DyeingPage.CODEC, DyeingPage.STREAM_CODEC);
        NeutralizerRulesPage.PAGE_TYPE = BookPageTypeRegistry.register(NeutralizerRulesPage.TYPE, NeutralizerRulesPage.CODEC, NeutralizerRulesPage.STREAM_CODEC);
        OpposingPairsPage.PAGE_TYPE = BookPageTypeRegistry.register(OpposingPairsPage.TYPE, OpposingPairsPage.CODEC, OpposingPairsPage.STREAM_CODEC);
        DispenserRulesPage.PAGE_TYPE = BookPageTypeRegistry.register(DispenserRulesPage.TYPE, DispenserRulesPage.CODEC, DispenserRulesPage.STREAM_CODEC);
        HoppersPistonsPage.PAGE_TYPE = BookPageTypeRegistry.register(HoppersPistonsPage.TYPE, HoppersPistonsPage.CODEC, HoppersPistonsPage.STREAM_CODEC);
        BattleOilFlowPage.PAGE_TYPE = BookPageTypeRegistry.register(BattleOilFlowPage.TYPE, BattleOilFlowPage.CODEC, BattleOilFlowPage.STREAM_CODEC);
        BattleOilRulesPage.PAGE_TYPE = BookPageTypeRegistry.register(BattleOilRulesPage.TYPE, BattleOilRulesPage.CODEC, BattleOilRulesPage.STREAM_CODEC);
        BottleEnchantsPage.PAGE_TYPE = BookPageTypeRegistry.register(BottleEnchantsPage.TYPE, BottleEnchantsPage.CODEC, BottleEnchantsPage.STREAM_CODEC);
        PlacedBottlesPage.PAGE_TYPE = BookPageTypeRegistry.register(PlacedBottlesPage.TYPE, PlacedBottlesPage.CODEC, PlacedBottlesPage.STREAM_CODEC);
        InsightPage.PAGE_TYPE = BookPageTypeRegistry.register(InsightPage.TYPE, InsightPage.CODEC, InsightPage.STREAM_CODEC);
        TippedArrowsMeleePage.PAGE_TYPE = BookPageTypeRegistry.register(TippedArrowsMeleePage.TYPE, TippedArrowsMeleePage.CODEC, TippedArrowsMeleePage.STREAM_CODEC);
        WorldHeatPage.PAGE_TYPE = BookPageTypeRegistry.register(WorldHeatPage.TYPE, WorldHeatPage.CODEC, WorldHeatPage.STREAM_CODEC);
        EffectCatalogPage.PAGE_TYPE = BookPageTypeRegistry.register(EffectCatalogPage.TYPE, EffectCatalogPage.CODEC, EffectCatalogPage.STREAM_CODEC);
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
    public static void openBook(ServerPlayer player, Identifier bookId) {
        try {
            Services.NETWORK.sendTo(player, new OpenBookOnClientMessage(bookId));
        } catch (Throwable t) {
            AspectAlchemyMod.LOGGER.error("Failed to open Modonomicon guide book {}", bookId, t);
        }
    }
}
