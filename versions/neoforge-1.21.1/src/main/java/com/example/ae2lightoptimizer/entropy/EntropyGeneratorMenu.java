package com.example.ae2lightoptimizer.entropy;

import appeng.api.orientation.RelativeSide;
import appeng.api.stacks.GenericStack;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.slot.AppEngSlot;
import appeng.menu.slot.RestrictedInputSlot;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class EntropyGeneratorMenu extends AEBaseMenu {
    private static final String ID = "entropy_recovery_generator";
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "ae2lpt");
    public static final DeferredHolder<MenuType<?>, MenuType<EntropyGeneratorMenu>> TYPE =
            MENUS.register(ID, () -> MenuTypeBuilder.create(EntropyGeneratorMenu::new, EntropyGeneratorEntity.class)
                    .buildUnregistered(ResourceLocation.fromNamespaceAndPath("ae2lpt", ID)));

    public static final int TOGGLE_ACTIVE_OUTPUT = 6;
    public static final int FILL = 7;
    public static final int CYCLE_REDSTONE = 9;
    public static final int TOGGLE_NETWORK = 14;

    @GuiSync(0) public int exportFaces;
    @GuiSync(1) public int redstoneMode;
    @GuiSync(2) public boolean activeOutput;
    @GuiSync(3) public boolean networkInteraction;
    @GuiSync(4) public GenericStack fuel;
    @GuiSync(5) public long rate;
    @GuiSync(6) public long storedFe;
    @GuiSync(7) public long capacityFe;
    private final EntropyGeneratorEntity machine;

    public EntropyGeneratorMenu(MenuType<EntropyGeneratorMenu> type, int id, Inventory inventory,
            EntropyGeneratorEntity machine) {
        super(type, id, inventory, machine);
        this.machine = machine;
        addSlot(new AppEngSlot(machine.getInternalInventory(), 0) {
            @Override public boolean mayPlace(ItemStack stack) {
                return super.mayPlace(stack) && machine.canCharge(stack);
            }
            @Override public int getMaxStackSize() { return 1; }
        }, SlotSemantics.MACHINE_INPUT);
        for (int slot = 0; slot < EntropyGeneratorEntity.UPGRADE_SLOTS; slot++) {
            addSlot(new RestrictedInputSlot(RestrictedInputSlot.PlacableItemType.UPGRADES, machine.upgrades(), slot),
                    SlotSemantics.UPGRADE);
        }
        createPlayerInventorySlots(inventory);
    }

    public Direction worldSide(RelativeSide relative) { return machine.getOrientation().getSide(relative); }
    public IUpgradeInventory upgrades() { return machine.upgrades(); }
    public ItemStack machineItem() { return machine.getBlockState().getBlock().asItem().getDefaultInstance(); }

    @Override
    public void broadcastChanges() {
        if (isServerSide()) {
            exportFaces = machine.exportFaces();
            redstoneMode = machine.redstoneMode();
            activeOutput = machine.activeOutput();
            networkInteraction = machine.networkInteraction();
            fuel = machine.tankContents();
            rate = machine.currentRate();
            storedFe = machine.storedFe();
            capacityFe = machine.capacityFe();
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!isServerSide() || !stillValid(player)) return false;
        if (id >= 0 && id < Direction.values().length) {
            machine.toggleFace(id);
        } else if (id == TOGGLE_ACTIVE_OUTPUT) {
            machine.toggleActiveOutput();
        } else if (id == CYCLE_REDSTONE) {
            machine.cycleRedstone();
        } else if (id == TOGGLE_NETWORK) {
            machine.toggleNetwork();
        } else if (id == FILL && !getCarried().isEmpty()) {
            var result = net.neoforged.neoforge.fluids.FluidUtil.tryEmptyContainerAndStow(getCarried(),
                    machine.fuelPort(), new net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper(player.getInventory()),
                    EntropyGeneratorEntity.TANK_CAPACITY, null, true);
            if (result.isSuccess()) setCarried(result.getResult());
            return result.isSuccess();
        } else {
            return false;
        }
        return true;
    }
}
