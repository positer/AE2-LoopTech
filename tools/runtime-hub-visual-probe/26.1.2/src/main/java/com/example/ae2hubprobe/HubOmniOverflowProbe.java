package com.example.ae2hubprobe;
import com.example.ae2lightoptimizer.client.OmniConnectorScreen;
import com.example.ae2lightoptimizer.omni.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.nio.file.*;
import java.util.*;
/** Disposable isolated world only. Real directory, real BEs, native AE2 buttons, no synthetic rows. */
public final class HubOmniOverflowProbe {
 final MinecraftServer server; final Path evidence; final BlockPos base=new BlockPos(62,192,58);
 final Set<String> seen=new HashSet<>(); volatile Throwable failure; volatile boolean built; int ticks,phase; boolean done;
 public HubOmniOverflowProbe(MinecraftServer server,Path evidence){this.server=server;this.evidence=evidence;}
 void setup(){try{
 var l=server.overworld();var player=server.getPlayerList().getPlayers().getFirst();
 player.connection.teleport(base.getX()+.5,base.getY(),base.getZ()+2.5,180,0);
 l.setBlockAndUpdate(base.south(2).below(),Blocks.STONE.defaultBlockState());
 var directory=OmniLinkSavedData.get(server);String[] ids=new String[13];
 for(int i=0;i<13;i++)ids[i]=directory.create(String.format(Locale.ROOT,"QA-%02d",i+1)).id();
 for(int i=0;i<25;i++){BlockPos p=base.offset(i%5*2,0,i/5*2);
 l.setBlockAndUpdate(p.west(),Blocks.STONE.defaultBlockState());
 l.setBlockAndUpdate(p,OmniContent.BLOCK.get().defaultBlockState().setValue(BlockStateProperties.FACING,Direction.EAST));
 ((OmniConnectorBlockEntity)l.getBlockEntity(p)).selectLink(ids[i<13?i:0]);}
 built=true;
 }catch(Throwable e){failure=e;}}
 void open(){try{var l=server.overworld();((OmniConnectorBlockEntity)l.getBlockEntity(base)).open(server.getPlayerList().getPlayers().getFirst());}catch(Throwable e){failure=e;}}
 AbstractWidget button(OmniConnectorScreen s,String name)throws Exception{var f=appeng.client.gui.AEBaseScreen.class.getDeclaredField("widgets");f.setAccessible(true);return ((com.example.ae2lightoptimizer.mixin.WidgetContainerAccessor)f.get(s)).ae2lightoptimizer$getWidgets().get(name);}
 void click(OmniConnectorScreen s,String n)throws Exception{var b=button(s,n);if(!b.active)throw new IllegalStateException("inactive "+n);s.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(b.getX()+8,b.getY()+8,new net.minecraft.client.input.MouseButtonInfo(0,0)),false);}
 void shot(Minecraft mc,String n){Screenshot.grab(evidence.toFile(),n+".png",mc.getMainRenderTarget(),1, msg->{});}
 void check(boolean ok,String m){if(!ok)throw new IllegalStateException(m);}
 void record(String s)throws Exception{Files.writeString(evidence.resolve("omni-overflow.txt"),s+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
 public boolean tick(Minecraft mc){if(done)return true;try{ticks++;if(failure!=null)throw new IllegalStateException(failure);check(ticks<1800,"timeout phase="+phase);
 if(phase==0){server.execute(this::setup);phase++;return false;}
 if(ticks%30!=0)return false;
 if(phase==1){if(!built)return false;server.execute(this::open);phase++;return false;}
 if(!(mc.screen instanceof OmniConnectorScreen s)||!(mc.player.containerMenu instanceof OmniConnectorMenu m))return false;
 var rows=m.entries(); if(phase==2){if(rows.size()!=6||rows.getFirst().endpoints()!=13)return false;
 check(m.page==0&&m.pages==3&&!button(s,"previous").active,"first page");for(var e:rows){check(e.endpoints()>0,"offline "+e);seen.add(e.id());}record("page1 "+rows);shot(mc,"omni-01-first");var b=button(s,"next");s.mouseScrolled(b.getX()-10,b.getY()-30,0,-1);phase++;}
 else if(phase==3){check(m.page==0,"wheel changed page");record("wheel did not navigate");click(s,"next");phase++;}
 else if(phase==4){check(m.page==1&&rows.size()==6,"page2");for(var e:rows){check(e.endpoints()>0,"offline "+e);seen.add(e.id());}record("page2 "+rows);shot(mc,"omni-02-second");click(s,"next");phase++;}
 else if(phase==5){check(m.page==2&&rows.size()==1&&!button(s,"next").active,"last");check(rows.getFirst().endpoints()>0,"last offline");seen.add(rows.getFirst().id());check(seen.size()==13,"distinct links");record("last "+rows);shot(mc,"omni-03-last");click(s,"previous");phase++;}
 else if(phase==6){check(m.page==1,"back");record("PASS: 13 channels, 25 loaded physical connectors, 6/6/1; native buttons; wheel leaves page unchanged");mc.player.closeContainer();done=true;}
 }catch(Throwable e){try{record("FAIL "+e);}catch(Exception ignored){}throw new IllegalStateException("omni overflow fixture",e);}return done;}
}

