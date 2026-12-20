package com.example.ae2lightoptimizer.client;

import com.example.ae2lightoptimizer.Ae2LightOptimizer;
import com.example.ae2lightoptimizer.client.visual.VisualResourceIndex;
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
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluids;

/** Loaded only by JEI's optional plugin discovery. */
@JeiPlugin
public final class FactoryEditorJeiPlugin implements IModPlugin {
    @Override public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(Ae2LightOptimizer.NAMESPACE, "factory_editor_identifiers");
    }

    @Override public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        var fluids = registration.getJeiHelpers().getPlatformFluidHelper();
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
        // Tell JEI the actual drawn panel bounds so it reserves its ingredient area beside the visual page.
        registration.addGuiScreenHandler(FactoryVisualScreen.class, screen -> {
            final Rect2i panel = screen.visualPanelArea();
            return new IGuiProperties() {
                @Override public Class<? extends net.minecraft.client.gui.screens.Screen> screenClass() { return FactoryVisualScreen.class; }
                @Override public int guiLeft() { return panel.getX(); }
                @Override public int guiTop() { return panel.getY(); }
                @Override public int guiXSize() { return panel.getWidth(); }
                @Override public int guiYSize() { return panel.getHeight(); }
                @Override public int screenWidth() {
                    var window = net.minecraft.client.Minecraft.getInstance().getWindow();
                    return window == null ? screen.width : window.getGuiScaledWidth();
                }
                @Override public int screenHeight() {
                    var window = net.minecraft.client.Minecraft.getInstance().getWindow();
                    return window == null ? screen.height : window.getGuiScaledHeight();
                }
            };
        });
        // The visual page exposes only legal resource fields. Accept uses its real replacement path.
        registration.addGhostIngredientHandler(FactoryVisualScreen.class, new IGhostIngredientHandler<FactoryVisualScreen>() {
            @Override public <I> List<Target<I>> getTargetsTyped(FactoryVisualScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
                // Only real item ingredients participate; fluid or other ingredient types never become item targets.
                var itemStack = ingredient.getItemStack();
                if (itemStack.isEmpty() || itemStack.get().isEmpty()) return List.of();
                String text = BuiltInRegistries.ITEM.getKey(itemStack.get().getItem()).toString();
                if (VisualResourceIndex.normalizeItemId(text) == null) return List.of();
                var targets = new java.util.ArrayList<Target<I>>();
                for (var slot : screen.resourceSlots()) {
                    if (!slot.acceptsItemDrop() || !screen.acceptsItemDropAt(slot.key(), text)) continue;
                    final Rect2i visible = screen.visibleDropArea(slot.key());
                    if (visible == null || visible.getWidth() <= 0 || visible.getHeight() <= 0) continue;
                    final String slotKey = slot.key();
                    final String itemId = text;
                    targets.add(new Target<I>() {
                        @Override public Rect2i getArea() { return visible; }
                        @Override public void accept(I ignored) { screen.applyExternalItemDrop(slotKey, itemId); }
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
