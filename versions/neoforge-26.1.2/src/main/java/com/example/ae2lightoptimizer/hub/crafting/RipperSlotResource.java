package com.example.ae2lightoptimizer.hub.crafting;

import appeng.api.inventories.InternalInventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.*;

/** Ripper's sparse dynamic tail isn't a platform Container; snapshot real slots, including grown/shrunk tail rows. */
final class RipperSlotResource implements ResourceHandler<ItemResource> {
    private final InternalInventory inv;
    RipperSlotResource(InternalInventory inv){this.inv=inv;}
    public int size(){return inv.size();}
    public ItemResource getResource(int i){return ItemResource.of(inv.getStackInSlot(i));}
    public long getAmountAsLong(int i){return inv.getStackInSlot(i).getCount();}
    public long getCapacityAsLong(int i,ItemResource resource){return inv.getSlotLimit(i);}
    public boolean isValid(int i,ItemResource resource){return !resource.isEmpty()&&inv.isItemValid(i,resource.toStack());}
    private void snapshot(int i,TransactionContext tx){
       // Each operation snapshots its physical stack before consuming the input. NeoForge unwinds in reverse order.
       new SnapshotJournal<ItemStack>(){
         protected ItemStack createSnapshot(){return inv.getStackInSlot(i).copy();}
         protected void revertToSnapshot(ItemStack before){inv.setItemDirect(i,before);}
       }.updateSnapshots(tx);
    }
    public int insert(int i,ItemResource k,int n,TransactionContext tx){
       if(n<=0||!isValid(i,k)||!inv.getStackInSlot(i).isEmpty())return 0;
       snapshot(i,tx);return 1-inv.insertItem(i,k.toStack(1),false).getCount();
    }
    public int extract(int i,ItemResource k,int n,TransactionContext tx){
       if(n<=0||k.isEmpty()||!k.matches(inv.getStackInSlot(i)))return 0;
       snapshot(i,tx);return inv.extractItem(i,n,false).getCount();
    }
}

