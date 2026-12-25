package nezerx.aspectalchemy.compat.rei;

import dev.architectury.event.CompoundEventResult;
import dev.architectury.event.EventResult;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.entry.filtering.base.BasicFilteringRule;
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
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.comparison.EntryComparator;
import me.shedaniel.rei.api.common.entry.comparison.ItemComparatorRegistry;
import me.shedaniel.rei.api.common.entry.type.EntryTypeRegistry;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.api.common.util.EntryStacks;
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
import java.util.Optional;
import java.util.stream.Collectors;

public class AspectAlchemyReiClientPlugin implements REIClientPlugin {
    private static final CategoryIdentifier<?> VANILLA_BREWING_ID =
            CategoryIdentifier.of("minecraft", "plugins/brewing");

    public static final CategoryIdentifier<CauldronBrewDisplayEntry> CAULDRON_BREW_ID =
            CategoryIdentifier.of(RecipeViewerDataHelper.CATEGORY_CAULDRON_BREWING);
    public static final CategoryIdentifier<AspectDisplayEntry> ASPECTS_ID =
            CategoryIdentifier.of(RecipeViewerDataHelper.CATEGORY_ASPECTS);
    public static final CategoryIdentifier<NeutralizerDisplayEntry> NEUTRALIZER_ID =
            CategoryIdentifier.of(RecipeViewerDataHelper.CATEGORY_NEUTRALIZER);
    public static final CategoryIdentifier<HoneyCraftDisplayEntry> HONEY_ID =
            CategoryIdentifier.of(RecipeViewerDataHelper.CATEGORY_HONEY_CRAFT);
    public static final CategoryIdentifier<WeaponOilDisplayEntry> OIL_ID =
            CategoryIdentifier.of(RecipeViewerDataHelper.CATEGORY_WEAPON_OIL);

    @Override
    public void registerEntryTypes(EntryTypeRegistry registry) {
        registry.register(ReiAspect.TYPE_ID, ReiAspect.DEFINITION);
    }

    @Override
    public void registerItemComparators(ItemComparatorRegistry registry) {
        EntryComparator<ItemStack> potionComparator = (context, stack) -> {
            String key = RecipeViewerDataHelper.getPotionSubtypeKey(stack);
            if (key.isEmpty()) {
                return 0L;
            }
            long hash = 0xcbf29ce484222325L;
            for (int i = 0; i < key.length(); i++) {
                hash ^= key.charAt(i);
                hash *= 0x100000001b3L;
            }
            return hash;
        };
        registry.register(potionComparator,
                ModItems.POTION_SMALL.get(),
                ModItems.POTION_MEDIUM.get(),
                ModItems.POTION_LARGE.get());
    }

    @Override
    public void registerEntries(EntryRegistry registry) {
        for (Holder<MobEffect> eff : RecipeViewerDataHelper.buildVisibleEffects()) {
            registry.addEntry(EntryStack.of(ReiAspect.DEFINITION, ReiAspect.of(eff, 1)));
        }
    }

    @Override
    public void registerBasicEntryFiltering(BasicFilteringRule<?> rule) {
        // Hide unobtainable vanilla potions and tipped arrows from the REI sidebar
        rule.hide(() -> EntryRegistry.getInstance().getEntryStacks()
                .filter(entry -> entry.getType() == VanillaEntryTypes.ITEM
                        && entry.getValue() instanceof ItemStack stack
                        && CreativePotionFilter.shouldHideFromCreative(stack))
                .collect(Collectors.toList()));
    }

