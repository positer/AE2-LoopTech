package com.example.ae2lightoptimizer.hub.addon.eco;

import appeng.api.networking.IGridNode;
import appeng.api.networking.events.GridCraftingCpuChange;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionHost;
import appeng.api.storage.IStorageProvider;
import appeng.me.cluster.IAECluster;
import appeng.me.cluster.IAEMultiBlock;
import appeng.me.cluster.MBCalculator;
import appeng.me.helpers.IGridConnectedBlockEntity;
import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import com.example.ae2lightoptimizer.hub.network.HubNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.Predicate;

/**
 * Generic multiblock adapter for Neo ECO AE Extension and any addon built on its NEBlockEntity / NECluster /
 * NEClusterCalculator framework (such as Neo ECO Prototype). No subclass or block-ID whitelist is used.
 *
 * <p>Enforces one controller per machine cluster type inside a hub to prevent member conflicts, addresses
 * compatible components anywhere inside the hub, and forcibly forms the native cluster without touching inventories.</p>
 */
public final class HubNeoEcoMultiblock implements HubStructures.Listener {
    private static final Logger LOG = LoggerFactory.getLogger("AE2LpT/HubNeoEco");
    private static HubNeoEcoMultiblock instance;

    private final Abi abi;
    private final Map<HubStructure, List<Mounted>> mounted = new IdentityHashMap<>();
    private final Set<BlockEntity> ownedMembers = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Object> ownedClusters = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<HubStructure> dirtyHubs = Collections.newSetFromMap(new IdentityHashMap<>());

    private record Mounted(Object cluster, BlockEntity controller, List<BlockEntity> members, MachineSpec spec) {}

    private HubNeoEcoMultiblock(Abi abi) {
        this.abi = abi;
    }

    public static void register() {
        if (instance != null || !ModList.get().isLoaded("neoecoae")) return;
        try {
            var adapter = new HubNeoEcoMultiblock(new Abi());
            instance = adapter;
            HubStructures.acceptAdditional((level, pos, be) ->
                    com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("neoecoae")
                            && adapter.isEcoMultiblockPart(be));
            HubStructures.listen(adapter);
        } catch (ReflectiveOperationException | LinkageError ex) {
            LOG.warn("NeoECOAE multiblock ABI unavailable; generic ECO hub adapter disabled.", ex);
        }
    }

    public static boolean owns(@Nullable BlockEntity be) {
        return be != null && instance != null && instance.ownedMembers.contains(be);
    }

    public static boolean ownsCluster(@Nullable Object cluster) {
        return cluster != null && instance != null && instance.ownedClusters.contains(cluster);
    }

    public static boolean ownsTarget(@Nullable Object calculator) {
        if (calculator == null || instance == null) return false;
        var be = instance.abi.targetOf(calculator);
        return be != null && instance.ownedMembers.contains(be);
    }

    public static boolean shouldPreferRawAdd(@Nullable Method addNeMember, @Nullable Method addRawMember) {
        return com.example.ae2lightoptimizer.hub.HubMethodOverloads.shouldPreferRawAdd(addNeMember, addRawMember);
    }

