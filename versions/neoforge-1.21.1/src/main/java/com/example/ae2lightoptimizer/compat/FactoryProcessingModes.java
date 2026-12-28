package com.example.ae2lightoptimizer.compat;

import appeng.api.ids.AEComponents;
import appeng.menu.me.items.PatternEncodingTermMenu;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** AE2's encodePattern() returns before Data Energistics applies its per-slot processing rules. */
public final class FactoryProcessingModes {
    private FactoryProcessingModes() {}

    public static boolean apply(PatternEncodingTermMenu menu, ServerLevel level, ItemStack nativePattern) {
        if (!nativePattern.has(AEComponents.ENCODED_PROCESSING_PATTERN)
                || !ModList.get().isLoaded("data_energistics")) return true;
        try {
            var input = menu.getClass().getMethod("data_energistics$getProcessingInputModes");
            var output = menu.getClass().getMethod("data_energistics$getProcessingOutputModes");
            String inputs = (String) input.invoke(menu);
            String outputs = (String) output.invoke(menu);
            if (inputs.isEmpty() && outputs.isEmpty()) return true;
            var matching = Class.forName("com.fish_dan_.data_energistics.common.crafting.pattern.matching.EncodedPatternMatching");
            return Boolean.TRUE.equals(matching.getMethod("apply", ServerLevel.class, ItemStack.class, String.class, String.class)
                    .invoke(null, level, nativePattern, inputs, outputs));
        } catch (NoSuchMethodException absent) {
            // Older versions without the matching UI can still encode exact patterns.
            return !hasModeControls(menu);
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            // Do not consume the blank or silently weaken a rule on an incompatible API.
            return false;
        }
    }

    private static boolean hasModeControls(PatternEncodingTermMenu menu) {
        return java.util.Arrays.stream(menu.getClass().getMethods())
                .anyMatch(method -> method.getName().equals("data_energistics$getProcessingInputModes"));
    }
}
