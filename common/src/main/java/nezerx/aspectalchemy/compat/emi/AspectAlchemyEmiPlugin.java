package nezerx.aspectalchemy.compat.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.EmiStackInteraction;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.client.CatalogHoverState;
import nezerx.aspectalchemy.compat.viewer.RecipeViewerDataHelper;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.CreativePotionFilter;

import java.util.List;

@EmiEntrypoint
public class AspectAlchemyEmiPlugin implements EmiPlugin {
    public static final EmiRecipeCategory CAULDRON_CATEGORY = new EmiRecipeCategory(
            RecipeViewerDataHelper.CATEGORY_CAULDRON_BREWING,
            EmiStack.of(Items.CAULDRON)
    );
    public static final EmiRecipeCategory ASPECTS_CATEGORY = new EmiRecipeCategory(
            RecipeViewerDataHelper.CATEGORY_ASPECTS,
            EmiStack.of(ModItems.ALCHEMISTS_GUIDE.get())
    );
    public static final EmiRecipeCategory NEUTRALIZER_CATEGORY = new EmiRecipeCategory(
            RecipeViewerDataHelper.CATEGORY_NEUTRALIZER,
            EmiStack.of(Items.BREWING_STAND)
    );
    public static final EmiRecipeCategory HONEY_CRAFT_CATEGORY = new EmiRecipeCategory(
            RecipeViewerDataHelper.CATEGORY_HONEY_BLOCK,
            EmiStack.of(Items.HONEY_BLOCK)
    );
    public static final EmiRecipeCategory WEAPON_OIL_CATEGORY = new EmiRecipeCategory(
            RecipeViewerDataHelper.CATEGORY_WEAPON_OIL,
            EmiStack.of(Items.IRON_SWORD)
    );

    @Override
    public void register(EmiRegistry registry) {
        Comparison potionComp = Comparison.of((a, b) -> {
            String ka = RecipeViewerDataHelper.getPotionSubtypeKey(a.getItemStack());
            String kb = RecipeViewerDataHelper.getPotionSubtypeKey(b.getItemStack());
            return ka.equals(kb);
        });
        registry.setDefaultComparison(ModItems.POTION_SMALL.get(), potionComp);
        registry.setDefaultComparison(ModItems.POTION_MEDIUM.get(), potionComp);
        registry.setDefaultComparison(ModItems.POTION_LARGE.get(), potionComp);

        registry.addCategory(CAULDRON_CATEGORY);
        registry.addCategory(ASPECTS_CATEGORY);
        registry.addCategory(NEUTRALIZER_CATEGORY);
        registry.addCategory(HONEY_CRAFT_CATEGORY);
        registry.addCategory(WEAPON_OIL_CATEGORY);

        registry.addWorkstation(CAULDRON_CATEGORY, EmiStack.of(Items.CAULDRON));
        registry.addWorkstation(NEUTRALIZER_CATEGORY, EmiStack.of(Items.BREWING_STAND));
        registry.addWorkstation(HONEY_CRAFT_CATEGORY, EmiStack.of(Items.CRAFTING_TABLE));
        registry.addWorkstation(WEAPON_OIL_CATEGORY, EmiStack.of(Items.CRAFTING_TABLE));
        registry.addWorkstation(WEAPON_OIL_CATEGORY, EmiStack.of(Items.CAULDRON));

        for (MobEffect eff : RecipeViewerDataHelper.buildVisibleEffects()) {
            registry.addEmiStack(AspectEmiStack.of(eff, 1));
        }

        registry.removeEmiStacks(stack -> CreativePotionFilter.shouldHideFromCreative(stack.getItemStack()));

        for (RecipeViewerDataHelper.CauldronBrewDisplay d : RecipeViewerDataHelper.buildCauldronBrewDisplays()) {
            registry.addRecipe(new CauldronBrewEmiRecipe(d));
        }
        for (RecipeViewerDataHelper.ItemAspectDisplay d : RecipeViewerDataHelper.buildItemAspectDisplays()) {
            registry.addRecipe(new ItemAspectEmiRecipe(d));
        }
        for (RecipeViewerDataHelper.NeutralizerDisplay d : RecipeViewerDataHelper.buildNeutralizerDisplays()) {
            registry.addRecipe(new NeutralizerEmiRecipe(d));
        }
        for (RecipeViewerDataHelper.HoneyCraftDisplay d : RecipeViewerDataHelper.buildHoneyCraftDisplays()) {
            registry.addRecipe(new HoneyCraftEmiRecipe(d));
        }
        for (RecipeViewerDataHelper.WeaponOilDisplay d : RecipeViewerDataHelper.buildWeaponOilDisplays()) {
            registry.addRecipe(new WeaponOilEmiRecipe(d));
        }

        registry.addGenericStackProvider((Screen screen, int mouseX, int mouseY) -> {
            CatalogHoverState.HoveredSlot slot = CatalogHoverState.getHoveredSlot(screen);
            if (slot != null && !slot.stack().isEmpty()) {
                return new EmiStackInteraction(EmiStack.of(slot.stack()), null, false);
            }
            return EmiStackInteraction.EMPTY;
        });
    }

