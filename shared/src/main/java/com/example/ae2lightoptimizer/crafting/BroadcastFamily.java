package com.example.ae2lightoptimizer.crafting;

import java.util.Locale;

/** Match capabilities, never translated names or the patterns currently advertised by a busy machine. */
public enum BroadcastFamily {
    STANDARD, ADVANCED, FACTORY, VIRTUAL, ASSEMBLER, STARWEB, EMBEDDED, REGISTERED, DEDICATED, UNKNOWN;

    public enum Recipe { CRAFT, ASSEMBLY, PROCESS, ADVANCED, FACTORY, VIRTUAL, UNKNOWN }

    public String key() { return name().toLowerCase(Locale.ROOT); }

    public static BroadcastFamily saved(String name) {
        for (var value : values()) if (value.name().equals(name)) return value;
        return UNKNOWN;
    }

    public boolean accepts(Recipe recipe) {
        return switch (this) {
            case STANDARD -> recipe == Recipe.CRAFT || recipe == Recipe.ASSEMBLY || recipe == Recipe.PROCESS;
            case ASSEMBLER -> recipe == Recipe.CRAFT || recipe == Recipe.ASSEMBLY;
            case EMBEDDED, REGISTERED, DEDICATED -> recipe == Recipe.PROCESS;
            case STARWEB -> recipe == Recipe.CRAFT;
            case ADVANCED -> recipe == Recipe.CRAFT || recipe == Recipe.ASSEMBLY
                    || recipe == Recipe.PROCESS || recipe == Recipe.ADVANCED;
            case FACTORY -> recipe == Recipe.FACTORY;
            case VIRTUAL -> recipe == Recipe.VIRTUAL;
            case UNKNOWN -> false;
        };
    }

    /** Before the first binding, retain all families that can execute every stored recipe. */
    public static int candidates(Recipe recipe) {
        int mask = 0;
        for (var family : values()) if (family.accepts(recipe)) mask |= family.bit();
        return mask;
    }

    public int bit() { return this == UNKNOWN ? 0 : 1 << ordinal(); }

    public boolean canJoin(BroadcastFamily lock, boolean empty, int recipes) {
        return (empty || this == lock) && (recipes & bit()) != 0;
    }

    public static Recipe recipe(String type) {
        return switch (type) {
            case "appeng.crafting.pattern.AECraftingPattern",
                 "com.extendedae_plus.api.crafting.ScaledMolecularAssemblerPattern",
                 "com.extendedae_plus.util.crafting.StrictMolecularAssemblerPattern" -> Recipe.CRAFT;
            case "appeng.crafting.pattern.AESmithingTablePattern",
                 "appeng.crafting.pattern.AEStonecuttingPattern" -> Recipe.ASSEMBLY;
            case "appeng.crafting.pattern.AEProcessingPattern",
                 "com.extendedae_plus.api.crafting.ScaledProcessingPattern",
                 "cn.dancingsnow.neoecoae.crafting.ECOComponentInsensitiveProcessingPattern",
                 "cn.dancingsnow.neoecoae.grid.crafting.pattern.ECOComponentInsensitiveProcessingPattern" -> Recipe.PROCESS;
            case "net.pedroksl.advanced_ae.common.patterns.AdvProcessingPattern",
                 "com.extendedae_plus.api.crafting.ScaledProcessingPatternAdv",
                 "cn.dancingsnow.neoecoae.integration.advanced_ae.ECOAdvancedAEPatternScaling$ScaledAdvancedPattern",
                 "cn.dancingsnow.neoecoae.compat.advanced_ae.ECOAdvancedAEPatternScaling$ScaledAdvancedPattern" -> Recipe.ADVANCED;
            case "dev.ae2virtualexecutor.content.VirtualPattern" -> Recipe.VIRTUAL;
            case "com.example.ae2lightoptimizer.factory.FactoryPatternDetails" -> Recipe.FACTORY;
            default -> Recipe.UNKNOWN;
        };
    }

    public boolean needsMachineId() { return this == EMBEDDED || this == REGISTERED || this == DEDICATED; }

    public boolean allowsBorrow() { return this != UNKNOWN; }

