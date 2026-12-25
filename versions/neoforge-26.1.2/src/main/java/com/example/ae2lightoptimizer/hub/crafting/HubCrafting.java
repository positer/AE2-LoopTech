package com.example.ae2lightoptimizer.hub.crafting;

import appeng.api.config.Actionable;
import appeng.api.config.LockCraftingMode;
import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.implementations.IPowerChannelState;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.*;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import appeng.core.definitions.AEItems;
import appeng.crafting.pattern.AECraftingPattern;
import appeng.helpers.patternprovider.*;
import appeng.me.cluster.IAEMultiBlock;
import com.example.ae2lightoptimizer.block.CraftingRipperBlockEntity;
import com.example.ae2lightoptimizer.hub.*;
import com.example.ae2lightoptimizer.mixin.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import java.io.IOException;
import java.util.*;

/** Keep AE2's planner, resource selection, CPU scheduling, redstone locks and each provider's inventory. */
public final class HubCrafting {
    private HubCrafting() {}
    public static void register() {
        HubStructures.listen(new HubStructures.Listener(){
            private void refresh(ServerLevel l,HubStructure h) {
                for(var pos:h.members()) if(l.hasChunkAt(pos) && l.getBlockEntity(pos) instanceof appeng.me.helpers.IGridConnectedBlockEntity grid
                        && isHubManagedProvider(l.getBlockEntity(pos)) && grid.getMainNode().getNode()!=null)
                    ICraftingProvider.requestUpdate(grid.getMainNode());
            }
            public void formed(ServerLevel l,HubStructure h){refresh(l,h);}
            public void removed(ServerLevel l,HubStructure h,boolean unloading){remoteMachines.remove(h); tickPlans.remove(h); dispatchCursors.remove(h); if(!unloading)refresh(l,h);}
        });
    }
    private static final ThreadLocal<BlockPos> SENDER = new ThreadLocal<>();
    public static final String RETURN_TO = "ae2lpt_hub_return";
    public static BlockPos sender() { return SENDER.get(); }

