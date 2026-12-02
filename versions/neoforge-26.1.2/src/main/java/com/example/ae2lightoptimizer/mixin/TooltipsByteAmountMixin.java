package com.example.ae2lightoptimizer.mixin;

import appeng.core.localization.Tooltips;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Guards AE2's {@link Tooltips#getByteAmount(long)} against {@link ArrayIndexOutOfBoundsException}
 * when formatting storage sizes >= 1000 * highest native unit (e.g. {@link Long#MAX_VALUE} from
 * infinite loop cells in an integrated CPU on AE2 1.21.1 where {@code BYTE_NUMS} stops at TiB).
 */
@Mixin(value = Tooltips.class, remap = false)
abstract class TooltipsByteAmountMixin {
    @Shadow
    @Final
    private static long[] BYTE_NUMS;

    private static final long[] AE2LPT_EXTENDED_BYTE_NUMS = {
        1L << 10, 1L << 20, 1L << 30, 1L << 40, 1L << 50, 1L << 60
    };
    private static final String[] AE2LPT_EXTENDED_BYTE_UNITS = {
        "k", "M", "G", "T", "P", "E"
    };

    @Inject(method = "getByteAmount(J)Lappeng/core/localization/Tooltips$Amount;",
            at = @At("HEAD"), cancellable = true)
    private static void ae2lpt$guardLargeByteAmount(long amount, CallbackInfoReturnable<Tooltips.Amount> cir) {
        long[] nativeNums = BYTE_NUMS;
        if (nativeNums.length == 0 || amount < nativeNums[0]) {
            return;
        }
        if (amount / nativeNums[nativeNums.length - 1] < 1000L) {
            return;
        }
        int i = 0;
        while (i < AE2LPT_EXTENDED_BYTE_NUMS.length - 1 && amount / AE2LPT_EXTENDED_BYTE_NUMS[i] >= 1000L) {
            i++;
        }
        cir.setReturnValue(new Tooltips.Amount(
                Tooltips.getAmount((double) amount, AE2LPT_EXTENDED_BYTE_NUMS[i]),
                AE2LPT_EXTENDED_BYTE_UNITS[i]));
    }
}
