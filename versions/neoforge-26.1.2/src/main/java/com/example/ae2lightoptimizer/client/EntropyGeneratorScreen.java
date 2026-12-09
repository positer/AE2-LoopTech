package com.example.ae2lightoptimizer.client;

import appeng.api.upgrades.Upgrades;
import appeng.client.gui.AEBaseScreen;
import appeng.util.Icon;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.IconButton;
import appeng.client.gui.widgets.UpgradesPanel;
import appeng.menu.SlotSemantics;
import com.example.ae2lightoptimizer.entropy.EntropyContent;
import com.example.ae2lightoptimizer.entropy.EntropyGeneratorEntity;
import com.example.ae2lightoptimizer.entropy.EntropyGeneratorMenu;
import java.text.NumberFormat;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class EntropyGeneratorScreen extends AEBaseScreen<EntropyGeneratorMenu> {
    private static final int BUFFER_X = 8, TANK_X = 20, GAUGE_Y = 30;
    private static final int BUFFER_WIDTH = 8, GAUGE_HEIGHT = 54;
    private final WorldSimulatorSidesScreen sides;
    private final IconButton fuelButton;

    EntropyGeneratorScreen(EntropyGeneratorMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
        widgets.add("upgrades", new UpgradesPanel(menu.getSlots(SlotSemantics.UPGRADE),
                () -> Upgrades.getTooltipLinesForMachine(menu.upgrades().getUpgradableItem())));
        addToLeftToolbar(new WorldSimulatorScreen.ModeButton(
                () -> menu.activeOutput ? Icon.AUTO_EXPORT_ON : Icon.AUTO_EXPORT_OFF,
                () -> List.of(WorldSimulatorScreen.tr("active_output"), state(menu.activeOutput)),
                () -> send(EntropyGeneratorMenu.TOGGLE_ACTIVE_OUTPUT)));
        Blitter sideIcon = style.getImage("sideConfigIcon").copy();
        addToLeftToolbar(new WorldSimulatorScreen.ModeButton(() -> null,
                () -> List.of(WorldSimulatorScreen.tr("sides"), WorldSimulatorScreen.tr("sides_hint")),
                () -> setSidesOpen(!sidesOpen())) {
            @Override public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
                super.extractContents(graphics, mouseX, mouseY, partialTick);
                sideIcon.dest(getX(), getY()).blit(graphics);
            }
        });
        addToLeftToolbar(new WorldSimulatorScreen.ModeButton(() -> switch (menu.redstoneMode) {
            case 1 -> Icon.REDSTONE_HIGH;
            case 2 -> Icon.REDSTONE_LOW;
            default -> Icon.REDSTONE_IGNORE;
        }, () -> List.of(WorldSimulatorScreen.tr("redstone"), WorldSimulatorScreen.tr("redstone." + menu.redstoneMode)),
                () -> send(EntropyGeneratorMenu.CYCLE_REDSTONE)));
        addToLeftToolbar(new WorldSimulatorScreen.NetworkButton(() -> menu.networkInteraction,
                () -> send(EntropyGeneratorMenu.TOGGLE_NETWORK)));
        fuelButton = new IconButton(ignored -> send(EntropyGeneratorMenu.FILL)) {
            {
                setDisableBackground(true);
                setWidth(18);
                setHeight(54);
            }
            @Override protected Icon getIcon() { return null; }
            @Override public List<Component> getTooltipMessage() {
                var fuel = menu.fuel;
                return fuel == null ? List.of(Component.translatable("gui.ae2lpt.world_simulator.fill",
                        WorldSimulatorScreen.tr("empty"), 0, EntropyGeneratorEntity.TANK_CAPACITY))
                        : List.of(Component.translatable("gui.ae2lpt.world_simulator.fill", fuel.what().getDisplayName(),
                            fuel.amount(), EntropyGeneratorEntity.TANK_CAPACITY), EntropyContent.lore());
            }
        };
        widgets.add("simulatorFluidIn", fuelButton);
        widgets.add("energyBuffer", new IconButton(ignored -> {}) {
            {
                setDisableBackground(true);
                setWidth(BUFFER_WIDTH);
                setHeight(GAUGE_HEIGHT);
            }
            @Override protected Icon getIcon() { return null; }
            @Override public List<Component> getTooltipMessage() {
                return List.of(Component.translatable("gui.ae2lpt.entropy_generator.buffer"),
                        Component.translatable("gui.ae2lpt.entropy_generator.buffer_value",
                                format(menu.storedFe), format(menu.capacityFe)));
            }
        });
        sides = new WorldSimulatorSidesScreen(() -> setSidesOpen(false), this::send, menu::machineItem);
        sides.widgets.forEach((name, widget) -> widgets.add(name, widget));
    }

    private boolean sidesOpen() { return sides.isOpen(); }

    private void setSidesOpen(boolean open) {
        sides.setOpen(open);
        fuelButton.visible = !open;
        fuelButton.active = !open;
        setSlotsHidden(SlotSemantics.MACHINE_INPUT, open);
        setTextHidden("dialog_title", open);
    }

    private static Component state(boolean on) {
        return WorldSimulatorScreen.tr(on ? "active_output.on" : "active_output.off");
    }

    private static String format(long number) {
        return NumberFormat.getIntegerInstance(java.util.Locale.ROOT).format(number);
    }

    private void send(int id) {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override protected void updateBeforeRender() {
        super.updateBeforeRender();
        sides.update(menu.exportFaces, menu::worldSide);
    }

    @Override
    public void drawBG(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY, float partialTicks) {
        super.drawBG(graphics, x, y, mouseX, mouseY, partialTicks);
        for (var semantic : List.of(SlotSemantics.PLAYER_INVENTORY, SlotSemantics.PLAYER_HOTBAR)) {
            for (var slot : menu.getSlots(semantic)) {
                Blitter.icon(Icon.SLOT_BACKGROUND).dest(x + slot.x - 1, y + slot.y - 1).blit(graphics);
            }
        }
        drawEnergyBuffer(graphics, x + BUFFER_X, y + GAUGE_Y);
        if (!sidesOpen()) {
            WorldSimulatorScreen.drawTank(minecraft, graphics, x + TANK_X, y + GAUGE_Y,
                    menu.fuel, EntropyGeneratorEntity.TANK_CAPACITY);
            var tool = menu.getSlots(SlotSemantics.MACHINE_INPUT).getFirst();
            WorldSimulatorScreen.drawItemWell(graphics, x + tool.x - 1, y + tool.y - 1);
            graphics.text(font, Component.translatable("gui.ae2lpt.entropy_generator.rate", format(menu.rate)),
                    x + 77, y + 53, 0xff404040, false);
        }
        sides.draw(graphics, font, x, y);
    }

    private void drawEnergyBuffer(GuiGraphicsExtractor graphics, int x, int y) {
        WorldSimulatorScreen.drawRecess(graphics, x, y, BUFFER_WIDTH, GAUGE_HEIGHT, 0xff777e8e);
        if (menu.capacityFe <= 0 || menu.storedFe <= 0) return;
        int inner = GAUGE_HEIGHT - 2;
        long stored = Math.min(menu.capacityFe, menu.storedFe);
        int height = (int) ((stored * inner + menu.capacityFe - 1) / menu.capacityFe);
        int bottom = y + GAUGE_HEIGHT - 1;
        graphics.fill(x + 1, bottom - height, x + BUFFER_WIDTH - 1, bottom, 0xff765c9a);
        graphics.fill(x + 1, bottom - height, x + BUFFER_WIDTH - 1, bottom - height + 1, 0xffccacdf);
    }
}