    private static final class CauldronBrewEmiRecipe extends BasicEmiRecipe {
        private final RecipeViewerDataHelper.CauldronBrewDisplay display;

        CauldronBrewEmiRecipe(RecipeViewerDataHelper.CauldronBrewDisplay display) {
            super(CAULDRON_CATEGORY, display.recipeId(), 126, 36);
            this.display = display;
            for (var in : display.inputs()) {
                this.inputs.add(EmiStack.of(in));
            }
            this.outputs.add(EmiStack.of(display.outputs().get(0)));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            int x = 4;
            for (var in : display.inputs()) {
                widgets.addSlot(EmiStack.of(in), x, 9);
                x += 20;
            }
            widgets.addSlot(EmiStack.of(Items.CAULDRON), 48, 9).drawBack(false)
                    .appendTooltip(Component.translatable("tooltip.aspectalchemy.viewer.cauldron_brew_hint"));
            if (display.soloRare()) {
                widgets.addTooltipText(
                        List.of(Component.translatable("tooltip.aspectalchemy.viewer.solo_rare_hint")),
                        4, 9, 18, 18
                );
            }
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 68, 10);
            widgets.addSlot(
                    EmiIngredient.of(display.outputs().stream().map(EmiStack::of).toList()),
                    98, 9
            ).recipeContext(this);
        }
    }

    private static final class ItemAspectEmiRecipe extends BasicEmiRecipe {
        private final RecipeViewerDataHelper.ItemAspectDisplay display;

        ItemAspectEmiRecipe(RecipeViewerDataHelper.ItemAspectDisplay display) {
            super(ASPECTS_CATEGORY, display.recipeId(), 132, 26);
            this.display = display;
            this.inputs.add(EmiStack.of(display.item()));
            for (var a : display.aspects()) {
                if (!a.masked() && a.effect() != null) {
                    this.outputs.add(AspectEmiStack.of(a.effect(), a.power()));
                }
            }
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(EmiStack.of(display.item()), 4, 4);
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 26, 5);
            int x = 54;
            for (var a : display.aspects()) {
                AspectEmiStack st = (!a.masked() && a.effect() != null)
                        ? AspectEmiStack.of(a.effect(), a.power())
                        : AspectEmiStack.masked(a.power());
                widgets.addSlot(st, x, 4).recipeContext(this);
                x += 18;
                if (x > 112) break;
            }
        }
    }

    private static final class NeutralizerEmiRecipe extends BasicEmiRecipe {
        private final RecipeViewerDataHelper.NeutralizerDisplay display;

        NeutralizerEmiRecipe(RecipeViewerDataHelper.NeutralizerDisplay display) {
            super(NEUTRALIZER_CATEGORY, display.recipeId(), 126, 28);
            this.display = display;
            this.inputs.add(EmiStack.of(display.recipient()));
            this.inputs.add(EmiStack.of(display.cleanser()));
            this.outputs.add(EmiStack.of(display.output()));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            widgets.addSlot(EmiStack.of(display.recipient()), 4, 5);
            widgets.addTexture(EmiTexture.PLUS, 25, 7);
            widgets.addSlot(EmiStack.of(display.cleanser()), 42, 5);
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 66, 6);
            widgets.addSlot(EmiStack.of(display.output()), 96, 5).recipeContext(this);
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
