package nezerx.aspectalchemy.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGlobalGuiHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IModIngredientRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.client.CatalogHoverState;
import nezerx.aspectalchemy.compat.viewer.RecipeViewerDataHelper;
import nezerx.aspectalchemy.init.ModItems;
import nezerx.aspectalchemy.item.CreativePotionFilter;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@JeiPlugin
public class AspectAlchemyJeiPlugin implements IModPlugin {
    public static final ResourceLocation PLUGIN_ID =
            ResourceLocation.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "jei_plugin");

    public static final RecipeType<RecipeViewerDataHelper.CauldronBrewDisplay> CAULDRON_BREW_TYPE =
            RecipeType.create(AspectAlchemyMod.MOD_ID, "cauldron_brewing", RecipeViewerDataHelper.CauldronBrewDisplay.class);
    public static final RecipeType<RecipeViewerDataHelper.ItemAspectDisplay> ASPECT_TYPE =
            RecipeType.create(AspectAlchemyMod.MOD_ID, "aspects", RecipeViewerDataHelper.ItemAspectDisplay.class);
    public static final RecipeType<RecipeViewerDataHelper.NeutralizerDisplay> NEUTRALIZER_TYPE =
            RecipeType.create(AspectAlchemyMod.MOD_ID, "neutralizer", RecipeViewerDataHelper.NeutralizerDisplay.class);
    public static final RecipeType<RecipeViewerDataHelper.HoneyCraftDisplay> HONEY_TYPE =
            RecipeType.create(AspectAlchemyMod.MOD_ID, "honey_block_craft", RecipeViewerDataHelper.HoneyCraftDisplay.class);
    public static final RecipeType<RecipeViewerDataHelper.WeaponOilDisplay> OIL_TYPE =
            RecipeType.create(AspectAlchemyMod.MOD_ID, "weapon_oil", RecipeViewerDataHelper.WeaponOilDisplay.class);

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_ID;
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        ISubtypeInterpreter<ItemStack> potionInterpreter = new ISubtypeInterpreter<>() {
            @Override
            public @Nullable Object getSubtypeData(ItemStack ingredient, UidContext context) {
                String key = RecipeViewerDataHelper.getPotionSubtypeKey(ingredient);
                return key.isEmpty() ? null : key;
            }

            @Override
            @SuppressWarnings("removal")
            public String getLegacyStringSubtypeInfo(ItemStack ingredient, UidContext context) {
                return RecipeViewerDataHelper.getPotionSubtypeKey(ingredient);
            }
        };
        registration.registerSubtypeInterpreter(ModItems.POTION_SMALL.get(), potionInterpreter);
        registration.registerSubtypeInterpreter(ModItems.POTION_MEDIUM.get(), potionInterpreter);
        registration.registerSubtypeInterpreter(ModItems.POTION_LARGE.get(), potionInterpreter);
    }

    @Override
    public void registerIngredients(IModIngredientRegistration registration) {
        List<JeiAspect> visible = new ArrayList<>();
        for (Holder<MobEffect> eff : RecipeViewerDataHelper.buildVisibleEffects()) {
            visible.add(JeiAspect.of(eff, 1));
        }
        registration.register(JeiAspect.TYPE, visible, new JeiAspect.Helper(), new JeiAspect.Renderer());
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new CauldronBrewCategory(gui),
                new NeutralizerCategory(gui),
                new AspectCategory(gui),
                new HoneyCraftCategory(gui),
                new WeaponOilCategory(gui)
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(CAULDRON_BREW_TYPE, RecipeViewerDataHelper.buildCauldronBrewDisplays());
        registration.addRecipes(NEUTRALIZER_TYPE, RecipeViewerDataHelper.buildNeutralizerDisplays());
        registration.addRecipes(ASPECT_TYPE, RecipeViewerDataHelper.buildItemAspectDisplays());
        registration.addRecipes(HONEY_TYPE, RecipeViewerDataHelper.buildHoneyBlockDisplays());
        registration.addRecipes(OIL_TYPE, RecipeViewerDataHelper.buildWeaponOilDisplays());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(Items.CAULDRON), CAULDRON_BREW_TYPE, ASPECT_TYPE, OIL_TYPE);
        registration.addRecipeCatalyst(new ItemStack(Items.BREWING_STAND), NEUTRALIZER_TYPE);
        registration.addRecipeCatalyst(new ItemStack(Items.CRAFTING_TABLE), HONEY_TYPE, OIL_TYPE);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        // Hide the disabled vanilla 3-bottle Brewing Stand category
        jeiRuntime.getRecipeManager().hideRecipeCategory(RecipeTypes.BREWING);

        // Hide unobtainable vanilla potions and tipped arrows from the JEI sidebar
        var ingredientManager = jeiRuntime.getIngredientManager();
        List<ItemStack> toHide = new ArrayList<>();
        for (ItemStack stack : ingredientManager.getAllIngredients(VanillaTypes.ITEM_STACK)) {
            if (CreativePotionFilter.shouldHideFromCreative(stack)) {
                toHide.add(stack);
            }
        }
        if (!toHide.isEmpty()) {
            ingredientManager.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, toHide);
        }
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGlobalGuiHandler(new IGlobalGuiHandler() {
            @Override
            public Optional<IClickableIngredient<?>> getClickableIngredientUnderMouse(
                    IClickableIngredientFactory builder,
                    double mouseX,
                    double mouseY
            ) {
                var screen = Minecraft.getInstance().screen;
                CatalogHoverState.HoveredSlot slot = CatalogHoverState.getHoveredSlot(screen);
                if (slot == null || slot.stack().isEmpty()) {
                    return Optional.empty();
                }
                if (mouseX < slot.x() || mouseX >= slot.x() + slot.width()
                        || mouseY < slot.y() || mouseY >= slot.y() + slot.height()) {
                    return Optional.empty();
                }
                return builder.createBuilder(slot.stack())
                        .buildWithArea(slot.x(), slot.y(), slot.width(), slot.height())
                        .map(c -> c);
            }
        });
    }

    private static final class AspectCategory implements IRecipeCategory<RecipeViewerDataHelper.ItemAspectDisplay> {
        private final IDrawable icon;
        private final IDrawable arrow;

        AspectCategory(IGuiHelper gui) {
            this.icon = gui.createDrawableItemStack(new ItemStack(Items.CAULDRON));
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public RecipeType<RecipeViewerDataHelper.ItemAspectDisplay> getRecipeType() {
            return ASPECT_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("item.aspectalchemy.tooltip.aspects");
        }

        @Override
        public int getWidth() {
            return 132;
        }

        @Override
        public int getHeight() {
            return 26;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeViewerDataHelper.ItemAspectDisplay recipe, IFocusGroup focuses) {
            builder.addInputSlot(4, 4).setStandardSlotBackground().addItemStack(recipe.item());
            int x = 58;
            for (RecipeViewerDataHelper.AspectDisplay a : recipe.aspects()) {
                JeiAspect ing = a.masked() || a.effect() == null
                        ? JeiAspect.masked(a.power())
                        : JeiAspect.of(a.effect(), a.power());
                // Masked aspects are display-only (RENDER_ONLY) so undiscovered effects cannot be reverse-queried
                RecipeIngredientRole role = a.masked() ? RecipeIngredientRole.RENDER_ONLY : RecipeIngredientRole.OUTPUT;
                builder.addSlot(role, x, 4).setStandardSlotBackground().addIngredient(JeiAspect.TYPE, ing);
                x += 20;
                if (x > 114) break;
            }
        }

        @Override
        public void draw(RecipeViewerDataHelper.ItemAspectDisplay recipe, IRecipeSlotsView view, GuiGraphics graphics, double mouseX, double mouseY) {
            arrow.draw(graphics, 28, 5);
        }
    }

    private static final class CauldronBrewCategory implements IRecipeCategory<RecipeViewerDataHelper.CauldronBrewDisplay> {
        private static final ItemStack CAULDRON_ICON = new ItemStack(Items.CAULDRON);
        private final IDrawable icon;
        private final IDrawable arrow;

        CauldronBrewCategory(IGuiHelper gui) {
            this.icon = gui.createDrawableItemStack(CAULDRON_ICON);
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public RecipeType<RecipeViewerDataHelper.CauldronBrewDisplay> getRecipeType() {
            return CAULDRON_BREW_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("category.aspectalchemy.cauldron_brewing");
        }

        @Override
        public int getWidth() {
            return 136;
        }

        @Override
        public int getHeight() {
            return 28;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeViewerDataHelper.CauldronBrewDisplay recipe, IFocusGroup focuses) {
            if (recipe.soloRare()) {
                builder.addInputSlot(21, 6).setStandardSlotBackground().addItemStack(recipe.inputs().get(0));
            } else {
                builder.addInputSlot(6, 6).setStandardSlotBackground().addItemStack(recipe.inputs().get(0));
                builder.addInputSlot(36, 6).setStandardSlotBackground().addItemStack(recipe.inputs().get(1));
            }
            builder.addOutputSlot(112, 6).setOutputSlotBackground().addItemStacks(recipe.outputs());
        }

        @Override
        public void draw(RecipeViewerDataHelper.CauldronBrewDisplay recipe, IRecipeSlotsView view, GuiGraphics graphics, double mouseX, double mouseY) {
            var font = Minecraft.getInstance().font;
            if (recipe.soloRare()) {
                graphics.drawString(font, "\u00D72", 41, 10, 0xFFD49B1A, true);
            } else {
                graphics.drawString(font, "+", 26, 10, 0xFF404040, false);
            }
            graphics.renderFakeItem(CAULDRON_ICON, 61, 6);
            arrow.draw(graphics, 82, 6);
        }

        @Override
        public void getTooltip(ITooltipBuilder tooltip, RecipeViewerDataHelper.CauldronBrewDisplay recipe, IRecipeSlotsView view, double mouseX, double mouseY) {
            if (mouseX >= 60 && mouseX < 78 && mouseY >= 5 && mouseY < 23) {
                tooltip.add(Component.translatable("tooltip.aspectalchemy.viewer.cauldron_brew_hint"));
            } else if (recipe.soloRare() && mouseX >= 40 && mouseX < 56 && mouseY >= 8 && mouseY < 20) {
                tooltip.add(Component.translatable("tooltip.aspectalchemy.viewer.solo_rare_hint"));
            }
        }
    }

    private static final class NeutralizerCategory implements IRecipeCategory<RecipeViewerDataHelper.NeutralizerDisplay> {
        private final IDrawable icon;
        private final IDrawable arrow;

        NeutralizerCategory(IGuiHelper gui) {
            this.icon = gui.createDrawableItemStack(new ItemStack(Items.BREWING_STAND));
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public RecipeType<RecipeViewerDataHelper.NeutralizerDisplay> getRecipeType() {
            return NEUTRALIZER_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("container.aspectalchemy.neutralizer");
        }

        @Override
        public int getWidth() {
            return 164;
        }

        @Override
        public int getHeight() {
            return 60;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeViewerDataHelper.NeutralizerDisplay recipe, IFocusGroup focuses) {
            // Exact item positions matching cropped neutralizer_stand.png slots (no duplicate backgrounds)
            builder.addSlot(RecipeIngredientRole.CATALYST, RecipeViewerDataHelper.NEUTRALIZER_FUEL_ITEM_X, RecipeViewerDataHelper.NEUTRALIZER_FUEL_ITEM_Y)
                    .addItemStack(recipe.fuel());
            builder.addInputSlot(RecipeViewerDataHelper.NEUTRALIZER_RECIP_ITEM_X, RecipeViewerDataHelper.NEUTRALIZER_RECIP_ITEM_Y)
                    .addItemStacks(recipe.recipientOptions());
            builder.addInputSlot(RecipeViewerDataHelper.NEUTRALIZER_NEUT_ITEM_X, RecipeViewerDataHelper.NEUTRALIZER_NEUT_ITEM_Y)
                    .addItemStacks(recipe.neutralizerOptions());
            builder.addOutputSlot(140, 39).setOutputSlotBackground().addItemStacks(recipe.resultOptions());
        }

        @Override
        public void draw(RecipeViewerDataHelper.NeutralizerDisplay recipe, IRecipeSlotsView view, GuiGraphics graphics, double mouseX, double mouseY) {
            RecipeViewerDataHelper.renderNeutralizerBackground(graphics, 0, 0);
            RecipeViewerDataHelper.renderNeutralizerProgress(graphics, 0, 0);
            var font = Minecraft.getInstance().font;
            int labelWidth = font.width(recipe.label());
            graphics.drawString(font, recipe.label(), 75 - labelWidth / 2, 33, 0xFF404040, false);
            arrow.draw(graphics, 111, 39);
        }
    }

    private static final class HoneyCraftCategory implements IRecipeCategory<RecipeViewerDataHelper.HoneyCraftDisplay> {
        private final IDrawable icon;
        private final IDrawable arrow;

        HoneyCraftCategory(IGuiHelper gui) {
            this.icon = gui.createDrawableItemStack(new ItemStack(Items.HONEY_BLOCK));
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public RecipeType<RecipeViewerDataHelper.HoneyCraftDisplay> getRecipeType() {
            return HONEY_TYPE;
        }

        @Override
        public Component getTitle() {
            return Items.HONEY_BLOCK.getDescription();
        }

        @Override
        public int getWidth() {
            return 132;
        }

        @Override
        public int getHeight() {
            return 32;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeViewerDataHelper.HoneyCraftDisplay recipe, IFocusGroup focuses) {
            int x = 4;
            for (ItemStack in : recipe.inputs()) {
                builder.addInputSlot(x, 7).setStandardSlotBackground().addItemStack(in);
                x += 18;
                if (x > 72) break;
            }
            builder.addOutputSlot(108, 7).setOutputSlotBackground().addItemStack(recipe.output());
        }

        @Override
        public void draw(RecipeViewerDataHelper.HoneyCraftDisplay recipe, IRecipeSlotsView view, GuiGraphics graphics, double mouseX, double mouseY) {
            arrow.draw(graphics, 80, 8);
        }
    }

    private static final class WeaponOilCategory implements IRecipeCategory<RecipeViewerDataHelper.WeaponOilDisplay> {
        private final IDrawable icon;
        private final IDrawable plus;
        private final IDrawable arrow;

        WeaponOilCategory(IGuiHelper gui) {
            this.icon = gui.createDrawableItemStack(new ItemStack(Items.IRON_SWORD));
            this.plus = gui.getRecipePlusSign();
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public RecipeType<RecipeViewerDataHelper.WeaponOilDisplay> getRecipeType() {
            return OIL_TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("book.aspectalchemy.alchemists_guide.guide.battle_oil.name");
        }

        @Override
        public int getWidth() {
            return 126;
        }

        @Override
        public int getHeight() {
            return 28;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeViewerDataHelper.WeaponOilDisplay recipe, IFocusGroup focuses) {
            builder.addInputSlot(4, 5).setStandardSlotBackground().addItemStack(recipe.weapon());
            builder.addInputSlot(42, 5).setStandardSlotBackground().addItemStack(recipe.bottle());
            builder.addOutputSlot(96, 5).setOutputSlotBackground().addItemStack(recipe.output());
        }

        @Override
        public void draw(RecipeViewerDataHelper.WeaponOilDisplay recipe, IRecipeSlotsView view, GuiGraphics graphics, double mouseX, double mouseY) {
            plus.draw(graphics, 25, 7);
            arrow.draw(graphics, 66, 6);
        }
    }
}
