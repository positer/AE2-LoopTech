package com.example.ae2hubprobe;

import com.example.ae2lightoptimizer.Ae2LightOptimizer;
import com.example.ae2lightoptimizer.storage.PortableLoopStorageCellItem;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Reads the real creative-tab display and search entries after the native rebuild. */
final class HubCreativeTabProbe {
    static void capture(Minecraft client, Path evidence) {
        var level = client.level;
        CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), true, level.registryAccess());
        var tab = Ae2LightOptimizer.AE2_LIGHTOPTIMIZER_TAB.get();
        var report = new LinkedHashMap<String, Object>();
        report.put("loaded_mods", ModList.get().getMods().stream()
                .map(mod -> mod.getModId() + "@" + mod.getVersion()).sorted().toList());
        report.put("icon", describe(List.of(tab.getIconItem())).getFirst());
        report.put("display", describe(tab.getDisplayItems()));
        report.put("search", describe(tab.getSearchTabDisplayItems()));
        try {
            Files.writeString(evidence.resolve("creative-tab.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(report));
        } catch (IOException error) {
            throw new IllegalStateException("Could not write the creative-tab readback", error);
        }
    }

    private static List<Map<String, Object>> describe(Collection<ItemStack> stacks) {
        return stacks.stream().map(stack -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            entry.put("count", stack.getCount());
            if (stack.getItem() instanceof PortableLoopStorageCellItem cell) {
                entry.put("ae", cell.getAECurrentPower(stack));
                entry.put("max_ae", cell.getAEMaxPower(stack));
            }
            return entry;
        }).toList();
    }

    private HubCreativeTabProbe() {}
}

