package com.example.ae2lightoptimizer.client;

import com.example.ae2lightoptimizer.Ae2LightOptimizer;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiProperties;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluids;

/** Loaded only by JEI's optional plugin discovery. */
@JeiPlugin
public final class FactoryEditorJeiPlugin implements IModPlugin {
    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Ae2LightOptimizer.NAMESPACE, "factory_editor_identifiers");
    }

    @Override public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        var fluids = registration.getJeiHelpers().getPlatformFluidHelper();
        // Expose the real drawn panel bounds so JEI reserves its ingredient list beside the compact canvas.
        registration.addGuiScreenHandler(FactoryVisualScreen.class, screen -> new IGuiProperties() {
            @Override public Class<? extends net.minecraft.client.gui.screens.Screen> screenClass() { return FactoryVisualScreen.class; }
            @Override public int guiLeft() { return screen.visualGuiLeft(); }
            @Override public int guiTop() { return screen.visualGuiTop(); }
            @Override public int guiXSize() { return screen.visualGuiWidth(); }
            @Override public int guiYSize() { return screen.visualGuiHeight(); }
            @Override public int screenWidth() {
                var window = net.minecraft.client.Minecraft.getInstance().getWindow();
                return window == null ? screen.width : window.getGuiScaledWidth();
            }
            @Override public int screenHeight() {
                var window = net.minecraft.client.Minecraft.getInstance().getWindow();
                return window == null ? screen.height : window.getGuiScaledHeight();
            }
        });
        registration.addGhostIngredientHandler(FactoryEditorScreen.class, new IGhostIngredientHandler<FactoryEditorScreen>() {
            @Override public <I> List<Target<I>> getTargetsTyped(FactoryEditorScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
                String text = selector(ingredient, fluids);
                var targets = new java.util.ArrayList<Target<I>>();
                if (screen.canInsertCode(text)) targets.add(new Target<I>() {
                    @Override public Rect2i getArea() { return screen.getCodeDropArea(); }
                    @Override public void accept(I ignored) { screen.insertCodeAtCursor(text); }
                });
                if (screen.blocksMode()) {
                    var item = ingredient.getItemStack();
                    if (item.isPresent() && !item.get().isEmpty()) {
                        String itemId = BuiltInRegistries.ITEM.getKey(item.get().getItem()).toString();
                        for (var box : screen.prototypeSlots()) {
                            final var b = box; final String id = itemId;
                            targets.add(new Target<I>() {
                                @Override public Rect2i getArea() { return new Rect2i(b.x(), b.y(), b.w(), b.h()); }
                                @Override public void accept(I ignored) { screen.dropPrototypeItem(b.key(), id); }
                            });
                        }
                    }
                }
                return targets;
            }
            @Override public void onComplete() { }
        });
        // Visual block page: only legal item selector fields are ghost-drag targets. The real drop
        // calls the same applyExternalItemDrop path as the probe API, which owns undo and rejection.
        registration.addGhostIngredientHandler(FactoryVisualScreen.class, new IGhostIngredientHandler<FactoryVisualScreen>() {
            @Override public <I> List<Target<I>> getTargetsTyped(FactoryVisualScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
                var item = ingredient.getItemStack();
                if (item.isEmpty() || item.get().isEmpty()) return List.of();
                String itemId = BuiltInRegistries.ITEM.getKey(item.get().getItem()).toString();
                var targets = new java.util.ArrayList<Target<I>>();
                for (var slot : screen.resourceSlots()) {
                    if (!slot.acceptsItemDrop()) continue;
                    Rect2i area = slot.area();
                    if (area.getWidth() <= 0 || area.getHeight() <= 0) continue;
                    if (!screen.acceptsItemDropAt(slot.key(), itemId)) continue;
                    targets.add(new Target<I>() {
                        @Override public Rect2i getArea() { return area; }
                        @Override public void accept(I ignored) { screen.applyExternalItemDrop(slot.key(), itemId); }
                    });
                }
                return targets;
            }
            @Override public void onComplete() { }
        });
    }

    private static <I, F> String selector(ITypedIngredient<I> ingredient, IPlatformFluidHelper<F> fluids) {
        var item = ingredient.getItemStack();
        if (item.isPresent() && !item.get().isEmpty()) return BuiltInRegistries.ITEM.getKey(item.get().getItem()).toString();
        var type = fluids.getFluidIngredientType();
        return ingredient.getIngredient(type).map(type::getBase).filter(fluid -> fluid != Fluids.EMPTY)
                .map(fluid -> BuiltInRegistries.FLUID.getKey(fluid).toString()).orElse("");
    }
}