    public static BroadcastFamily provider(String type) {
        if (type.startsWith("io.github.shenfnx.mekanismae.block.entity.")) return EMBEDDED;
        if (type.startsWith("com.beipuo.mekenergistics.blockentity.")) return REGISTERED;
        return switch (type) {
            case "appeng.blockentity.crafting.PatternProviderBlockEntity",
                 "appeng.parts.crafting.PatternProviderPart",
                 "com.glodblock.github.extendedae.common.tileentities.TileExPatternProvider",
                 "com.glodblock.github.extendedae.common.parts.PartExPatternProvider",
                 "com.moakiee.ae2lt.blockentity.OverloadedPatternProviderBlockEntity",
                 "com.moakiee.ae2lt.blockentity.ExtendedOverloadedPatternProviderBlockEntity",
                 "com.moakiee.ae2lt.blockentity.PigmeePatternProviderBlockEntity",
                 "com.fish_dan_.data_energistics.common.blockentity.patternprovider.AdaptivePatternProviderBlockEntity",
                 "com.fish_dan_.data_energistics.common.part.patternprovider.AdaptivePatternProviderPart",
                 "io.github.lounode.ae2cs.common.block.entity.SimplePatternProviderBlockEntity",
                 "io.github.lounode.ae2cs.common.block.entity.ResonatingPatternProviderBlockEntity",
                 "io.github.lounode.ae2cs.common.block.entity.MeteoritePatternProviderBlockEntity",
                 "io.github.lounode.ae2cs.common.me.part.SimplePatternProviderPart",
                 "io.github.lounode.ae2cs.common.me.part.ResonatingPatternProviderPart",
                 "io.github.lounode.ae2cs.common.me.part.MeteoritePatternProviderPart",
                 "io.github.lounode.ae2cs.common.block.entity.MirrorPatternProviderBlockEntity",
                 "io.github.lounode.ae2cs.common.me.part.MirrorPatternProviderPart",
                 "io.github.lounode.ae2cs.common.block.entity.IntegratedInterfaceBlockEntity",
                 "io.github.lounode.ae2cs.common.me.part.IntegratedInterfacePart",
                 "com.extendedae_plus.content.ae2.MirrorPatternProviderBlockEntity",
                 "com.fish_dan_.data_energistics.common.blockentity.patternprovider.DigitalPackagedPatternProviderBlockEntity",
                 "cn.dancingsnow.neoecoprototype.blockentity.trinity.SimplifyTrinityCraftingModuleBlockEntity",
                 "cn.dancingsnow.neoecoprototype.part.SimplifyPatternProviderPart",
                 "cn.dancingsnow.neoecoprototype.blockentity.crafting.SimplifyPatternProviderBlockEntity",
                 "com.atir.molecularmanipulator.blockentity.MolecularAutoCrafterBlockEntity" -> STANDARD;
            case "net.pedroksl.advanced_ae.common.logic.AdvPatternProviderLogic",
                 "net.pedroksl.advanced_ae.common.entities.AdvPatternProviderEntity",
                 "net.pedroksl.advanced_ae.common.entities.SmallAdvPatternProviderEntity",
                 "net.pedroksl.advanced_ae.common.parts.AdvPatternProviderPart",
                 "net.pedroksl.advanced_ae.common.parts.SmallAdvPatternProviderPart" -> ADVANCED;
            case "com.example.ae2lightoptimizer.factory.FactoryBlockEntity" -> FACTORY;
            case "com.glodblock.github.extendedae.common.tileentities.matrix.TileAssemblerMatrixPattern",
                 "cn.dancingsnow.neoecoae.blocks.entity.crafting.ECOCraftingPatternBusBlockEntity",
                 "cn.dancingsnow.neoecoprototype.blockentity.crafting.SimplifyCraftingPatternBusBlockEntity",
                 "com.moakiee.ae2lt.blockentity.MatrixPatternStorageBlockEntity",
                 "com.extendedae_plus.content.matrix.PatternCorePlusBlockEntity",
                 "com.extendedae_plus.content.matrix.HybridCoreBlockEntity",
                 "com.extendedae_plus.content.matrix.supermatrix.SuperAssemblerMatrixBlockEntity",
                 "com.extendedae_plus.content.matrix.supermatrix.SuperAssemblerMatrixFrameBlockEntity",
                 "com.extendedae_plus.content.matrix.supermatrix.SuperAssemblerMatrixWallBlockEntity",
                 "com.atir.molecularmanipulator.blockentity.MolecularCenterBlockEntity",
                 "com.atir.molecularmanipulator.blockentity.MolecularManipulatorBlockEntity" -> ASSEMBLER;
            case "cn.dancingsnow.neoecoae.blocks.entity.ECOLargeIntegratedWorkingStationInterfaceBlockEntity",
                 "com.atir.molecularmanipulator.blockentity.MatterFabricationPatternAssemblyBlockEntity",
                 "com.appliedmoremachines.FactoryControllerBlockEntity",
                 "com.appliedmoremachines.ReactorControllerBlockEntity",
                 "com.appliedmoremachines.factory.FactoryCraftingProvider",
                 "com.appliedmoremachines.reactor.ReactorCraftingProvider" -> DEDICATED;
            default -> UNKNOWN;
        };
    }
}
