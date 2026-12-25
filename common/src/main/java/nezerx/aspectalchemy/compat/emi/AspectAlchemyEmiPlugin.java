package nezerx.aspectalchemy.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.EmiStackInteraction;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.client.CatalogHoverState;
import nezerx.aspectalchemy.compat.viewer.RecipeViewerDataHelper;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.CreativePotionFilter;

import java.util.ArrayList;
import java.util.List;

@EmiEntrypoint
public class AspectAlchemyEmiPlugin implements EmiPlugin {
    public static final EmiRecipeCategory CAULDRON_BREWING_CATEGORY = new EmiRecipeCategory(
            RecipeViewerDataHelper.CATEGORY_CAULDRON_BREWING,
            EmiStack.of(Items.CAULDRON)
    );
    public static final EmiRecipeCategory ASPECTS_CATEGORY = new EmiRecipeCategory(
            RecipeViewerDataHelper.CATEGORY_ASPECTS,
            EmiStack.of(Items.CAULDRON)
    );
    public static final EmiRecipeCategory NEUTRALIZER_CATEGORY = new EmiRecipeCategory(
            RecipeViewerDataHelper.CATEGORY_NEUTRALIZER,
            EmiStack.of(Items.BREWING_STAND)
    );
    public static final EmiRecipeCategory HONEY_CRAFT_CATEGORY = new EmiRecipeCategory(
            RecipeViewerDataHelper.CATEGORY_HONEY_CRAFT,
            EmiStack.of(Items.HONEY_BLOCK)
    );
    public static final EmiRecipeCategory WEAPON_OIL_CATEGORY = new EmiRecipeCategory(
            RecipeViewerDataHelper.CATEGORY_WEAPON_OIL,
            EmiStack.of(Items.IRON_SWORD)
    );

    @Override
    public void register(EmiRegistry registry) {
        // Distinguish multi-use potion bottles by effective potion effects/amplifiers
        Comparison potionComparison = Comparison.compareData(s -> RecipeViewerDataHelper.getPotionSubtypeKey(s.getItemStack()));
        registry.setDefaultComparison(ModItems.POTION_SMALL.get(), potionComparison);
        registry.setDefaultComparison(ModItems.POTION_MEDIUM.get(), potionComparison);
        registry.setDefaultComparison(ModItems.POTION_LARGE.get(), potionComparison);

        // Hide the disabled vanilla 3-bottle Brewing Stand category and recipes
        registry.removeRecipes(r -> VanillaEmiRecipeCategories.BREWING.equals(r.getCategory()));

        // Hide unobtainable vanilla potions and tipped arrows from the EMI sidebar
        registry.removeEmiStacks(stack -> CreativePotionFilter.shouldHideFromCreative(stack.getItemStack()));

        registry.addCategory(CAULDRON_BREWING_CATEGORY);
        registry.addCategory(NEUTRALIZER_CATEGORY);
        registry.addCategory(ASPECTS_CATEGORY);
        registry.addCategory(HONEY_CRAFT_CATEGORY);
        registry.addCategory(WEAPON_OIL_CATEGORY);

        registry.addWorkstation(CAULDRON_BREWING_CATEGORY, EmiStack.of(Items.CAULDRON));
        registry.addWorkstation(ASPECTS_CATEGORY, EmiStack.of(Items.CAULDRON));
        registry.addWorkstation(NEUTRALIZER_CATEGORY, EmiStack.of(Items.BREWING_STAND));
        registry.addWorkstation(HONEY_CRAFT_CATEGORY, EmiStack.of(Items.CRAFTING_TABLE));
        registry.addWorkstation(WEAPON_OIL_CATEGORY, EmiStack.of(Items.CRAFTING_TABLE));
        registry.addWorkstation(WEAPON_OIL_CATEGORY, EmiStack.of(Items.CAULDRON));

        // Dynamic Level I cauldron brew demo recipes (always visible)
        for (RecipeViewerDataHelper.CauldronBrewDisplay disp : RecipeViewerDataHelper.buildCauldronBrewDisplays()) {
            registry.addRecipe(new CauldronBrewEmiRecipe(disp));
        }

        // Visible aspects in sidebar
        for (Holder<MobEffect> eff : RecipeViewerDataHelper.buildVisibleEffects()) {
            registry.addEmiStack(AspectEmiStack.of(eff, 1));
        }

        // Bidirectional Item <-> Aspect displays (respecting discovery fog-of-war)
        for (RecipeViewerDataHelper.ItemAspectDisplay disp : RecipeViewerDataHelper.buildItemAspectDisplays()) {
            registry.addRecipe(new ItemAspectEmiRecipe(disp));
        }

        // Potion Neutralizer pairs (from live AlchemyEngine.getOpposingPairs())
        for (RecipeViewerDataHelper.NeutralizerDisplay disp : RecipeViewerDataHelper.buildNeutralizerDisplays()) {
            registry.addRecipe(new NeutralizerEmiRecipe(disp));
        }

        // Representative Honey Block & Weapon Oil recipes
        for (RecipeViewerDataHelper.HoneyCraftDisplay disp : RecipeViewerDataHelper.buildHoneyBlockDisplays()) {
            registry.addRecipe(new HoneyCraftEmiRecipe(disp));
        }
        for (RecipeViewerDataHelper.WeaponOilDisplay disp : RecipeViewerDataHelper.buildWeaponOilDisplays()) {
            registry.addRecipe(new WeaponOilEmiRecipe(disp));
        }

        // Forward hovered Aspect Catalog items for R/U hotkeys without Modonomicon imports
        registry.addGenericStackProvider((screen, mouseX, mouseY) -> {
            CatalogHoverState.HoveredSlot hovered = CatalogHoverState.getHoveredSlot(screen);
            if (hovered != null && !hovered.stack().isEmpty()) {
                return new EmiStackInteraction(EmiStack.of(hovered.stack()), null, false);
            }
            return EmiStackInteraction.EMPTY;
        });

        registry.addAlias(EmiStack.of(ModItems.ALCHEMISTS_GUIDE.get()), Component.translatable("tooltip.aspectalchemy.alchemists_guide_alias"));
    }

