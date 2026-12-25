package nezerx.aspectalchemy.compat.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGlobalGuiHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter;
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
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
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
    public static final ResourceLocation PLUGIN_ID = new ResourceLocation(AspectAlchemyMod.MOD_ID, "jei_plugin");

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
        IIngredientSubtypeInterpreter<ItemStack> interp = (ItemStack stack, UidContext ctx) ->
                RecipeViewerDataHelper.getPotionSubtypeKey(stack);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, ModItems.POTION_SMALL.get(), interp);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, ModItems.POTION_MEDIUM.get(), interp);
        registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, ModItems.POTION_LARGE.get(), interp);
    }

    @Override
    public void registerIngredients(IModIngredientRegistration registration) {
        List<JeiAspect> visible = new ArrayList<>();
        for (MobEffect eff : RecipeViewerDataHelper.buildVisibleEffects()) {
            visible.add(JeiAspect.of(eff, 1));
        }
        registration.register(JeiAspect.TYPE, visible, new JeiAspect.Helper(), new JeiAspect.Renderer());
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new CauldronCategory(gui),
                new AspectCategory(gui),
                new NeutralizerCategory(gui),
                new HoneyCategory(gui),
                new OilCategory(gui)
        );
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(Items.CAULDRON), CAULDRON_BREW_TYPE, OIL_TYPE);
        registration.addRecipeCatalyst(new ItemStack(Items.BREWING_STAND), NEUTRALIZER_TYPE);
        registration.addRecipeCatalyst(new ItemStack(Items.CRAFTING_TABLE), HONEY_TYPE, OIL_TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.ALCHEMISTS_GUIDE.get()), ASPECT_TYPE);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(CAULDRON_BREW_TYPE, RecipeViewerDataHelper.buildCauldronBrewDisplays());
        registration.addRecipes(ASPECT_TYPE, RecipeViewerDataHelper.buildItemAspectDisplays());
        registration.addRecipes(NEUTRALIZER_TYPE, RecipeViewerDataHelper.buildNeutralizerDisplays());
        registration.addRecipes(HONEY_TYPE, RecipeViewerDataHelper.buildHoneyCraftDisplays());
        registration.addRecipes(OIL_TYPE, RecipeViewerDataHelper.buildWeaponOilDisplays());
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGlobalGuiHandler(new IGlobalGuiHandler() {
            @Override
            public Optional<IClickableIngredient<?>> getClickableIngredientUnderMouse(double mouseX, double mouseY) {
                var screen = Minecraft.getInstance().screen;
                CatalogHoverState.HoveredSlot slot = CatalogHoverState.getHoveredSlot(screen);
                if (slot == null || slot.stack().isEmpty()) {
                    return Optional.empty();
                }
                Rect2i area = new Rect2i(slot.x(), slot.y(), slot.width(), slot.height());
                return registration.getJeiHelpers().getIngredientManager()
                        .createTypedIngredient(VanillaTypes.ITEM_STACK, slot.stack())
                        .map(typed -> new IClickableIngredient<ItemStack>() {
                            @Override
                            public mezz.jei.api.ingredients.ITypedIngredient<ItemStack> getTypedIngredient() {
                                return typed;
                            }

                            @Override
                            public Rect2i getArea() {
                                return area;
                            }
                        });
            }
        });
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        IIngredientManager manager = runtime.getIngredientManager();
        List<ItemStack> toHide = new ArrayList<>();
        for (ItemStack stack : manager.getAllIngredients(VanillaTypes.ITEM_STACK)) {
            if (CreativePotionFilter.shouldHideFromCreative(stack)) {
                toHide.add(stack);
            }
        }
        if (!toHide.isEmpty()) {
            manager.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, toHide);
        }
    }

    private static final class CauldronCategory implements IRecipeCategory<RecipeViewerDataHelper.CauldronBrewDisplay> {
        private final IDrawable bg;
        private final IDrawable icon;

        CauldronCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(126, 36);
            this.icon = gui.createDrawableItemStack(new ItemStack(Items.CAULDRON));
        }

        @Override public RecipeType<RecipeViewerDataHelper.CauldronBrewDisplay> getRecipeType() { return CAULDRON_BREW_TYPE; }
        @Override public Component getTitle() { return Component.translatable("emi.category.aspectalchemy.cauldron_brewing"); }
        @Override public IDrawable getBackground() { return bg; }
        @Override public @Nullable IDrawable getIcon() { return icon; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeViewerDataHelper.CauldronBrewDisplay d, IFocusGroup focuses) {
            int x = 4;
            for (ItemStack in : d.inputs()) {
                builder.addSlot(RecipeIngredientRole.INPUT, x, 9).addItemStack(in);
                x += 20;
            }
            builder.addSlot(RecipeIngredientRole.CATALYST, 48, 9).addItemStack(new ItemStack(Items.CAULDRON));
            builder.addSlot(RecipeIngredientRole.OUTPUT, 98, 9).addItemStacks(d.outputs());
        }

        @Override
        public void draw(RecipeViewerDataHelper.CauldronBrewDisplay d, IRecipeSlotsView view, GuiGraphics g, double mx, double my) {
            g.drawString(Minecraft.getInstance().font, "->", 72, 13, 0xFF404040, false);
        }
    }

    private static final class AspectCategory implements IRecipeCategory<RecipeViewerDataHelper.ItemAspectDisplay> {
        private final IDrawable bg;
        private final IDrawable icon;

        AspectCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(132, 26);
            this.icon = gui.createDrawableItemStack(new ItemStack(ModItems.ALCHEMISTS_GUIDE.get()));
        }

        @Override public RecipeType<RecipeViewerDataHelper.ItemAspectDisplay> getRecipeType() { return ASPECT_TYPE; }
        @Override public Component getTitle() { return Component.translatable("book.aspectalchemy.alchemists_guide.guide.list.name"); }
        @Override public IDrawable getBackground() { return bg; }
        @Override public @Nullable IDrawable getIcon() { return icon; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeViewerDataHelper.ItemAspectDisplay d, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 4, 5).addItemStack(d.item());
            int x = 46;
            for (var a : d.aspects()) {
                JeiAspect aspect = (!a.masked() && a.effect() != null)
                        ? JeiAspect.of(a.effect(), a.power())
                        : JeiAspect.masked(a.power());
                builder.addSlot(RecipeIngredientRole.OUTPUT, x, 5).addIngredient(JeiAspect.TYPE, aspect);
                x += 18;
                if (x > 112) break;
            }
        }

        @Override
        public void draw(RecipeViewerDataHelper.ItemAspectDisplay d, IRecipeSlotsView view, GuiGraphics g, double mx, double my) {
            g.drawString(Minecraft.getInstance().font, "->", 27, 9, 0xFF404040, false);
        }
    }

    private static final class NeutralizerCategory implements IRecipeCategory<RecipeViewerDataHelper.NeutralizerDisplay> {
        private final IDrawable bg;
        private final IDrawable icon;

        NeutralizerCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(126, 28);
            this.icon = gui.createDrawableItemStack(new ItemStack(Items.BREWING_STAND));
        }

        @Override public RecipeType<RecipeViewerDataHelper.NeutralizerDisplay> getRecipeType() { return NEUTRALIZER_TYPE; }
        @Override public Component getTitle() { return Component.translatable("emi.category.aspectalchemy.neutralizer"); }
        @Override public IDrawable getBackground() { return bg; }
        @Override public @Nullable IDrawable getIcon() { return icon; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeViewerDataHelper.NeutralizerDisplay d, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 4, 6).addItemStack(d.recipient());
            builder.addSlot(RecipeIngredientRole.INPUT, 42, 6).addItemStack(d.cleanser());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 96, 6).addItemStack(d.output());
        }

        @Override
        public void draw(RecipeViewerDataHelper.NeutralizerDisplay d, IRecipeSlotsView view, GuiGraphics g, double mx, double my) {
            var font = Minecraft.getInstance().font;
            g.drawString(font, "+", 28, 10, 0xFF404040, false);
            g.drawString(font, "->", 70, 10, 0xFF404040, false);
        }
    }

    private static final class HoneyCategory implements IRecipeCategory<RecipeViewerDataHelper.HoneyCraftDisplay> {
        private final IDrawable bg;
        private final IDrawable icon;

        HoneyCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(132, 32);
            this.icon = gui.createDrawableItemStack(new ItemStack(Items.HONEY_BLOCK));
        }

        @Override public RecipeType<RecipeViewerDataHelper.HoneyCraftDisplay> getRecipeType() { return HONEY_TYPE; }
        @Override public Component getTitle() { return Component.translatable("book.aspectalchemy.alchemists_guide.guide.fluid_flasks.name"); }
        @Override public IDrawable getBackground() { return bg; }
        @Override public @Nullable IDrawable getIcon() { return icon; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeViewerDataHelper.HoneyCraftDisplay d, IFocusGroup focuses) {
            int x = 4;
            for (ItemStack in : d.inputs()) {
                builder.addSlot(RecipeIngredientRole.INPUT, x, 8).addItemStack(in);
                x += 18;
                if (x > 72) break;
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT, 108, 8).addItemStack(d.output());
        }

        @Override
        public void draw(RecipeViewerDataHelper.HoneyCraftDisplay d, IRecipeSlotsView view, GuiGraphics g, double mx, double my) {
            g.drawString(Minecraft.getInstance().font, "->", 84, 12, 0xFF404040, false);
        }
    }

    private static final class OilCategory implements IRecipeCategory<RecipeViewerDataHelper.WeaponOilDisplay> {
        private final IDrawable bg;
        private final IDrawable icon;

        OilCategory(IGuiHelper gui) {
            this.bg = gui.createBlankDrawable(126, 28);
            this.icon = gui.createDrawableItemStack(new ItemStack(Items.IRON_SWORD));
        }

        @Override public RecipeType<RecipeViewerDataHelper.WeaponOilDisplay> getRecipeType() { return OIL_TYPE; }
        @Override public Component getTitle() { return Component.translatable("book.aspectalchemy.alchemists_guide.guide.battle_oil.name"); }
        @Override public IDrawable getBackground() { return bg; }
        @Override public @Nullable IDrawable getIcon() { return icon; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeViewerDataHelper.WeaponOilDisplay d, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 4, 6).addItemStack(d.weapon());
            builder.addSlot(RecipeIngredientRole.INPUT, 42, 6).addItemStack(d.bottle());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 96, 6).addItemStack(d.output());
        }

        @Override
        public void draw(RecipeViewerDataHelper.WeaponOilDisplay d, IRecipeSlotsView view, GuiGraphics g, double mx, double my) {
            var font = Minecraft.getInstance().font;
            g.drawString(font, "+", 28, 10, 0xFF404040, false);
            g.drawString(font, "->", 70, 10, 0xFF404040, false);
        }
    }
}
