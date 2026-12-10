package com.example.ae2lightoptimizer.mixin;

import appeng.blockentity.networking.ControllerBlockEntity;
import appeng.menu.AEBaseMenu;
import appeng.menu.guisync.GuiSync;
import appeng.menu.me.networktool.NetworkStatusMenu;
import appeng.util.Platform;
import com.example.ae2lightoptimizer.controller.LoopControllerEntity;
import com.example.ae2lightoptimizer.controller.LoopControllerMenuActions;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = NetworkStatusMenu.class, remap = false)
abstract class LoopControllerStatusMenuMixin extends AEBaseMenu implements LoopControllerMenuActions {
    @Unique private static final appeng.menu.guisync.ClientActionKey<Void> OPEN_LINK =
            new appeng.menu.guisync.ClientActionKey<>("ae2lptOpenControllerLink");
    @Unique private static final appeng.menu.guisync.ClientActionKey<Void> TOGGLE_FE =
            new appeng.menu.guisync.ClientActionKey<>("ae2lptToggleControllerFe");

    @GuiSync(44) public boolean ae2lptRefillFromFe;

    protected LoopControllerStatusMenuMixin(MenuType<?> type, int id, Inventory inventory, Object host) {
        super(type, id, inventory, host);
    }

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lappeng/blockentity/networking/ControllerBlockEntity;)V",
            at = @At("TAIL"))
    private void registerLoopActions(int id, Inventory inventory, ControllerBlockEntity host, CallbackInfo ci) {
        if (!(host instanceof LoopControllerEntity)) return;
        registerClientAction(OPEN_LINK, this::openLoopControllerLink);
        registerClientAction(TOGGLE_FE, this::toggleLoopControllerFeRefill);
    }

    @Inject(method = "broadcastChanges", at = @At("HEAD"))
    private void updateFeSetting(CallbackInfo ci) {
        if (isServerSide() && getBlockEntity() instanceof LoopControllerEntity controller) {
            ae2lptRefillFromFe = controller.refillFromFe();
        }
    }

    @Override public boolean loopController() {
        return getBlockEntity() instanceof LoopControllerEntity;
    }

    @Override public boolean loopControllerFeRefill() {
        return ae2lptRefillFromFe;
    }

    @Override public void openLoopControllerLink() {
        if (isClientSide()) {
            sendClientAction(OPEN_LINK);
        } else if (authorized()) {
            ((LoopControllerEntity) getBlockEntity()).openLinkMenu(getPlayer());
        }
    }

    @Override public void toggleLoopControllerFeRefill() {
        if (isClientSide()) {
            sendClientAction(TOGGLE_FE);
        } else if (authorized()) {
            ((LoopControllerEntity) getBlockEntity()).toggleFeRefill();
        }
    }

    @Unique private boolean authorized() {
        if (!(getBlockEntity() instanceof LoopControllerEntity controller)
                || getPlayer().containerMenu != this || !stillValid(getPlayer())) return false;
        return Platform.hasPermissions(new appeng.api.util.DimensionalBlockPos(
                controller.getLevel(), controller.getBlockPos()), getPlayer());
    }
}
