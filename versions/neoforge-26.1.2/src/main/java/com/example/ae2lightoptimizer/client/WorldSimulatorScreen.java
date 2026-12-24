package com.example.ae2lightoptimizer.client;

import appeng.client.api.AEKeyRendering;
import appeng.api.stacks.GenericStack;
import appeng.api.orientation.RelativeSide;
import net.minecraft.client.renderer.Rect2i;
import appeng.api.upgrades.Upgrades;
import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.IconButton;
import appeng.client.gui.widgets.ProgressBar;
import appeng.client.gui.widgets.UpgradesPanel;
import appeng.menu.SlotSemantics;
import appeng.util.Icon;
import com.example.ae2lightoptimizer.world.WorldSimulatorMenu;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class WorldSimulatorScreen extends AEBaseScreen<WorldSimulatorMenu> {
    private static final String LABEL = "gui.ae2lpt.world_simulator.";
    private static final int INPUT_X = 8, OUTPUT_X = 155, TANK_Y = 30;
    private static final int TANK_WIDTH = 18, TANK_HEIGHT = 54;
    private static final int RECESS_SHADOW = 0xff858a9a;
    private static final int RECESS_LIGHT = 0xffeceef4;
    private static final int ITEM_WELL = 0xffa9aebe;
    private static final int FLUID_WELL = 0xff777e8e;

    private final WorldSimulatorSidesScreen sides;
    private int pendingClear = -1;
    private long pendingClearTime;

    WorldSimulatorScreen(WorldSimulatorMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
        Blitter progressTrack = style.getImage("progressTrack").copy();
        widgets.add("progressBar", new ProgressBar(menu, style.getImage("progressBar"), ProgressBar.Direction.VERTICAL) {
            @Override
            public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                if (menu.isRecrystallizer() && isSideConfigurationOpen()) return;
                progressTrack.dest(getX(), getY()).blit(graphics);
                super.extractWidgetRenderState(graphics, mouseX, mouseY, partialTick);
            }
        });
        widgets.add("upgrades", new UpgradesPanel(menu.getSlots(SlotSemantics.UPGRADE),
                () -> Upgrades.getTooltipLinesForMachine(menu.upgrades().getUpgradableItem())));
        addToLeftToolbar(new ModeButton(() -> menu.activeOutput ? Icon.AUTO_EXPORT_ON : Icon.AUTO_EXPORT_OFF,
                () -> List.of(tr("active_output"), tr(menu.activeOutput ? "active_output.on" : "active_output.off")),
                () -> send(WorldSimulatorMenu.TOGGLE_ACTIVE_OUTPUT)));
        Blitter sideConfigIcon = style.getImage("sideConfigIcon").copy();
        addToLeftToolbar(new ModeButton(() -> null, () -> List.of(tr("sides"), tr("sides_hint")),
                () -> { if (isSideConfigurationOpen()) backToSimulator(); else openSideConfiguration(); }) {
            @Override public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                super.extractContents(graphics, mouseX, mouseY, partialTick);
                // This asymmetric glyph includes its lower shadow. Align its visible center
                // while keeping the blit on whole framebuffer pixels at odd GUI scales.
                var window = minecraft.getWindow();
                float scaleX = (float) window.getWidth() / window.getGuiScaledWidth();
                float scaleY = (float) window.getHeight() / window.getGuiScaledHeight();
                float dx = Math.round((getX() + 0.5f) * scaleX) / scaleX - getX();
                float dy = Math.round((getY() + 1.5f) * scaleY) / scaleY - getY();
                var pose = graphics.pose();
                pose.pushMatrix();
                try {
                    pose.translate(dx, dy);
                    sideConfigIcon.dest(getX(), getY()).blit(graphics);
                } finally {
                    pose.popMatrix();
                }
            }
        });
        addToLeftToolbar(new ModeButton(() -> switch (menu.redstoneMode) {
            case 1 -> Icon.REDSTONE_HIGH; case 2 -> Icon.REDSTONE_LOW; default -> Icon.REDSTONE_IGNORE;
        }, () -> List.of(tr("redstone"), tr("redstone." + menu.redstoneMode)), () -> send(WorldSimulatorMenu.CYCLE_REDSTONE)));

        addToLeftToolbar(new NetworkButton(() -> menu.networkInteraction,
                () -> send(WorldSimulatorMenu.TOGGLE_NETWORK)));
        if (!menu.isRecrystallizer()) {
            addToLeftToolbar(new ModeButton(() -> Icon.TAB_PROCESSING, WorldSimulatorScreen::roleTooltip, () -> {}));
        }

        sides = new WorldSimulatorSidesScreen(this::backToSimulator, this::send,
                menu::machineItem);
        sides.widgets.forEach((name, widget) -> widgets.add(name, widget));
    }

    public void openSideConfiguration() {
        if (isSideConfigurationOpen()) return;
        sides.setOpen(true);
        setSlotsHidden(SlotSemantics.MACHINE_CRAFTING_GRID, true);
        if (menu.isRecrystallizer()) setSlotsHidden(SlotSemantics.MACHINE_OUTPUT, true);
        setTextHidden("dialog_title", true);
    }

    public void backToSimulator() {
        if (!isSideConfigurationOpen()) return;
        sides.setOpen(false);
        setSlotsHidden(SlotSemantics.MACHINE_CRAFTING_GRID, false);
        if (menu.isRecrystallizer()) setSlotsHidden(SlotSemantics.MACHINE_OUTPUT, false);
        setTextHidden("dialog_title", false);
    }

    public boolean isSideConfigurationOpen() { return sides.isOpen(); }

    public Rect2i faceButtonBounds(RelativeSide side) { return sides.faceBounds(side); }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        sides.update(menu.exportFaces, menu::worldSide);
    }

    static Component tr(String suffix) { return Component.translatable(LABEL + suffix); }

    /** Hover text for the input-role rules button and the input tank tooltip. */
    static List<Component> roleTooltip() {
        return List.of(tr("roles"), tr("roles.raw"), tr("roles.fuel"), tr("roles.catalyst"));
    }

    static class ModeButton extends IconButton {
        private final Supplier<Icon> icon;
        private final Supplier<List<Component>> tooltip;
        ModeButton(Supplier<Icon> icon, Supplier<List<Component>> tooltip, Runnable click) {
            super(button -> click.run());
            this.icon = icon;
            this.tooltip = tooltip;
        }
        @Override protected Icon getIcon() { return icon.get(); }
        @Override public List<Component> getTooltipMessage() { return tooltip.get(); }
    }

    static final class NetworkButton extends ModeButton {
        private final java.util.function.BooleanSupplier enabled;

        NetworkButton(java.util.function.BooleanSupplier enabled, Runnable click) {
            super(() -> Icon.POWER_UNIT_AE,
                    () -> List.of(tr("network"), tr(enabled.getAsBoolean() ? "active_output.on" : "active_output.off")),
                    click);
            this.enabled = enabled;
        }

        @Override public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            super.extractContents(graphics, mouseX, mouseY, partialTick);
            int x = getX() + getWidth() - 6;
            int y = getY() + getHeight() - 6;
            graphics.fill(x, y, x + 3, y + 3, enabled.getAsBoolean() ? 0xff51a374 : 0xff646879);
        }
    }

    private boolean handleStockTarget(double mouseX, double mouseY, int button) {
        if (button != 1 || !minecraft.hasShiftDown() || isSideConfigurationOpen()) return false;
        var inputSlots = menu.getSlots(SlotSemantics.MACHINE_CRAFTING_GRID);
        for (int i = 0; i < inputSlots.size(); i++) {
            var slot = inputSlots.get(i);
            if (mouseX >= leftPos + slot.x && mouseX < leftPos + slot.x + 16
                    && mouseY >= topPos + slot.y && mouseY < topPos + slot.y + 16) {
                send(WorldSimulatorMenu.SET_ITEM_TARGET + i);
                return true;
            }
        }
        return false;
    }

    private boolean handleTankClick(double mouseX, double mouseY, int button) {
        int tank = tankAt(mouseX, mouseY);
        if (tank == 0 && button == 1 && minecraft.hasShiftDown()) {
            pendingClear = -1;
            send(WorldSimulatorMenu.SET_TANK_TARGET);
            return true;
        }
        if (tank >= 0 && !menu.getCarried().isEmpty() && (button == 0 || button == 1)) {
            pendingClear = -1;
            if (tank == 0 || button == 0) send(tank == 0 ? WorldSimulatorMenu.FILL_INPUT : WorldSimulatorMenu.DRAIN_OUTPUT);
            return true;
        }
        int target = button != 1 || tank < 0 ? -1
                : tank == 0 ? WorldSimulatorMenu.CLEAR_INPUT : WorldSimulatorMenu.CLEAR_OUTPUT;
        long now = System.nanoTime();
        if (pendingClear != -1 && (target != pendingClear || now - pendingClearTime > 250_000_000L)) {
            send(WorldSimulatorMenu.CANCEL_CLEAR);
            pendingClear = -1;
        }
        if (target < 0) return false;
        send(target);
        pendingClear = target == pendingClear ? -1 : target;
        pendingClearTime = now;
        return true;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        return handleStockTarget(event.x(), event.y(), event.button())
                || handleTankClick(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubleClick);
    }

    static boolean hit(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    private int tankAt(double x, double y) {
        if (isSideConfigurationOpen()) return -1;
        if (hit(x, y, leftPos + INPUT_X, topPos + TANK_Y, TANK_WIDTH, TANK_HEIGHT)) return 0;
        return hit(x, y, leftPos + OUTPUT_X, topPos + TANK_Y, TANK_WIDTH, TANK_HEIGHT) ? 1 : -1;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int tank = tankAt(mouseX, mouseY);
        if (tank >= 0) {
            var stock = tank == 0 ? menu.fluidTarget() : null;
            var tooltip = tankTooltip(tank == 0 ? menu.fluidInput : menu.fluidOutput, menu.tankCapacity, stock);
            if (tank == 0) {
                tooltip.add(tr("stock_target"));
                if (!menu.isRecrystallizer()) tooltip.addAll(roleTooltip());
            }
            tooltip.add(tr("clear_tank_hint"));
            drawTooltip(graphics, mouseX, mouseY, tooltip);
        }
    }

    static List<Component> tankTooltip(GenericStack fluid, int capacity, GenericStack target) {
        var lines = new ArrayList<Component>();
        lines.add(fluid == null ? tr("empty") : fluid.what().getDisplayName());
        lines.add(Component.translatable(LABEL + "tank_amount", format(fluid == null ? 0 : fluid.amount()), format(capacity)));
        if (fluid != null && com.example.ae2lightoptimizer.entropy.EntropyContent.key().matches(fluid)) {
            lines.add(com.example.ae2lightoptimizer.entropy.EntropyContent.lore());
        }
        if (target != null) {
            lines.add(Component.translatable(LABEL + "target_fluid", target.what().getDisplayName(), format(target.amount())));
        }
        return lines;
    }

    static String format(long amount) {
        return NumberFormat.getIntegerInstance(Locale.ROOT).format(amount);
    }

    void send(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    @Override
    public void drawBG(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTicks) {
        super.drawBG(graphics, x, y, mouseX, mouseY, partialTicks);
        // Match AE2's recessed slot frame, leaving the player and upgrades chrome native.
        var inputSlots = menu.getSlots(SlotSemantics.MACHINE_CRAFTING_GRID);
        if (!menu.isRecrystallizer() || !isSideConfigurationOpen()) {
            for (var slot : inputSlots) {
                drawItemWell(graphics, x + slot.x - 1, y + slot.y - 1);
            }
            if (!menu.isRecrystallizer() && !inputSlots.isEmpty()) {
                var topLeft = inputSlots.getFirst();
                int left = x + topLeft.x - 2;
                int top = y + topLeft.y - 1;
                // A single quiet outer edge groups the three rows; the top/bottom line up with both tanks.
                graphics.fill(left, top, left + 1, top + TANK_HEIGHT, RECESS_SHADOW);
                graphics.fill(left + TANK_HEIGHT + 1, top, left + TANK_HEIGHT + 2, top + TANK_HEIGHT, RECESS_LIGHT);
            }
            for (var slot : menu.getSlots(SlotSemantics.MACHINE_OUTPUT)) {
                drawItemWell(graphics, x + slot.x - 1, y + slot.y - 1);
            }
        }
        for (var semantic : List.of(SlotSemantics.PLAYER_INVENTORY, SlotSemantics.PLAYER_HOTBAR)) {
            for (var slot : menu.getSlots(semantic)) {
                Blitter.icon(Icon.SLOT_BACKGROUND).dest(x + slot.x - 1, y + slot.y - 1).blit(graphics);
            }
        }
        if (!isSideConfigurationOpen()) {
            var fluidTarget = menu.fluidTarget();
            if (menu.fluidInput == null && fluidTarget != null) {
                drawTank(graphics, x + INPUT_X, y + TANK_Y, fluidTarget);
                graphics.fill(x + INPUT_X + 1, y + TANK_Y + 1, x + INPUT_X + TANK_WIDTH - 1,
                        y + TANK_Y + TANK_HEIGHT - 1, 0xaa777e8e);
                drawGhostCount(graphics, fluidTarget.amount(), x + INPUT_X + 16, y + TANK_Y + TANK_HEIGHT - 12);
            } else {
                drawTank(graphics, x + INPUT_X, y + TANK_Y, menu.fluidInput);
            }
            for (int i = 0; i < inputSlots.size(); i++) {
                var target = menu.stockTarget(i);
                if (target == null) continue;
                var slot = inputSlots.get(i);
                int sx = x + slot.x, sy = y + slot.y;
                if (slot.getItem().isEmpty() && target.what() instanceof appeng.api.stacks.AEItemKey) {
                    drawGhostItem(graphics, target, sx, sy);
                }
                graphics.fill(sx, sy, sx + 3, sy + 3, 0xff568889);
            }
            if (fluidTarget != null) {
                graphics.fill(x + INPUT_X + 1, y + TANK_Y + 1, x + INPUT_X + 4, y + TANK_Y + 4, 0xff568889);
            }
            drawTank(graphics, x + OUTPUT_X, y + TANK_Y, menu.fluidOutput);
        }
        sides.draw(graphics, font, x, y);
    }

    static void drawRecess(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int inside) {
        graphics.fill(x, y, x + width, y + height, RECESS_LIGHT);
        graphics.fill(x, y, x + width - 1, y + height - 1, RECESS_SHADOW);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, inside);
    }

    static void drawItemWell(GuiGraphicsExtractor graphics, int x, int y) {
        drawRecess(graphics, x, y, 18, 18, ITEM_WELL);
    }

    private void drawTank(GuiGraphicsExtractor graphics, int x, int y, GenericStack stack) {
        drawTank(minecraft, graphics, x, y, stack, menu.tankCapacity);
    }

    static void drawTank(net.minecraft.client.Minecraft minecraft, GuiGraphicsExtractor graphics,
            int x, int y, GenericStack stack, int capacity) {
        drawRecess(graphics, x, y, TANK_WIDTH, TANK_HEIGHT, FLUID_WELL);
        if (stack == null || stack.amount() <= 0 || capacity <= 0) {
            return;
        }
        int inner = TANK_HEIGHT - 2;
        int height = (int) Math.min(inner, (inner * stack.amount() + capacity - 1) / capacity);
        int bottom = y + TANK_HEIGHT - 1;
        graphics.enableScissor(x + 1, bottom - height, x + TANK_WIDTH - 1, bottom);
        try {
            for (int tile = bottom - 16; tile + 16 > bottom - height; tile -= 16) {
                AEKeyRendering.drawInGui(minecraft, graphics, x + 1, tile, stack.what());
            }
        } finally {
            graphics.disableScissor();
        }
    }

    private void drawGhostItem(GuiGraphicsExtractor graphics, GenericStack target, int x, int y) {
        graphics.fakeItem(((appeng.api.stacks.AEItemKey) target.what()).toStack(), x, y);
        graphics.nextStratum();
        graphics.fill(x, y, x + 16, y + 16, 0x88a9aebe);
        drawGhostCount(graphics, target.amount(), x + 17, y + 9);
    }

    private void drawGhostCount(GuiGraphicsExtractor graphics, long amount, int right, int y) {
        String count = Long.toString(amount);
        int width = font.width(count);
        float scale = Math.min(1f, 16f / width);
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(right, y);
        pose.scale(scale, scale);
        graphics.text(font, count, -width, 0, 0xffd9eaf0, true);
        pose.popMatrix();
    }
}
