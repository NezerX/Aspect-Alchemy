package nezerx.aspectalchemy.compat.rei;

import dev.architectury.event.CompoundEventResult;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.entry.EntryRegistry;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.comparison.ItemComparatorRegistry;
import me.shedaniel.rei.api.common.entry.type.EntryTypeRegistry;
import me.shedaniel.rei.api.common.util.EntryStacks;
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

public class AspectAlchemyReiClientPlugin implements REIClientPlugin {
    public static final CategoryIdentifier<CauldronDisplay> CAULDRON_ID =
            CategoryIdentifier.of(RecipeViewerDataHelper.CATEGORY_CAULDRON_BREWING);
    public static final CategoryIdentifier<AspectDisplay> ASPECT_ID =
            CategoryIdentifier.of(RecipeViewerDataHelper.CATEGORY_ASPECTS);
    public static final CategoryIdentifier<NeutralizerDisplay> NEUTRALIZER_ID =
            CategoryIdentifier.of(RecipeViewerDataHelper.CATEGORY_NEUTRALIZER);
    public static final CategoryIdentifier<HoneyDisplay> HONEY_ID =
            CategoryIdentifier.of(RecipeViewerDataHelper.CATEGORY_HONEY_BLOCK);
    public static final CategoryIdentifier<OilDisplay> OIL_ID =
            CategoryIdentifier.of(RecipeViewerDataHelper.CATEGORY_WEAPON_OIL);

    @Override
    public void registerEntryTypes(EntryTypeRegistry registry) {
        registry.register(ReiAspect.TYPE, ReiAspect.DEFINITION);
    }

    @Override
    public void registerItemComparators(ItemComparatorRegistry registry) {
        registry.register(
                (ctx, stack) -> RecipeViewerDataHelper.getPotionSubtypeKey(stack).hashCode(),
                ModItems.POTION_SMALL.get(),
                ModItems.POTION_MEDIUM.get(),
                ModItems.POTION_LARGE.get()
        );
    }

    @Override
    public void registerEntries(EntryRegistry registry) {
        registry.removeEntryIf(entry -> {
            Object value = entry.getValue();
            return value instanceof ItemStack stack && CreativePotionFilter.shouldHideFromCreative(stack);
        });
        for (MobEffect eff : RecipeViewerDataHelper.buildVisibleEffects()) {
            registry.addEntry(EntryStack.of(ReiAspect.TYPE, ReiAspect.of(eff, 1)));
        }
    }

    @Override
    public void registerCategories(CategoryRegistry registry) {
        registry.add(new CauldronCategory(), new AspectCategory(), new NeutralizerCategory(), new HoneyCategory(), new OilCategory());
        registry.addWorkstations(CAULDRON_ID, EntryStacks.of(Items.CAULDRON));
        registry.addWorkstations(NEUTRALIZER_ID, EntryStacks.of(Items.BREWING_STAND));
        registry.addWorkstations(HONEY_ID, EntryStacks.of(Items.CRAFTING_TABLE));
        registry.addWorkstations(OIL_ID, EntryStacks.of(Items.CRAFTING_TABLE), EntryStacks.of(Items.CAULDRON));
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        for (var d : RecipeViewerDataHelper.buildCauldronBrewDisplays()) {
            registry.add(new CauldronDisplay(d));
        }
        for (var d : RecipeViewerDataHelper.buildItemAspectDisplays()) {
            registry.add(new AspectDisplay(d));
        }
        for (var d : RecipeViewerDataHelper.buildNeutralizerDisplays()) {
            registry.add(new NeutralizerDisplay(d));
        }
        for (var d : RecipeViewerDataHelper.buildHoneyCraftDisplays()) {
            registry.add(new HoneyDisplay(d));
        }
        for (var d : RecipeViewerDataHelper.buildWeaponOilDisplays()) {
            registry.add(new OilDisplay(d));
        }
    }

    @Override
    public void registerScreens(ScreenRegistry registry) {
        registry.registerFocusedStack((screen, mouse) -> {
            CatalogHoverState.HoveredSlot slot = CatalogHoverState.getHoveredSlot(screen);
            if (slot != null && !slot.stack().isEmpty()) {
                return CompoundEventResult.interruptTrue(EntryStacks.of(slot.stack()));
            }
            return CompoundEventResult.pass();
        });
    }

    private static final class CauldronDisplay implements Display {
        final RecipeViewerDataHelper.CauldronBrewDisplay data;
        CauldronDisplay(RecipeViewerDataHelper.CauldronBrewDisplay data) { this.data = data; }
        @Override public List<EntryIngredient> getInputEntries() { return data.inputs().stream().map(EntryIngredientsHelper::ofItem).toList(); }
        @Override public List<EntryIngredient> getOutputEntries() { return List.of(EntryIngredient.of(data.outputs().stream().map(EntryStacks::of).toList())); }
        @Override public CategoryIdentifier<?> getCategoryIdentifier() { return CAULDRON_ID; }
    }

