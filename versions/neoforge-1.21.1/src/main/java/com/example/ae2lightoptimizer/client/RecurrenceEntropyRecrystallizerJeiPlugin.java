package com.example.ae2lightoptimizer.client;

import com.example.ae2lightoptimizer.entropy.EntropyContent;
import com.example.ae2lightoptimizer.item.ModItems;
import com.example.ae2lightoptimizer.world.RecurrenceEntropyRecrystallization.Recipe;
import java.util.List;
import java.util.Locale;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public final class RecurrenceEntropyRecrystallizerJeiPlugin implements IModPlugin {
    private static final RecipeType<Recipe> TYPE = RecipeType.create("ae2lpt", "recurrence_entropy_recrystallizer", Recipe.class);

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.parse("ae2lpt:recurrence_entropy_recrystallizer");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new Category(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(TYPE, java.util.Arrays.stream(Recipe.values()).filter(Recipe::isEnabled).toList());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(ModItems.RECURRENCE_ENTROPY_RECRYSTALLIZER.get().getDefaultInstance(), TYPE);
    }

    private static final class Category implements IRecipeCategory<Recipe> {
        private final IDrawable icon;
        private final IDrawable arrow;
        private final IDrawable slotBackground;
        Category(IGuiHelper gui) {
            icon = gui.createDrawableItemStack(ModItems.RECURRENCE_ENTROPY_RECRYSTALLIZER.get().getDefaultInstance());
            arrow = gui.getRecipeArrow();
            slotBackground = gui.getSlotDrawable();
        }

        @Override public RecipeType<Recipe> getRecipeType() { return TYPE; }
        @Override public Component getTitle() { return Component.translatable("block.ae2lpt.recurrence_entropy_recrystallizer"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 130; }
        @Override public int getHeight() { return 55; }

        @Override
        public ResourceLocation getRegistryName(Recipe recipe) {
            return ResourceLocation.fromNamespaceAndPath("ae2lpt", "recurrence_entropy_recrystallizer/" + recipe.name().toLowerCase(Locale.ROOT));
        }

        @Override
        public void draw(Recipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            arrow.draw(graphics, 43, 11);
            var label = Component.translatable(recipe.consumesItem()
                    ? "gui.ae2lpt.recurrence_entropy_recrystallizer.random" : "gui.ae2lpt.recurrence_entropy_recrystallizer.catalyst");
            graphics.drawString(Minecraft.getInstance().font, label, 2, 44, 0xff404040, false);
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, Recipe recipe, IFocusGroup focus) {
            var fluid = background(layout.addInputSlot(2, 11));
            fluid.setFluidRenderer(recipe.entropyPerUnit(), false, 16, 16);
            fluid.addFluidStack(EntropyContent.SOURCE.get(), recipe.entropyPerUnit());
            var role = recipe.consumesItem() ? RecipeIngredientRole.INPUT : RecipeIngredientRole.CATALYST;
            background(layout.addSlot(role, 23, 11)).addItemStacks(recipe.inputs().stream().map(ItemStack::new).toList());
            var products = recipe.displayProducts();
            for (int i = 0; i < products.size(); i++) {
                background(layout.addOutputSlot(73 + i % 3 * 18, (products.size() == 1 ? 11 : 2) + i / 3 * 18))
                        .addItemStack(products.get(i));
            }
        }

        private IRecipeSlotBuilder background(IRecipeSlotBuilder slot) {
            return slot.setBackground(slotBackground, -1, -1);
        }
    }
}
