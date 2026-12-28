package com.example.ae2lightoptimizer.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.me.crafting.CraftAmountScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.NumberEntryWidget;
import appeng.menu.me.crafting.CraftAmountMenu;
import com.example.ae2lightoptimizer.crafting.BulkQuantity;
import com.example.ae2lightoptimizer.menu.BulkMenu;
import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftAmountScreen.class, remap = false, priority = 500)
abstract class BulkAmountScreenMixin extends AEBaseScreen<CraftAmountMenu> {
    @Shadow @Final private Button next;
    @Shadow @Final private NumberEntryWidget amountToCraft;
    @Shadow private void confirm() { throw new AssertionError(); }
    @Unique private boolean ae2lpt$enabled;
    @Unique private boolean ae2lpt$overflow;
    @Unique private String ae2lpt$armed;
    @Unique private String ae2lpt$quantity;
    @Unique private Tooltip ae2lpt$previousTip;
    @Unique private Tooltip ae2lpt$customTip;

    protected BulkAmountScreenMixin(CraftAmountMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ae2lpt$setup(CallbackInfo ci) {
        if (!(menu instanceof BulkMenu)) return;
        ae2lpt$enabled = true;
        var field = ((BulkNumberAccessor) amountToCraft).ae2lpt$field();
        // Keep one extra character so an overlong paste cannot become a valid prefix.
        field.setMaxLength(BulkQuantity.MAX_INPUT_LENGTH + 1);
        field.setOnConfirm(this::confirm);
        amountToCraft.setOnChange(this::ae2lpt$refresh);
    }

    @Unique
    private void ae2lpt$refresh() {
        ae2lpt$armed = null;
        ae2lpt$quantity = null;
        if (ae2lpt$customTip != null) {
            if (next.getTooltip() == ae2lpt$customTip) next.setTooltip(ae2lpt$previousTip);
            ae2lpt$customTip = null;
        }
        var field = ((BulkNumberAccessor) amountToCraft).ae2lpt$field();
        String raw = field.getValue();
        // AE2 narrows its BigDecimal via longValue(). Never let an unsupported
        // expression, including a missing-amount order, wrap into a small job.
        ae2lpt$overflow = ((BulkNumberAccessor) amountToCraft).ae2lpt$decimal()
                .filter(value -> value.abs().compareTo(java.math.BigDecimal.valueOf(Integer.MAX_VALUE)) > 0)
                .isPresent() || raw.length() > BulkQuantity.MAX_INPUT_LENGTH;
        var stack = menu.getWhatToCraft();
        if (stack == null) return;
        var count = BulkQuantity.parse(raw);
        if (count == null || !(stack.what() instanceof AEItemKey)) {
            boolean missing = raw.startsWith("=") && (ae2lpt$overflow || BulkQuantity.parse(raw.substring(1)) != null);
            boolean invalid = !raw.isBlank() && amountToCraft.getIntValue().orElse(0) <= 0;
            if (ae2lpt$overflow || missing || count != null || invalid && stack.what() instanceof AEItemKey) {
                ae2lpt$overflow = true;
                field.setTextColor(0xFFB02020);
                String message = !(stack.what() instanceof AEItemKey) ? "item_only" : missing ? "absolute" : "format";
                ae2lpt$tip(Component.translatable("gui.ae2lpt.bulk." + message));
            }
            return;
        }
        ae2lpt$quantity = count.toString();
        field.setTextColor(0xFF008080);
        ae2lpt$tip(Component.translatable("gui.ae2lpt.bulk.preview",
                stack.what().getDisplayName(), ae2lpt$quantity));
    }

    @Unique
    private void ae2lpt$tip(Component text) {
        ((BulkNumberAccessor) amountToCraft).ae2lpt$field().setTooltipMessage(List.of(text));
        ae2lpt$previousTip = next.getTooltip();
        ae2lpt$customTip = Tooltip.create(text);
        next.setTooltip(ae2lpt$customTip);
    }

    @Inject(method = "updateBeforeRender", at = @At("TAIL"))
    private void ae2lpt$update(CallbackInfo ci) {
        if (!ae2lpt$enabled) return;
        if (ae2lpt$quantity == null) {
            if (ae2lpt$overflow) {
                next.active = false;
                next.setMessage(Component.translatable("gui.ae2lpt.bulk.check"));
            }
            return;
        }
        next.active = true;
        next.setMessage(Component.translatable(ae2lpt$armed == null
                ? "gui.ae2lpt.bulk.bulk" : "gui.ae2lpt.bulk.accept"));
    }

    @Inject(method = "confirm", at = @At("HEAD"), cancellable = true)
    private void ae2lpt$confirm(CallbackInfo ci) {
        if (!ae2lpt$enabled) return;
        if (ae2lpt$quantity == null) {
            if (ae2lpt$overflow) ci.cancel();
            return;
        }
        ci.cancel();
        if (!ae2lpt$quantity.equals(ae2lpt$armed)) {
            ae2lpt$armed = ae2lpt$quantity;
            return;
        }
        ((BulkMenu) menu).ae2lpt$requestBulk(ae2lpt$quantity);
        ae2lpt$armed = null;
    }
}
