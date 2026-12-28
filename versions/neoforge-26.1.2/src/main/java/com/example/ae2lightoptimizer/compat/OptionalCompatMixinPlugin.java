package com.example.ae2lightoptimizer.compat;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Check optional addon classes without loading their classes ahead of the mixin transformer. */
public final class OptionalCompatMixinPlugin implements IMixinConfigPlugin {
    private static final List<String> OPTIONAL_NAMESPACES = List.of(
            "com.extendedae_plus.", "com.moakiee.", "com.glodblock.", "com.lowdragmc.", "com.sorrowmist.",
            "com.fish_dan_.", "net.pedroksl.", "cn.dancingsnow.", "io.github.lounode.", "guideme.");

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }

    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith(".TransformCategoryDisplayMixin")) {
            return present("mezz.jei.api.IModPlugin")
                    && present(targetClassName)
                    && hasFields(targetClassName,
                            "val$recipe:Lappeng/recipes/transform/TransformRecipe;",
                            "val$yOffset:I");
        }
        // acceptTargets sees active injections, including third-party names unknown at build time.
        if (OPTIONAL_NAMESPACES.stream().noneMatch(targetClassName::startsWith)) return true;
        if (mixinClassName.endsWith(".ThunderboltBorrowedCapacityMixin")
                && !present("com.moakiee.thunderbolt.core.channel.HighCapacityChannelSupport")) return false;
        if (!present(targetClassName)) return false;

        // These optional mixins reference private fields directly. Injection require=0 cannot guard a missing shadow.
        String name = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        return switch (name) {
            case "FactoryInductionTickerMixin" -> hasFields(targetClassName, "host:Ljava/lang/Object;");
            case "HubExtendedAssemblerThreadMixin" -> hasFields(targetClassName,
                    "host:Lappeng/blockentity/AEBaseBlockEntity;", "myPattern:Lnet/minecraft/world/item/ItemStack;");
            case "HubSelfAssemblerRateMixin" -> hasFields(targetClassName, "maxWorksInRound:I");
            default -> true;
        };
    }

    private static String resource(String name) {
        return name.replace('.', '/') + ".class";
    }

    private static boolean present(String name) {
        return OptionalCompatMixinPlugin.class.getClassLoader().getResource(resource(name)) != null;
    }

    private static boolean hasFields(String target, String... fields) {
        try (var input = OptionalCompatMixinPlugin.class.getClassLoader().getResourceAsStream(resource(target))) {
            if (input == null) return false;
            var metadata = new ClassNode();
            new ClassReader(input).accept(metadata, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            for (var field : fields) {
                if (metadata.fields.stream().noneMatch(candidate -> field.equals(candidate.name + ":" + candidate.desc))) {
                    return false;
                }
            }
            return true;
        } catch (IOException | IllegalArgumentException unreadable) {
            return false;
        }
    }

    // At this point all regular configs have registered their targets, irrespective of
    // their priority. Remove only our own entries, before any of the hooks can apply.
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
        var amount = Set.of("appeng.menu.me.crafting.CraftAmountMenu",
                "appeng.client.gui.me.crafting.CraftAmountScreen",
                "appeng.client.gui.widgets.NumberEntryWidget");
        if (otherTargets.stream().anyMatch(amount::contains)) myTargets.removeAll(amount);
    }
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
