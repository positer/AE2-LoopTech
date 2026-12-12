package com.example.ae2lightoptimizer.world;

import appeng.api.orientation.RelativeSide;
import appeng.api.stacks.GenericStack;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.slot.AppEngSlot;
import appeng.menu.slot.RestrictedInputSlot;
import appeng.menu.interfaces.IProgressProvider;
import com.example.ae2lightoptimizer.Ae2LightOptimizer;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class WorldSimulatorMenu extends AEBaseMenu implements IProgressProvider {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Ae2LightOptimizer.NAMESPACE);
    public static final DeferredHolder<MenuType<?>, MenuType<WorldSimulatorMenu>> TYPE = MENUS.register(
            "loop_world_simulator", () -> MenuTypeBuilder.create(WorldSimulatorMenu::new, WorldSimulatorBlockEntity.class)
                    .buildUnregistered(Identifier.fromNamespaceAndPath(Ae2LightOptimizer.NAMESPACE, "loop_world_simulator")));
    public static final DeferredHolder<MenuType<?>, MenuType<WorldSimulatorMenu>> RECRYSTALLIZER_TYPE = MENUS.register(
            "recurrence_entropy_recrystallizer", () -> MenuTypeBuilder.create(WorldSimulatorMenu::new, WorldSimulatorBlockEntity.class)
                    .buildUnregistered(Identifier.fromNamespaceAndPath(Ae2LightOptimizer.NAMESPACE, "recurrence_entropy_recrystallizer")));
    public static final int TOGGLE_ACTIVE_OUTPUT = 6;
    public static final int FILL_INPUT = 7;
    public static final int DRAIN_OUTPUT = 8;
    public static final int CYCLE_REDSTONE = 9;

    public static final int CLEAR_INPUT = 11;
    public static final int CLEAR_OUTPUT = 12;
    public static final int CANCEL_CLEAR = 13;
    public static final int TOGGLE_NETWORK = 14;
    public static final int SET_TANK_TARGET = 15;
    public static final int SET_ITEM_TARGET = 16;
    private static final long CLEAR_INTERVAL_NS = 300_000_000L;

    private final WorldSimulatorBlockEntity machine;
    private int armedTank = -1;
    private long clearStartedAt;
    @GuiSync(0) public int progress;
    @GuiSync(1) public int exportFaces;
    @GuiSync(2) public boolean activeOutput;
    @GuiSync(3) public GenericStack fluidInput;
    @GuiSync(4) public GenericStack fluidOutput;
    @GuiSync(5) public int redstoneMode;
    @GuiSync(6) public int tankCapacity = WorldSimulatorBlockEntity.TANK_CAPACITY;
    @GuiSync(7) public int cycleTicks = WorldSimulatorBlockEntity.CYCLE_TICKS;
    @GuiSync(8) public boolean networkInteraction;
    @GuiSync(9) public int targetMask;
    @GuiSync(10) public GenericStack target0;
    @GuiSync(11) public GenericStack target1;
    @GuiSync(12) public GenericStack target2;
    @GuiSync(13) public GenericStack target3;
    @GuiSync(14) public GenericStack target4;
    @GuiSync(15) public GenericStack target5;
    @GuiSync(16) public GenericStack target6;
    @GuiSync(17) public GenericStack target7;
    @GuiSync(18) public GenericStack target8;
    @GuiSync(19) public GenericStack target9;
    private final int[] displayCounts = new int[WorldSimulatorBlockEntity.INPUT_SLOTS + 1];

    public WorldSimulatorMenu(MenuType<WorldSimulatorMenu> type, int id, Inventory inventory,
            WorldSimulatorBlockEntity machine) {
        super(type, id, inventory, machine);
        this.machine = machine;
        for (int slot = 0; slot < displayCounts.length; slot++) {
            int index = slot;
            addSlot(new BulkSlot(slot), slot < machine.inputSlots()
                    ? SlotSemantics.MACHINE_CRAFTING_GRID : SlotSemantics.MACHINE_OUTPUT);
            addDataSlot(new net.minecraft.world.inventory.DataSlot() {
                @Override
                public int get() {
                    return isServerSide() ? machine.getInternalInventory().getStackInSlot(index).getCount() : displayCounts[index];
                }

                @Override
                public void set(int value) {
                    displayCounts[index] = value;
                }
            });
        }
        for (int slot = 0; slot < WorldSimulatorBlockEntity.UPGRADE_SLOTS; slot++) {
            addSlot(new RestrictedInputSlot(RestrictedInputSlot.PlacableItemType.UPGRADES, machine.upgrades(), slot),
                    SlotSemantics.UPGRADE);
        }
        createPlayerInventorySlots(inventory);
    }

    public boolean isRecrystallizer() {
        return machine.isRecrystallizer();
    }

    public GenericStack fluidTarget() {
        return stockTarget(machine.inputSlots());
    }

    public ItemStack machineItem() {
        return machine.getBlockState().getBlock().asItem().getDefaultInstance();
    }

    public GenericStack stockTarget(int slot) {
        return switch (slot) {
            case 0 -> target0;
            case 1 -> target1;
            case 2 -> target2;
            case 3 -> target3;
            case 4 -> target4;
            case 5 -> target5;
            case 6 -> target6;
            case 7 -> target7;
            case 8 -> target8;
            case 9 -> target9;
            default -> null;
        };
    }

    public Direction worldSide(RelativeSide relative) {
        return machine.getOrientation().getSide(relative);
    }

    public appeng.api.upgrades.IUpgradeInventory upgrades() {
        return machine.upgrades();
    }

    @Override
    public int getCurrentProgress() {
        return progress;
    }

    @Override
    public int getMaxProgress() {
        return cycleTicks;
    }

    @Override
    public void broadcastChanges() {
        if (isServerSide()) {
            networkInteraction = machine.networkInteraction();
            targetMask = machine.targetMask();
            target0 = machine.stockTarget(0);
            target1 = machine.stockTarget(1);
            target2 = machine.stockTarget(2);
            target3 = machine.stockTarget(3);
            target4 = machine.stockTarget(4);
            target5 = machine.stockTarget(5);
            target6 = machine.stockTarget(6);
            target7 = machine.stockTarget(7);
            target8 = machine.stockTarget(8);
            target9 = machine.stockTarget(9);
            progress = machine.progress();
            exportFaces = machine.exportFaces();
            activeOutput = machine.activeOutput();
            redstoneMode = machine.redstoneMode();
            tankCapacity = machine.tankCapacity();
            cycleTicks = machine.cycleTicks();
            fluidInput = machine.tankContents(0);
            fluidOutput = machine.tankContents(1);
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!isServerSide() || !stillValid(player)) {
            return false;
        }
        if (id == CLEAR_INPUT || id == CLEAR_OUTPUT) {
            return handleTankClear(id == CLEAR_INPUT ? 0 : 1);
        }
        armedTank = -1;
        if (id == CANCEL_CLEAR) {
            return true;
        }
        if (id >= 0 && id < Direction.values().length) {
            machine.toggleOutputFace(Direction.values()[id]);
        } else if (id == TOGGLE_ACTIVE_OUTPUT) {
            machine.toggleActiveOutput();
        } else if (id == TOGGLE_NETWORK) {
            machine.toggleNetworkInteraction();
        } else if (id >= SET_ITEM_TARGET && id < SET_ITEM_TARGET + machine.inputSlots()) {
            return machine.configureTarget(id - SET_ITEM_TARGET);
        } else if (id == SET_TANK_TARGET) {
            return machine.configureTarget(machine.inputSlots());
        } else if (id == CYCLE_REDSTONE) {
            machine.cycleRedstone();
        } else if (id == FILL_INPUT || id == DRAIN_OUTPUT) {
            return useContainer(player, id == FILL_INPUT);
        } else {
            return false;
        }
        return true;
    }

    /** The server also sees both taps; a single menu action never deletes fluid. */
    private boolean handleTankClear(int tank) {
        if (!getCarried().isEmpty() || machine.tankContents(tank) == null) {
            armedTank = -1;
            return false;
        }
        long now = System.nanoTime();
        if (armedTank == tank && now - clearStartedAt <= CLEAR_INTERVAL_NS) {
            armedTank = -1;
            return machine.clearTank(tank);
        }
        armedTank = tank;
        clearStartedAt = now;
        return true;
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput input, Player player) {
        armedTank = -1;
        super.clicked(slotId, button, input, player);
    }

    private final class BulkSlot extends AppEngSlot {
        private final int index;

        BulkSlot(int slot) {
            super(machine.getInternalInventory(), slot);
            index = slot;
        }

        @Override
        public ItemStack getItem() {
            var stack = super.getItem();
            // Keep the vanilla slot packet and cursor within an ordinary item stack.
            return stack.getCount() > stack.getMaxStackSize() ? stack.copyWithCount(stack.getMaxStackSize()) : stack;
        }

        @Override
        public void set(ItemStack replacement) {
            var current = machine.getInternalInventory().getStackInSlot(index);
            int extra = current.getCount() - Math.min(current.getCount(), current.getMaxStackSize());
            if (!isServerSide() || extra <= 0) {
                super.set(replacement);
            } else if (replacement.isEmpty() || ItemStack.isSameItemSameComponents(current, replacement)) {
                super.set(current.copyWithCount(extra + replacement.getCount()));
            }
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            var current = machine.getInternalInventory().getStackInSlot(index);
            return index < machine.inputSlots() && super.mayPlace(stack)
                    && (current.getCount() <= current.getMaxStackSize() || ItemStack.isSameItemSameComponents(current, stack));
        }

        @Override
        public ItemStack safeInsert(ItemStack stack, int amount) {
            if (stack.isEmpty() || amount <= 0 || !mayPlace(stack)) {
                return stack;
            }
            int offered = Math.min(amount, stack.getCount());
            var remainder = machine.insertInput(index, stack.copyWithCount(offered), false);
            stack.shrink(offered - remainder.getCount());
            return stack;
        }

        @Override
        public java.util.List<net.minecraft.network.chat.Component> getCustomTooltip(ItemStack carried) {
            var stack = getItem();
            int count = displayCounts[index];
            if (!stack.isEmpty() && count > stack.getMaxStackSize()) {
                return java.util.List.of(stack.getHoverName(),
                        net.minecraft.network.chat.Component.translatable("gui.ae2lpt.world_simulator.item_count", count));
            }
            return super.getCustomTooltip(carried);
        }
    }

    private boolean useContainer(Player player, boolean fillInput) {
        if (getCarried().isEmpty()) {
            return false;
        }
        var item = ItemAccess.forPlayerCursor(player, this).getCapability(Capabilities.Fluid.ITEM);
        if (item == null) {
            return false;
        }
        try (var transaction = Transaction.openRoot()) {
            var source = fillInput ? item : machine.fluidPort();
            var destination = fillInput ? machine.fluidPort() : item;
            int moved = ResourceHandlerUtil.move(source, destination, resource -> true, Integer.MAX_VALUE, transaction);
            if (moved == 0) {
                return false;
            }
            transaction.commit();
            return true;
        }
    }
}
