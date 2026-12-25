package com.example.ae2lightoptimizer.hub.addon.ae2mm;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IManagedGridNode;
import appeng.api.stacks.AEItemKey;
import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.addon.ae2mm.Ae2mmLayout.DisplayHint;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/** One-shot reflection binding for AE2MM 1.7. Zero compile-time third-party dependency. */
final class Ae2mmApi {
    private static Class<?> cls(String fqcn) throws ClassNotFoundException {
        return Class.forName(fqcn, false, Ae2mmApi.class.getClassLoader());
    }

    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        for (Class<?> cur = type; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            try {
                var f = cur.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }

    private static Method method(Class<?> type, String name, Class<?>... params) throws ReflectiveOperationException {
        for (Class<?> cur = type; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            try {
                var m = cur.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
            }
        }
        var m = type.getMethod(name, params);
        m.setAccessible(true);
        return m;
    }

    final Class<?> factoryControllerClass = cls("com.appliedmoremachines.FactoryControllerBlockEntity");
    final Class<?> factoryPatternClass = cls("com.appliedmoremachines.FactoryPatternBlockEntity");
    final Class<?> factoryFormationClass = cls("com.appliedmoremachines.factory.FactoryFormation");
    final Class<?> factoryStructureClass = cls("com.appliedmoremachines.factory.FactoryStructure");
    final Class<?> factoryUpgradeEnum = cls("com.appliedmoremachines.factory.FactoryStructure$Upgrade");
    final Class<?> factoryStructuresClass = cls("com.appliedmoremachines.factory.FactoryStructures");
    final Class<?> factoryProcessorClass = cls("com.appliedmoremachines.factory.FactoryProcessor");
    final Class<?> factoryRecipesClass = cls("com.appliedmoremachines.factory.FactoryRecipes");
    final Class<?> factoryMatchClass = cls("com.appliedmoremachines.factory.FactoryRecipes$Match");
    final Class<?> factoryUpgradeCardsClass = cls("com.appliedmoremachines.FactoryUpgradeCards");
    final Class<?> factoryTierEnum = cls("com.appliedmoremachines.factory.FactoryMachineTiers$Tier");
    final Class<?> machineSettingsClass = cls("com.appliedmoremachines.MachineSettings");

    final Class<?> reactorControllerClass = cls("com.appliedmoremachines.ReactorControllerBlockEntity");
    final Class<?> reactorPatternClass = cls("com.appliedmoremachines.ReactorPatternBlockEntity");
    final Class<?> reactorFormationClass = cls("com.appliedmoremachines.reactor.ReactorFormation");
    final Class<?> reactorStructureClass = cls("com.appliedmoremachines.reactor.ReactorStructure");
    final Class<?> reactorStructuresClass = cls("com.appliedmoremachines.reactor.ReactorStructures");
    final Class<?> reactorProcessorClass = cls("com.appliedmoremachines.reactor.ReactorProcessor");
    final Class<?> reactorRecipesClass = cls("com.appliedmoremachines.reactor.ReactorRecipes");

    final Class<?> displayClass = cls("com.appliedmoremachines.MultiblockDisplayBlockEntity");
    final Class<?> displayBlockClass = cls("com.appliedmoremachines.MultiblockDisplayBlock");
    final Class<?> roleEnum = cls("com.appliedmoremachines.MultiblockDisplayBlockEntity$Role");
    final Class<?> energyFormationClass = cls("com.appliedmoremachines.structure.EnergyHubFormation");
    final Class<?> energyDataClass = cls("com.appliedmoremachines.power.EnergyHubData");
    final Class<?> towerFormationClass = cls("com.appliedmoremachines.structure.ImmersiveTowerFormation");
    final Class<?> mysticFormationClass = cls("com.appliedmoremachines.structure.MysticProjectionFormation");
    final Class<?> unlocksClass = cls("com.appliedmoremachines.structure.StructureUnlocks");
    final Class<?> unlockEnum = cls("com.appliedmoremachines.structure.StructureUnlocks$Structure");
    final Class<?> occultismRecipesClass = cls("com.appliedmoremachines.occultism.OccultismRecipes");
    final Class<?> chunksClass = cls("com.appliedmoremachines.structure.MultiblockChunks");
    final Class<?> clockClass = cls("com.appliedmoremachines.structure.StructureCheckClock");
    final Class<?> projectionMetricsClass = cls("com.appliedmoremachines.MultiblockDisplayBlockEntity$ProjectionMetrics");

    final Constructor<?> factoryFormationCtor = factoryFormationClass.getConstructor(BlockPos.class, int.class);
    final Method factoryFormationPos = method(factoryFormationClass, "position", BlockPos.class);
    final Method factoryGetFormation = method(factoryControllerClass, "formation");
    final Method factorySetFormation = method(factoryControllerClass, "setFormation", factoryFormationClass);
    final Method factoryIsFormed = method(factoryControllerClass, "isFormed");
    final Method factoryGetCheck = method(factoryControllerClass, "structureCheck");
    final Method factoryGetProcessor = method(factoryControllerClass, "processor");
    final Method factoryGetMainNode = method(factoryControllerClass, "getMainNode");
    final Method factoryGetUpgrade = method(factoryControllerClass, "getUpgrade", int.class);
    final Method factoryIsCreativeCard = method(factoryUpgradeCardsClass, "isCreativeCard", ItemStack.class);
    final Method factoryFilterInstalled = method(factoryUpgradeCardsClass, "filterInstalled", factoryControllerClass);
    final Method factoryPatternSetFormed = method(factoryPatternClass, "setStructureFormed", boolean.class);
    final Method factoryPatternUpdateIllegal = method(factoryPatternClass, "updateIllegalPatterns", Set.class);
    final Method factoryPatternSize = method(factoryPatternClass, "getContainerSize");
    final Method factoryPatternItem = method(factoryPatternClass, "getItem", int.class);

    final Method factoryDef = method(factoryStructureClass, "definition");
    final Method factoryControllerOffsets = method(factoryStructureClass, "controllerOffsets");
    final Method factoryPatternOffsets = method(factoryStructureClass, "patternOffsets");
    final Method factoryMachineCells = method(factoryStructureClass, "machineCells");
    final Method factoryCellBlock = method(cls("com.appliedmoremachines.factory.FactoryStructure$Cell"), "block");
    final Method factoryStructuresEnabled = method(factoryStructuresClass, "enabled");
    final Method factoryRecipesGen = method(factoryRecipesClass, "generation");
    final Method factoryChemicalsAvailable = method(factoryRecipesClass, "chemicalsAvailable");
    final Method factoryRecipesMatch = method(factoryRecipesClass, "match",
            Level.class, Set.class, IPatternDetails.class, Map.class, boolean.class, boolean.class);
    final Method factoryMatchBulk = method(factoryMatchClass, "parallelMultiplier");
    final Method settingsServer = method(machineSettingsClass, "server");
    final Method settingsExtras = method(settingsServer.getReturnType(), "extras");
    final Method factoryRefresh = method(factoryProcessorClass, "refresh", factoryControllerClass);
    final Method factoryHost = method(factoryProcessorClass, "host", factoryControllerClass);
    final Method factoryQueueUpdates = method(factoryProcessorClass, "queueProviderUpdates", factoryControllerClass);

    final Field fpAvailable = field(factoryProcessorClass, "available");
    final Field fpIllegalPatterns = field(factoryProcessorClass, "illegalPatterns");
    final Field fpMachines = field(factoryProcessorClass, "machines");
    final Field fpInstalled = field(factoryProcessorClass, "installed");
    final Field fpAdvertisedHost = field(factoryProcessorClass, "advertisedHost");
    final Field fpPendingUpdates = field(factoryProcessorClass, "pendingProviderUpdates");
    final Field fpRefreshed = field(factoryProcessorClass, "refreshed");
    final Field fpGeneration = field(factoryProcessorClass, "generation");
    final Field fpLoadedRecipes = field(factoryProcessorClass, "loadedRecipes");
    final Field fpMatches = field(factoryProcessorClass, "matches");
    final Field fpBulkKinds = field(factoryProcessorClass, "bulkRecipeKinds");
    final Field fpIllegal = field(factoryProcessorClass, "illegal");
    final Field fpChemicalPaused = field(factoryProcessorClass, "chemicalPaused");
    final Field fpValidationReq = field(factoryProcessorClass, "validationRequired");
    final Field fpHeavyWater = field(factoryProcessorClass, "heavyWaterFilterEnabled");

    final Object[] factoryTierValues = (Object[]) factoryTierEnum.getMethod("values").invoke(null);
    final Object factoryTierUltimate = Enum.valueOf(enumClass(factoryTierEnum), "ULTIMATE");
    final Method factoryTierPaymentBit = method(factoryTierEnum, "paymentBit");

    final Map<String, Object> upgradeByName = new HashMap<>();
    final Map<String, ResourceLocation> upgradeMachineId = new HashMap<>();
    final Map<String, Integer> upgradeBit = new HashMap<>();
    final Set<ResourceLocation> baseFactoryMachines;

    final Constructor<?> reactorFormationCtor = reactorFormationClass.getConstructor(BlockPos.class, int.class);
    final Method reactorFormationPos = method(reactorFormationClass, "position", BlockPos.class);
    final Method reactorGetFormation = method(reactorControllerClass, "formation");
    final Method reactorSetFormation = method(reactorControllerClass, "setFormation", reactorFormationClass);
    final Method reactorIsFormed = method(reactorControllerClass, "isFormed");
    final Method reactorGetCheck = method(reactorControllerClass, "structureCheck");
    final Method reactorGetProcessor = method(reactorControllerClass, "processor");
    final Method reactorGetMainNode = method(reactorControllerClass, "getMainNode");
    final Method reactorPatternMainNode = method(reactorPatternClass, "getMainNode");
    final Method reactorPatternSize = method(reactorPatternClass, "getContainerSize");
    final Method reactorPatternItem = method(reactorPatternClass, "getItem", int.class);
    final Method reactorPatternUpdateIllegal = method(reactorPatternClass, "updateIllegalPatterns", reactorFormationClass, Set.class);
    final Method reactorDef = method(reactorStructureClass, "definition");
    final Method reactorBlockTypes = method(reactorStructureClass, "blockTypes");
    final Method reactorControllerOffsets = method(reactorStructureClass, "controllerOffsets");
    final Method reactorPatternOffsets = method(reactorStructureClass, "patternOffsets");
    final Method reactorStructuresEnabled = method(reactorStructuresClass, "enabled");
    final Method reactorRecipesGen = method(reactorRecipesClass, "generation");
    final Method reactorRecipesMatch = method(reactorRecipesClass, "match", Level.class, Set.class, IPatternDetails.class, Map.class);
    final Method reactorRefresh = method(reactorProcessorClass, "refresh", reactorControllerClass);
    final Method reactorQueueUpdates = method(reactorProcessorClass, "queueProviderUpdates", reactorControllerClass);

    final Field rpAvailable = field(reactorProcessorClass, "available");
    final Field rpMachines = field(reactorProcessorClass, "machines");
    final Field rpInstalled = field(reactorProcessorClass, "installed");
    final Field rpAdvertisedHost = field(reactorProcessorClass, "advertisedHost");
    final Field rpPendingUpdates = field(reactorProcessorClass, "pendingProviderUpdates");
    final Field rpRefreshed = field(reactorProcessorClass, "refreshed");
    final Field rpGeneration = field(reactorProcessorClass, "generation");
    final Field rpLoadedRecipes = field(reactorProcessorClass, "loadedRecipes");
    final Field rpIllegalPatterns = field(reactorProcessorClass, "illegalPatterns");
    final Field rpMatches = field(reactorProcessorClass, "matches");
    final Field rpBulkKinds = field(reactorProcessorClass, "bulkRecipeKinds");
    final Field rpIllegal = field(reactorProcessorClass, "illegal");
    final Field rpChemicalPaused = field(reactorProcessorClass, "chemicalPaused");
    final Field rpValidationReq = field(reactorProcessorClass, "validationRequired");

    final Method displayRole = method(displayClass, "role");
    final Method displayFormed = method(displayClass, "formed");
    final Method displayOwner = method(displayClass, "energyOwner");
    final Method displayFormationOwner = method(displayClass, "formationOwner");
    final Method displayEnergySelected = method(displayClass, "energyHubSelected");
    final Method displayTowerSelected = method(displayClass, "immersiveTowerSelected");
    final Method displaySelected = method(displayClass, "selected");
    final Method displayMysticFormation = method(displayClass, "formation");
    final Method displayEnergyFormation = method(displayClass, "energyHub");
    final Method displayTowerFormation = method(displayClass, "immersiveTower");
    final Method displayUpdateMystic = method(displayClass, "updateFormation", mysticFormationClass, int.class, boolean.class, long.class);
    final Method displayUpdateTower = method(displayClass, "updateImmersiveTower", towerFormationClass, int.class, boolean.class, long.class);
    final Method displayUpdateEnergy = method(displayClass, "updateEnergyHub", energyFormationClass, BlockPos.class, boolean.class, long.class);
    final Method displayProjectionItems = method(displayClass, "projectionItems");
    final Field displayProjectionItemsField = field(displayClass, "projectionItems");
    final DirectionProperty displayFacing = (DirectionProperty) displayBlockClass.getField("FACING").get(null);

    final Object roleNone = Enum.valueOf(enumClass(roleEnum), "NONE");
    final Object roleMysticCtrl = Enum.valueOf(enumClass(roleEnum), "CONTROLLER");
    final Object roleMysticPat = Enum.valueOf(enumClass(roleEnum), "PATTERN");
    final Object roleMysticSlot = Enum.valueOf(enumClass(roleEnum), "PROJECTION_SLOT");
    final Object roleEnergyCtrl = Enum.valueOf(enumClass(roleEnum), "ENERGY_HUB_CONTROLLER");
    final Object roleEnergyUp = Enum.valueOf(enumClass(roleEnum), "ENERGY_HUB_UPGRADE");
    final Object roleTowerCtrl = Enum.valueOf(enumClass(roleEnum), "IMMERSIVE_TOWER_CONTROLLER");
    final Object roleTowerPat = Enum.valueOf(enumClass(roleEnum), "IMMERSIVE_TOWER_PATTERN");

    final Method energyAt = method(energyFormationClass, "at", BlockPos.class, Direction.class);
    final BlockPos energyAnchorOffset = (BlockPos) energyFormationClass.getField("ANCHOR").get(null);
    final BlockPos energyUpgradeOffset = (BlockPos) energyFormationClass.getField("UPGRADE").get(null);
    @SuppressWarnings("unchecked")
    final List<BlockPos> energyScreens = (List<BlockPos>) energyFormationClass.getField("SCREENS").get(null);
    final Method energyPosition = method(energyFormationClass, "position", BlockPos.class);
    final Method energyDataGet = method(energyDataClass, "get", ServerLevel.class, UUID.class);
    final Method energyDataClaim = method(energyDataClass, "claim", ServerLevel.class, BlockPos.class);
    final Method energyDataOwns = method(energyDataClass, "owns", ServerLevel.class, BlockPos.class);
    final Method energyDataVacant = method(energyDataClass, "vacant");

    final Method towerAt = method(towerFormationClass, "at", BlockPos.class, Direction.class);
    @SuppressWarnings("unchecked")
    final List<BlockPos> towerScreens = (List<BlockPos>) towerFormationClass.getField("SCREENS").get(null);
    final Method towerScreen = method(towerFormationClass, "screen", int.class);

    final Method mysticAt = method(mysticFormationClass, "at", BlockPos.class, Direction.class, int.class);
    @SuppressWarnings("unchecked")
    final List<BlockPos> mysticScreens = (List<BlockPos>) mysticFormationClass.getField("SCREENS").get(null);
    final Method mysticScreen = method(mysticFormationClass, "screen", int.class);

    final Method unlocksAllowed = method(unlocksClass, "allowed", ServerLevel.class, UUID.class, unlockEnum);
    final Object unlockMystic = Enum.valueOf(enumClass(unlockEnum), "MYSTIC");
    final Object unlockEnergy = Enum.valueOf(enumClass(unlockEnum), "ENERGY");
    final Object unlockTower = Enum.valueOf(enumClass(unlockEnum), "TOWER");
    final Method occultismLoaded = method(occultismRecipesClass, "loaded");

    final Method chunksFactory = method(chunksClass, "factory", Level.class, factoryFormationClass, factoryFormationClass);
    final Method chunksReactor = method(chunksClass, "reactor", Level.class, reactorFormationClass, reactorFormationClass);
    final Method chunksEnergyHub = method(chunksClass, "energyHub", ServerLevel.class, energyFormationClass);
    final Method chunksTower = method(chunksClass, "immersiveTower", ServerLevel.class, towerFormationClass);
    final Method chunksRemoveFactory = method(chunksClass, "removeFactoryController", Level.class, BlockPos.class, factoryFormationClass);
    final Method chunksRemoveReactor = method(chunksClass, "removeReactorController", Level.class, BlockPos.class, reactorFormationClass);
    final Method chunksRemoveEnergy = method(chunksClass, "removeEnergyHub", ServerLevel.class, BlockPos.class);
    final Method chunksRemoveTower = method(chunksClass, "removeImmersiveTower", ServerLevel.class, BlockPos.class);

    final Method clockChecked = method(clockClass, "checked", long.class);
    final Constructor<?> metricsCtor = projectionMetricsClass.getDeclaredConstructor(int.class, int.class);
    final Method upgradeRuleAllowed = resolveOptionalMethod(
            "com.appliedmoremachines.production.MachineUpgradeRules", "allowed",
            Level.class, String.class, ItemStack.class);
    final Method upgradeCardType = resolveOptionalMethod(
            "com.appliedmoremachines.FactoryUpgradeCards", "type", ItemStack.class);

    private static Method resolveOptionalMethod(String className, String methodName, Class<?>... params) {
        try {
            var m = cls(className).getDeclaredMethod(methodName, params);
            m.setAccessible(true);
            return m;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    Ae2mmApi() throws ReflectiveOperationException {
        metricsCtor.setAccessible(true);
        Field machineField = factoryUpgradeEnum.getField("machine");
        Method bitMethod = factoryUpgradeEnum.getMethod("bit");
        for (Object constant : factoryUpgradeEnum.getEnumConstants()) {
            String name = ((Enum<?>) constant).name();
            upgradeByName.put(name, constant);
            upgradeMachineId.put(name, (ResourceLocation) machineField.get(constant));
            upgradeBit.put(name, (Integer) bitMethod.invoke(constant));
        }
        Set<ResourceLocation> baseMachines = new LinkedHashSet<>();
        Object def = factoryDef.invoke(null);
        List<?> cells = (List<?>) factoryMachineCells.invoke(def);
        for (Object cell : cells) {
            baseMachines.add((ResourceLocation) factoryCellBlock.invoke(cell));
        }
        baseFactoryMachines = Set.copyOf(baseMachines);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Class<Enum> enumClass(Class<?> cls) {
        return (Class<Enum>) cls;
    }

    boolean reactorEnabled() {
        try {
            return Boolean.TRUE.equals(reactorStructuresEnabled.invoke(null));
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    boolean factoryEnabled() {
        try {
            return Boolean.TRUE.equals(factoryStructuresEnabled.invoke(null));
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    boolean isOccultismLoaded() {
        try {
            return Boolean.TRUE.equals(occultismLoaded.invoke(null));
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    DisplayHint displayHint(BlockEntity be) {
        try {
            Object role = displayRole.invoke(be);
            if (role == roleEnergyCtrl) return DisplayHint.ENERGY_CONTROLLER;
            if (role == roleEnergyUp) return DisplayHint.ENERGY_UPGRADE;
            if (role == roleTowerCtrl) return DisplayHint.TOWER_CONTROLLER;
            if (role == roleTowerPat) return DisplayHint.TOWER_PATTERN;
            if (role == roleMysticCtrl) return DisplayHint.MYSTIC_CONTROLLER;
            if (role == roleMysticSlot) return DisplayHint.MYSTIC_PROJECTION;
            if (role == roleMysticPat) return DisplayHint.MYSTIC_PATTERN;
            if (Boolean.TRUE.equals(displayEnergySelected.invoke(be))) return DisplayHint.ENERGY_CONTROLLER;
            if (Boolean.TRUE.equals(displayTowerSelected.invoke(be))) return DisplayHint.TOWER_CONTROLLER;
            if (Boolean.TRUE.equals(displaySelected.invoke(be))) return DisplayHint.MYSTIC_CONTROLLER;
            return DisplayHint.NONE;
        } catch (ReflectiveOperationException e) {
            return DisplayHint.NONE;
        }
    }

    UUID displayOwner(BlockEntity be) {
        try {
            UUID owner = (UUID) displayOwner.invoke(be);
            return owner != null ? owner : (UUID) displayFormationOwner.invoke(be);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    boolean energyAllowed(ServerLevel level, BlockEntity be, UUID owner) {
        try {
            if (owner == null) return false;
            if (!Boolean.TRUE.equals(unlocksAllowed.invoke(null, level, owner, unlockEnergy))) return false;
            Object data = energyDataGet.invoke(null, level, owner);
            return Boolean.TRUE.equals(energyDataVacant.invoke(data))
                    || Boolean.TRUE.equals(energyDataOwns.invoke(data, level, be.getBlockPos()));
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    boolean towerAllowed(ServerLevel level, UUID owner) {
        try {
            return Boolean.TRUE.equals(unlocksAllowed.invoke(null, level, owner, unlockTower));
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    boolean mysticAllowed(ServerLevel level, UUID owner) {
        try {
            return isOccultismLoaded() && Boolean.TRUE.equals(unlocksAllowed.invoke(null, level, owner, unlockMystic));
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    boolean availableFactory(ServerLevel level, BlockEntity be, HubStructure hub) {
        try {
            Object formation = factoryGetFormation.invoke(be);
            if (formation == null) return true;
            Object def = factoryDef.invoke(null);
            for (Object off : (List<?>) factoryControllerOffsets.invoke(def)) {
                BlockPos pos = (BlockPos) factoryFormationPos.invoke(formation, off);
                if (!hub.contains(pos) && level.hasChunkAt(pos) && factoryControllerClass.isInstance(level.getBlockEntity(pos))) {
                    return false;
                }
            }
            for (Object off : (List<?>) factoryPatternOffsets.invoke(def)) {
                BlockPos pos = (BlockPos) factoryFormationPos.invoke(formation, off);
                if (!hub.contains(pos) && level.hasChunkAt(pos) && factoryPatternClass.isInstance(level.getBlockEntity(pos))) {
                    return false;
                }
            }
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    boolean availableReactor(ServerLevel level, BlockEntity be, HubStructure hub) {
        try {
            Object formation = reactorGetFormation.invoke(be);
            if (formation == null) return true;
            Object def = reactorDef.invoke(null);
            for (Object off : (List<?>) reactorControllerOffsets.invoke(def)) {
                BlockPos pos = (BlockPos) reactorFormationPos.invoke(formation, off);
                if (!hub.contains(pos) && level.hasChunkAt(pos) && reactorControllerClass.isInstance(level.getBlockEntity(pos))) {
                    return false;
                }
            }
            for (Object off : (List<?>) reactorPatternOffsets.invoke(def)) {
                BlockPos pos = (BlockPos) reactorFormationPos.invoke(formation, off);
                if (!hub.contains(pos) && level.hasChunkAt(pos) && reactorPatternClass.isInstance(level.getBlockEntity(pos))) {
                    return false;
                }
            }
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    boolean availableDisplay(ServerLevel level, BlockEntity be, HubStructure hub) {
        try {
            if (!Boolean.TRUE.equals(displayFormed.invoke(be))) return true;
            Object energy = displayEnergyFormation.invoke(be);
            if (energy != null) {
                for (BlockPos off : energyScreens) {
                    BlockPos pos = (BlockPos) energyPosition.invoke(energy, off);
                    if (!hub.contains(pos) && level.hasChunkAt(pos) && displayClass.isInstance(level.getBlockEntity(pos))) {
                        return false;
                    }
                }
            }
            Object tower = displayTowerFormation.invoke(be);
            if (tower != null) {
                for (int i = 0; i < towerScreens.size(); i++) {
                    BlockPos pos = (BlockPos) towerScreen.invoke(tower, i);
                    if (!hub.contains(pos) && level.hasChunkAt(pos) && displayClass.isInstance(level.getBlockEntity(pos))) {
                        return false;
                    }
                }
            }
            Object mystic = displayMysticFormation.invoke(be);
            if (mystic != null) {
                for (int i = 0; i < mysticScreens.size(); i++) {
                    BlockPos pos = (BlockPos) mysticScreen.invoke(mystic, i);
                    if (!hub.contains(pos) && level.hasChunkAt(pos) && displayClass.isInstance(level.getBlockEntity(pos))) {
                        return false;
                    }
                }
            }
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    Object resolveActiveHost(List<BlockEntity> controllers, Method mainNodeGetter, Class<?> controllerClass) {
        try {
            for (BlockEntity candidate : controllers) {
                if (candidate.isRemoved()) continue;
                IManagedGridNode mainNode = (IManagedGridNode) mainNodeGetter.invoke(candidate);
                if (mainNode == null || !mainNode.isActive() || !mainNode.isOnline()) continue;
                IGrid grid = mainNode.getGrid();
                if (grid == null) continue;
                int ctrlCount = 0;
                for (var kind : grid.getMachineClasses()) {
                    if (!controllerClass.isAssignableFrom(kind)) {
                        return candidate;
                    }
                    for (var ignored : grid.getMachineNodes(kind)) ctrlCount++;
                }
                if (grid.size() > ctrlCount) {
                    return candidate;
                }
            }
        } catch (ReflectiveOperationException ignored) {
        }
        return null;
    }

    boolean isCreativeCard(ItemStack stack) {
        try {
            return Boolean.TRUE.equals(factoryIsCreativeCard.invoke(null, stack));
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    ItemStack getFactoryUpgrade(BlockEntity controller, int slot) {
        try {
            return (ItemStack) factoryGetUpgrade.invoke(controller, slot);
        } catch (ReflectiveOperationException e) {
            return ItemStack.EMPTY;
        }
    }

    Object effectiveTier(int paidTiers) {
        try {
            for (int i = factoryTierValues.length - 1; i > 0; i--) {
                Object tier = factoryTierValues[i];
                int bit = (Integer) factoryTierPaymentBit.invoke(tier);
                if ((paidTiers & bit) != 0) return tier;
            }
        } catch (ReflectiveOperationException ignored) {
        }
        return factoryTierUltimate;
    }

    Container projectionContainer(BlockEntity display) {
        try {
            return (Container) displayProjectionItems.invoke(display);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    Object computeProjectionMetrics(BlockEntity projectionSlot) {
        int parallel = 1;
        int duration = 160;
        try {
            if (projectionSlot != null && !projectionSlot.isRemoved()
                    && upgradeRuleAllowed != null && upgradeCardType != null) {
                SimpleContainer items = (SimpleContainer) displayProjectionItemsField.get(projectionSlot);
                if (items != null) {
                    for (int i = 36; i < 40 && i < items.getContainerSize(); i++) {
                        ItemStack stack = items.getItem(i);
                        if (stack.isEmpty()) continue;
                        if (!Boolean.TRUE.equals(upgradeRuleAllowed.invoke(null, projectionSlot.getLevel(),
                                "ae2mm:ae_mystic_projection_factory", stack))) continue;
                        Object kind = upgradeCardType.invoke(null, stack);
                        if (kind instanceof Enum<?> e) {
                            if ("AE_SPEED".equals(e.name())) {
                                parallel *= 2;
                                duration -= 16;
                            } else if ("OVERLOAD".equals(e.name())) {
                                parallel *= 4;
                                duration -= 32;
                            }
                        }
                    }
                }
            }
            return metricsCtor.newInstance(parallel, duration);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    void refreshFactoryProcessor(Object processor, BlockEntity controller, List<BlockEntity> patternEntities,
            Set<String> installedUpgradeNames, BlockEntity host) {
        if (!(controller.getLevel() instanceof ServerLevel level)) return;
        try {
            long gameTime = level.getGameTime();
            Collection<?> loadedRecipes = level.getRecipeManager().getRecipes();
            boolean formed = Boolean.TRUE.equals(factoryIsFormed.invoke(controller));
            boolean filterEnabled = Boolean.TRUE.equals(factoryFilterInstalled.invoke(null, controller));
            long gen = (Long) factoryRecipesGen.invoke(null);

            long prevRefreshed = fpRefreshed.getLong(processor);
            if (prevRefreshed != Long.MIN_VALUE
                    && gameTime - prevRefreshed < 20L
                    && fpGeneration.getLong(processor) == gen
                    && fpLoadedRecipes.get(processor) == loadedRecipes
                    && fpAdvertisedHost.get(processor) == host
                    && fpHeavyWater.getBoolean(processor) == filterEnabled
                    && (formed || ((Map<?, ?>) fpAvailable.get(processor)).isEmpty())) {
                return;
            }

            fpRefreshed.setLong(processor, gameTime);
            List<AEItemKey> installed = new ArrayList<>();
            Set<ResourceLocation> machineSet = new LinkedHashSet<>();
            if (formed) {
                machineSet.addAll(baseFactoryMachines);
                for (String name : installedUpgradeNames) {
                    ResourceLocation id = upgradeMachineId.get(name);
                    if (id != null) machineSet.add(id);
                }
                for (BlockEntity pe : patternEntities) {
                    if (pe.isRemoved()) continue;
                    int size = (Integer) factoryPatternSize.invoke(pe);
                    for (int i = 0; i < size; i++) {
                        ItemStack stack = (ItemStack) factoryPatternItem.invoke(pe, i);
                        if (!stack.isEmpty()) {
                            AEItemKey key = AEItemKey.of(stack);
                            if (key != null) installed.add(key);
                        }
                    }
                }
            }

            List<?> prevInstalled = (List<?>) fpInstalled.get(processor);
            Set<?> prevMachines = (Set<?>) fpMachines.get(processor);
            if (!prevInstalled.equals(installed)
                    || !prevMachines.equals(machineSet)
                    || fpGeneration.getLong(processor) != gen
                    || fpLoadedRecipes.get(processor) != loadedRecipes
                    || fpHeavyWater.getBoolean(processor) != filterEnabled) {
                fpInstalled.set(processor, List.copyOf(installed));
                fpMachines.set(processor, Set.copyOf(machineSet));
                fpHeavyWater.setBoolean(processor, filterEnabled);
                Map<AEItemKey, Object> matchMap = (Map<AEItemKey, Object>) fpMatches.get(processor);
                matchMap.clear();
                fpValidationReq.setBoolean(processor, true);
                fpGeneration.setLong(processor, gen);
                fpLoadedRecipes.set(processor, loadedRecipes);

                Map<AEItemKey, IPatternDetails> avail = new LinkedHashMap<>();
                Set<AEItemKey> illegal = new LinkedHashSet<>();
                int illegalCount = 0;
                int chemPaused = 0;
                boolean chemAvail = Boolean.TRUE.equals(factoryChemicalsAvailable.invoke(null));
                boolean extras = Boolean.TRUE.equals(settingsExtras.invoke(settingsServer.invoke(null)));
                for (AEItemKey key : installed) {
                    if (!chemAvail && key.toTagGeneric(level.registryAccess()).toString().contains("appmek:")) {
                        chemPaused++;
                        continue;
                    }
                    IPatternDetails decoded = PatternDetailsHelper.decodePattern(key, level);
                    Object matched = decoded == null ? null : factoryRecipesMatch.invoke(
                            null, level, machineSet, decoded, null, extras, filterEnabled);
                    matchMap.put(key, matched);
                    if (decoded != null && matched != null) {
                        avail.put(key, decoded);
                    } else {
                        illegalCount++;
                        illegal.add(key);
                    }
                }
                fpIllegal.setInt(processor, illegalCount);
                fpChemicalPaused.setInt(processor, chemPaused);
                fpAvailable.set(processor, avail);
                fpIllegalPatterns.set(processor, Set.copyOf(illegal));
                Set<String> bulkIds = new LinkedHashSet<>();
                for (AEItemKey k : avail.keySet()) {
                    Object m = matchMap.get(k);
                    if (m != null && ((Integer) factoryMatchBulk.invoke(m)) == 1000) {
                        bulkIds.add(String.valueOf(factoryMatchClass.getMethod("recipe").invoke(m)));
                    }
                }
                fpBulkKinds.setInt(processor, bulkIds.size());
                factoryQueueUpdates.invoke(processor, controller);
            }

            Set<AEItemKey> illegalSet = (Set<AEItemKey>) fpIllegalPatterns.get(processor);
            for (BlockEntity pe : patternEntities) {
                if (!pe.isRemoved()) factoryPatternUpdateIllegal.invoke(pe, illegalSet);
            }

            Object prevHost = fpAdvertisedHost.get(processor);
            if (prevHost != host) {
                if (prevHost != null) ((Set<Object>) fpPendingUpdates.get(processor)).add(prevHost);
                fpAdvertisedHost.set(processor, host);
                factoryQueueUpdates.invoke(processor, controller);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to refresh hub-managed AE2MM factory", e);
        }
    }

    @SuppressWarnings("unchecked")
    void refreshReactorProcessor(Object processor, BlockEntity controller, List<BlockEntity> patternEntities,
            BlockEntity host) {
        if (!(controller.getLevel() instanceof ServerLevel level)) return;
        try {
            long gameTime = level.getGameTime();
            Collection<?> loadedRecipes = level.getRecipeManager().getRecipes();
            boolean formed = Boolean.TRUE.equals(reactorIsFormed.invoke(controller));
            long gen = (Long) reactorRecipesGen.invoke(null);

            long prevRefreshed = rpRefreshed.getLong(processor);
            if (prevRefreshed != Long.MIN_VALUE
                    && gameTime - prevRefreshed < 20L
                    && rpGeneration.getLong(processor) == gen
                    && rpLoadedRecipes.get(processor) == loadedRecipes
                    && rpAdvertisedHost.get(processor) == host
                    && (formed || ((Map<?, ?>) rpAvailable.get(processor)).isEmpty())) {
                return;
            }

            rpRefreshed.setLong(processor, gameTime);
            List<AEItemKey> installed = new ArrayList<>();
            Set<ResourceLocation> machineSet = formed
                    ? (Set<ResourceLocation>) reactorBlockTypes.invoke(reactorDef.invoke(null))
                    : Set.of();
            List<BlockEntity> activePatterns = new ArrayList<>();
            if (formed) {
                for (BlockEntity pe : patternEntities) {
                    if (pe.isRemoved()) continue;
                    IManagedGridNode node = (IManagedGridNode) reactorPatternMainNode.invoke(pe);
                    if (node == null || !node.isActive()) continue;
                    activePatterns.add(pe);
                    int size = (Integer) reactorPatternSize.invoke(pe);
                    for (int i = 0; i < size; i++) {
                        ItemStack stack = (ItemStack) reactorPatternItem.invoke(pe, i);
                        if (!stack.isEmpty()) {
                            AEItemKey key = AEItemKey.of(stack);
                            if (key != null) installed.add(key);
                        }
                    }
                }
            }

            List<?> prevInstalled = (List<?>) rpInstalled.get(processor);
            Set<?> prevMachines = (Set<?>) rpMachines.get(processor);
            if (!prevInstalled.equals(installed)
                    || !prevMachines.equals(machineSet)
                    || rpGeneration.getLong(processor) != gen
                    || rpLoadedRecipes.get(processor) != loadedRecipes) {
                rpInstalled.set(processor, List.copyOf(installed));
                rpMachines.set(processor, Set.copyOf(machineSet));
                Map<AEItemKey, Object> matchMap = (Map<AEItemKey, Object>) rpMatches.get(processor);
                matchMap.clear();
                rpValidationReq.setBoolean(processor, true);
                rpGeneration.setLong(processor, gen);
                rpLoadedRecipes.set(processor, loadedRecipes);

                Map<AEItemKey, IPatternDetails> avail = new LinkedHashMap<>();
                Set<AEItemKey> illegal = new LinkedHashSet<>();
                int illegalCount = 0;
                for (AEItemKey key : installed) {
                    IPatternDetails decoded = PatternDetailsHelper.decodePattern(key, level);
                    Object matched = decoded == null ? null : reactorRecipesMatch.invoke(null, level, machineSet, decoded, null);
                    matchMap.put(key, matched);
                    if (decoded != null && matched != null) {
                        avail.put(key, decoded);
                    } else {
                        illegalCount++;
                        illegal.add(key);
                    }
                }
                rpIllegal.setInt(processor, illegalCount);
                rpChemicalPaused.setInt(processor, 0);
                rpIllegalPatterns.set(processor, Set.copyOf(illegal));
                rpAvailable.set(processor, avail);
                rpBulkKinds.setInt(processor, 0);
                reactorQueueUpdates.invoke(processor, controller);
            }

            Object formation = reactorGetFormation.invoke(controller);
            Set<AEItemKey> illegalSet = (Set<AEItemKey>) rpIllegalPatterns.get(processor);
            for (BlockEntity pe : activePatterns) {
                reactorPatternUpdateIllegal.invoke(pe, formation, illegalSet);
            }

            Object prevHost = rpAdvertisedHost.get(processor);
            if (prevHost != host) {
                if (prevHost != null) ((Set<Object>) rpPendingUpdates.get(processor)).add(prevHost);
                rpAdvertisedHost.set(processor, host);
                reactorQueueUpdates.invoke(processor, controller);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to refresh hub-managed AE2MM reactor", e);
        }
    }
}
