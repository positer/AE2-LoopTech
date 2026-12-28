package com.example.ae2lightoptimizer.mixin.tianshu;

import appeng.crafting.execution.CraftingCpuLogic;
import com.example.ae2lightoptimizer.hub.cpu.HubSplitGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets="cn.furina.ae2split.split.SplitCpuManager",remap=false)
abstract class HubSplitCheckpointMixin {
    // Split 1.2.6 validates the list container with TAG_LIST correctly, but
    // getList takes the *element* type (the saved native children are compounds).
    // Limit the compatibility correction to restoration of a validated hub snapshot.
    @Redirect(method="readChildren",
            at=@At(value="INVOKE",
                    target="Lnet/minecraft/nbt/CompoundTag;getList(Ljava/lang/String;I)Lnet/minecraft/nbt/ListTag;",
                    remap=false), require=0)
    private static ListTag ae2lpt$readNativeChildCompounds(CompoundTag parent,String key,int elementType){
        if(HubSplitGuard.restoring() && elementType==Tag.TAG_LIST && key.equals("ae2split_children")){
            return parent.getList(key,Tag.TAG_COMPOUND);
        }
        return parent.getList(key,elementType);
    }

    /** Manager still unpublishes and marks the children destroyed. Returning their actual
     * reserved stacks after snapshotting would allow those stacks to be used twice. */
    @Redirect(method="destroyChildren",
            at=@At(value="INVOKE",target="Lappeng/crafting/execution/CraftingCpuLogic;cancel()V",remap=false), require=0)
    private static void ae2lpt$cancelUnlessAlreadyCheckpointed(CraftingCpuLogic logic){
        if(!HubSplitGuard.checkpointing())logic.cancel();
    }
}