    private static final class AspectDisplay implements Display {
        final RecipeViewerDataHelper.ItemAspectDisplay data;
        AspectDisplay(RecipeViewerDataHelper.ItemAspectDisplay data) { this.data = data; }
        @Override public List<EntryIngredient> getInputEntries() { return List.of(EntryIngredientsHelper.ofItem(data.item())); }
        @Override public List<EntryIngredient> getOutputEntries() {
            List<EntryIngredient> list = new ArrayList<>();
            for (var a : data.aspects()) {
                ReiAspect ra = (!a.masked() && a.effect() != null) ? ReiAspect.of(a.effect(), a.power()) : ReiAspect.masked(a.power());
                list.add(EntryIngredient.of(EntryStack.of(ReiAspect.TYPE, ra)));
            }
            return list;
        }
        @Override public CategoryIdentifier<?> getCategoryIdentifier() { return ASPECT_ID; }
    }

    private static final class NeutralizerDisplay implements Display {
        final RecipeViewerDataHelper.NeutralizerDisplay data;
        NeutralizerDisplay(RecipeViewerDataHelper.NeutralizerDisplay data) { this.data = data; }
        @Override public List<EntryIngredient> getInputEntries() { return List.of(EntryIngredientsHelper.ofItem(data.recipient()), EntryIngredientsHelper.ofItem(data.cleanser())); }
        @Override public List<EntryIngredient> getOutputEntries() { return List.of(EntryIngredientsHelper.ofItem(data.output())); }
        @Override public CategoryIdentifier<?> getCategoryIdentifier() { return NEUTRALIZER_ID; }
    }

    private static final class HoneyDisplay implements Display {
        final RecipeViewerDataHelper.HoneyCraftDisplay data;
        HoneyDisplay(RecipeViewerDataHelper.HoneyCraftDisplay data) { this.data = data; }
        @Override public List<EntryIngredient> getInputEntries() { return data.inputs().stream().map(EntryIngredientsHelper::ofItem).toList(); }
        @Override public List<EntryIngredient> getOutputEntries() { return List.of(EntryIngredientsHelper.ofItem(data.output())); }
        @Override public CategoryIdentifier<?> getCategoryIdentifier() { return HONEY_ID; }
    }

    private static final class OilDisplay implements Display {
        final RecipeViewerDataHelper.WeaponOilDisplay data;
        OilDisplay(RecipeViewerDataHelper.WeaponOilDisplay data) { this.data = data; }
        @Override public List<EntryIngredient> getInputEntries() { return List.of(EntryIngredientsHelper.ofItem(data.weapon()), EntryIngredientsHelper.ofItem(data.bottle())); }
        @Override public List<EntryIngredient> getOutputEntries() { return List.of(EntryIngredientsHelper.ofItem(data.output())); }
        @Override public CategoryIdentifier<?> getCategoryIdentifier() { return OIL_ID; }
    }

    private static final class EntryIngredientsHelper {
        static EntryIngredient ofItem(net.minecraft.world.item.ItemStack stack) {
            return EntryIngredient.of(EntryStacks.of(stack));
        }
    }

    private static final class CauldronCategory implements DisplayCategory<CauldronDisplay> {
        @Override public CategoryIdentifier<? extends CauldronDisplay> getCategoryIdentifier() { return CAULDRON_ID; }
        @Override public Component getTitle() { return Component.translatable("emi.category.aspectalchemy.cauldron_brewing"); }
        @Override public Renderer getIcon() { return EntryStacks.of(Items.CAULDRON); }
        @Override public int getDisplayHeight() { return 42; }
        @Override
        public List<Widget> setupDisplay(CauldronDisplay display, Rectangle bounds) {
            List<Widget> w = new ArrayList<>();
            w.add(Widgets.createRecipeBase(bounds));
            int x = bounds.x + 8;
            int y = bounds.y + 13;
            for (var in : display.getInputEntries()) {
                w.add(Widgets.createSlot(new Point(x, y)).entries(in).markInput());
                x += 20;
            }
            w.add(Widgets.createArrow(new Point(bounds.x + 56, y)));
            w.add(Widgets.createSlot(new Point(bounds.x + 86, y)).entries(display.getOutputEntries().get(0)).markOutput());
            return w;
        }
    }

