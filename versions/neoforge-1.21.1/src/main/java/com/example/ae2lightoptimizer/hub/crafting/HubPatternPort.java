package com.example.ae2lightoptimizer.hub.crafting;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.inventories.BaseInternalInventory;
import appeng.api.inventories.InternalInventory;
import com.example.ae2lightoptimizer.hub.HubStructure;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.*;

/** Ephemeral index into the real provider slot. No ItemStack is owned, serialized, dropped or copied here. */
final class HubPatternPort implements InternalInventory {
    // An external pipe must use insert/extract (including simulations). Do not expose the raw
    // IItemHandlerModifiable overwrite operation: it has no remainder / rollback semantics.
    @Override public net.neoforged.neoforge.items.IItemHandler toItemHandler() {
        return new net.neoforged.neoforge.items.IItemHandler() {
            public int getSlots(){return size();}
            public ItemStack getStackInSlot(int i){return HubPatternPort.this.getStackInSlot(i).copy();}
            public int getSlotLimit(int i){return HubPatternPort.this.getSlotLimit(i);}
            public boolean isItemValid(int i,ItemStack stack){return HubPatternPort.this.isItemValid(i,stack);}
            public ItemStack insertItem(int i,ItemStack stack,boolean sim){return HubPatternPort.this.insertItem(i,stack,sim);}
            public ItemStack extractItem(int i,int n,boolean sim){return HubPatternPort.this.extractItem(i,n,sim);}
        };
    }
    private final BlockEntity shell; private final net.minecraft.core.Direction side;
    private HubStructure last;
    private long tick=Long.MIN_VALUE;
    private List<Range> ranges=List.of();
    private int slots;
    record Range(BlockEntity owner,InternalInventory inv,int first,int limit) {}
    HubPatternPort(BlockEntity shell,net.minecraft.core.Direction side) { this.shell=shell;this.side=side; }
    private boolean outward(HubStructure h) {
        var p=shell.getBlockPos();
        if(side!=null) return !h.contains(p.relative(side));
        for(var f:net.minecraft.core.Direction.values()) if(!h.contains(p.relative(f))) return true;
        return false;
    }
    private void refresh() {
        var h=HubCrafting.structure(shell); if(h!=null && !outward(h))h=null;
        long now=h==null ? Long.MIN_VALUE : shell.getLevel().getGameTime();
        if(last==h && tick==now) return;
        tick=now;last=h;slots=0;
        if(h==null){ranges=List.of();return;}
        var r=new ArrayList<Range>();
        for(var p:h.members()) {
            var b=shell.getLevel().getBlockEntity(p);var inv=HubCrafting.patternInventory(b);
            if(inv==null || inv.size()<=0) continue;
            int end=(int)Math.min(Integer.MAX_VALUE,(long)slots+inv.size());
            if(end==slots) break;
            r.add(new Range(b,inv,slots,end));slots=end;
        }
        ranges=List.copyOf(r);
    }
    private Range range(int slot) {
        refresh();int lo=0,hi=ranges.size()-1;
        while(lo<=hi){int m=(lo+hi)>>>1;var r=ranges.get(m);
            if(slot<r.first)hi=m-1;else if(slot>=r.limit)lo=m+1;
            else return !r.owner.isRemoved() && slot-r.first<r.inv.size()?r:null;
        }return null;
    }
    public int size(){refresh();return slots;}
    public int getSlotLimit(int slot){var r=range(slot);return r==null?0:r.inv.getSlotLimit(slot-r.first);}
    public ItemStack getStackInSlot(int slot){var r=range(slot);return r==null?ItemStack.EMPTY:r.inv.getStackInSlot(slot-r.first);}
    public void setItemDirect(int slot,ItemStack stack){var r=range(slot);if(r==null)throw new IndexOutOfBoundsException(slot);
        if(!stack.isEmpty() && (!isItemValid(slot,stack) || stack.getCount()>getSlotLimit(slot))) {
            if(ItemStack.matches(r.inv.getStackInSlot(slot-r.first),stack))return; // unchanged historical stack
            throw new IllegalArgumentException("Hub ports accept only a valid encoded crafting pattern");
        }
        r.inv.setItemDirect(slot-r.first,stack);}
    public boolean isItemValid(int slot,ItemStack stack){var r=range(slot);return r!=null && !stack.isEmpty() && HubCrafting.crafting(PatternDetailsHelper.decodePattern(stack,shell.getLevel())) && r.inv.isItemValid(slot-r.first,stack);}
    public ItemStack insertItem(int slot,ItemStack stack,boolean simulate){var r=range(slot);return r==null||!isItemValid(slot,stack)?stack:r.inv.insertItem(slot-r.first,stack,simulate);}
    public ItemStack extractItem(int slot,int amount,boolean simulate){var r=range(slot);return r==null?ItemStack.EMPTY:r.inv.extractItem(slot-r.first,amount,simulate);}
    
}