    private static final ClassValue<Boolean> STANDARD_PROVIDER_LOGIC = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            if (!PatternProviderLogic.class.isAssignableFrom(type)) return false;
            if (type == PatternProviderLogic.class) return true;
            boolean overridesPush = false;
            for (Class<?> cur = type; cur != null && cur != PatternProviderLogic.class; cur = cur.getSuperclass()) {
                try {
                    cur.getDeclaredMethod("pushPattern", IPatternDetails.class, KeyCounter[].class);
                    overridesPush = true;
                    break;
                } catch (NoSuchMethodException ignored) {
                }
            }
            if (!overridesPush) return true;
            for (Class<?> cur = type; cur != null && cur != PatternProviderLogic.class; cur = cur.getSuperclass()) {
                if (forwardsToExternalTargets(cur)) return true;
            }
            return false;
        }
    };

    private static boolean forwardsToExternalTargets(Class<?> logicClass) {
        String resource = logicClass.getName().replace('.', '/') + ".class";
        var loader = logicClass.getClassLoader();
        if (loader == null) return false;
        try (var in = loader.getResourceAsStream(resource)) {
            if (in == null) return false;
            final boolean[] forwards = new boolean[1];
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    if (forwards[0]) return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String mName, String mDesc, boolean isInterface) {
                            if (forwards[0]) return;
                            if ((opcode == Opcodes.INVOKESPECIAL && "appeng/helpers/patternprovider/PatternProviderLogic".equals(owner) && "pushPattern".equals(mName))
                                    || "appeng/helpers/patternprovider/PatternProviderTarget".equals(owner)
                                    || "appeng/api/implementations/blockentities/ICraftingMachine".equals(owner)) {
                                forwards[0] = true;
                            }
                        }
                        @Override
                        public void visitTypeInsn(int opcode, String typeName) {
                            if ("appeng/helpers/patternprovider/PatternProviderTarget".equals(typeName)
                                    || "appeng/api/implementations/blockentities/ICraftingMachine".equals(typeName)) {
                                forwards[0] = true;
                            }
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return forwards[0];
        } catch (IOException | RuntimeException ex) {
            return false;
        }
    }

    /** True only for vanilla-path pattern providers that dispatch crafting patterns to molecular assemblers.
     * Excludes dedicated pattern slots (Ripper, ECO pattern buses, self-assemblers, custom multiblock pattern bays). */
    public static boolean isStandardProviderLogicClass(Class<?> logicClass) {
        return logicClass != null && STANDARD_PROVIDER_LOGIC.get(logicClass);
    }

    public static boolean isHubManagedProvider(BlockEntity be) {
        if (be == null || be.isRemoved()) return false;
        if (!(be instanceof PatternProviderLogicHost host) || !(be instanceof PatternContainer container)) return false;
        if (be instanceof CraftingRipperBlockEntity
                || be instanceof com.example.ae2lightoptimizer.block.LoopPatternProviderProviderBlockEntity
                || be instanceof ICraftingMachine || be instanceof IAEMultiBlock<?>) return false;
        PatternProviderLogic logic = host.getLogic();
        if (logic == null || logic instanceof HubSelfAssembler) return false;
        var inv = logic.getPatternInv();
        if (inv == null || inv.size() <= 0 || container.getTerminalPatternInventory() != inv) return false;
        return STANDARD_PROVIDER_LOGIC.get(logic.getClass());
    }

    public static InternalInventory patternInventory(BlockEntity be) {
        return isHubManagedProvider(be) ? ((PatternContainer) be).getTerminalPatternInventory() : null;
    }
    public static InternalInventory patternPort(BlockEntity shell) { return patternPort(shell,null); }
    /** A cached capability always rechecks the current structure and the requested external face. */
    public static InternalInventory patternPort(BlockEntity shell,Direction side) { return new HubPatternPort(shell,side); }
    public static boolean crafting(IPatternDetails details) { return details instanceof AECraftingPattern; }
    public static HubStructure structure(BlockEntity be) {
        return be != null && !be.isRemoved() && be.getLevel() instanceof ServerLevel l ? HubStructures.findForIO(l, be.getBlockPos()) : null;
    }
    public static BlockEntity owner(ICraftingProvider provider) {
        return provider instanceof HubProviderHostAccessor a ? a.ae2lpt$host().getBlockEntity() : null;
    }
    public static List<IPatternDetails> catalog(ICraftingProvider p, List<IPatternDetails> original) {
        var be = owner(p);
        return isHubManagedProvider(be) && structure(be) != null ? original.stream().filter(HubCrafting::crafting).toList() : original;
    }
    public static boolean sharedRipperPattern(CraftingRipperBlockEntity ripper, IPatternDetails pattern) {
        return sharedDonor(ripper,pattern)!=null;
    }
    private static PatternProviderLogic sharedDonor(CraftingRipperBlockEntity ripper,IPatternDetails pattern) {
        var h=structure(ripper);
        if (h==null || !crafting(pattern) || !ripper.getMainNode().isActive()) return null;
        PatternProviderLogic best=null;
        for(var pos:h.members()) {
            var be=ripper.getLevel().getBlockEntity(pos);
            if(isHubManagedProvider(be) && be instanceof PatternProviderLogicHost host
                    && host.getLogic().getGrid()==ripper.getMainNode().getGrid()
                    && !host.getLogic().isBusy() && host.getLogic().getCraftingLockedReason()==LockCraftingMode.NONE
                    && host.getLogic().getAvailablePatterns().contains(pattern)
                    && (best==null || host.getLogic().getPatternPriority()>best.getPatternPriority())) best=host.getLogic();
        }
        return best;
    }
    /** Called only after the ripper's native CPU transaction has committed its real output. */
    public static void borrowedRipperCommit(CraftingRipperBlockEntity ripper,IPatternDetails pattern){
        if(structure(ripper)==null || ripper.getLogic().getAvailablePatterns().contains(pattern))return; // own native pattern
        var donor=sharedDonor(ripper,pattern);
        if(donor==null)return;
        var locks=(PatternProviderLogicInvoker)(Object)donor;
        locks.ae2lightoptimizer$onPushPatternSuccess(pattern);
        locks.ae2lightoptimizer$onStackReturnedToNetwork(pattern.getPrimaryOutput());
        donor.saveChanges();
    }
    private static final ClassValue<Boolean> EXTENDED_ASSEMBLER = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return type.getName().equals("com.glodblock.github.extendedae.common.tileentities.TileExMolecularAssembler");
        }
    };
    private static boolean extended(BlockEntity be) {
        return EXTENDED_ASSEMBLER.get(be.getClass());
    }
    /** Native progress units/tick in the pinned AE2 and ExtendedAE branches. */
    static int speed(BlockEntity be) {
        int n=be instanceof IUpgradeableObject u ? u.getInstalledUpgrades(AEItems.SPEED_CARD) : 0;
        int rate=switch(n) {case 0 -> 10;case 1 -> 13;case 2 -> 17;case 3 -> 20;case 4 -> 25;default -> 50;};
        return extended(be) ? rate*2 : rate;
    }
    /** Addons may provide an actual native crafting engine with transactional acceptance. */
    @FunctionalInterface public interface MatrixSpeed {int get(ServerLevel l,HubStructure hub);}
    @FunctionalInterface public interface MatrixPush {boolean run(ServerLevel l,HubStructure hub,IPatternDetails pattern,KeyCounter[] inputs);}
    private static MatrixSpeed matrixSpeed=(l,h)->0;
    private static MatrixPush matrixPush=(l,h,p,i)->false;
    public static void matrixAdapter(MatrixSpeed speed,MatrixPush push) {matrixSpeed=Objects.requireNonNull(speed);matrixPush=Objects.requireNonNull(push);}
    private static final Map<HubStructure,List<BlockPos>> remoteMachines=new IdentityHashMap<>();
    private static final Map<HubStructure,TickPlan> tickPlans=new IdentityHashMap<>();
    private static final Map<HubStructure,Integer> dispatchCursors=new IdentityHashMap<>();
    private record StaticTarget(BlockPos pos,int speed,boolean selfAssembler) {}
    private record TickPlan(long gameTime,List<StaticTarget> targets) {}
    private static List<BlockPos> machines(ServerLevel l,HubStructure h) {
        return remoteMachines.computeIfAbsent(h,k->k.members().stream().filter(pos->{
            var be=l.getBlockEntity(pos);return be instanceof MolecularAssemblerBlockEntity || be!=null && extended(be) || be instanceof PatternProviderLogicHost pp && pp.getLogic() instanceof HubSelfAssembler;
        }).toList());
    }
    private static List<StaticTarget> staticTargets(ServerLevel level,HubStructure hub) {
        long now=level.getGameTime();
        var cached=tickPlans.get(hub);
        if(cached!=null && cached.gameTime==now) return cached.targets;
        var built=new ArrayList<StaticTarget>();
        for(var pos:machines(level,hub)) {
            if(!level.hasChunkAt(pos)) continue;
            var be=level.getBlockEntity(pos);
            if(be==null || be.isRemoved() || be instanceof IPowerChannelState power && !power.isActive()) continue;
            if(be instanceof PatternProviderLogicHost self && self.getLogic() instanceof HubSelfAssembler batch) {
                built.add(new StaticTarget(pos,1_000_000+Math.clamp(batch.ae2lpt$batchCapacity(),0,1_000_000),true));
            } else {
                built.add(new StaticTarget(pos,speed(be),false));
            }
        }
        built.sort(Comparator.comparingInt(StaticTarget::speed).reversed());
        var immutable=List.copyOf(built);
        tickPlans.put(hub,new TickPlan(now,immutable));
        return immutable;
    }
    private record Target(ICraftingMachine machine,Direction side,int speed) {}
    private static KeyCounter[] copyInputs(KeyCounter[] src) {
        var copy=new KeyCounter[src.length];
        for(int i=0;i<src.length;i++){copy[i]=new KeyCounter();copy[i].addAll(src[i]);}
        return copy;
    }
    /** null=not managed; false=native CPU may retry without losing its reservations. */
    public static Boolean dispatch(ICraftingProvider provider, IPatternDetails pattern, KeyCounter[] inputs) {
        var from=owner(provider);
        var hub=structure(from);
        if(hub==null || !isHubManagedProvider(from)) return null;
        if(!crafting(pattern) || !(provider instanceof PatternProviderLogic logic) || logic.isBusy()
                || logic.getCraftingLockedReason()!=LockCraftingMode.NONE
                || (!logic.getAvailablePatterns().contains(pattern)
                        && !com.example.ae2lightoptimizer.crafting.BroadcastDispatchContext.allows(logic, pattern))) return false;
        // Rippers execute atomically inside the existing CPU chain. Never push the same job a second time.
        if(from instanceof CraftingRipperBlockEntity) return null;
        var level=(ServerLevel)from.getLevel();
        boolean allowMatrixLockFree = logic.getConfigManager().getSetting(appeng.api.config.Settings.LOCK_CRAFTING_MODE)!=LockCraftingMode.LOCK_UNTIL_RESULT;
        var candidates=new ArrayList<Target>();
        for(var st:staticTargets(level,hub)) {
            if(!level.hasChunkAt(st.pos)) continue;
            var be=level.getBlockEntity(st.pos);
            if(be==null || be.isRemoved() || be instanceof IPowerChannelState power && !power.isActive()) continue;
            if(st.selfAssembler) {
                if(allowMatrixLockFree && be instanceof PatternProviderLogicHost self && self.getLogic() instanceof HubSelfAssembler
                        && !self.getLogic().isBusy() && self.getLogic().getCraftingLockedReason()==LockCraftingMode.NONE) {
                    var engine=self.getLogic();
                    var machine=new ICraftingMachine(){
                        public boolean acceptsPlans(){return true;}
                        public appeng.api.implementations.blockentities.PatternContainerGroup getCraftingMachineInfo(){return self.getTerminalGroup();}
                        public boolean pushPattern(IPatternDetails p,KeyCounter[] in,Direction unused){return engine.pushPattern(p,in);}
                    };
                    candidates.add(new Target(machine,Direction.UP,st.speed));
                }
                continue;
            }
            for(var side:Direction.values()) {
                var machine=ICraftingMachine.of(level,st.pos,side);
                if(machine!=null && machine.acceptsPlans()) { candidates.add(new Target(machine,side,st.speed));break;}
            }
        }
        // Adjacent third-party machines without a known remote-return contract may only receive directly.
        for(var side:Direction.values()) {
            var adjacent=from.getBlockPos().relative(side);
            if(!hub.contains(adjacent) || !level.hasChunkAt(adjacent)) continue;
            var be=level.getBlockEntity(adjacent);
            if(be==null || be.isRemoved() || be instanceof MolecularAssemblerBlockEntity || extended(be)
                    || be instanceof PatternProviderLogicHost pp && pp.getLogic() instanceof HubSelfAssembler
                    || be instanceof IPowerChannelState power && !power.isActive()) continue;
            var machine=ICraftingMachine.of(level,adjacent,side.getOpposite());
            if(machine!=null && machine.acceptsPlans()) candidates.add(new Target(machine,side.getOpposite(),speed(be)));
        }
        if(allowMatrixLockFree) {
            // Matrix outputs go to its own AE2 return service rather than the sending provider.
            int rate=matrixSpeed.get(level,hub);
            if(rate>0)candidates.add(new Target(null,null,rate));
        }
        if(candidates.size()>1) candidates.sort(Comparator.comparingInt(Target::speed).reversed()); // stable for ties
        int startCursor = dispatchCursors.getOrDefault(hub, 0);
        var previous=SENDER.get();
        SENDER.set(from.getBlockPos());
        try {
            int n=candidates.size();
            for(int lo=0;lo<n;) {
                int bandSpeed=candidates.get(lo).speed;
                int hi=lo+1;
                while(hi<n && candidates.get(hi).speed==bandSpeed) hi++;
                int span=hi-lo;
                int offset=span>1?Math.floorMod(startCursor,span):0;
                for(int k=0;k<span;k++) {
                    int idx=lo+(offset+k)%span;
                    var target=candidates.get(idx);
                    // A rejecting third-party capability must not alter the CPU's retry vector.
                    var attempt=copyInputs(inputs);
                    boolean accepted=target.machine==null ? matrixPush.run(level,hub,pattern,attempt) :
                        target.machine.pushPattern(pattern,attempt,target.side);
                    if(!accepted)continue;
                    if(span>1) dispatchCursors.put(hub,(offset+k+1)%span);
                    for(int i=0;i<inputs.length;i++){inputs[i].clear();inputs[i].addAll(attempt[i]);}
                    ((PatternProviderLogicInvoker)(Object)logic).ae2lightoptimizer$onPushPatternSuccess(pattern);
                    return true;
                }
                lo=hi;
            }
        } finally { if(previous==null) SENDER.remove();else SENDER.set(previous); }
        return false;
    }
    /** The assembler keeps its unaccepted remainder. Never synthesize an output or use adjacent storage. */
    public static ItemStack returnTo(BlockEntity machine, long origin, ItemStack stack) {
        if(stack.isEmpty() || !(machine.getLevel() instanceof ServerLevel l)) return stack;
        var at=BlockPos.of(origin);
        if(!l.hasChunkAt(at)) return stack;
        var hub=structure(machine);
        if(hub==null || !hub.contains(at)) return stack;
        if(!(l.getBlockEntity(at) instanceof PatternProviderLogicHost provider)) return stack;
        var received=provider.getLogic().getReturnInv().insert(AEItemKey.of(stack),stack.getCount(),Actionable.MODULATE,IActionSource.empty());
        if(received<=0) return stack;
        machine.setChanged();
        return received>=stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount()-(int)received);
    }
}

