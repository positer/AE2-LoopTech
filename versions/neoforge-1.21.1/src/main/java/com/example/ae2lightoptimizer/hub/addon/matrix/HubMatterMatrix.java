package com.example.ae2lightoptimizer.hub.addon.matrix;

import com.example.ae2lightoptimizer.hub.*;
import com.example.ae2lightoptimizer.hub.addon.tianshu.HubLightningAmplifiers;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.slf4j.LoggerFactory;

/** Alternative geometry only for Lightning's actual Matter Warping Matrix (not its TimeWheel CPU).
 * Port, core, threaders, thermal units, pattern storage, native job queue, energy and UUID remain original. */
public final class HubMatterMatrix implements HubStructures.Listener {
 private static final String OWNER="ae2lt:matter_matrix";
 private static HubMatterMatrix singleton;
 private final Abi a;
 private record Mount(HubStructure h, BlockEntity owner, BlockEntity port, Object attempt, Set<BlockPos> components, List<BlockPos> amplifiers){}
 private record BaseScan(BlockEntity owner, BlockEntity port, BlockPos core, String mode, LinkedHashMap<BlockPos,Enum<?>> all, int stores, int threads, int thermals){}
 private final Map<HubStructure,Mount> mounted=new IdentityHashMap<>();
 private final Map<HubStructure,Long> retry=new IdentityHashMap<>();
 private final Map<BlockEntity,Mount> byOwner=new IdentityHashMap<>();
 private HubMatterMatrix(Abi a){this.a=a;}
 public static void register(){
  if(singleton!=null||!ModList.get().isLoaded("ae2lt"))return;
  try{
   var t=new HubMatterMatrix(new Abi());
   singleton=t;
   HubLightningAmplifiers.register(new HubLightningAmplifiers.ClaimantProvider() {
    @Override public String owner(){return OWNER;}
    @Override public int priority(){return 20;}
    @Override public boolean isAmplifier(ServerLevel level, BlockPos pos){
     return kind(((Enum<?>)call(t.a.component,null,level,pos)).name())==Kind.AMP;
    }
    @Override public OptionalInt assessMaxAmplifiers(ServerLevel level, HubStructure hub){
     return t.assessAmplifierClaim(level,hub);
    }
   });
   HubStructures.acceptAdditional((l,p,b)->com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("ae2lt")&&t.realPart(l,p));
   HubStructures.listen(t);
  }
  catch(ReflectiveOperationException|LinkageError incompatible){LoggerFactory.getLogger("AE2LpT/MatterMatrix").info("Native matter matrix ABI not present; vanilla geometry left untouched.");}
 }
 private enum Kind { CONTROL,PORT,CORE,THREAD,THERMAL,AMP,STORE,IGNORE }
 private static Kind kind(String k){
  if(k.equals("MATRIX_CONTROLLER"))return Kind.CONTROL;if(k.equals("MATRIX_PORT"))return Kind.PORT;
  if(k.endsWith("_MAIN_CORE"))return Kind.CORE;if(k.startsWith("THREAD_UNIT_"))return Kind.THREAD;
  if(k.startsWith("THERMAL_CONTROL_UNIT_"))return Kind.THERMAL;if(k.equals("AMPLIFIER_UNIT"))return Kind.AMP;
  if(k.startsWith("PATTERN_STORAGE_"))return Kind.STORE;return Kind.IGNORE;
 }
 private boolean realPart(ServerLevel l,BlockPos p){return kind(((Enum<?>)call(a.component,null,l,p)).name())!=Kind.IGNORE;}
 @Override public void formed(ServerLevel l,HubStructure h){
  if(!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("ae2lt"))return;
  for(var p:h.members()){
   var be=l.getBlockEntity(p);
   if(a.ctrl.isInstance(be)){retry.put(h,l.getGameTime());return;}
  }
 }
 @Override public void tick(ServerLevel l,HubStructure h){
  if(!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("ae2lt"))return;
  Long nextTick=retry.get(h);
  if(nextTick==null || l.getGameTime()<nextTick)return;
  retry.put(h,l.getGameTime()+10);
  var current=mounted.get(h);
  try{
   var next=describe(l,h);
   if(current!=null){
    if(next==null || next.owner!=current.owner || next.port!=current.port || !(boolean)call(a.persistent,next.owner) || next.owner.isRemoved() || next.port.isRemoved()){
     detach(l,h,false);
     return;
    }
    if(next.components.equals(current.components) && (boolean)call(a.formed,current.owner))return;
    mounted.put(h,next);byOwner.put(next.owner,next);
    HubLightningAmplifiers.recordClaim(h,OWNER,next.amplifiers);
    a.clearIssue(next.owner);call(a.refresh,next.owner);
    if(!(boolean)call(a.formed,next.owner))detach(l,h,false);
    return;
   }
   if(next==null)return;
   if(!(boolean)call(a.persistent,next.owner)||next.owner.isRemoved()||next.port.isRemoved())return;
   var natural=call(a.scan,null,l,next.owner.getBlockPos(),call(a.orientation,next.owner));
   if((boolean)call(a.good,natural))return; // Fully valid native structure wins.
   var existing=(BlockPos)call(a.portOwner,next.port);if(existing!=null&&!existing.equals(next.owner.getBlockPos()))return;
   mounted.put(h,next);byOwner.put(next.owner,next);
   HubLightningAmplifiers.recordClaim(h,OWNER,next.amplifiers);
   a.clearIssue(next.owner);call(a.refresh,next.owner);
   if(!(boolean)call(a.formed,next.owner))detach(l,h,false);
  }catch(RuntimeException ex){
   retry.remove(h);
   detach(l,h,false);
   LoggerFactory.getLogger("AE2LpT/MatterMatrix").error("Matter matrix skipped at {}",h.anchor(),ex);
  }
 }
 @Override public void removed(ServerLevel l,HubStructure h,boolean unload){
  retry.remove(h);
  detach(l,h,unload);
 }
 private void detach(ServerLevel l,HubStructure h,boolean unload){
  var m=mounted.remove(h);if(m==null)return;
  try{if(!m.owner.isRemoved() && m.owner.getLevel()==l){call(a.persist,m.owner);call(unload?a.suspend:a.deform,m.owner);}}
  finally{byOwner.remove(m.owner);HubLightningAmplifiers.releaseClaim(h,OWNER);}
 }
 private BaseScan scanBase(ServerLevel l,HubStructure h){
  // No native owner = no optional-adapter traversal over a 13^3 hub.
  BlockEntity owner=null;
  for(var p:h.members()){var be=l.getBlockEntity(p);if(a.ctrl.isInstance(be)){if(owner!=null)return null;owner=be;}}
  if(owner==null)return null;
  var all=new LinkedHashMap<BlockPos,Enum<?>>();BlockEntity port=null;BlockPos core=null;String mode="";int stores=0,threads=0,thermals=0;
  for(var p:h.members()){
   if(!l.hasChunkAt(p))return null;var be=l.getBlockEntity(p);
   var c=(Enum<?>)call(a.component,null,l,p);Kind k=kind(c.name());if(k==Kind.IGNORE || k==Kind.AMP)continue;all.put(p.immutable(),c);
   switch(k){
    case PORT->{if(port!=null||!a.port.isInstance(be))return null;port=be;}
    case CORE->{if(core!=null)return null;core=p.immutable();mode=c.name();}
    case STORE->{if(!a.storage.isInstance(be))return null;var old=(BlockPos)call(a.storageOwner,be);if(old!=null&&!old.equals(owner.getBlockPos()))return null;stores++;}
    case THREAD->threads++;case THERMAL->thermals++;default->{}
   }
  }
  if(port==null||core==null||stores<1||stores>50||owner.isRemoved()||port.isRemoved())return null;
  boolean multi=mode.equals("MULTIDIMENSIONAL_MAIN_CORE");
  if(multi?(threads!=0||thermals!=0):(threads<1||threads+thermals>80))return null;
  return new BaseScan(owner,port,core,mode,all,stores,threads,thermals);
 }
 private OptionalInt assessAmplifierClaim(ServerLevel l,HubStructure h){
  if(!com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.hubBypass().allows("ae2lt"))return OptionalInt.empty();
  if(!retry.containsKey(h))return OptionalInt.empty();
  var base=scanBase(l,h);if(base==null)return OptionalInt.empty();
  if(!(boolean)call(a.persistent,base.owner))return OptionalInt.empty();
  var existing=(BlockPos)call(a.portOwner,base.port);if(existing!=null&&!existing.equals(base.owner.getBlockPos()))return OptionalInt.empty();
  if(!mounted.containsKey(h)){
   var natural=call(a.scan,null,l,base.owner.getBlockPos(),call(a.orientation,base.owner));
   if((boolean)call(a.good,natural))return OptionalInt.empty();
  }
  boolean multi=base.mode.equals("MULTIDIMENSIONAL_MAIN_CORE"),stable=base.mode.equals("STABLE_MAIN_CORE");
  if(multi || stable)return OptionalInt.of(0);
  return OptionalInt.of(Math.min(15,Math.max(0,80-base.threads-base.thermals)));
 }
 private Mount describe(ServerLevel l,HubStructure h){
  var base=scanBase(l,h);if(base==null)return null;
  var allocation=HubLightningAmplifiers.resolve(l,h);
  var myAmps=allocation.owned(OWNER);
  var unassigned=allocation.unassigned();
  int effectiveAmps=myAmps.size()+unassigned.size();
  boolean multi=base.mode.equals("MULTIDIMENSIONAL_MAIN_CORE"),stable=base.mode.equals("STABLE_MAIN_CORE");
  if(base.threads+base.thermals+effectiveAmps>80)return null;
  if(multi?(base.threads+base.thermals+effectiveAmps!=0):base.threads<1)return null;
  if(effectiveAmps>(stable?0:15))return null;
  for(var ampPos:myAmps){
   var c=(Enum<?>)call(a.component,null,l,ampPos);
   if(kind(c.name())!=Kind.AMP)return null;
   base.all.put(ampPos,c);
  }
  var members=new ArrayList<>();var craft=new ArrayList<>();var patterns=new ArrayList<>();Direction d=(Direction)call(a.orientation,base.owner);
  for(var entry:base.all.entrySet()){
   var p=entry.getKey();var c=entry.getValue();Kind k=kind(c.name());String role=switch(k){case CONTROL->"CONTROLLER";case PORT->"PORT_CANDIDATE";case STORE->"PATTERN_BAY";default->"CRAFTING_BAY";};
   // Native thermal falloff takes Manhattan distance from the main core. Translate actual offsets
   // into the native local frame, never collapse every cooler onto the center.
   var local=a.origin.offset(p.getX()-base.core.getX(),p.getY()-base.core.getY(),p.getZ()-base.core.getZ());
   var mem=make(a.member,p,local,Enum.valueOf(a.role,role),c);members.add(mem);if(k==Kind.STORE)patterns.add(mem);else if(k!=Kind.CONTROL&&k!=Kind.PORT)craft.add(mem);
  }
  var lo=h.memberBound(base.all.keySet(),false);var hi=h.memberBound(base.all.keySet(),true);
  var r=make(a.result,base.owner.getBlockPos(),d,lo,hi,base.port.getBlockPos(),List.copyOf(members),List.copyOf(craft),List.copyOf(patterns));
  return new Mount(h,base.owner,base.port,make(a.attempt,d,List.of(),r),Set.copyOf(base.all.keySet()),List.copyOf(myAmps));
 }
 public static Object attempt(BlockEntity b){var m=singleton==null?null:singleton.byOwner.get(b);return m==null?null:m.attempt;}
 public static Boolean loaded(BlockEntity b){var m=singleton==null?null:singleton.byOwner.get(b);if(m==null)return null;
  if(!(b.getLevel() instanceof ServerLevel l))return false;var p=m.h.anchor();var end=m.h.max();
  for(int x=p.getX()>>4;x<=end.getX()>>4;x++)for(int z=p.getZ()>>4;z<=end.getZ()>>4;z++)if(!l.getChunkSource().hasChunk(x,z))return false;return true;}
 public static void suspendWhenMissing(BlockEntity b){if(singleton!=null && singleton.byOwner.containsKey(b))call(singleton.a.suspend,b);}
 public static boolean skipPaint(BlockEntity b,BlockPos p){var m=singleton==null?null:singleton.byOwner.get(b);return m!=null&&!m.components.contains(p);}
 private static Object call(Method m,Object target,Object...args){try{return m.invoke(target,args);}catch(ReflectiveOperationException e){throw new IllegalStateException(m.toString(),e);}}
 private static Object make(Constructor<?> c,Object...args){try{return c.newInstance(args);}catch(ReflectiveOperationException e){throw new IllegalStateException(c.toString(),e);}}
 private static class Abi{
  final Class<?> ctrl,port,storage;final Class<? extends Enum> role;final Constructor<?> member,result,attempt;
  final Field issue; void clearIssue(Object c){try{issue.set(c,null);}catch(IllegalAccessException ex){throw new IllegalStateException(ex);}}
  final BlockPos origin;final Method component,scan,good,orientation,formed,persistent,portOwner,storageOwner,refresh,deform,suspend,persist;
  Abi()throws ReflectiveOperationException{
   final String base="com.moakiee.ae2lt.",logic=base+"logic.craft.",be=base+"blockentity.";
   ctrl=Class.forName(be+"MatrixControllerBlockEntity");port=Class.forName(be+"MatrixPortBlockEntity");storage=Class.forName(be+"MatrixPatternStorageBlockEntity");
   var sc=Class.forName(logic+"MatrixMultiblockScanner");var cp=Class.forName(logic+"MatrixMultiblockComponent");role=Class.forName(logic+"MatrixMultiblockRole").asSubclass(Enum.class);
   var m=Class.forName(logic+"MatrixMultiblockMember");var r=Class.forName(logic+"MatrixMultiblockScanResult");var at=Class.forName(logic+"MatrixMultiblockScanAttempt");
   component=sc.getMethod("componentAt",BlockGetter.class,BlockPos.class);scan=sc.getMethod("scan",Level.class,BlockPos.class,Direction.class);good=at.getMethod("formed");
   var template=Class.forName(logic+"MatrixMultiblockTemplate");var field=template.getDeclaredField("CRAFTING_CENTER_LOCAL");field.setAccessible(true);origin=(BlockPos)field.get(null);
   member=m.getConstructor(BlockPos.class,BlockPos.class,role,cp);result=r.getDeclaredConstructor(BlockPos.class,Direction.class,BlockPos.class,BlockPos.class,BlockPos.class,List.class,List.class,List.class);result.setAccessible(true);
   attempt=at.getConstructor(Direction.class,List.class,r);orientation=ctrl.getMethod("getOrientation");formed=ctrl.getMethod("isFormed");persistent=ctrl.getMethod("isPersistentStateOwner");
   portOwner=port.getMethod("getControllerPos");storageOwner=storage.getMethod("getControllerPos");persist=ctrl.getMethod("persistRuntimeStateIfChanged");
   issue=ctrl.getDeclaredField("primaryScanIssue");issue.setAccessible(true);
   refresh=ctrl.getDeclaredMethod("refreshStructure");deform=ctrl.getDeclaredMethod("deform");suspend=ctrl.getDeclaredMethod("suspendForUnloadedChunks");
   for(var method:List.of(refresh,deform,suspend))method.setAccessible(true);
  }
 }
}