    private static final class AspectCategory implements DisplayCategory<AspectDisplay> {
        @Override public CategoryIdentifier<? extends AspectDisplay> getCategoryIdentifier() { return ASPECT_ID; }
        @Override public Component getTitle() { return Component.translatable("book.aspectalchemy.alchemists_guide.guide.list.name"); }
        @Override public Renderer getIcon() { return EntryStacks.of(ModItems.ALCHEMISTS_GUIDE.get()); }
        @Override public int getDisplayHeight() { return 34; }
        @Override
        public List<Widget> setupDisplay(AspectDisplay display, Rectangle bounds) {
            List<Widget> w = new ArrayList<>();
            w.add(Widgets.createRecipeBase(bounds));
            int y = bounds.y + 9;
            w.add(Widgets.createSlot(new Point(bounds.x + 8, y)).entries(display.getInputEntries().get(0)).markInput());
            w.add(Widgets.createArrow(new Point(bounds.x + 30, y)));
            int x = bounds.x + 60;
            for (var out : display.getOutputEntries()) {
                w.add(Widgets.createSlot(new Point(x, y)).entries(out).markOutput());
                x += 18;
                if (x > bounds.getMaxX() - 22) break;
            }
            return w;
        }
    }

    private static final class NeutralizerCategory implements DisplayCategory<NeutralizerDisplay> {
        @Override public CategoryIdentifier<? extends NeutralizerDisplay> getCategoryIdentifier() { return NEUTRALIZER_ID; }
        @Override public Component getTitle() { return Component.translatable("emi.category.aspectalchemy.neutralizer"); }
        @Override public Renderer getIcon() { return EntryStacks.of(Items.BREWING_STAND); }
        @Override public int getDisplayHeight() { return 36; }
        @Override
        public List<Widget> setupDisplay(NeutralizerDisplay display, Rectangle bounds) {
            List<Widget> w = new ArrayList<>();
            w.add(Widgets.createRecipeBase(bounds));
            int y = bounds.y + 10;
            w.add(Widgets.createSlot(new Point(bounds.x + 8, y)).entries(display.getInputEntries().get(0)).markInput());
            w.add(Widgets.createSlot(new Point(bounds.x + 34, y)).entries(display.getInputEntries().get(1)).markInput());
            w.add(Widgets.createArrow(new Point(bounds.x + 60, y)));
            w.add(Widgets.createSlot(new Point(bounds.x + 90, y)).entries(display.getOutputEntries().get(0)).markOutput());
            return w;
        }
    }

    private static final class HoneyCategory implements DisplayCategory<HoneyDisplay> {
        @Override public CategoryIdentifier<? extends HoneyDisplay> getCategoryIdentifier() { return HONEY_ID; }
        @Override public Component getTitle() { return Component.translatable("book.aspectalchemy.alchemists_guide.guide.fluid_flasks.name"); }
        @Override public Renderer getIcon() { return EntryStacks.of(Items.HONEY_BLOCK); }
        @Override public int getDisplayHeight() { return 38; }
        @Override
        public List<Widget> setupDisplay(HoneyDisplay display, Rectangle bounds) {
            List<Widget> w = new ArrayList<>();
            w.add(Widgets.createRecipeBase(bounds));
            int y = bounds.y + 11;
            int x = bounds.x + 8;
            for (var in : display.getInputEntries()) {
                w.add(Widgets.createSlot(new Point(x, y)).entries(in).markInput());
                x += 18;
                if (x > bounds.x + 70) break;
            }
            w.add(Widgets.createArrow(new Point(bounds.x + 78, y)));
            w.add(Widgets.createSlot(new Point(bounds.x + 108, y)).entries(display.getOutputEntries().get(0)).markOutput());
            return w;
        }
    }

    private static final class OilCategory implements DisplayCategory<OilDisplay> {
        @Override public CategoryIdentifier<? extends OilDisplay> getCategoryIdentifier() { return OIL_ID; }
        @Override public Component getTitle() { return Component.translatable("book.aspectalchemy.alchemists_guide.guide.battle_oil.name"); }
        @Override public Renderer getIcon() { return EntryStacks.of(Items.IRON_SWORD); }
        @Override public int getDisplayHeight() { return 36; }
        @Override
        public List<Widget> setupDisplay(OilDisplay display, Rectangle bounds) {
            List<Widget> w = new ArrayList<>();
            w.add(Widgets.createRecipeBase(bounds));
            int y = bounds.y + 10;
            w.add(Widgets.createSlot(new Point(bounds.x + 8, y)).entries(display.getInputEntries().get(0)).markInput());
            w.add(Widgets.createSlot(new Point(bounds.x + 34, y)).entries(display.getInputEntries().get(1)).markInput());
            w.add(Widgets.createArrow(new Point(bounds.x + 60, y)));
            w.add(Widgets.createSlot(new Point(bounds.x + 90, y)).entries(display.getOutputEntries().get(0)).markOutput());
            return w;
        }
    }
}
