package com.example.ae2lightoptimizer.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.menu.AEBaseMenu;
import appeng.menu.me.crafting.CraftAmountMenu;
import com.example.ae2lightoptimizer.block.BulkOrder;
import com.example.ae2lightoptimizer.menu.BulkMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftAmountMenu.class, remap = false, priority = 500)
abstract class BulkAmountMenuMixin extends AEBaseMenu implements BulkMenu {
    @Unique private static final appeng.menu.guisync.ClientActionKey<String> ae2lpt$action =
            new appeng.menu.guisync.ClientActionKey<>("ae2lptBulk");
    @Shadow private AEKey whatToCraft;
    @Unique private boolean ae2lpt$consumed;

    protected BulkAmountMenuMixin(MenuType<?> type, int id, Inventory inventory, Object host) {
        super(type, id, inventory, host);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ae2lpt$register(CallbackInfo ci) {
        registerClientAction(ae2lpt$action, net.minecraft.network.codec.ByteBufCodecs.stringUtf8(80), this::ae2lpt$requestBulk);
    }

    @Override
    public void ae2lpt$requestBulk(String amount) {
        if (ae2lpt$consumed) return;
        if (!isServerSide()) {
            sendClientAction(ae2lpt$action, amount);
            return;
        }
        var player = getPlayer();
        // Ignore old packets without closing the player's new menu. A request for the
        // still-open menu is single-use, including any denial after confirmation.
        if (player.containerMenu != this) return;
        ae2lpt$consumed = true;
        if (getLocator() == null || !stillValid(player) || !(whatToCraft instanceof AEItemKey item)) {
            player.sendSystemMessage(Component.translatable("gui.ae2lpt.bulk.invalid"));
            player.closeContainer();
            return;
        }
        if (player.isSpectator() || !player.mayBuild()) {
            player.sendSystemMessage(Component.translatable("gui.ae2lpt.bulk.denied"));
            player.closeContainer();
            return;
        }
        var menu = (CraftAmountMenu) (Object) this;
        var current = getLocator().locate(player, appeng.api.storage.ISubMenuHost.class);
        var host = getActionHost();
        var node = host == null ? null : host.getActionableNode();
        if (!(current instanceof appeng.api.networking.security.IActionHost live)
                || node == null || live.getActionableNode() != node || !node.isActive()) {
            player.sendSystemMessage(Component.translatable("gui.ae2lpt.bulk.invalid"));
            player.closeContainer();
            return;
        }
        var result = BulkOrder.submit(node.getGrid(), item, amount);
        if (result.success()) {
            player.sendSystemMessage(Component.translatable("gui.ae2lpt.bulk.done",
                    item.getDisplayName(), result.produced().toString()));
        } else if (result.missingItem() != null) {
            player.sendSystemMessage(Component.translatable("gui.ae2lpt.bulk.shortage",
                    result.missingItem().getDisplayName(), result.missingCount().toString()));
        } else {
            player.sendSystemMessage(Component.translatable("gui.ae2lpt.bulk." + result.status()));
        }
        menu.getHost().returnToMainMenu(player, menu);
    }
}