    @Override
    public void registerCategories(CategoryRegistry registry) {
        // Hide the disabled vanilla 3-bottle Brewing Stand category
        registry.registerVisibilityPredicate(category ->
                category.getCategoryIdentifier().equals(VANILLA_BREWING_ID)
                        ? EventResult.interruptFalse()
                        : EventResult.pass()
        );

        registry.add(new CauldronBrewCategory());
        registry.add(new NeutralizerCategory());
        registry.add(new AspectCategory());
        registry.add(new HoneyCraftCategory());
        registry.add(new WeaponOilCategory());

        registry.addWorkstations(CAULDRON_BREW_ID, EntryStacks.of(Items.CAULDRON));
        registry.addWorkstations(ASPECTS_ID, EntryStacks.of(Items.CAULDRON));
        registry.addWorkstations(NEUTRALIZER_ID, EntryStacks.of(Items.BREWING_STAND));
        registry.addWorkstations(HONEY_ID, EntryStacks.of(Items.CRAFTING_TABLE));
        registry.addWorkstations(OIL_ID, EntryStacks.of(Items.CRAFTING_TABLE), EntryStacks.of(Items.CAULDRON));
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        // Hide vanilla Brewing Stand displays as well so Brewing Stand / potion lookups never open them
        registry.registerVisibilityPredicate((category, display) ->
                display.getCategoryIdentifier().equals(VANILLA_BREWING_ID)
                        || (category != null && category.getCategoryIdentifier().equals(VANILLA_BREWING_ID))
                        ? EventResult.interruptFalse()
                        : EventResult.pass()
        );

        for (RecipeViewerDataHelper.CauldronBrewDisplay d : RecipeViewerDataHelper.buildCauldronBrewDisplays()) {
            registry.add(new CauldronBrewDisplayEntry(d));
        }
        for (RecipeViewerDataHelper.ItemAspectDisplay d : RecipeViewerDataHelper.buildItemAspectDisplays()) {
            registry.add(new AspectDisplayEntry(d));
        }
        for (RecipeViewerDataHelper.NeutralizerDisplay d : RecipeViewerDataHelper.buildNeutralizerDisplays()) {
            registry.add(new NeutralizerDisplayEntry(d));
        }
        for (RecipeViewerDataHelper.HoneyCraftDisplay d : RecipeViewerDataHelper.buildHoneyBlockDisplays()) {
            registry.add(new HoneyCraftDisplayEntry(d));
        }
        for (RecipeViewerDataHelper.WeaponOilDisplay d : RecipeViewerDataHelper.buildWeaponOilDisplays()) {
            registry.add(new WeaponOilDisplayEntry(d));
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

    // ---- Displays ----

    public static final class CauldronBrewDisplayEntry extends BasicDisplay {
        final RecipeViewerDataHelper.CauldronBrewDisplay data;

        CauldronBrewDisplayEntry(RecipeViewerDataHelper.CauldronBrewDisplay data) {
            super(
                    data.inputs().stream().map(EntryIngredients::of).toList(),
                    List.of(EntryIngredients.ofItemStacks(data.outputs())),
                    Optional.of(data.recipeId())
            );
            this.data = data;
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return CAULDRON_BREW_ID;
        }
    }

    public static final class AspectDisplayEntry extends BasicDisplay {
        final RecipeViewerDataHelper.ItemAspectDisplay data;

        AspectDisplayEntry(RecipeViewerDataHelper.ItemAspectDisplay data) {
            super(
                    List.of(EntryIngredients.of(data.item())),
                    buildOutputs(data),
                    Optional.of(data.recipeId())
            );
            this.data = data;
        }

        private static List<EntryIngredient> buildOutputs(RecipeViewerDataHelper.ItemAspectDisplay data) {
            List<EntryIngredient> out = new ArrayList<>();
            for (RecipeViewerDataHelper.AspectDisplay a : data.aspects()) {
                // Masked aspects are excluded from output indexing so undiscovered effects cannot leak
                if (!a.masked() && a.effect() != null) {
                    out.add(EntryIngredient.of(EntryStack.of(ReiAspect.DEFINITION, ReiAspect.of(a.effect(), a.power()))));
                }
            }
            return out;
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return ASPECTS_ID;
        }
    }

    public static final class NeutralizerDisplayEntry extends BasicDisplay {
        final RecipeViewerDataHelper.NeutralizerDisplay data;

        NeutralizerDisplayEntry(RecipeViewerDataHelper.NeutralizerDisplay data) {
            super(
                    List.of(
                            EntryIngredients.ofItemStacks(data.recipientOptions()),
                            EntryIngredients.ofItemStacks(data.neutralizerOptions()),
                            EntryIngredients.of(data.fuel())
                    ),
                    List.of(EntryIngredients.ofItemStacks(data.resultOptions())),
                    Optional.of(data.recipeId())
            );
            this.data = data;
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return NEUTRALIZER_ID;
        }
    }

    public static final class HoneyCraftDisplayEntry extends BasicDisplay {
        final RecipeViewerDataHelper.HoneyCraftDisplay data;

        HoneyCraftDisplayEntry(RecipeViewerDataHelper.HoneyCraftDisplay data) {
            super(
                    data.inputs().stream().map(EntryIngredients::of).toList(),
                    List.of(EntryIngredients.of(data.output())),
                    Optional.of(data.recipeId())
            );
            this.data = data;
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return HONEY_ID;
        }
    }

    public static final class WeaponOilDisplayEntry extends BasicDisplay {
        final RecipeViewerDataHelper.WeaponOilDisplay data;

        WeaponOilDisplayEntry(RecipeViewerDataHelper.WeaponOilDisplay data) {
            super(
                    List.of(EntryIngredients.of(data.weapon()), EntryIngredients.of(data.bottle())),
                    List.of(EntryIngredients.of(data.output())),
                    Optional.of(data.recipeId())
            );
            this.data = data;
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return OIL_ID;
        }
    }

    // ---- Categories ----

    private static final class CauldronBrewCategory implements DisplayCategory<CauldronBrewDisplayEntry> {
        private static final ItemStack CAULDRON_ICON = new ItemStack(Items.CAULDRON);

        @Override
        public CategoryIdentifier<? extends CauldronBrewDisplayEntry> getCategoryIdentifier() {
            return CAULDRON_BREW_ID;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("category.aspectalchemy.cauldron_brewing");
        }

        @Override
        public Renderer getIcon() {
            return EntryStacks.of(Items.CAULDRON);
        }

        @Override
        public int getDisplayHeight() {
            return 36;
        }

        @Override
        public List<Widget> setupDisplay(CauldronBrewDisplayEntry display, Rectangle bounds) {
            Point origin = new Point(bounds.getCenterX() - 68, bounds.getCenterY() - 14);
            List<Widget> widgets = new ArrayList<>();
            widgets.add(Widgets.createRecipeBase(bounds));
            if (display.data.soloRare()) {
                widgets.add(Widgets.createSlot(new Point(origin.x + 21, origin.y + 6))
                        .entry(EntryStacks.of(display.data.inputs().get(0))).markInput());
                widgets.add(Widgets.createLabel(new Point(origin.x + 48, origin.y + 10), Component.literal("\u00D72"))
                        .color(0xFFD49B1A));
                widgets.add(Widgets.createTooltip(
                        new Rectangle(origin.x + 40, origin.y + 8, 16, 12),
                        Component.translatable("tooltip.aspectalchemy.viewer.solo_rare_hint")
                ));
            } else {
                widgets.add(Widgets.createSlot(new Point(origin.x + 6, origin.y + 6))
                        .entry(EntryStacks.of(display.data.inputs().get(0))).markInput());
                widgets.add(Widgets.createLabel(new Point(origin.x + 29, origin.y + 10), Component.literal("+"))
                        .noShadow().color(0xFF404040));
                widgets.add(Widgets.createSlot(new Point(origin.x + 36, origin.y + 6))
                        .entry(EntryStacks.of(display.data.inputs().get(1))).markInput());
            }
            widgets.add(Widgets.createDrawableWidget((graphics, mouseX, mouseY, delta) ->
                    graphics.renderFakeItem(CAULDRON_ICON, origin.x + 61, origin.y + 6)
            ));
            widgets.add(Widgets.createTooltip(
                    new Rectangle(origin.x + 60, origin.y + 5, 18, 18),
                    Component.translatable("tooltip.aspectalchemy.viewer.cauldron_brew_hint")
            ));
            widgets.add(Widgets.createArrow(new Point(origin.x + 82, origin.y + 6)));
            widgets.add(Widgets.createResultSlotBackground(new Point(origin.x + 112, origin.y + 6)));
            widgets.add(Widgets.createSlot(new Point(origin.x + 112, origin.y + 6))
                    .entries(EntryIngredients.ofItemStacks(display.data.outputs()))
                    .disableBackground()
                    .markOutput());
            return widgets;
        }
    }

    private static final class AspectCategory implements DisplayCategory<AspectDisplayEntry> {
        @Override
        public CategoryIdentifier<? extends AspectDisplayEntry> getCategoryIdentifier() {
            return ASPECTS_ID;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("item.aspectalchemy.tooltip.aspects");
        }

        @Override
        public Renderer getIcon() {
            return EntryStacks.of(Items.CAULDRON);
        }

        @Override
        public int getDisplayHeight() {
            return 34;
        }

        @Override
        public List<Widget> setupDisplay(AspectDisplayEntry display, Rectangle bounds) {
            Point origin = new Point(bounds.getCenterX() - 62, bounds.getCenterY() - 9);
            List<Widget> widgets = new ArrayList<>();
            widgets.add(Widgets.createRecipeBase(bounds));
            widgets.add(Widgets.createSlot(origin).entry(EntryStacks.of(display.data.item())).markInput());
            widgets.add(Widgets.createArrow(new Point(origin.x + 24, origin.y)));
            int x = origin.x + 54;
            for (RecipeViewerDataHelper.AspectDisplay a : display.data.aspects()) {
                ReiAspect aspect = a.masked() || a.effect() == null
                        ? ReiAspect.masked(a.power())
                        : ReiAspect.of(a.effect(), a.power());
                var slot = Widgets.createSlot(new Point(x, origin.y))
                        .entry(EntryStack.of(ReiAspect.DEFINITION, aspect));
                if (!a.masked()) {
                    slot.markOutput();
                } else {
                    slot.disableHighlight();
                }
                widgets.add(slot);
                x += 20;
                if (x > origin.x + 108) break;
            }
            return widgets;
        }
    }

    private static final class NeutralizerCategory implements DisplayCategory<NeutralizerDisplayEntry> {
        @Override
        public CategoryIdentifier<? extends NeutralizerDisplayEntry> getCategoryIdentifier() {
            return NEUTRALIZER_ID;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("container.aspectalchemy.neutralizer");
        }

        @Override
        public Renderer getIcon() {
            return EntryStacks.of(Items.BREWING_STAND);
        }

        @Override
        public int getDisplayWidth(NeutralizerDisplayEntry display) {
            return 172;
        }

        @Override
        public int getDisplayHeight() {
            return 68;
        }

        @Override
        public List<Widget> setupDisplay(NeutralizerDisplayEntry display, Rectangle bounds) {
            Point origin = new Point(bounds.getCenterX() - 82, bounds.getCenterY() - 30);
            List<Widget> widgets = new ArrayList<>();
            widgets.add(Widgets.createRecipeBase(bounds));
            widgets.add(Widgets.createDrawableWidget((graphics, mouseX, mouseY, delta) -> {
                RecipeViewerDataHelper.renderNeutralizerBackground(graphics, origin.x, origin.y);
                RecipeViewerDataHelper.renderNeutralizerProgress(graphics, origin.x, origin.y);
            }));
            widgets.add(Widgets.createSlot(new Point(origin.x + RecipeViewerDataHelper.NEUTRALIZER_FUEL_ITEM_X, origin.y + RecipeViewerDataHelper.NEUTRALIZER_FUEL_ITEM_Y))
                    .entry(EntryStacks.of(display.data.fuel())).disableBackground().markInput());
            widgets.add(Widgets.createSlot(new Point(origin.x + RecipeViewerDataHelper.NEUTRALIZER_RECIP_ITEM_X, origin.y + RecipeViewerDataHelper.NEUTRALIZER_RECIP_ITEM_Y))
                    .entries(EntryIngredients.ofItemStacks(display.data.recipientOptions())).disableBackground().markInput());
            widgets.add(Widgets.createSlot(new Point(origin.x + RecipeViewerDataHelper.NEUTRALIZER_NEUT_ITEM_X, origin.y + RecipeViewerDataHelper.NEUTRALIZER_NEUT_ITEM_Y))
                    .entries(EntryIngredients.ofItemStacks(display.data.neutralizerOptions())).disableBackground().markInput());
            widgets.add(Widgets.createLabel(new Point(origin.x + 75, origin.y + 33), display.data.label())
                    .centered().noShadow().color(0xFF404040));
            widgets.add(Widgets.createArrow(new Point(origin.x + 111, origin.y + 39)));
            widgets.add(Widgets.createResultSlotBackground(new Point(origin.x + 140, origin.y + 39)));
            widgets.add(Widgets.createSlot(new Point(origin.x + 140, origin.y + 39))
                    .entries(EntryIngredients.ofItemStacks(display.data.resultOptions())).disableBackground().markOutput());
            return widgets;
        }
    }

    private static final class HoneyCraftCategory implements DisplayCategory<HoneyCraftDisplayEntry> {
        @Override
        public CategoryIdentifier<? extends HoneyCraftDisplayEntry> getCategoryIdentifier() {
            return HONEY_ID;
        }

        @Override
        public Component getTitle() {
            return Items.HONEY_BLOCK.getDescription();
        }

        @Override
        public Renderer getIcon() {
            return EntryStacks.of(Items.HONEY_BLOCK);
        }

        @Override
        public int getDisplayHeight() {
            return 38;
        }

        @Override
        public List<Widget> setupDisplay(HoneyCraftDisplayEntry display, Rectangle bounds) {
            Point origin = new Point(bounds.getCenterX() - 62, bounds.getCenterY() - 9);
            List<Widget> widgets = new ArrayList<>();
            widgets.add(Widgets.createRecipeBase(bounds));
            int x = origin.x;
            for (var in : display.data.inputs()) {
                widgets.add(Widgets.createSlot(new Point(x, origin.y)).entry(EntryStacks.of(in)).markInput());
                x += 18;
                if (x > origin.x + 68) break;
            }
            widgets.add(Widgets.createArrow(new Point(origin.x + 76, origin.y)));
            widgets.add(Widgets.createResultSlotBackground(new Point(origin.x + 104, origin.y)));
            widgets.add(Widgets.createSlot(new Point(origin.x + 104, origin.y)).entry(EntryStacks.of(display.data.output())).disableBackground().markOutput());
            return widgets;
        }
    }

    private static final class WeaponOilCategory implements DisplayCategory<WeaponOilDisplayEntry> {
        @Override
        public CategoryIdentifier<? extends WeaponOilDisplayEntry> getCategoryIdentifier() {
            return OIL_ID;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("book.aspectalchemy.alchemists_guide.guide.battle_oil.name");
        }

        @Override
        public Renderer getIcon() {
            return EntryStacks.of(Items.IRON_SWORD);
        }

        @Override
        public int getDisplayHeight() {
            return 36;
        }

        @Override
        public List<Widget> setupDisplay(WeaponOilDisplayEntry display, Rectangle bounds) {
            Point origin = new Point(bounds.getCenterX() - 56, bounds.getCenterY() - 9);
            List<Widget> widgets = new ArrayList<>();
            widgets.add(Widgets.createRecipeBase(bounds));
            widgets.add(Widgets.createSlot(new Point(origin.x, origin.y)).entry(EntryStacks.of(display.data.weapon())).markInput());
            widgets.add(Widgets.createLabel(new Point(origin.x + 25, origin.y + 4), Component.literal("+")).noShadow().color(0xFF555555));
            widgets.add(Widgets.createSlot(new Point(origin.x + 34, origin.y)).entry(EntryStacks.of(display.data.bottle())).markInput());
            widgets.add(Widgets.createArrow(new Point(origin.x + 58, origin.y)));
            widgets.add(Widgets.createResultSlotBackground(new Point(origin.x + 88, origin.y)));
            widgets.add(Widgets.createSlot(new Point(origin.x + 88, origin.y)).entry(EntryStacks.of(display.data.output())).disableBackground().markOutput());
            return widgets;
        }
    }
}
