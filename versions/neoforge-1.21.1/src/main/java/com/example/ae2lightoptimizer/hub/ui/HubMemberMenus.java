package com.example.ae2lightoptimizer.hub.ui;

import appeng.block.AEBaseEntityBlock;
import appeng.blockentity.crafting.*;
import appeng.blockentity.misc.*;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import appeng.blockentity.spatial.*;
import appeng.blockentity.storage.*;
import appeng.helpers.InterfaceLogicHost;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.menu.MenuOpener;
import appeng.menu.implementations.*;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.crafting.CraftingCPUMenu;
import com.example.ae2lightoptimizer.block.*;
import com.example.ae2lightoptimizer.hub.HubBlockEntity;
import com.example.ae2lightoptimizer.hub.cpu.HubCpu;
import com.example.ae2lightoptimizer.menu.*;
import com.example.ae2lightoptimizer.omni.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Use genuine menu factories, not a synthetic right click: an unknown block interaction
 * may rotate, dismantle, or remove an upgrade, which is never a reasonable "open UI". */
public final class HubMemberMenus {
    private static final String USE_WITHOUT_ITEM_DESC_PREFIX =
            "(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;";
    private static final Class<?> LDLIB_BLOCK_UI;
    private static final Method LDLIB_OPEN_UI;

    static {
        Class<?> ui = null;
        Method open = null;
        try {
            var loader = HubMemberMenus.class.getClassLoader();
            ui = Class.forName("com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType$BlockUI", false, loader);
            var menuType = Class.forName("com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType", false, loader);
            open = menuType.getMethod("openUI", ServerPlayer.class, BlockPos.class);
        } catch (ReflectiveOperationException ignored) {
            ui = null;
            open = null;
        }
        LDLIB_BLOCK_UI = ui;
        LDLIB_OPEN_UI = open;
    }

