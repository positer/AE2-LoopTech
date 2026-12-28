package com.example.ae2lightoptimizer.client;

import com.example.ae2lightoptimizer.Ae2LightOptimizer;
import java.lang.reflect.Method;
import net.minecraft.resources.Identifier;

/** GuideME is supplied at runtime. Unknown readers keep their native layout. */
public final class LoopGuidePage {
    private static final Method CURRENT_PAGE = findCurrentPage();

    private LoopGuidePage() {}

    private static Method findCurrentPage() {
        try {
            var screen = Class.forName("guideme.internal.screen.GuideScreen", false, LoopGuidePage.class.getClassLoader());
            return screen.getMethod("getCurrentPageId");
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }

    public static boolean isOpen(Object screen) {
        if (CURRENT_PAGE == null || !CURRENT_PAGE.getDeclaringClass().isInstance(screen)) return false;
        try {
            return CURRENT_PAGE.invoke(screen) instanceof Identifier page
                    && Ae2LightOptimizer.NAMESPACE.equals(page.getNamespace());
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return false;
        }
    }
}