    @Override
    public void formed(ServerLevel level, HubStructure hub) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("neoecoae")) return;
        dirtyHubs.add(hub);
    }

    @Override
    public void tick(ServerLevel level, HubStructure hub) {
        if (!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("neoecoae")) return;
        if (MBCalculator.isModificationInProgress()) return;
        var current = mounted.get(hub);
        if (current != null && !dirtyHubs.contains(hub)) {
            if (Math.floorMod(level.getGameTime() + hub.anchor().asLong(), 20) != 0) return;
            for (var m : current) {
                if (m.controller.isRemoved() || ((IAECluster) m.cluster).isDestroyed()
                        || m.members.stream().anyMatch(BlockEntity::isRemoved)) {
                    teardown(level, hub, false);
                    dirtyHubs.add(hub);
                    break;
                }
            }
            return;
        }
        if (current == null && !dirtyHubs.contains(hub)) return;
        if (Math.floorMod(level.getGameTime() + hub.anchor().asLong(), 5) != 0) return;
        if (current != null) teardown(level, hub, false);
        mountHub(level, hub);
    }

    @Override
    public void removed(ServerLevel level, HubStructure hub, boolean unloading) {
        dirtyHubs.remove(hub);
        teardown(level, hub, unloading);
    }

    private void mountHub(ServerLevel level, HubStructure hub) {
        HubNetwork.Pool hubPool = null;
        var ecoParts = new ArrayList<BlockEntity>();
        var externallyClustered = Collections.newSetFromMap(new IdentityHashMap<BlockEntity, Boolean>());
        for (var pos : hub.members()) {
            if (!level.hasChunkAt(pos)) return;
            var be = level.getBlockEntity(pos);
            if (!isEcoMultiblockPart(be)) continue;
            var node = gridNode(be);
            if (node != null) {
                var p = HubNetwork.memberPool(node);
                if (p == null || p.demand() == null || p.demand().getGrid() != node.getGrid()) return;
                if (hubPool == null) hubPool = p;
                else if (hubPool != p) return;
            }
            var existingCluster = ((IAEMultiBlock<?>) be).getCluster();
            if (existingCluster != null && !existingCluster.isDestroyed() && !ownedClusters.contains(existingCluster)) {
                externallyClustered.add(be);
            }
            ecoParts.add(be);
        }
        dirtyHubs.remove(hub);
        if (ecoParts.isEmpty()) return;

        // Discover controllers grouped by cluster type; enforce at most 1 controller per machine type.
        record Candidate(BlockEntity controller, MBCalculator<?, ?> calc, MachineSpec spec) {}
        Map<Class<?>, List<Candidate>> byFamily = new LinkedHashMap<>();
        for (var be : ecoParts) {
            if (externallyClustered.contains(be)) continue;
            var calc = abi.calculatorOf(be);
            if (calc == null) continue;
            var spec = abi.specOf(calc.getClass());
            if (spec == null || !spec.isController(be)) continue;
            byFamily.computeIfAbsent(spec.clusterClass, k -> new ArrayList<>()).add(new Candidate(be, calc, spec));
        }

        var claimed = Collections.newSetFromMap(new IdentityHashMap<BlockEntity, Boolean>());
        var newMounts = new ArrayList<Mounted>();

        for (var entry : byFamily.entrySet()) {
            var candidates = entry.getValue();
            if (candidates.size() != 1) {
                LOG.debug("Skipping ECO machine family {} at {}: found {} controllers (must be unique).",
                        entry.getKey().getSimpleName(), hub.anchor(), candidates.size());
                continue;
            }
            var ctrl = candidates.getFirst();
            if (claimed.contains(ctrl.controller)) continue;

            var members = new ArrayList<BlockEntity>();
            members.add(ctrl.controller);
            for (var part : ecoParts) {
                if (part == ctrl.controller || claimed.contains(part) || externallyClustered.contains(part)) continue;
                if (!ctrl.calc.isValidBlockEntity(part)) continue;
                if (!abi.supportsTier(ctrl.controller, part)) continue;
                members.add(part);
            }

            var mount = buildCluster(level, hub, ctrl.controller, ctrl.calc, ctrl.spec, members);
            if (mount != null) {
                claimed.addAll(members);
                newMounts.add(mount);
            }
        }

        if (!newMounts.isEmpty()) {
            mounted.put(hub, List.copyOf(newMounts));
        }
    }

    @Nullable
    private Mounted buildCluster(
            ServerLevel level,
            HubStructure hub,
            BlockEntity controller,
            MBCalculator<?, ?> ctrlCalc,
            MachineSpec spec,
            List<BlockEntity> members
    ) {
        var positions = members.stream().map(BlockEntity::getBlockPos).toList();
        BlockPos lo = hub.memberBound(positions, false);
        BlockPos hi = hub.memberBound(positions, true);
        Object cluster;
        try {
            cluster = spec.createCluster.invoke(ctrlCalc, level, lo, hi);
        } catch (ReflectiveOperationException ex) {
            LOG.error("Failed creating ECO cluster {} at {}", spec.clusterClass.getSimpleName(), hub.anchor(), ex);
            return null;
        }
        if (cluster == null) return null;

        ownedClusters.add(cluster);
        ownedMembers.addAll(members);
        MBCalculator.setModificationInProgress((IAECluster) cluster);
        try {
            for (var m : members) {
                spec.addMember(cluster, m, abi);
            }
            for (var m : members) {
                abi.updateCluster(m, cluster);
            }
            spec.bindFallbackSetters(cluster, members);
            abi.updateFormed.invoke(cluster, true);
            if (spec.onClusterAttached != null) {
                spec.onClusterAttached.invoke(ctrlCalc, cluster);
            }
            abi.updateStatus.invoke(cluster, true);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            ownedMembers.removeAll(members);
            try {
                abi.destroy.invoke(cluster);
            } catch (ReflectiveOperationException | RuntimeException cleanup) {
                ex.addSuppressed(cleanup);
            } finally {
                ownedClusters.remove(cluster);
            }
            LOG.error("Failed mounting ECO cluster {} at {}", spec.clusterClass.getSimpleName(), hub.anchor(), ex);
            return null;
        } finally {
            MBCalculator.setModificationInProgress(null);
        }

        announceServices(members);
        return new Mounted(cluster, controller, List.copyOf(members), spec);
    }

    private void teardown(ServerLevel level, HubStructure hub, boolean unloading) {
        var list = mounted.remove(hub);
        if (list == null) return;
        for (var m : list) {
            ownedMembers.removeAll(m.members);
            try {
                if (!((IAECluster) m.cluster).isDestroyed()) {
                    abi.destroy.invoke(m.cluster);
                }
            } catch (ReflectiveOperationException | RuntimeException ex) {
                LOG.error("Failed destroying ECO cluster {} at {}", m.spec.clusterClass.getSimpleName(), hub.anchor(), ex);
            } finally {
                ownedClusters.remove(m.cluster);
            }
            if (!unloading) {
                for (var be : m.members) {
                    if (!be.isRemoved() && level.hasChunkAt(be.getBlockPos()) && level.getBlockEntity(be.getBlockPos()) == be) {
                        abi.tryUpdateMultiBlock(be);
                    }
                }
                announceServices(m.members);
            }
        }
    }

    private void announceServices(List<BlockEntity> members) {
        for (var be : members) {
            if (be.isRemoved()) continue;
            var main = be instanceof IGridConnectedBlockEntity g ? g.getMainNode() : null;
            if (main != null && main.getNode() != null) {
                if (be instanceof IStorageProvider) IStorageProvider.requestUpdate(main);
                if (be instanceof ICraftingProvider) ICraftingProvider.requestUpdate(main);
                main.getGrid().postEvent(new GridCraftingCpuChange(main.getNode()));
            } else {
                var n = gridNode(be);
                if (n != null && n.getGrid() != null) {
                    n.getGrid().postEvent(new GridCraftingCpuChange(n));
                }
            }
            abi.tryRefreshPatterns(be);
        }
    }

    @Nullable
    private static IGridNode gridNode(BlockEntity be) {
        if (be instanceof IActionHost host) return host.getActionableNode();
        if (be instanceof IGridConnectedBlockEntity grid) return grid.getMainNode().getNode();
        return null;
    }

    private boolean isEcoMultiblockPart(@Nullable BlockEntity be) {
        if (be == null || be.isRemoved() || !(be instanceof IAEMultiBlock<?>)) return false;
        if (abi.isSelfCompactHost(be.getClass())) return false;
        if (abi.neBlockEntity.isInstance(be)) return true;
        return abi.hasEcoClusterHook(be.getClass());
    }

    private static final class MachineSpec {
        final Class<?> clusterClass;
        final @Nullable Class<?> controllerClass;
        final Method createCluster;
        final @Nullable Method addNeMember;
        final @Nullable Method addRawMember;
        final boolean preferRawAdd;
        final @Nullable Method onClusterAttached;
        final @Nullable Method getController;
        final @Nullable Method refreshServices;
        final List<Method> setters;

        MachineSpec(
                Class<?> clusterClass,
                @Nullable Class<?> controllerClass,
                Method createCluster,
                @Nullable Method addNeMember,
                @Nullable Method addRawMember,
                @Nullable Method onClusterAttached,
                @Nullable Method getController,
                @Nullable Method refreshServices,
                List<Method> setters
        ) {
            this.clusterClass = clusterClass;
            this.controllerClass = controllerClass;
            this.createCluster = createCluster;
            this.addNeMember = addNeMember;
            this.addRawMember = addRawMember;
            this.preferRawAdd = shouldPreferRawAdd(addNeMember, addRawMember);
            this.onClusterAttached = onClusterAttached;
            this.getController = getController;
            this.refreshServices = refreshServices;
            this.setters = setters;
        }

        boolean isController(BlockEntity be) {
            return controllerClass != null && controllerClass.isInstance(be);
        }

        void addMember(Object cluster, BlockEntity be, Abi abi) throws InvocationTargetException, IllegalAccessException {
            if (!preferRawAdd && addNeMember != null && abi.neBlockEntity.isInstance(be)) {
                addNeMember.invoke(cluster, be);
            } else if (addRawMember != null) {
                addRawMember.invoke(cluster, be);
            } else if (addNeMember != null && abi.neBlockEntity.isInstance(be)) {
                addNeMember.invoke(cluster, be);
            }
        }

        void bindFallbackSetters(Object cluster, List<BlockEntity> members) throws InvocationTargetException, IllegalAccessException {
            if (getController != null && getController.invoke(cluster) == null) {
                for (var setter : setters) {
                    Class<?> param = setter.getParameterTypes()[0];
                    for (var m : members) {
                        if (param.isInstance(m)) {
                            setter.invoke(cluster, m);
                            break;
                        }
                    }
                }
            }
            if (refreshServices != null) {
                refreshServices.invoke(cluster);
            }
        }
    }

    private static final class Abi {
        final Class<?> neBlockEntity;
        final Class<?> neCluster;
        final Class<?> neCalculator;
        final Method getCalculator;
        final Method neUpdateCluster;
        final Method neUpdateMultiBlock;
        final Method getTier;
        final Method supportsComponentTier;
        final Method updateFormed;
        final Method updateStatus;
        final Method destroy;
        final Field mbTargetField;

        private final ClassValue<Boolean> compactHostCache = new ClassValue<>() {
            @Override
            protected Boolean computeValue(Class<?> type) {
                for (Class<?> cur = type; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
                    try {
                        for (Class<?> iface : cur.getInterfaces()) {
                            if (iface.getSimpleName().equals("CompactHost")) return true;
                        }
                    } catch (LinkageError ignored) {
                    }
                }
                return false;
            }
        };

        private final ClassValue<Boolean> ecoClusterHookCache = new ClassValue<>() {
            @Override
            protected Boolean computeValue(Class<?> type) {
                for (var m : findPublicMethodsSafe(type, name -> name.equals("updateCluster"))) {
                    if (m.getParameterCount() == 1 && neCluster.isAssignableFrom(m.getParameterTypes()[0])) {
                        return true;
                    }
                }
                return false;
            }
        };

        private final ClassValue<Optional<Field>> calculatorFieldCache = new ClassValue<>() {
            @Override
            protected Optional<Field> computeValue(Class<?> type) {
                return findCalculatorFieldSafe(type);
            }
        };

        private final ClassValue<Optional<Method>> updateMultiBlockMethodCache = new ClassValue<>() {
            @Override
            protected Optional<Method> computeValue(Class<?> type) {
                try {
                    return Optional.of(type.getMethod("updateMultiBlock", BlockPos.class));
                } catch (NoSuchMethodException | LinkageError ex) {
                    return Optional.ofNullable(findMethod(type, "updateMultiBlock", BlockPos.class));
                }
            }
        };

        private final ClassValue<Optional<Method>> updateClusterMethodCache = new ClassValue<>() {
            @Override
            protected Optional<Method> computeValue(Class<?> type) {
                for (var m : findPublicMethodsSafe(type, name -> name.equals("updateCluster"))) {
                    if (m.getParameterCount() == 1 && neCluster.isAssignableFrom(m.getParameterTypes()[0])) {
                        return Optional.of(m);
                    }
                }
                return Optional.empty();
            }
        };

        private final ClassValue<Optional<Method>> refreshPatternsCache = new ClassValue<>() {
            @Override
            protected Optional<Method> computeValue(Class<?> type) {
                try {
                    var m = type.getMethod("refreshAdvertisedPatterns");
                    return Optional.of(m);
                } catch (NoSuchMethodException | LinkageError ignored) {
                    for (Class<?> cur = type; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
                        try {
                            var m = cur.getDeclaredMethod("refreshAdvertisedPatterns");
                            m.setAccessible(true);
                            return Optional.of(m);
                        } catch (NoSuchMethodException | LinkageError ignoredInner) {
                        }
                    }
                    return Optional.empty();
                }
            }
        };

        private final ClassValue<Optional<MachineSpec>> specCache = new ClassValue<>() {
            @Override
            protected Optional<MachineSpec> computeValue(Class<?> calcClass) {
                Method bestCreate = null;
                Class<?> clusterClass = null;
                for (var m : findPublicMethodsSafe(calcClass, name -> name.equals("createCluster"))) {
                    if (m.getParameterCount() != 3) continue;
                    var ret = m.getReturnType();
                    if (!neCluster.isAssignableFrom(ret) || ret == neCluster || ret == IAECluster.class) continue;
                    if (clusterClass == null || clusterClass.isAssignableFrom(ret)) {
                        clusterClass = ret;
                        bestCreate = m;
                    }
                }
                if (bestCreate == null || clusterClass == null) return Optional.empty();

                Method getController = null;
                Class<?> controllerClass = null;
                try {
                    getController = clusterClass.getMethod("getController");
                    if (BlockEntity.class.isAssignableFrom(getController.getReturnType())) {
                        controllerClass = getController.getReturnType();
                    }
                } catch (NoSuchMethodException | LinkageError ignored) {
                    var candidates = findPublicMethodsSafe(clusterClass, name -> name.equals("getController"));
                    for (var c : candidates) {
                        if (c.getParameterCount() == 0 && BlockEntity.class.isAssignableFrom(c.getReturnType())) {
                            getController = c;
                            controllerClass = c.getReturnType();
                            break;
                        }
                    }
                }
                if (controllerClass == null) {
                    for (var m : findPublicMethodsSafe(clusterClass, name -> name.equals("setController"))) {
                        if (m.getParameterCount() == 1 && BlockEntity.class.isAssignableFrom(m.getParameterTypes()[0])) {
                            controllerClass = m.getParameterTypes()[0];
                            break;
                        }
                    }
                }
                if (controllerClass == null) return Optional.empty();

                Method addNe = null;
                Method addRaw = null;
                try {
                    addNe = clusterClass.getMethod("addBlockEntity", neBlockEntity);
                } catch (NoSuchMethodException | LinkageError ignored) {
                }
                try {
                    addRaw = clusterClass.getMethod("addBlockEntity", BlockEntity.class);
                } catch (NoSuchMethodException | LinkageError ignored) {
                }

                Method onAttached = findMethod(calcClass, "onClusterAttached", clusterClass);
                if (onAttached == null) onAttached = findMethod(calcClass, "onClusterAttached", neCluster);

                Method refreshServices = null;
                try {
                    refreshServices = clusterClass.getMethod("refreshServices");
                } catch (NoSuchMethodException | LinkageError ignored) {
                    var refreshCandidates = findPublicMethodsSafe(clusterClass, name -> name.equals("refreshServices"));
                    for (var c : refreshCandidates) {
                        if (c.getParameterCount() == 0) {
                            refreshServices = c;
                            break;
                        }
                    }
                }

                var setters = new ArrayList<Method>();
                for (var m : findPublicMethodsSafe(clusterClass, name -> name.startsWith("set"))) {
                    if (m.getParameterCount() == 1
                            && m.getReturnType() == void.class
                            && BlockEntity.class.isAssignableFrom(m.getParameterTypes()[0])) {
                        setters.add(m);
                    }
                }

                return Optional.of(new MachineSpec(
                        clusterClass, controllerClass, bestCreate, addNe, addRaw,
                        onAttached, getController, refreshServices, List.copyOf(setters)));
            }
        };

        Abi() throws ReflectiveOperationException {
            var loader = HubNeoEcoMultiblock.class.getClassLoader();
            neBlockEntity = Class.forName("cn.dancingsnow.neoecoae.blocks.entity.NEBlockEntity", false, loader);
            neCluster = Class.forName("cn.dancingsnow.neoecoae.multiblock.cluster.NECluster", false, loader);
            neCalculator = Class.forName("cn.dancingsnow.neoecoae.multiblock.calculator.NEClusterCalculator", false, loader);
            Class<?> tierIface = Class.forName("cn.dancingsnow.neoecoae.api.IECOTier", false, loader);
            getCalculator = neBlockEntity.getMethod("getCalculator");
            neUpdateCluster = neBlockEntity.getMethod("updateCluster", neCluster);
            neUpdateMultiBlock = neBlockEntity.getMethod("updateMultiBlock", BlockPos.class);
            getTier = neBlockEntity.getMethod("getTier");
            supportsComponentTier = tierIface.getMethod("supportsComponentTier", tierIface);
            updateFormed = neCluster.getMethod("updateFormed", boolean.class);
            updateStatus = neCluster.getMethod("updateStatus", boolean.class);
            destroy = neCluster.getMethod("destroy");
            mbTargetField = MBCalculator.class.getDeclaredField("target");
            mbTargetField.setAccessible(true);
        }

        boolean isSelfCompactHost(Class<?> cls) {
            return compactHostCache.get(cls);
        }

        boolean hasEcoClusterHook(Class<?> cls) {
            return ecoClusterHookCache.get(cls);
        }

        @Nullable
        BlockEntity targetOf(Object calculator) {
            try {
                return mbTargetField.get(calculator) instanceof BlockEntity be ? be : null;
            } catch (IllegalAccessException ex) {
                return null;
            }
        }

        @Nullable
        MBCalculator<?, ?> calculatorOf(BlockEntity be) {
            try {
                if (neBlockEntity.isInstance(be)) {
                    return getCalculator.invoke(be) instanceof MBCalculator<?, ?> c ? c : null;
                }
                var field = calculatorFieldCache.get(be.getClass()).orElse(null);
                return field != null && field.get(be) instanceof MBCalculator<?, ?> c ? c : null;
            } catch (ReflectiveOperationException ex) {
                return null;
            }
        }

        @Nullable
        MachineSpec specOf(Class<?> calcClass) {
            return specCache.get(calcClass).orElse(null);
        }

        void updateCluster(BlockEntity be, Object cluster) throws InvocationTargetException, IllegalAccessException {
            if (neBlockEntity.isInstance(be)) {
                neUpdateCluster.invoke(be, cluster);
            } else {
                var m = updateClusterMethodCache.get(be.getClass()).orElse(null);
                if (m != null) m.invoke(be, cluster);
            }
        }

        boolean supportsTier(BlockEntity controller, BlockEntity member) {
            if (!neBlockEntity.isInstance(controller) || !neBlockEntity.isInstance(member)) return true;
            try {
                Object ctrlTier = getTier.invoke(controller);
                Object memTier = getTier.invoke(member);
                if (ctrlTier == null || memTier == null) return true;
                return Boolean.TRUE.equals(supportsComponentTier.invoke(ctrlTier, memTier));
            } catch (ReflectiveOperationException ex) {
                return true;
            }
        }

        void tryUpdateMultiBlock(BlockEntity be) {
            try {
                if (neBlockEntity.isInstance(be)) {
                    neUpdateMultiBlock.invoke(be, be.getBlockPos());
                } else {
                    var m = updateMultiBlockMethodCache.get(be.getClass()).orElse(null);
                    if (m != null) m.invoke(be, be.getBlockPos());
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }

        void tryRefreshPatterns(BlockEntity be) {
            var m = refreshPatternsCache.get(be.getClass()).orElse(null);
            if (m != null) {
                try {
                    m.invoke(be);
                } catch (ReflectiveOperationException ignored) {
                }
            }
        }

        @Nullable
        private static Method findMethod(Class<?> start, String name, Class<?> param) {
            for (Class<?> cur = start; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
                try {
                    var m = cur.getDeclaredMethod(name, param);
                    m.setAccessible(true);
                    return m;
                } catch (NoSuchMethodException | LinkageError ignored) {
                }
            }
            return null;
        }

        private static List<Method> findPublicMethodsSafe(Class<?> type, Predicate<String> nameFilter) {
            try {
                var all = type.getMethods();
                var matched = new ArrayList<Method>();
                for (var m : all) {
                    if (nameFilter.test(m.getName())) {
                        matched.add(m);
                    }
                }
                return matched;
            } catch (LinkageError ignored) {
            }
            var result = new ArrayList<Method>();
            var loader = type.getClassLoader();
            for (Class<?> cur = type; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
                var curLoader = cur.getClassLoader();
                if (curLoader == null) continue;
                String resource = cur.getName().replace('.', '/') + ".class";
                try (var in = curLoader.getResourceAsStream(resource)) {
                    if (in == null) continue;
                    var candidates = new ArrayList<String[]>();
                    new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                        @Override
                        public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                            if ((access & Opcodes.ACC_PUBLIC) != 0 && nameFilter.test(name)) {
                                candidates.add(new String[]{name, desc});
                            }
                            return null;
                        }
                    }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    for (String[] c : candidates) {
                        try {
                            var asmTypes = org.objectweb.asm.Type.getArgumentTypes(c[1]);
                            var paramClasses = new Class<?>[asmTypes.length];
                            for (int i = 0; i < asmTypes.length; i++) {
                                paramClasses[i] = loadAsmType(asmTypes[i], loader != null ? loader : curLoader);
                            }
                            result.add(cur.getDeclaredMethod(c[0], paramClasses));
                        } catch (ReflectiveOperationException | LinkageError ignored) {
                        }
                    }
                } catch (IOException | LinkageError ignored) {
                }
            }
            return result;
        }

        private static Optional<Field> findCalculatorFieldSafe(Class<?> type) {
            for (Class<?> cur = type; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
                try {
                    for (Field f : cur.getDeclaredFields()) {
                        if (MBCalculator.class.isAssignableFrom(f.getType())) {
                            f.setAccessible(true);
                            return Optional.of(f);
                        }
                    }
                    continue;
                } catch (LinkageError ignored) {
                }
                var curLoader = cur.getClassLoader();
                if (curLoader == null) continue;
                String resource = cur.getName().replace('.', '/') + ".class";
                try (var in = curLoader.getResourceAsStream(resource)) {
                    if (in == null) continue;
                    var candidateNames = new ArrayList<String>();
                    new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                        @Override
                        public FieldVisitor visitField(int access, String name, String desc, String sig, Object val) {
                            if (desc != null && desc.startsWith("L")) {
                                candidateNames.add(name);
                            }
                            return null;
                        }
                    }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    for (String name : candidateNames) {
                        try {
                            Field f = cur.getDeclaredField(name);
                            if (MBCalculator.class.isAssignableFrom(f.getType())) {
                                f.setAccessible(true);
                                return Optional.of(f);
                            }
                        } catch (ReflectiveOperationException | LinkageError ignored) {
                        }
                    }
                } catch (IOException | LinkageError ignored) {
                }
            }
            return Optional.empty();
        }

        private static Class<?> loadAsmType(org.objectweb.asm.Type t, ClassLoader loader) throws ClassNotFoundException {
            return switch (t.getSort()) {
                case org.objectweb.asm.Type.VOID -> void.class;
                case org.objectweb.asm.Type.BOOLEAN -> boolean.class;
                case org.objectweb.asm.Type.BYTE -> byte.class;
                case org.objectweb.asm.Type.SHORT -> short.class;
                case org.objectweb.asm.Type.CHAR -> char.class;
                case org.objectweb.asm.Type.INT -> int.class;
                case org.objectweb.asm.Type.LONG -> long.class;
                case org.objectweb.asm.Type.FLOAT -> float.class;
                case org.objectweb.asm.Type.DOUBLE -> double.class;
                case org.objectweb.asm.Type.ARRAY -> Class.forName(t.getDescriptor().replace('/', '.'), false, loader);
                default -> Class.forName(t.getClassName(), false, loader);
            };
        }
    }
}