    private static final class ItemAspectEmiRecipe extends BasicEmiRecipe {
        private final RecipeViewerDataHelper.ItemAspectDisplay display;

        ItemAspectEmiRecipe(RecipeViewerDataHelper.ItemAspectDisplay display) {
            super(ASPECTS_CATEGORY, display.recipeId(), 132, 26);
            this.display = display;
            this.inputs.add(EmiStack.of(display.item()));
            List<AspectEmiStack> out = new ArrayList<>(display.aspects().size());
            for (RecipeViewerDataHelper.AspectDisplay a : display.aspects()) {
                out.add(a.masked() || a.effect() == null ? AspectEmiStack.masked(a.power()) : AspectEmiStack.of(a.effect(), a.power()));
            }
            // Do NOT expose masked aspects as clickable reverse-lookup outputs
            for (AspectEmiStack st : out) {
                if (!st.isMasked()) {
                    this.outputs.add(st);
                }
            }
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(EmiStack.of(display.item()), 4, 4);
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 28, 5);
            int x = 58;
            for (RecipeViewerDataHelper.AspectDisplay a : display.aspects()) {
                AspectEmiStack st = a.masked() || a.effect() == null
                        ? AspectEmiStack.masked(a.power())
                        : AspectEmiStack.of(a.effect(), a.power());
                widgets.addSlot(st, x, 4).recipeContext(this);
                x += 20;
                if (x > 114) break;
            }
        }
    }

    private static final class CauldronBrewEmiRecipe extends BasicEmiRecipe {
        private static final ItemStack CAULDRON_ICON = new ItemStack(Items.CAULDRON);
        private final RecipeViewerDataHelper.CauldronBrewDisplay display;

        CauldronBrewEmiRecipe(RecipeViewerDataHelper.CauldronBrewDisplay display) {
            super(CAULDRON_BREWING_CATEGORY, display.recipeId(), 136, 28);
            this.display = display;
            for (ItemStack in : display.inputs()) {
                this.inputs.add(EmiStack.of(in));
            }
            for (ItemStack out : display.outputs()) {
                this.outputs.add(EmiStack.of(out));
            }
        }

        @Override
        public boolean supportsRecipeTree() {
            return false;
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            if (display.soloRare()) {
                widgets.addSlot(EmiStack.of(display.inputs().get(0)), 20, 5);
                widgets.addText(Component.literal("\u00D72"), 41, 10, 0xFFD49B1A, true);
                widgets.addTooltipText(
                        List.of(Component.translatable("tooltip.aspectalchemy.viewer.solo_rare_hint")),
                        40, 8, 16, 12
                );
            } else {
                widgets.addSlot(EmiStack.of(display.inputs().get(0)), 5, 5);
                widgets.addText(Component.literal("+"), 26, 10, 0xFF404040, false);
                widgets.addSlot(EmiStack.of(display.inputs().get(1)), 35, 5);
            }
            widgets.addDrawable(61, 6, 16, 16, (g, mx, my, d) -> g.renderFakeItem(CAULDRON_ICON, 0, 0));
            widgets.addTooltipText(
                    List.of(Component.translatable("tooltip.aspectalchemy.viewer.cauldron_brew_hint")),
                    60, 5, 18, 18
            );
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 82, 6);
            EmiIngredient outputCycle = EmiIngredient.of(this.outputs);
            widgets.addSlot(outputCycle, 111, 5).recipeContext(this);
        }
    }

    private static final class NeutralizerEmiRecipe extends BasicEmiRecipe {
        private final RecipeViewerDataHelper.NeutralizerDisplay display;
        private final EmiIngredient recipientCycle;
        private final EmiIngredient neutralizerCycle;
        private final EmiIngredient resultCycle;

        NeutralizerEmiRecipe(RecipeViewerDataHelper.NeutralizerDisplay display) {
            super(NEUTRALIZER_CATEGORY, display.recipeId(), 164, 60);
            this.display = display;
            this.recipientCycle = EmiIngredient.of(display.recipientOptions().stream().map(EmiStack::of).toList());
            this.neutralizerCycle = EmiIngredient.of(display.neutralizerOptions().stream().map(EmiStack::of).toList());
            List<EmiStack> outStacks = display.resultOptions().stream().map(EmiStack::of).toList();
            this.resultCycle = EmiIngredient.of(outStacks);
            this.inputs.add(this.recipientCycle);
            this.inputs.add(this.neutralizerCycle);
            this.catalysts.add(EmiStack.of(display.fuel()));
            this.outputs.addAll(outStacks);
        }

        @Override
        public boolean supportsRecipeTree() {
            return false;
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addDrawable(0, 0, 164, 60, (g, mx, my, d) -> {
                RecipeViewerDataHelper.renderNeutralizerBackground(g, 0, 0);
                RecipeViewerDataHelper.renderNeutralizerProgress(g, 0, 0);
            });
            widgets.addSlot(EmiStack.of(display.fuel()), 4, 4).drawBack(false).catalyst(true);
            widgets.addSlot(this.recipientCycle, 43, 38).drawBack(false);
            widgets.addSlot(this.neutralizerCycle, 89, 38).drawBack(false);
            int labelWidth = Minecraft.getInstance().font.width(display.label());
            widgets.addText(display.label(), 75 - labelWidth / 2, 33, 0xFF404040, false);
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 111, 39);
            widgets.addSlot(this.resultCycle, 139, 38).recipeContext(this);
        }
    }

    private static final class HoneyCraftEmiRecipe extends BasicEmiRecipe {
        private final RecipeViewerDataHelper.HoneyCraftDisplay display;

        HoneyCraftEmiRecipe(RecipeViewerDataHelper.HoneyCraftDisplay display) {
            super(HONEY_CRAFT_CATEGORY, display.recipeId(), 132, 32);
            this.display = display;
            for (var in : display.inputs()) {
                this.inputs.add(EmiStack.of(in));
            }
            this.outputs.add(EmiStack.of(display.output()));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            int x = 4;
            for (var in : display.inputs()) {
                widgets.addSlot(EmiStack.of(in), x, 7);
                x += 18;
                if (x > 72) break;
            }
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 80, 8);
            widgets.addSlot(EmiStack.of(display.output()), 108, 7).recipeContext(this);
        }
    }

    private static final class WeaponOilEmiRecipe extends BasicEmiRecipe {
        private final RecipeViewerDataHelper.WeaponOilDisplay display;

        WeaponOilEmiRecipe(RecipeViewerDataHelper.WeaponOilDisplay display) {
            super(WEAPON_OIL_CATEGORY, display.recipeId(), 126, 28);
            this.display = display;
            this.inputs.add(EmiStack.of(display.weapon()));
            this.inputs.add(EmiStack.of(display.bottle()));
            this.outputs.add(EmiStack.of(display.output()));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(EmiStack.of(display.weapon()), 4, 5);
            widgets.addTexture(EmiTexture.PLUS, 25, 7);
            widgets.addSlot(EmiStack.of(display.bottle()), 42, 5);
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 66, 6);
            widgets.addSlot(EmiStack.of(display.output()), 96, 5).recipeContext(this);
        }
    }
}