    private static final ClassValue<Boolean> OPENS_UI_VIA_USE_WITHOUT_ITEM = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> cur = type; cur != null && !isBaseBlockClass(cur); cur = cur.getSuperclass()) {
                Boolean result = inspectBlockUseWithoutItem(cur);
                if (result != null) {
                    return result;
                }
            }
            return false;
        }
    };

    private HubMemberMenus() {}

    private static boolean isBaseBlockClass(Class<?> cls) {
        return cls == Block.class
                || cls == BaseEntityBlock.class
                || cls == BlockBehaviour.class
                || cls == AEBaseEntityBlock.class
                || cls == Object.class;
    }

    private record MethodRef(String owner, String name, String desc) {}

    private static String modPackageRoot(String internalName) {
        if (internalName == null
                || internalName.startsWith("java/")
                || internalName.startsWith("javax/")
                || internalName.startsWith("sun/")
                || internalName.startsWith("jdk/")
                || internalName.startsWith("net/minecraft/")
                || internalName.startsWith("net/neoforged/")
                || internalName.startsWith("com/mojang/")) {
            return null;
        }
        int first = internalName.indexOf('/');
        if (first < 0) return null;
        int second = internalName.indexOf('/', first + 1);
        return second >= 0 ? internalName.substring(0, second + 1) : internalName.substring(0, first + 1);
    }

    private static boolean isTraceableOwner(String root, String owner) {
        return root != null && owner != null && owner.startsWith(root);
    }

    private static byte[] readClassBytes(ClassLoader loader, String internalName, Map<String, byte[]> cache) {
        if (cache.containsKey(internalName)) return cache.get(internalName);
        if (cache.size() >= 8) return null;
        try (var in = loader.getResourceAsStream(internalName + ".class")) {
            if (in == null) return null;
            byte[] bytes = in.readAllBytes();
            cache.put(internalName, bytes);
            return bytes;
        } catch (IOException ex) {
            return null;
        }
    }

    private static boolean scanHop(ClassLoader loader, String root, Set<MethodRef> frontier, Set<MethodRef> visited,
            Map<String, byte[]> cache, Set<MethodRef> nextHop) {
        Map<String, Set<String>> byOwner = new HashMap<>();
        for (MethodRef ref : frontier) {
            if (visited.add(ref)) {
                byOwner.computeIfAbsent(ref.owner(), k -> new HashSet<>()).add(ref.name() + ref.desc());
            }
        }
        if (byOwner.isEmpty()) return false;
        final boolean[] opensUi = new boolean[1];
        for (var entry : byOwner.entrySet()) {
            if (opensUi[0]) return true;
            String ownerClass = entry.getKey();
            Set<String> targets = entry.getValue();
            byte[] bytes = readClassBytes(loader, ownerClass, cache);
            if (bytes == null) continue;
            new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if (opensUi[0] || !targets.contains(name + descriptor)) return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String mName, String mDesc, boolean isInterface) {
                            if (isDirectUiOpener(owner, mName)) {
                                opensUi[0] = true;
                            } else if (!"<init>".equals(mName) && !"<clinit>".equals(mName)
                                    && (ownerClass.equals(owner) || isTraceableOwner(root, owner))) {
                                MethodRef ref = new MethodRef(owner, mName, mDesc);
                                if (!visited.contains(ref)) nextHop.add(ref);
                            }
                        }

                        @Override
                        public void visitInvokeDynamicInsn(String indyName, String indyDesc, Handle bsm, Object... bsmArgs) {
                            for (Object arg : bsmArgs) {
                                if (arg instanceof Handle h && !"<init>".equals(h.getName()) && !"<clinit>".equals(h.getName())
                                        && (ownerClass.equals(h.getOwner()) || isTraceableOwner(root, h.getOwner()))) {
                                    MethodRef ref = new MethodRef(h.getOwner(), h.getName(), h.getDesc());
                                    if (!visited.contains(ref)) nextHop.add(ref);
                                }
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        return opensUi[0];
    }

    private static Boolean inspectBlockUseWithoutItem(Class<?> blockClass) {
        var loader = blockClass.getClassLoader();
        if (loader == null) return null;
        String internalName = blockClass.getName().replace('.', '/');
        String root = modPackageRoot(internalName);
        Map<String, byte[]> classCache = new HashMap<>();
        byte[] bytes = readClassBytes(loader, internalName, classCache);
        if (bytes == null) return null;

        final boolean[] declared = new boolean[1];
        final boolean[] opensUi = new boolean[1];
        final boolean[] callsSuper = new boolean[1];
        final Set<MethodRef> firstHopCallees = new HashSet<>();

        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                if (!"useWithoutItem".equals(name) || !descriptor.startsWith(USE_WITHOUT_ITEM_DESC_PREFIX)) {
                    return null;
                }
                declared[0] = true;
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String mName, String mDesc, boolean isInterface) {
                        if (isDirectUiOpener(owner, mName)) {
                            opensUi[0] = true;
                            return;
                        }
                        if (opcode == Opcodes.INVOKESPECIAL && "useWithoutItem".equals(mName) && !internalName.equals(owner)) {
                            callsSuper[0] = true;
                        } else if (!"<init>".equals(mName) && !"<clinit>".equals(mName)
                                && (internalName.equals(owner) || isTraceableOwner(root, owner))) {
                            firstHopCallees.add(new MethodRef(owner, mName, mDesc));
                        }
                    }

                    @Override
                    public void visitInvokeDynamicInsn(String indyName, String indyDesc, Handle bsm, Object... bsmArgs) {
                        for (Object arg : bsmArgs) {
                            if (arg instanceof Handle h && !"<init>".equals(h.getName()) && !"<clinit>".equals(h.getName())
                                    && (internalName.equals(h.getOwner()) || isTraceableOwner(root, h.getOwner()))) {
                                firstHopCallees.add(new MethodRef(h.getOwner(), h.getName(), h.getDesc()));
                            }
                        }
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);

        if (!declared[0]) return null;
        if (opensUi[0]) return true;

        Set<MethodRef> visited = new HashSet<>();
        Set<MethodRef> frontier = firstHopCallees;
        for (int depth = 0; depth < 2 && !frontier.isEmpty(); depth++) {
            Set<MethodRef> nextHop = new HashSet<>();
            if (scanHop(loader, root, frontier, visited, classCache, nextHop)) {
                return true;
            }
            frontier = nextHop;
        }

        return callsSuper[0] ? null : false;
    }

    private static boolean isDirectUiOpener(String owner, String methodName) {
        return "openMenu".equals(methodName)
                || "openUI".equals(methodName)
                || "openScreen".equals(methodName)
                || "openGui".equals(methodName)
                || ("appeng/menu/MenuOpener".equals(owner) && "open".equals(methodName));
    }

    private static MenuType<?> menuType(BlockEntity m) {
        if (m instanceof appeng.blockentity.networking.ControllerBlockEntity) return appeng.menu.me.networktool.NetworkStatusMenu.CONTROLLER_TYPE;
        if (m instanceof LoopIntegratedCpuBlockEntity) return LoopIntegratedCpuMenu.TYPE.get();
        if (m instanceof CraftingBlockEntity cpu && HubCpu.isVanillaPathCpuMember(cpu) && cpu.getCluster() != null) return CraftingCPUMenu.TYPE;
        if (m instanceof LoopTickerBlockEntity) return LoopTickerMenu.TYPE.get();
        if (m instanceof OmniConnectorBlockEntity) return OmniConnectorMenu.TYPE.get();
        if (m instanceof MolecularAssemblerBlockEntity) return MolecularAssemblerMenu.TYPE;
        if (m instanceof InterfaceLogicHost) return InterfaceMenu.TYPE;
        if (m instanceof SpatialIOPortBlockEntity) return SpatialIOPortMenu.TYPE;
        if (m instanceof MEChestBlockEntity) return MEChestMenu.TYPE;
        if (m instanceof DriveBlockEntity) return DriveMenu.TYPE;
        if (m instanceof VibrationChamberBlockEntity) return VibrationChamberMenu.TYPE;
        if (m instanceof IOPortBlockEntity) return IOPortMenu.TYPE;
        if (m instanceof InscriberBlockEntity) return InscriberMenu.TYPE;
        if (m instanceof CellWorkbenchBlockEntity) return CellWorkbenchMenu.TYPE;
        if (m instanceof SpatialAnchorBlockEntity) return SpatialAnchorMenu.TYPE;
        if (m instanceof CondenserBlockEntity) return CondenserMenu.TYPE;
        if (m instanceof WirelessAccessPointBlockEntity) return WirelessAccessPointMenu.TYPE;
        return null;
    }

    // Exact, audited optional block openers. In particular, the wireless controller must
    // execute its own frequency ACL checks and extra-data serialization, not a raw menu factory.
    private static boolean nativeAddonMenu(BlockEntity m) {
        String name=m.getBlockState().getBlock().getClass().getName();
        return switch(name) {
            case "appeng.block.qnb.QuantumLinkChamberBlock",
                 "com.glodblock.github.extendedae.common.blocks.BlockExMolecularAssembler",
                 "com.glodblock.github.extendedae.common.blocks.BlockCrystalAssembler",
                 "com.moakiee.ae2lt.block.WirelessOverloadedControllerBlock",
                 "com.moakiee.ae2lt.block.AdvancedWirelessOverloadedControllerBlock",
                 "com.moakiee.ae2lt.block.PigmeeMolecularAssemblerBlock",
                 "com.moakiee.ae2lt.block.MatrixControllerBlock",
                 "com.moakiee.ae2lt.block.MatrixPortBlock",
                 "com.moakiee.ae2lt.block.TianshuSupercomputerControllerBlock" -> true;
            default -> false;
        };
    }

    private static boolean isLdlibBlockUi(BlockEntity m) {
        return LDLIB_BLOCK_UI != null && LDLIB_OPEN_UI != null
                && LDLIB_BLOCK_UI.isInstance(m.getBlockState().getBlock());
    }

    static boolean opensUiViaUseWithoutItem(Class<?> blockClass) {
        return blockClass != null && OPENS_UI_VIA_USE_WITHOUT_ITEM.get(blockClass);
    }

    static boolean opensUiViaUseWithoutItem(Block block) {
        return block != null && opensUiViaUseWithoutItem(block.getClass());
    }

    private static boolean opensUiViaUseWithoutItem(BlockEntity m) {
        return opensUiViaUseWithoutItem(m.getBlockState().getBlock());
    }

    public static boolean hasMenu(BlockEntity m) {
        return m != null && (m instanceof PatternProviderLogicHost || nativeAddonMenu(m)
                || isLdlibBlockUi(m) || menuType(m) != null
                || m.getBlockState().getMenuProvider(m.getLevel(), m.getBlockPos()) != null
                || m instanceof MenuProvider
                || opensUiViaUseWithoutItem(m));
    }

    static boolean open(ServerPlayer actor, BlockEntity m) {
        return open(actor, null, m);
    }

    public static boolean open(ServerPlayer actor, BlockEntity anchor, BlockEntity m) {
        var before = actor.containerMenu;
        var locator = MenuLocators.forBlockEntity(m);
        HubMemberLease.beginOpening(actor, anchor, m);
        try {
            // The virtual host method is intentional: add-ons and the Ripper keep their own UI.
            if (m instanceof PatternProviderLogicHost provider) provider.openMenu(actor, locator);
            else if (nativeAddonMenu(m)) {
                var pos = m.getBlockPos();
                var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                m.getBlockState().useWithoutItem(actor.level(), actor, hit);
            } else if (isLdlibBlockUi(m)) {
                try {
                    LDLIB_OPEN_UI.invoke(null, actor, m.getBlockPos());
                } catch (ReflectiveOperationException ignored) {
                }
            } else {
                var type = menuType(m);
                if (type != null) MenuOpener.open(type, actor, locator);
                else {
                    if (opensUiViaUseWithoutItem(m)) {
                        var pos = m.getBlockPos();
                        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                        m.getBlockState().useWithoutItem(actor.level(), actor, hit);
                    }
                    if (before == actor.containerMenu) {
                        var provider = m.getBlockState().getMenuProvider(actor.level(), m.getBlockPos());
                        if (provider == null && m instanceof MenuProvider directProvider) {
                            provider = directProvider;
                        }
                        if (provider != null) {
                            actor.openMenu(provider, m.getBlockPos());
                        }
                    }
                }
            }
            return before != actor.containerMenu;
        } finally {
            HubMemberLease.endOpening(actor);
        }
    }
}
