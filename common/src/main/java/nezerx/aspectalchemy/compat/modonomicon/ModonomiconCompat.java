package nezerx.aspectalchemy.compat.modonomicon;

import com.klikli_dev.modonomicon.data.LoaderRegistry;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import net.minecraft.resources.ResourceLocation;
import nezerx.aspectalchemy.AspectAlchemyMod;

/**
 * Server-safe isolated wrapper for Modonomicon 1.79.3 (Minecraft 1.20.1) constants,
 * page loaders, and client entry hooks so no Modonomicon classes are loaded when
 * Modonomicon is absent at runtime.
 */
public final class ModonomiconCompat {
    public static final ResourceLocation GUIDE_BOOK_ID =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "alchemists_guide");
    public static final ResourceLocation BATTLE_OIL_FLOW_PAGE =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "battle_oil_flow_page");
    public static final ResourceLocation BATTLE_OIL_RULES_PAGE =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "battle_oil_rules_page");
    public static final ResourceLocation WORLD_HEAT_PAGE =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "world_heat_page");
    public static final ResourceLocation INSIGHT_PAGE =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "insight_page");
    public static final ResourceLocation TIPPED_ARROWS_MELEE_PAGE =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "tipped_arrows_melee_page");
    public static final ResourceLocation BOTTLE_ENCHANTS_PAGE =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "bottle_enchants_page");
    public static final ResourceLocation PLACED_BOTTLES_PAGE =
            new ResourceLocation(AspectAlchemyMod.MOD_ID, "placed_bottles_page");

    private ModonomiconCompat() {}

    /**
     * Registers all custom Modonomicon page loaders.
     * Must only be called when {@code Platform.isModLoaded("modonomicon")} is true.
     */
    public static void registerLoaders() {
        LoaderRegistry.registerPageLoader(AspectCatalogPage.TYPE, AspectCatalogPage::fromJson, AspectCatalogPage::fromNetwork);
        LoaderRegistry.registerPageLoader(EffectCatalogPage.TYPE, EffectCatalogPage::fromJson, EffectCatalogPage::fromNetwork);
        LoaderRegistry.registerPageLoader(CauldronBasicsPage.TYPE, CauldronBasicsPage::fromJson, CauldronBasicsPage::fromNetwork);
        LoaderRegistry.registerPageLoader(ResonanceExamplesPage.TYPE, ResonanceExamplesPage::fromJson, ResonanceExamplesPage::fromNetwork);
        LoaderRegistry.registerPageLoader(DiscoveryPage.TYPE, DiscoveryPage::fromJson, DiscoveryPage::fromNetwork);
        LoaderRegistry.registerPageLoader(TippedArrowsFlowPage.TYPE, TippedArrowsFlowPage::fromJson, TippedArrowsFlowPage::fromNetwork);
        LoaderRegistry.registerPageLoader(TippedArrowsRulesPage.TYPE, TippedArrowsRulesPage::fromJson, TippedArrowsRulesPage::fromNetwork);
        LoaderRegistry.registerPageLoader(ArmorInfusionFlowPage.TYPE, ArmorInfusionFlowPage::fromJson, ArmorInfusionFlowPage::fromNetwork);
        LoaderRegistry.registerPageLoader(ArmorInfusionRulesPage.TYPE, ArmorInfusionRulesPage::fromJson, ArmorInfusionRulesPage::fromNetwork);
        LoaderRegistry.registerPageLoader(HoneyBlockCraftPage.TYPE, HoneyBlockCraftPage::fromJson, HoneyBlockCraftPage::fromNetwork);
        LoaderRegistry.registerPageLoader(FluidUsesPage.TYPE, FluidUsesPage::fromJson, FluidUsesPage::fromNetwork);
        LoaderRegistry.registerPageLoader(BathingPage.TYPE, BathingPage::fromJson, BathingPage::fromNetwork);
        LoaderRegistry.registerPageLoader(DyeingPage.TYPE, DyeingPage::fromJson, DyeingPage::fromNetwork);
        LoaderRegistry.registerPageLoader(NeutralizerRulesPage.TYPE, NeutralizerRulesPage::fromJson, NeutralizerRulesPage::fromNetwork);
        LoaderRegistry.registerPageLoader(OpposingPairsPage.TYPE, OpposingPairsPage::fromJson, OpposingPairsPage::fromNetwork);
        LoaderRegistry.registerPageLoader(DispenserRulesPage.TYPE, DispenserRulesPage::fromJson, DispenserRulesPage::fromNetwork);
        LoaderRegistry.registerPageLoader(HoppersPistonsPage.TYPE, HoppersPistonsPage::fromJson, HoppersPistonsPage::fromNetwork);
        registerSimpleTitled(BATTLE_OIL_FLOW_PAGE);
        registerSimpleTitled(BATTLE_OIL_RULES_PAGE);
        registerSimpleTitled(WORLD_HEAT_PAGE);
        registerSimpleTitled(INSIGHT_PAGE);
        registerSimpleTitled(TIPPED_ARROWS_MELEE_PAGE);
        registerSimpleTitled(BOTTLE_ENCHANTS_PAGE);
        registerSimpleTitled(PLACED_BOTTLES_PAGE);
    }

    private static void registerSimpleTitled(ResourceLocation type) {
        LoaderRegistry.registerPageLoader(
                type,
                json -> SimpleTitledPage.fromJson(type, json),
                buf -> SimpleTitledPage.fromNetwork(type, buf)
        );
    }

    /**
     * Opens the Alchemist's Guide on the client. Safe to call from common item code on
     * {@code level.isClientSide} when {@code Platform.isModLoaded("modonomicon")} is true.
     */
    public static void openGuideClient() {
        EnvExecutor.runInEnv(Env.CLIENT, () -> ModonomiconClientCompat::openGuide);
    }

    public static void openGuideAtBookmarkClient(nezerx.aspectalchemy.item.GuideBookmark bookmark) {
        EnvExecutor.runInEnv(Env.CLIENT, () -> () -> ModonomiconClientCompat.openGuideAtBookmark(bookmark));
    }
}
