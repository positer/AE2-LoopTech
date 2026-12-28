package com.example.ae2lightoptimizer.entropy;

import appeng.api.config.Actionable;
import appeng.api.config.PowerUnit;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.security.IActionSource;
import appeng.api.orientation.RelativeSide;
import appeng.api.stacks.GenericStack;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.UpgradeInventories;
import appeng.blockentity.grid.AENetworkedInvBlockEntity;
import appeng.core.definitions.AEItems;
import com.example.ae2lightoptimizer.item.ModItems;
import appeng.util.inv.AppEngInternalInventory;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public final class EntropyGeneratorEntity extends AENetworkedInvBlockEntity {
    public static final int TANK_CAPACITY = 8000;
    public static final int UPGRADE_SLOTS = 4;
    private static final int FLUID_PER_TICK = 2;
    private final AppEngInternalInventory tool = new AppEngInternalInventory(this, 1);
    private final IUpgradeInventory upgrades;
    private final int coreSize;
    // Included in the fuel tank total. Only this portion may be sent back to ME.
    private int recovered;
    private long storedFe;
    private double spentFraction;
    private long currentRate;
    private int redstoneMode;
    private int exportFaces = 63;
    private boolean activeOutput;
    private boolean networkInteraction;
    private boolean sending;

    public EntropyGeneratorEntity(BlockPos pos, BlockState state) {
        super(EntropyGenerators.ENTITY.get(), pos, state);
        var block = (EntropyGeneratorBlock) state.getBlock();
        coreSize = block.coreSize();
        upgrades = UpgradeInventories.forMachine(block, UPGRADE_SLOTS, this::setChanged);
        getMainNode().setIdlePowerUsage(0);
    }

    @Override public InternalInventory getInternalInventory() { return tool; }
    public IUpgradeInventory upgrades() { return upgrades; }
    public boolean activeOutput() { return activeOutput; }
    public boolean networkInteraction() { return networkInteraction; }
    public int redstoneMode() { return redstoneMode; }
    public int exportFaces() { return exportFaces; }
    public long currentRate() { return currentRate; }
    public long storedFe() { return storedFe; }

    private static int fuelPerTick() {
        return com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.entropyGenerator().fuelPerTickMb();
    }

    private long ratedOutput() {
        var cfg = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.entropyGenerator();
        long base = (coreSize * 4L) << upgrades.getInstalledUpgrades(AEItems.SPEED_CARD);
        double scaled = base * cfg.outputMultiplier();
        long raw = scaled >= (Long.MAX_VALUE / 8000L) ? (Long.MAX_VALUE / 8000L) : Math.max(0L, Math.round(scaled));
        return cfg.allowLoopCardRecycling() && upgrades.isInstalled(ModItems.LOOP_CARD.get())
                ? raw / cfg.loopCardOutputDivisor() : raw;
    }

    public long capacityFe() { return 8000L * ratedOutput(); }

    public GenericStack tankContents() {
        int amount = fuelAmount();
        return amount == 0 ? null : new GenericStack(EntropyContent.key(), amount);
    }

    public void toggleActiveOutput() { activeOutput = !activeOutput; setChanged(); }
    public void toggleNetwork() { networkInteraction = !networkInteraction; setChanged(); }
    public void cycleRedstone() { redstoneMode = (redstoneMode + 1) % 3; setChanged(); }
    public void toggleFace(int face) { exportFaces ^= 1 << face; setChanged(); }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        super.addAdditionalDrops(level, pos, drops);
        upgrades.forEach(drops::add);
        if (fuelAmount() > 0) EntropyContent.key().addDrops(fuelAmount(), drops, level, pos);
    }

    @Override public void clearContent() {
        super.clearContent();
        upgrades.clear();
        setFuel(0);
        recovered = 0;
        storedFe = 0;
        spentFraction = 0;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, EntropyGeneratorEntity machine) {
        if (level instanceof ServerLevel server) machine.tick(server);
    }

    private void tick(ServerLevel level) {
        boolean enabled = redstoneMode == 0 || (redstoneMode == 1) == level.hasNeighborSignal(worldPosition);
        long rate = ratedOutput();
        currentRate = 0;
        var grid = networkInteraction ? getMainNode().getGrid() : null;
        var cfg = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.entropyGenerator();
        boolean recycling = cfg.allowLoopCardRecycling() && upgrades.isInstalled(ModItems.LOOP_CARD.get());
        int fuelCost = fuelPerTick();
        // A full buffer must be able to resume production on the same tick that an output opens.
        boolean preFlushed = networkInteraction && storedFe > capacityFe() - rate;
        if (preFlushed) distribute(level, grid, rate, enabled);

        if (networkInteraction && recovered > 0) returnEntropy();
        if (enabled && storedFe <= capacityFe() - rate) {
            // With a Loop Card, request only the deficit for one cycle. Never prefetch the refund.
            int target = recycling ? fuelCost : TANK_CAPACITY;
            if (grid != null && getMainNode().isActive() && fuelAmount() < target
                    && (fuelAmount() < fuelCost || level.getGameTime() % 5 == 0)) {
                int pulled = (int) grid.getStorageService().getInventory().extract(EntropyContent.key(),
                        target - fuelAmount(), Actionable.MODULATE, IActionSource.ofMachine(this));
                if (pulled > 0) setFuel(fuelAmount() + pulled);
            }
            if (fuelAmount() >= fuelCost) {
                // Consume recovered fuel first. An equal refund fits even when the tank is full.
                recovered = recycling ? fuelCost : 0;
                if (recycling) {
                    setChanged();
                    if (networkInteraction) returnEntropy();
                } else {
                    setFuel(fuelAmount() - fuelCost);
                }
                storedFe += rate;
                currentRate = rate;
            }
        }
        if ((enabled || networkInteraction) && storedFe > 0 && (!preFlushed || currentRate > 0)) {
            distribute(level, grid, rate, enabled && !preFlushed);
        }
        boolean active = currentRate > 0;
        if (getBlockState().getValue(EntropyGeneratorBlock.ACTIVE) != active) {
            level.setBlock(worldPosition, getBlockState().setValue(EntropyGeneratorBlock.ACTIVE, active), 3);
        }
    }

    private void returnEntropy() {
        int accepted = (int) EntropyContent.insert(getMainNode(), recovered, Actionable.MODULATE);
        if (accepted > 0) {
            recovered -= accepted;
            setFuel(fuelAmount() - accepted);
        }
    }

    private void distribute(ServerLevel level, appeng.api.networking.IGrid grid, long rate, boolean chargeTool) {
        sending = true;
        try {
            long budget = networkInteraction ? storedFe : Math.min(rate, storedFe);
            if (chargeTool) {
                int offered = (int) Math.min(Math.min(rate, budget), Integer.MAX_VALUE);
                int charged = chargeNativeTool(offered);
                if (charged == 0) charged = chargeItem(offered);
                spend(charged);
                budget -= charged;
            }
            if (activeOutput) {
                var faces = RelativeSide.values();
                int start = Math.floorMod(level.getGameTime(), faces.length);
                for (int i = 0; i < faces.length && budget > 0; i++) {
                    var face = faces[(start + i) % faces.length];
                    if ((exportFaces & (1 << face.getUnrotatedSide().ordinal())) == 0) continue;
                    var direction = getOrientation().getSide(face);
                    var target = worldPosition.relative(direction);
                    if (!level.hasChunkAt(target)) continue;
                    var neighbor = level.getCapability(Capabilities.Energy.BLOCK, target, direction.getOpposite());
                    int moved = sendEnergy(neighbor, (int) Math.min(budget, Integer.MAX_VALUE));
                    spend(moved);
                    budget -= moved;
                }
            }
            if (grid != null && budget > 0) sendToGrid(grid, budget);
        } finally {
            sending = false;
        }
    }

    private void sendToGrid(appeng.api.networking.IGrid grid, long budget) {
        double offered = PowerUnit.FE.convertTo(PowerUnit.AE, budget);
        double unused = grid.getEnergyService().injectPower(offered, Actionable.MODULATE);
        double acceptedFe = PowerUnit.AE.convertTo(PowerUnit.FE, Math.max(0, offered - unused));
        budget -= spendFractional(Math.min(budget, acceptedFe));
        if (budget <= 0 || !getMainNode().isActive()) return;

        var fe = EntropyContent.forgeEnergyKey();
        if (fe != null) {
            long stored = grid.getStorageService().getInventory().insert(fe, budget,
                    Actionable.MODULATE, IActionSource.ofMachine(this));
            spend(stored);
        }
    }

    public boolean canCharge(ItemStack stack) {
        if (stack.getItem() instanceof IAEItemPowerStorage powered) return powered.getPowerFlow(stack).isAllowInsertion();
        return !stack.isEmpty() && ItemAccess.forStack(stack.copy()).getCapability(Capabilities.Energy.ITEM) != null;
    }

    private int chargeNativeTool(int budget) {
        var stack = tool.getStackInSlot(0);
        if (!(stack.getItem() instanceof IAEItemPowerStorage powered) || !powered.getPowerFlow(stack).isAllowInsertion()) {
            return 0;
        }
        double offered = Math.min(powered.getChargeRate(stack), PowerUnit.FE.convertTo(PowerUnit.AE, budget));
        double accepted = offered - powered.injectAEPower(stack, offered, Actionable.MODULATE);
        if (accepted > 0) setChanged();
        return (int) Math.min(budget, Math.ceil(PowerUnit.AE.convertTo(PowerUnit.FE, Math.max(0, accepted))));
    }

    private int transferableEnergy() {
        return sending ? 0 : (int) Math.min(storedFe, Integer.MAX_VALUE);
    }

    private void spend(long amount) {
        if (amount <= 0) return;
        storedFe -= amount;
        if (storedFe == 0) spentFraction = 0;
        setChanged();
    }

    private long spendFractional(double amount) {
        if (!(amount > 0)) return 0;
        // Round up, reserving the fractional credit for later ME transfers.
        double due = amount - spentFraction;
        long charge = Math.max(0, (long) Math.ceil(due));
        storedFe -= charge;
        spentFraction = charge - due;
        setChanged();
        return charge;
    }

    private final FluidStacksResourceHandler fuel = new FluidStacksResourceHandler(1, TANK_CAPACITY) {
        @Override
        protected int getCapacity(int index, FluidResource resource) {
            return resource.isEmpty() || EntropyContent.SOURCE.get().isSame(resource.getFluid()) ? TANK_CAPACITY : 0;
        }
        @Override protected void onContentsChanged(int index, FluidStack previous) { setChanged(); }
        @Override public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
        @Override public int extract(FluidResource resource, int amount, TransactionContext transaction) { return 0; }
    };

    public ResourceHandler<FluidResource> fuelPort() { return fuel; }

    public boolean fillFrom(ItemAccess access) {
        var from = access.getCapability(Capabilities.Fluid.ITEM);
        if (from == null) return false;
        try (var tx = Transaction.openRoot()) {
            int moved = ResourceHandlerUtil.move(from, fuel, r -> EntropyContent.SOURCE.get().isSame(r.getFluid()),
                    TANK_CAPACITY, tx);
            if (moved <= 0) return false;
            tx.commit();
            return true;
        }
    }

    private int fuelAmount() { return fuel.getAmountAsInt(0); }

    private void setFuel(int amount) {
        fuel.set(0, FluidResource.of(EntropyContent.SOURCE.get()), amount);
        setChanged();
    }

    private int sendEnergy(EnergyHandler receiver, int offered) {
        if (receiver == null || offered == 0) return 0;
        try (var tx = Transaction.openRoot()) {
            int accepted = receiver.insert(offered, tx);
            if (accepted > 0) tx.commit();
            return accepted;
        }
    }

    private int chargeItem(int offered) {
        var access = ItemAccess.forHandlerIndex(tool.toResourceHandler(), 0);
        return sendEnergy(access.getCapability(Capabilities.Energy.ITEM), offered);
    }

    private final SnapshotJournal<Long> energyJournal = new SnapshotJournal<>() {
        @Override protected Long createSnapshot() { return storedFe; }
        @Override protected void revertToSnapshot(Long original) { storedFe = original; }
        @Override protected void onRootCommit(Long original) { setChanged(); }
    };

    private final EnergyHandler output = new EnergyHandler() {
        @Override public long getAmountAsLong() { return storedFe; }
        @Override public long getCapacityAsLong() { return capacityFe(); }
        @Override public int insert(int amount, TransactionContext transaction) { return 0; }
        @Override public int extract(int amount, TransactionContext transaction) {
            int extracted = Math.max(0, Math.min(amount, transferableEnergy()));
            if (extracted > 0) {
                energyJournal.updateSnapshots(transaction);
                storedFe -= extracted;
            }
            return extracted;
        }
    };

    public EnergyHandler energyPort() { return output; }

    @Override public void loadTag(ValueInput data) {
        super.loadTag(data);
        setFuel(Math.clamp(data.getIntOr("fuel", 0), 0, TANK_CAPACITY));
        recovered = Math.clamp(data.getIntOr("recovered", 0), 0, Math.min(fuelAmount(), fuelPerTick()));
        storedFe = Math.max(0, data.getLongOr("storedFe", 0));
        spentFraction = data.getDoubleOr("spentFraction", 0);
        redstoneMode = Math.clamp(data.getIntOr("redstoneMode", 0), 0, 2);
        exportFaces = data.getIntOr("exportFaces", 63) & 63;
        activeOutput = data.getBooleanOr("activeOutput", false);
        networkInteraction = data.getBooleanOr("networkInteraction", false);
        upgrades.readFromNBT(data, "upgrades");
    }

    @Override public void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        upgrades.writeToNBT(data, "upgrades");
        data.putInt("fuel", fuelAmount());
        data.putInt("recovered", recovered);
        data.putLong("storedFe", storedFe);
        data.putDouble("spentFraction", spentFraction);
        data.putInt("redstoneMode", redstoneMode);
        data.putInt("exportFaces", exportFaces);
        data.putBoolean("activeOutput", activeOutput);
        data.putBoolean("networkInteraction", networkInteraction);
    }
}
