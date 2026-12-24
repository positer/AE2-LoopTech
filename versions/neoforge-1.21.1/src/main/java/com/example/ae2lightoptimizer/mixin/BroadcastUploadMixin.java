package com.example.ae2lightoptimizer.mixin;

import appeng.api.networking.IGrid;
import com.example.ae2lightoptimizer.block.BroadcastTerminalChannel;
import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** ExtendedAE Plus lists providers independently from AE2's pattern access terminal. */
@Pseudo
@Mixin(targets = {"com.extendedae_plus.util.uploadPattern.ProviderUploadUtil",
        "com.extendedae_plus.util.uploadPattern.CtrlQPendingUploadUtil",
        "com.extendedae_plus.util.uploadPattern.MatrixUploadUtil"}, remap = false)
abstract class BroadcastUploadMixin {
    @Redirect(method = {"listAvailableProvidersFromGrid(Lappeng/api/networking/IGrid;)Ljava/util/List;",
            "listAvailableProvidersFromGrid(Ljava/lang/Object;)Ljava/util/List;",
            "listAllProvidersFromGrid(Lappeng/api/networking/IGrid;)Ljava/util/List;",
            "uploadFromEncodingMenuToAnyProvider(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/Object;)Z", "findProviderContainerByLocation"}, require = 0,
            at = @At(value = "INVOKE", target = "Lappeng/api/networking/IGrid;getActiveMachines(Ljava/lang/Class;)Ljava/util/Set;"))
    private static Set<?> ae2lpt$uploadChannels(IGrid grid, Class<?> type) {
        return BroadcastTerminalChannel.expand(grid, type);
    }

    @Redirect(method = {"findAllMatrixPatternInventories", "findSuperMatrices", "findProviderContainerByLocation"},
            require = 0, at = @At(value = "INVOKE", target = "Lappeng/api/networking/IGrid;getMachines(Ljava/lang/Class;)Ljava/util/Set;"))
    private static Set<?> ae2lpt$visibleMachines(IGrid grid, Class<?> type) {
        return BroadcastTerminalChannel.visible(grid, grid.getMachines(type));
    }
}
