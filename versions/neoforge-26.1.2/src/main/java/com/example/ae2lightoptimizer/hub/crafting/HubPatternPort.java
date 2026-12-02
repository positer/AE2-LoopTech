package com.example.ae2lightoptimizer.hub.crafting;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.inventories.BaseInternalInventory;
import appeng.api.inventories.InternalInventory;
import com.example.ae2lightoptimizer.hub.HubStructure;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.*;

/** Ephemeral index into the real provider slot. No ItemStack is owned, serialized, dropped or copied here. */
final class HubPatternPort extends BaseInternalInventory {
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
    private static net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource> physical(Range r) {
        return r.inv instanceof com.example.ae2lightoptimizer.block.RipperPatternInventory ? new RipperSlotResource(r.inv) : r.inv.toResourceHandler();
    }
    // Forward the original transaction to the physical slot's transactional handler; never snapshot a virtual slot index.
    @Override protected net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource> createResourceHandler() {
        return new net.neoforged.neoforge.transfer.ResourceHandler<>() {
            public int size(){return HubPatternPort.this.size();}
            public net.neoforged.neoforge.transfer.item.ItemResource getResource(int i){var r=range(i);return r==null?net.neoforged.neoforge.transfer.item.ItemResource.EMPTY:physical(r).getResource(i-r.first);}
            public long getAmountAsLong(int i){var r=range(i);return r==null?0:physical(r).getAmountAsLong(i-r.first);}
            public long getCapacityAsLong(int i,net.neoforged.neoforge.transfer.item.ItemResource k){var r=range(i);return r==null?0:physical(r).getCapacityAsLong(i-r.first,k);}
            public boolean isValid(int i,net.neoforged.neoforge.transfer.item.ItemResource k){return !k.isEmpty() && isItemValid(i,k.toStack());}
            public int insert(int i,net.neoforged.neoforge.transfer.item.ItemResource k,int n,net.neoforged.neoforge.transfer.transaction.TransactionContext tx){var r=range(i);return r==null||!isValid(i,k)?0:physical(r).insert(i-r.first,k,n,tx);}
            public int extract(int i,net.neoforged.neoforge.transfer.item.ItemResource k,int n,net.neoforged.neoforge.transfer.transaction.TransactionContext tx){var r=range(i);return r==null?0:physical(r).extract(i-r.first,k,n,tx);}
        };
    }
}

