package com.example.ae2lightoptimizer.world;

import appeng.api.inventories.InternalInventory;
import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.storage.MEStorage;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.security.IActionSource;
import appeng.helpers.MultiCraftingTracker;
import com.google.common.collect.ImmutableSet;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.GenericStack;
import appeng.api.orientation.RelativeSide;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.UpgradeInventories;
import appeng.core.definitions.AEItems;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.FilteredInternalInventory;
import appeng.util.inv.filter.IAEItemFilter;
import com.example.ae2lightoptimizer.block.ModBlockEntities;
import com.example.ae2lightoptimizer.block.ModBlocks;
import com.example.ae2lightoptimizer.entropy.EntropyContent;
import com.mojang.logging.LogUtils;
import java.util.EnumMap;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;

public final class WorldSimulatorBlockEntity extends appeng.blockentity.grid.AENetworkedInvBlockEntity
        implements appeng.api.networking.crafting.ICraftingRequester {
    public static final int INPUT_SLOTS = 9;
    public static final int TANK_CAPACITY = 8000;
    public static final int CYCLE_TICKS = 20;
    private static final RelativeSide[] FACES = RelativeSide.values();
    private static final int ALL_FACES = (1 << Direction.values().length) - 1;

    private final boolean recrystallizer;
    private RecurrenceEntropyRecrystallization.Recipe recrystallizationRecipe;
    private ItemStack recrystallizerInput = ItemStack.EMPTY;
    private long lastParticleEmission = Long.MIN_VALUE;
    private final BulkInventory items = new BulkInventory();
    private final EnumMap<Direction, IItemHandler> sidedItems = new EnumMap<>(Direction.class);
    private final EnumMap<Direction, IFluidHandler> sidedFluids = new EnumMap<>(Direction.class);
    private final FluidTank[] tanks = {newTank(), newTank()};
    private final IFluidHandler fluidPort = new FluidPort(null); // manual menu only
    public static final int UPGRADE_SLOTS = 4;
    private static final int[] CYCLE_LENGTH = {20, 10, 5, 3, 1};
    private final IUpgradeInventory upgrades;
    private final GenericStack[] targets = new GenericStack[INPUT_SLOTS + 1];
    private final MultiCraftingTracker[] orders = new MultiCraftingTracker[targets.length];
    private final IActionSource source = IActionSource.ofMachine(this);
    // One committed batch at most. Retain actual keys (including frequencies) across retries.
    private final List<GenericStack> pendingOutputs = new LinkedList<>();
    private boolean networkInteraction;
    private int work;
    private int exportFaces = ALL_FACES;
    private boolean activeOutput;
    private int redstoneMode;
    private boolean moving;
    private boolean ioChanged;
    private final EnumMap<Direction, NeighborPorts> neighbors = new EnumMap<>(Direction.class);
    private final int[] pushCursor = new int[6];
    // Normally empty. Keep a remainder if an external handler changes its offer
    // between simulate and execute rather than dropping/deleting the difference.
    private ItemStack pendingPull = ItemStack.EMPTY;
    private final FluidTank pendingFluid = new FluidTank(Integer.MAX_VALUE);
    private boolean dirty = true;
    private List<WorldRecipeCatalog.Entry> catalog;
    private List<WorldRecipeCatalog.Plan> plans = List.of();
    private PlanInputs planInputs;

    private record PlanInputs(ItemStack[] items, ItemStack output, FluidStack fluidIn, FluidStack fluidOut,
            int multiplier, boolean direct) {
        PlanInputs snapshot() {
            var copies = new ItemStack[items.length];
            for (int i = 0; i < items.length; i++) copies[i] = items[i].copy();
            return new PlanInputs(copies, output.copy(), fluidIn.copy(), fluidOut.copy(), multiplier, direct);
        }

        boolean sameAs(PlanInputs other) {
            if (other == null || direct != other.direct || multiplier != other.multiplier || !ItemStack.matches(output, other.output)
                    || !sameFluid(fluidIn, other.fluidIn) || !sameFluid(fluidOut, other.fluidOut)) {
                return false;
            }
            for (int i = 0; i < items.length; i++) {
                if (!ItemStack.matches(items[i], other.items[i])) return false;
            }
            return true;
        }

        private static boolean sameFluid(FluidStack left, FluidStack right) {
            return left.getAmount() == right.getAmount()
                    && FluidStack.isSameFluidSameComponents(left, right);
        }
    }

    public WorldSimulatorBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, false);
    }

    public WorldSimulatorBlockEntity(BlockPos pos, BlockState state, boolean recrystallizer) {
        super(recrystallizer ? ModBlockEntities.RECURRENCE_ENTROPY_RECRYSTALLIZER.get() : ModBlockEntities.WORLD_SIMULATOR.get(), pos, state);
        this.recrystallizer = recrystallizer;
        var block = recrystallizer ? ModBlocks.RECURRENCE_ENTROPY_RECRYSTALLIZER.get() : ModBlocks.WORLD_SIMULATOR.get();
        upgrades = UpgradeInventories.forMachine(block, UPGRADE_SLOTS, this::upgradesChanged);
        getMainNode().setIdlePowerUsage(0).addService(ICraftingRequester.class, this);
        for (int i = 0; i < orders.length; i++) orders[i] = new MultiCraftingTracker(this, 1);
    }

    public boolean isRecrystallizer() {
        return recrystallizer;
    }

    public ItemStack recrystallizerDisplayInput() {
        return recrystallizerInput;
    }

    public boolean claimRecrystallizerParticleEmission() {
        var level = getLevel();
        if (level == null || !level.isClientSide()) return false;
        long tick = level.getGameTime();
        if (tick % 3 != 0 || tick == lastParticleEmission) return false;
        lastParticleEmission = tick;
        return true;
    }

    private void updateRecrystallizerDisplay(ItemStack stack) {
        if (!ItemStack.isSameItemSameComponents(recrystallizerInput, stack)) {
            recrystallizerInput = stack.copyWithCount(1);
            markForUpdate();
        }
    }

    @Override
    protected void writeToStream(RegistryFriendlyByteBuf buf) {
        super.writeToStream(buf);
        if (recrystallizer) ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, recrystallizerInput);
    }

    @Override
    protected boolean readFromStream(RegistryFriendlyByteBuf buf) {
        boolean changed = super.readFromStream(buf);
        if (recrystallizer) recrystallizerInput = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
        return changed;
    }

    public int inputSlots() {
        return recrystallizer ? 1 : INPUT_SLOTS;
    }

    private int targetSlots() {
        return inputSlots() + 1;
    }

    @Override
    public InternalInventory getInternalInventory() {
        return items;
    }

    @Override
    public IItemHandler getExposedItemHandler(Direction side) {
        if (side == null) return null;
        return sidedItems.computeIfAbsent(side, face -> new FilteredInternalInventory(items, new IAEItemFilter() {
            @Override public boolean allowInsert(InternalInventory inv, int slot, ItemStack stack) {
                return slot < inputSlots() && !moving;
            }
            @Override public boolean allowExtract(InternalInventory inv, int slot, int amount) {
                return slot >= inputSlots() && !moving;
            }
        }).toItemHandler());
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inventory, int slot) {
        changed();
    }

    private void changed() {
        dirty = true;
        if (moving) {
            ioChanged = true;
        } else {
            setChanged();
        }
    }

    public int progress() {
        return Math.min(work, cycleTicks());
    }

    public int cycleTicks() {
        return CYCLE_LENGTH[upgrades.getInstalledUpgrades(AEItems.SPEED_CARD)];
    }

    public int capacityMultiplier() {
        return recrystallizer ? 1 : 1 << upgrades.getInstalledUpgrades(AEItems.CAPACITY_CARD);
    }

    public int tankCapacity() {
        return TANK_CAPACITY * capacityMultiplier();
    }

    public ItemStack insertInput(int slot, ItemStack stack, boolean simulate) {
        return items.insertItem(slot, stack, simulate);
    }

    private void upgradesChanged() {
        for (var tank : tanks) { tank.setCapacity(tankCapacity()); }
        changed();
    }

    public int exportFaces() {
        return exportFaces;
    }

    public boolean autoExport() {
        return activeOutput;
    }

    public IUpgradeInventory upgrades() {
        return upgrades;
    }

    public void toggleAutoExport() {
        toggleActiveOutput();
    }

    public void toggleExport(Direction direction) { toggleOutputFace(direction); }

    public int redstoneMode() { return redstoneMode; }
    private static int validMode(int mode, int size) { return mode >= 0 && mode < size ? mode : 0; }
    public boolean activeOutput() { return activeOutput; }
    public void cycleRedstone() { redstoneMode = (redstoneMode + 1) % 3; setChanged(); }
    public void toggleActiveOutput() { activeOutput = !activeOutput; setChanged(); }
    public void toggleOutputFace(Direction relative) {
        exportFaces ^= 1 << relative.ordinal();
        setChanged();
    }

    public boolean clearTank(int tank) {
        if (tank < 0 || tank >= tanks.length || getFluid(tank).isEmpty()) return false;
        setFluid(tank, FluidStack.EMPTY);
        return true;
    }

    private boolean enabled(ServerLevel level) {
        return redstoneMode == 0 || (redstoneMode == 1) == level.hasNeighborSignal(worldPosition);
    }

    public GenericStack tankContents(int tank) {
        var stack = getFluid(tank);
        return stack.isEmpty() ? null : new GenericStack(AEFluidKey.of(stack), stack.getAmount());
    }

    public static void tick(Level level, BlockPos pos, BlockState state, WorldSimulatorBlockEntity machine) {
        if (level instanceof ServerLevel server) {
            machine.tick(server);
        }
    }

    public boolean networkInteraction() { return networkInteraction; }

    public void toggleNetworkInteraction() {
        networkInteraction = !networkInteraction;
        if (!networkInteraction) {
            for (int i = 0; i < orders.length; i++) cancelOrder(i);
        }
        setChanged();
    }

    public boolean configureTarget(int slot) {
        if (slot < 0 || slot >= targetSlots()) return false;
        cancelOrder(slot);
        var held = slot == inputSlots() ? tankContents(0) : GenericStack.fromItemStack(items.getStackInSlot(slot));
        targets[slot] = recrystallizer && java.util.Objects.equals(held, targets[slot]) ? null : held;
        setChanged();
        return true;
    }

    GenericStack stockTarget(int slot) { return targets[slot]; }

    public int targetMask() {
        int mask = 0;
        for (int i = 0; i < targets.length; i++) {
            if (targets[i] != null) mask |= 1 << i;
        }
        return mask;
    }

    private void cancelOrder(int slot) {
        for (var job : orders[slot].getRequestedJobs()) job.cancel();
        orders[slot] = new MultiCraftingTracker(this, 1);
    }

    private int requestedAmount(int slot, AEKey key, long limit) {
        var target = targets[slot];
        if (target == null || !target.what().equals(key)) return 0;
        if (slot == inputSlots() && key instanceof AEFluidKey) {
            var held = tankContents(0);
            if (held != null && !key.matches(held)) return 0;
            return (int) Math.max(0, Math.min(limit, Math.min(target.amount(), tankCapacity())
                    - GenericStack.getStackSizeOrZero(held)));
        }
        if (!(key instanceof AEItemKey item) || slot == inputSlots()) return 0;
        var held = items.getStackInSlot(slot);
        if (!held.isEmpty() && !item.equals(AEItemKey.of(held))) return 0;
        int capacity = item.toStack().getMaxStackSize() * capacityMultiplier();
        return (int) Math.max(0, Math.min(limit, Math.min(target.amount(), capacity) - held.getCount()));
    }

    private void acceptStock(int slot, AEKey key, int amount) {
        if (slot == inputSlots()) {
            setFluid(0, ((AEFluidKey) key).toStack(getFluid(0).getAmount() + amount));
        } else {
            items.setItemDirect(slot, ((AEItemKey) key).toStack(items.getStackInSlot(slot).getCount() + amount));
        }
    }

    private void exportToNetwork(MEStorage storage) {
        for (int slot = inputSlots(); slot < items.size(); slot++) {
            var output = items.getStackInSlot(slot);
            if (output.isEmpty()) continue;
            int accepted = (int) storage.insert(AEItemKey.of(output), output.getCount(), Actionable.MODULATE, source);
            if (accepted > 0) {
                items.setItemDirect(slot, output.copyWithCount(output.getCount() - accepted));
            }
        }
        var fluid = getFluid(1);
        if (!fluid.isEmpty()) {
            int accepted = (int) storage.insert(AEFluidKey.of(fluid), fluid.getAmount(), Actionable.MODULATE, source);
            if (accepted > 0) setFluid(1, fluid.copyWithAmount(fluid.getAmount() - accepted));
        }
    }

    private void refillFromNetwork(ServerLevel level, IGrid grid, MEStorage storage) {
        // Storage stock is available every tick. Planning CPU jobs can run at a slower cadence.
        var crafting = level.getGameTime() % 5 == 0 && upgrades.isInstalled(AEItems.CRAFTING_CARD)
                ? grid.getCraftingService() : null;
        for (int slot = 0; slot < targets.length; slot++) {
            var target = targets[slot];
            if (target == null) continue;
            var key = target.what();
            int missing = requestedAmount(slot, key, target.amount());
            if (missing == 0) continue;
            var tracker = orders[slot];
            int extracted = (int) storage.extract(key, missing, Actionable.MODULATE, source);
            if (extracted > 0) acceptStock(slot, key, extracted);
            if (crafting != null && missing > extracted && tracker.getRequestedJobs().isEmpty() && crafting.isCraftable(key)) {
                tracker.handleCrafting(0, key, missing - extracted, level, crafting, source);
                setChanged();
            }
        }
    }

    @Override
    public ImmutableSet<ICraftingLink> getRequestedJobs() {
        var jobs = ImmutableSet.<ICraftingLink>builder();
        for (var tracker : orders) jobs.addAll(tracker.getRequestedJobs());
        return jobs.build();
    }

    @Override
    public long insertCraftedItems(ICraftingLink link, AEKey key, long amount, Actionable mode) {
        if (!networkInteraction) return 0;
        for (int i = 0; i < orders.length; i++) {
            if (orders[i].getRequestedJobs().stream().noneMatch(job -> job.getCraftingID().equals(link.getCraftingID()))) {
                continue;
            }
            int accepted = requestedAmount(i, key, amount);
            if (accepted > 0 && mode == Actionable.MODULATE) acceptStock(i, key, accepted);
            var grid = getMainNode().getGrid();
            return accepted + (grid != null && amount > accepted
                    ? grid.getStorageService().getInventory().insert(key, amount - accepted, mode, source) : 0);
        }
        return 0;
    }

    @Override
    public void jobStateChange(ICraftingLink link) {
        for (var tracker : orders) tracker.jobStateChange(link);
        setChanged();
    }

    private void tick(ServerLevel level) {
        boolean enabled = enabled(level);
        var grid = networkInteraction && getMainNode().isActive() ? getMainNode().getGrid() : null;
        // Use the storage-service inventory: AE2 mounts CraftingServiceStorage on it, so inserts also settle waiting
        // crafting CPU pattern tasks (including outputs produced and returned within this same accelerated tick).
        var storage = grid == null ? null : grid.getStorageService().getInventory();
        moving = true;
        try {
            // A redstone pause stops production and stocking, but must not trap network-bound output.
            if (networkInteraction) flushOutputs(level, storage);
            if (enabled) {
                // Every server tick and every extra Loop Tick Accelerator tick runs this complete pull -> process ->
                // deliver path. A 1-tick cycle (four Speed Cards) therefore settles once per accelerated tick, and
                // slower cycles carry accumulated work across normal and accelerated calls until a batch is due.
                restoreLegacyPull();
                if (storage != null) refillFromNetwork(level, grid, storage);
                // Pulling ingredients may have freed storage space for a previously rejected batch.
                if (!networkInteraction || storage != null && (hasOutput() || !pendingOutputs.isEmpty())) {
                    flushOutputs(level, storage);
                }
                if (pendingOutputs.isEmpty() && process(level, storage)) flushOutputs(level, storage);
            }
        } finally {
            moving = false;
            if (ioChanged) {
                ioChanged = false;
                setChanged();
            }
        }
        boolean running = enabled && pendingOutputs.isEmpty() && (recrystallizer ? recrystallizationRecipe != null : !plans.isEmpty());
        if (getBlockState().getValue(WorldSimulatorBlock.ACTIVE) != running) {
            level.setBlock(worldPosition, getBlockState().setValue(WorldSimulatorBlock.ACTIVE, running), 3);
        }
    }

    private boolean process(ServerLevel level, MEStorage storage) {
        boolean direct = storage != null;
        if (recrystallizer) return recrystallize(level, direct);

        refreshPlan(level, direct);
        if (plans.isEmpty() || ++work < cycleTicks()) return false;
        double energyCost = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.worldSimulator().energyPerCycleAe();
        appeng.api.networking.energy.IEnergyService energyService = null;
        if (energyCost > 0.0) {
            var powerGrid = getMainNode().getGrid();
            if (powerGrid == null) {
                work = cycleTicks();
                return false;
            }
            energyService = powerGrid.getEnergyService();
            double available = energyService.extractAEPower(energyCost, Actionable.SIMULATE,
                    appeng.api.config.PowerMultiplier.ONE);
            if (available + 1e-6 < energyCost) {
                work = cycleTicks();
                return false;
            }
        }
        work = 0;
        boolean crafted = false;
        for (var batch : plans) {
            if (!finish(level, batch, storage)) break;
            crafted = true;
        }
        if (crafted) {
            if (energyService != null && energyCost > 0.0) {
                energyService.extractAEPower(energyCost, Actionable.MODULATE,
                        appeng.api.config.PowerMultiplier.ONE);
            }
            dirty = true;
        }
        return crafted;
    }

    private boolean recrystallize(ServerLevel level, boolean direct) {
        var input = items.getStackInSlot(RecurrenceEntropyRecrystallization.INPUT_SLOT);
        var fluid = getFluid(0);
        var recipe = RecurrenceEntropyRecrystallization.Recipe.forInput(input);
        int limit = recipe == null ? 0 : Math.min(input.getCount(), fluid.getAmount() / recipe.entropyPerUnit());
        if (limit == 0 || !EntropyContent.key().matches(tankContents(0))) {
            recipe = null;
            limit = 0;
        }
        if (!direct && recipe != null) {
            limit = Math.min(limit, recipe.capacity(items));
            if (limit == 0) recipe = null;
        }
        if (recipe != recrystallizationRecipe || recipe == null) work = 0;
        recrystallizationRecipe = recipe;
        updateRecrystallizerDisplay(recipe == null ? ItemStack.EMPTY : input);
        if (recipe == null || ++work < cycleTicks()) return false;

        work = 0;
        if (direct) recipe.rollBatch(pendingOutputs, limit, level.getRandom());
        else recipe.produce(items, limit, level.getRandom());
        setFluid(0, fluid.copyWithAmount(fluid.getAmount() - limit * recipe.entropyPerUnit()));
        if (recipe.consumesItem()) {
            items.setItemDirect(RecurrenceEntropyRecrystallization.INPUT_SLOT, input.copyWithCount(input.getCount() - limit));
        }
        return true;
    }

    private void flushOutputs(ServerLevel level, MEStorage storage) {
        flushTray(level, storage);
        if (pendingOutputs.isEmpty()) return;

        // Evaluate every key even when another type was refused. No simulation of shared ME capacity.
        var iterator = pendingOutputs.listIterator();
        while (iterator.hasNext()) {
            var output = iterator.next();
            long left = output.amount();
            if (left > 0 && storage != null) {
                left -= storage.insert(output.what(), left, Actionable.MODULATE, source);
            }
            if (left > 0 && activeOutput && exportFaces != 0) {
                // Reuse the visible slots as often as needed for attached inventories.
                while (left > 0) {
                    long staged = stageOutput(output.what(), left);
                    if (staged == 0) break;
                    left -= staged;
                    flushTray(level, storage);
                }
            }
            if (left > 0) left -= stageOutput(output.what(), left);
            if (left == output.amount()) continue;
            if (left == 0) iterator.remove();
            else iterator.set(new GenericStack(output.what(), left));
            changed();
        }
    }

    private long stageOutput(AEKey key, long amount) {
        if (key instanceof AEFluidKey fluid) {
            var held = getFluid(1);
            if (!held.isEmpty() && !fluid.equals(AEFluidKey.of(held))) return 0;
            int moved = (int) Math.min(amount, Math.max(0, tankCapacity() - held.getAmount()));
            if (moved > 0) setFluid(1, fluid.toStack(held.getAmount() + moved));
            return moved;
        }
        var product = ((AEItemKey) key).toStack();
        long left = amount;
        int max = product.getMaxStackSize() * capacityMultiplier();
        for (int slot = inputSlots(); slot < items.size() && left > 0; slot++) {
            var held = items.getStackInSlot(slot);
            if (!held.isEmpty() && !ItemStack.isSameItemSameComponents(product, held)) continue;
            int moved = (int) Math.min(left, max - held.getCount());
            if (moved <= 0) continue;
            items.setItemDirect(slot, product.copyWithCount(held.getCount() + moved));
            left -= moved;
        }
        return amount - left;
    }

    private void flushTray(ServerLevel level, MEStorage storage) {
        if (!hasOutput()) return;
        if (activeOutput && exportFaces != 0) export(level);
        if (storage != null && hasOutput()) exportToNetwork(storage);
    }

    private boolean hasOutput() {
        if (!getFluid(1).isEmpty()) return true;
        for (int slot = inputSlots(); slot < items.size(); slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) return true;
        }
        return false;
    }

    private void refreshPlan(ServerLevel level, boolean direct) {
        var entries = WorldRecipeCatalog.entries(level.getServer());
        boolean reloaded = catalog != entries;
        if (!reloaded && !dirty && (planInputs == null || direct == planInputs.direct())) return;

        var inputs = new ItemStack[INPUT_SLOTS];
        boolean any = false;
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            inputs[slot] = items.getStackInSlot(slot);
            any |= !inputs[slot].isEmpty();
        }
        var current = any ? new PlanInputs(inputs, items.getStackInSlot(INPUT_SLOTS),
                getFluid(0), getFluid(1), capacityMultiplier(), direct) : null;
        dirty = false;
        // Continuous refill often restores the exact inventory used by the preceding batch.
        if (!reloaded && current != null && current.sameAs(planInputs)) return;

        var previous = plans;
        catalog = entries;
        planInputs = current == null ? null : current.snapshot();
        plans = current == null ? List.of() : findPlans(entries, current);
        if (reloaded || plans.isEmpty() || !sameRecipes(previous, plans)) work = 0;
    }

    private static boolean sameRecipes(List<WorldRecipeCatalog.Plan> left, List<WorldRecipeCatalog.Plan> right) {
        if (left.size() != right.size()) return false;
        for (int i = 0; i < left.size(); i++) {
            if (left.get(i).recipe() != right.get(i).recipe()) return false;
        }
        return true;
    }

    // Allocate every non-conflicting recipe against the same input cycle. Consumed items and
    // input fluid (and, outside direct ME mode, visible output slots/tanks) are subtracted as
    // each plan is accepted; retained catalysts stay available for other recipes.
    private static List<WorldRecipeCatalog.Plan> findPlans(List<WorldRecipeCatalog.Entry> entries, PlanInputs stock) {
        var remaining = new ItemStack[stock.items().length];
        for (int slot = 0; slot < remaining.length; slot++) remaining[slot] = stock.items()[slot].copy();
        var remainingFluid = stock.fluidIn().copy();
        var plannedOutput = stock.output().copy();
        var plannedOutFluid = stock.fluidOut().copy();
        var planned = new ArrayList<WorldRecipeCatalog.Plan>();
        var fluidCaps = fairFluidCaps(entries, stock);
        for (var entry : entries) {
            var entryFluid = remainingFluid;
            Integer cap = fluidCaps.get(entry);
            if (cap != null && cap <= 0) continue;
            if (cap != null && entryFluid.getAmount() > cap) entryFluid = entryFluid.copyWithAmount(cap);
            var candidate = entry.plan(remaining, plannedOutput, entryFluid, plannedOutFluid,
                    stock.multiplier(), stock.direct());
            if (candidate == null) continue;
            int batches = candidate.items().batches();
            var consumed = candidate.items().consumed();
            for (int slot = 0; slot < remaining.length; slot++) {
                if (consumed[slot] <= 0) continue;
                int left = remaining[slot].getCount() - consumed[slot];
                remaining[slot] = left > 0 ? remaining[slot].copyWithCount(left) : ItemStack.EMPTY;
            }
            if (entry.fluidInput() != null) {
                int used = entry.fluidInput().consumedFor(batches);
                int left = remainingFluid.getAmount() - used;
                remainingFluid = left > 0 ? remainingFluid.copyWithAmount(left) : FluidStack.EMPTY;
            }
            if (!stock.direct()) {
                if (!entry.result().isEmpty()) {
                    int added = entry.result().getCount() * batches;
                    plannedOutput = plannedOutput.isEmpty()
                            ? entry.result().copyWithCount(added)
                            : plannedOutput.copyWithCount(plannedOutput.getCount() + added);
                }
                if (!candidate.fluidOutput().isEmpty()) {
                    long total = (long) (plannedOutFluid.isEmpty() ? 0 : plannedOutFluid.getAmount()) + candidate.fluidOutput().getAmount();
                    int capped = (int) Math.min(Integer.MAX_VALUE, total);
                    plannedOutFluid = plannedOutFluid.isEmpty()
                            ? candidate.fluidOutput().copyWithAmount(capped)
                            : plannedOutFluid.copyWithAmount(capped);
                }
            }
            planned.add(candidate);
        }
        return List.copyOf(planned);
    }

    // Direct ME mode can output several product keys in one batch. Split a contested input
    // fluid fairly between the recipes that can run, so a higher-sorted recipe does not
    // consume the whole tank every cycle (for example several crystal budding families).
    private static IdentityHashMap<WorldRecipeCatalog.Entry, Integer> fairFluidCaps(
            List<WorldRecipeCatalog.Entry> entries, PlanInputs stock) {
        var caps = new IdentityHashMap<WorldRecipeCatalog.Entry, Integer>();
        if (!stock.direct() || stock.fluidIn().isEmpty()) return caps;
        var candidates = new ArrayList<WorldRecipeCatalog.Entry>();
        var maxBatches = new ArrayList<Integer>();
        var costs = new ArrayList<Integer>();
        for (var entry : entries) {
            if (entry.fluidInput() == null || !entry.fluidInput().matches().test(stock.fluidIn().getFluid())) continue;
            if (entry.fluidInput().role() == ConsumptionRole.CATALYST) continue; // never consumed, needs no fluid budget
            var probe = entry.plan(stock.items(), ItemStack.EMPTY, stock.fluidIn(), FluidStack.EMPTY,
                    stock.multiplier(), true);
            if (probe == null || probe.items().batches() <= 0) continue;
            candidates.add(entry);
            maxBatches.add(entry.fluidInput().role() == ConsumptionRole.FUEL ? 1 : probe.items().batches());
            costs.add(entry.fluidInput().amount());
        }
        if (candidates.size() <= 1) return caps;
        var budgets = WorldSimulatorExtraRecipes.fairFluidBudgets(stock.fluidIn().getAmount(), costs, maxBatches);
        for (int i = 0; i < candidates.size(); i++) {
            caps.put(candidates.get(i), budgets[i]);
        }
        return caps;
    }

    private long deliver(MEStorage storage, AEKey key, long amount) {
        if (amount <= 0) return 0;
        if (storage != null) {
            long accepted = Math.max(0, Math.min(amount, storage.insert(key, amount, Actionable.MODULATE, source)));
            amount -= accepted;
        }
        if (amount > 0) pendingOutputs.add(new GenericStack(key, amount));
        return amount;
    }

    private boolean finish(ServerLevel level, WorldRecipeCatalog.Plan batch, MEStorage storage) {
        var recipe = batch.recipe();
        if (recipe.crystalGrowth()) {
            return finishCrystalGrowth(level, batch, storage);
        }
        int count = batch.items().batches();
        var result = recipe.result();
        if (!result.isEmpty()) {
            var prepare = recipe.prepareResult();
            if (prepare == null) {
                deliver(storage, AEItemKey.of(result), (long) result.getCount() * count);
            } else {
                var prepared = new ArrayList<GenericStack>();
                try {
                    for (int i = 0; i < count; i++) {
                        var product = result.copy();
                        prepare.accept(product);
                        prepared.add(new GenericStack(AEItemKey.of(product), product.getCount()));
                    }
                } catch (RuntimeException ex) {
                    LogUtils.getLogger().error("Cannot produce world simulator result for {}", recipe.id(), ex);
                    return false;
                }
                for (var output : prepared) deliver(storage, output.what(), output.amount());
            }
        }
        for (int slot = 0; slot < INPUT_SLOTS; slot++) {
            int consumed = batch.items().consumed()[slot];
            if (consumed > 0) {
                var stack = items.getStackInSlot(slot);
                items.setItemDirect(slot, stack.copyWithCount(stack.getCount() - consumed));
            }
        }
        if (recipe.fluidInput() != null) {
            int consumed = recipe.fluidInput().consumedFor(count);
            if (consumed > 0) {
                var input = getFluid(0);
                setFluid(0, input.copyWithAmount(input.getAmount() - consumed));
            }
            if (!batch.fluidOutput().isEmpty()) {
                deliver(storage, AEFluidKey.of(batch.fluidOutput()), batch.fluidOutput().getAmount());
            }
        }
        return true;
    }

    private boolean finishCrystalGrowth(ServerLevel level, WorldRecipeCatalog.Plan batch, MEStorage storage) {
        var recipe = batch.recipe();
        int count = batch.items().batches();
        var cfg = com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.worldSimulator().crystalGrowth();
        var rng = level.getRandom();
        var result = recipe.result();
        if (!result.isEmpty()) {
            long produced = CrystalGrowthSettlement.rollOutputAmount(count, result.getCount(), cfg, rng::nextDouble);
            if (produced > 0L) {
                deliver(storage, AEItemKey.of(result), produced);
            }
        }
        if (cfg.degradeEnabled() && !recipe.requirements().isEmpty()) {
            var req = recipe.requirements().get(0);
            int remainingParticipating = count;
            var toReturnBudding = new ArrayList<ItemStack>();
            for (int slot = 0; slot < INPUT_SLOTS && remainingParticipating > 0; slot++) {
                var stack = items.getStackInSlot(slot);
                if (stack.isEmpty() || !req.matches().test(stack)) continue;
                int used = Math.min(remainingParticipating, stack.getCount());
                remainingParticipating -= used;
                if (!(stack.getItem() instanceof net.minecraft.world.item.BlockItem blockItem)) continue;
                String blockId = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(blockItem.getBlock()).toString();
                boolean flawless = WorldSimulatorExtraRecipes.isFlawlessBudding(blockId);
                int degraded = CrystalGrowthSettlement.rollDegradedCount(used, flawless, cfg, rng::nextDouble);
                if (degraded <= 0) continue;
                int left = stack.getCount() - degraded;
                items.setItemDirect(slot, left > 0 ? stack.copyWithCount(left) : ItemStack.EMPTY);
                dirty = true;
                if (cfg.degradeMode() == com.example.ae2lightoptimizer.config.LoopTechRuntimeConfig.DegradeMode.STEP_DOWN) {
                    String nextId = WorldSimulatorExtraRecipes.degradedBlockId(blockId);
                    if (nextId != null) {
                        var nextKey = net.minecraft.resources.ResourceLocation.parse(nextId);
                        var nextBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(nextKey).orElse(null);
                        var nextItem = nextBlock == null ? net.minecraft.world.item.Items.AIR : nextBlock.asItem();
                        if (nextItem != net.minecraft.world.item.Items.AIR) {
                            if (WorldSimulatorExtraRecipes.crystalFamily(nextId) != null) {
                                toReturnBudding.add(new ItemStack(nextItem, degraded));
                            } else {
                                deliver(storage, AEItemKey.of(nextItem), degraded);
                            }
                        }
                    }
                }
            }
            for (var degradedStack : toReturnBudding) {
                var leftover = degradedStack.copy();
                for (int slot = 0; slot < INPUT_SLOTS && !leftover.isEmpty(); slot++) {
                    var existing = items.getStackInSlot(slot);
                    if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, leftover)) {
                        leftover = items.insertItem(slot, leftover, false);
                    }
                }
                for (int slot = 0; slot < INPUT_SLOTS && !leftover.isEmpty(); slot++) {
                    if (items.getStackInSlot(slot).isEmpty()) {
                        leftover = items.insertItem(slot, leftover, false);
                    }
                }
                if (!leftover.isEmpty()) {
                    deliver(storage, AEItemKey.of(leftover), leftover.getCount());
                }
            }
        }
        if (recipe.fluidInput() != null) {
            int consumed = recipe.fluidInput().consumedFor(count);
            if (consumed > 0) {
                var input = getFluid(0);
                setFluid(0, input.copyWithAmount(input.getAmount() - consumed));
            }
            if (!batch.fluidOutput().isEmpty()) {
                deliver(storage, AEFluidKey.of(batch.fluidOutput()), batch.fluidOutput().getAmount());
            }
        }
        return true;
    }

    // Restore only material already saved inside this machine by the old implementation.
    private void restoreLegacyPull() {
        if (!pendingPull.isEmpty()) {
            int before = pendingPull.getCount();
            for (int to = 0; to < INPUT_SLOTS && !pendingPull.isEmpty(); to++)
                pendingPull = items.insertItem(to, pendingPull, false);
            if (before != pendingPull.getCount()) setChanged();
        }
        if (!pendingFluid.isEmpty()) {
            int accepted = tanks[0].fill(pendingFluid.getFluid(), IFluidHandler.FluidAction.EXECUTE);
            if (accepted > 0) {
                pendingFluid.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
                setChanged();
            }
        }
    }

    private record NeighborPorts(BlockCapabilityCache<IItemHandler, Direction> items,
            BlockCapabilityCache<IFluidHandler, Direction> fluids) {}

    private NeighborPorts neighborPorts(ServerLevel level, Direction side) {
        return neighbors.computeIfAbsent(side, direction -> {
            var target = worldPosition.relative(direction);
            var targetSide = direction.getOpposite();
            return new NeighborPorts(
                    BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level, target, targetSide),
                    BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, level, target, targetSide));
        });
    }

    private void export(ServerLevel level) {
        int start = Math.floorMod(level.getGameTime(), FACES.length);
        for (int step = 0; step < FACES.length && hasOutput(); step++) {
            var relative = FACES[(start + step) % FACES.length];
            if ((exportFaces & (1 << relative.getUnrotatedSide().ordinal())) == 0) continue;
            var side = getOrientation().getSide(relative);
            var target = worldPosition.relative(side);
            if (!level.hasChunkAt(target)) continue;
            exportTo(neighborPorts(level, side), side.getOpposite());
        }
    }

    private void exportTo(NeighborPorts ports, Direction targetSide) {
        var storage = ports.items().getCapability();
        if (storage != null && storage.getSlots() > 0) {
            for (int slot = inputSlots(); slot < items.size(); slot++) {
                pushItem(storage, targetSide, slot);
            }
        }
        var fluid = getFluid(1);
        if (!fluid.isEmpty()) {
            var fluidStorage = ports.fluids().getCapability();
            if (fluidStorage != null) {
                int accepted = Math.clamp(fluidStorage.fill(fluid.copy(), IFluidHandler.FluidAction.EXECUTE),
                        0, fluid.getAmount());
                if (accepted > 0) setFluid(1, fluid.copyWithAmount(fluid.getAmount() - accepted));
            }
        }
    }

    private void pushItem(IItemHandler storage, Direction targetSide, int outputSlot) {
        var item = items.getStackInSlot(outputSlot);
        if (item.isEmpty()) return;
        int remaining = item.getCount();
        int slots = storage.getSlots(), face = targetSide.ordinal();
        int start = Math.floorMod(pushCursor[face], slots);
        for (int j = 0; j < slots && remaining > 0; j++) {
            int slot = (int) (((long) start + j) % slots);
            pushCursor[face] = (slot + 1) % slots;
            int offered = Math.min(remaining, item.getMaxStackSize());
            var leftover = storage.insertItem(slot, item.copyWithCount(offered), false);
            remaining -= offered - Math.clamp(leftover.getCount(), 0, offered);
        }
        if (remaining < item.getCount()) items.setItemDirect(outputSlot, item.copyWithCount(remaining));
    }

    @Override
    public void addAdditionalDrops(Level level, BlockPos pos, List<ItemStack> drops) {
        for (var stack : items) {
            for (int remaining = stack.getCount(); remaining > 0; remaining -= stack.getMaxStackSize()) {
                drops.add(stack.copyWithCount(Math.min(stack.getMaxStackSize(), remaining)));
            }
        }
        upgrades.forEach(drops::add);
        for (var output : pendingOutputs) output.what().addDrops(output.amount(), drops, level, pos);
        if (!pendingPull.isEmpty()) drops.add(pendingPull.copy());
        if (!pendingFluid.isEmpty()) {
            AEFluidKey.of(pendingFluid.getFluid()).addDrops(pendingFluid.getFluidAmount(), drops, level, pos);
        }
        for (int tank = 0; tank < 2; tank++) {
            var contents = tankContents(tank);
            if (contents != null) {
                contents.what().addDrops(contents.amount(), drops, level, pos);
            }
        }
    }

    @Override
    public void clearContent() {
        super.clearContent();
        pendingOutputs.clear();
        pendingPull = ItemStack.EMPTY;
        pendingFluid.setFluid(FluidStack.EMPTY);
        upgrades.clear();
        setFluid(0, FluidStack.EMPTY);
        setFluid(1, FluidStack.EMPTY);
    }

    public IFluidHandler fluidPort() {
        return fluidPort;
    }

    public IFluidHandler fluidPort(Direction side) {
        return side == null ? null : sidedFluids.computeIfAbsent(side, FluidPort::new);
    }

    private FluidStack getFluid(int tank) {
        return tanks[tank].getFluid();
    }

    private void setFluid(int tank, FluidStack stack) {
        tanks[tank].setFluid(stack);
        changed();
    }

    private FluidTank newTank() {
        return new FluidTank(TANK_CAPACITY) {
            @Override
            protected void onContentsChanged() {
                changed();
            }
        };
    }

    @Override
    public void loadTag(CompoundTag data, HolderLookup.Provider registries) {
        super.loadTag(data, registries);
        pendingOutputs.clear();
        if (data.contains("pendingOutputs")) {
            pendingOutputs.addAll(GenericStack.CODEC.listOf().parse(
                    registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),
                    data.get("pendingOutputs")).getOrThrow());
        }
        networkInteraction = data.getBoolean("networkInteraction");
        for (int i = 0; i < targets.length; i++) {
            var slot = data.getCompound("networkInput" + i);
            targets[i] = GenericStack.readTag(registries, slot.getCompound("target"));
            orders[i].readFromNBT(slot);
        }
        pendingPull = ItemStack.parseOptional(registries, data.getCompound("pendingPull"));
        pendingFluid.readFromNBT(registries, data.getCompound("pendingFluid"));
        tanks[0].readFromNBT(registries, data.getCompound("inputTank"));
        tanks[1].readFromNBT(registries, data.getCompound("outputTank"));
        if (data.contains("activeOutput")) {
            activeOutput = data.getBoolean("activeOutput");
        } else if (data.contains("activeMode")) {
            int mode = data.getInt("activeMode");
            activeOutput = mode == 2 || mode == 3;
        } else {
            activeOutput = data.getBoolean("autoExport");
        }
        redstoneMode = data.contains("redstoneMode") ? validMode(data.getInt("redstoneMode"), 3) : 0;
        upgrades.readFromNBT(data, "upgrades", registries);
        exportFaces = data.contains("exportFaces") ? data.getInt("exportFaces") & ALL_FACES : ALL_FACES;
        var counts = java.util.Arrays.stream(data.getIntArray("bulkCounts")).boxed().toList();
        for (int slot = 0; slot < Math.min(items.size(), counts.size()); slot++) {
            var stack = items.getStackInSlot(slot);
            int count = counts.get(slot);
            if (!stack.isEmpty() && count >= stack.getCount() && count <= stack.getMaxStackSize() * (1 << UPGRADE_SLOTS)) {
                items.setItemDirect(slot, stack.copyWithCount(count));
            }
        }
        upgradesChanged();
        dirty = true;
    }

    @Override
    public void saveAdditional(CompoundTag data, HolderLookup.Provider registries) {
        items.saving = true;
        try {
            super.saveAdditional(data, registries);
        } finally {
            items.saving = false;
        }
        data.putIntArray("bulkCounts", java.util.stream.IntStream.range(0, items.size())
                .map(slot -> items.getStackInSlot(slot).getCount()).toArray());
        data.put("inputTank", tanks[0].writeToNBT(registries, new CompoundTag()));
        data.put("outputTank", tanks[1].writeToNBT(registries, new CompoundTag()));
        if (!pendingPull.isEmpty()) data.put("pendingPull", pendingPull.save(registries));
        data.put("pendingFluid", pendingFluid.writeToNBT(registries, new CompoundTag()));
        data.putBoolean("activeOutput", activeOutput);
        data.putInt("redstoneMode", redstoneMode);
        data.putBoolean("autoExport", autoExport());
        upgrades.writeToNBT(data, "upgrades", registries);
        data.putInt("exportFaces", exportFaces);
        if (!pendingOutputs.isEmpty()) {
            data.put("pendingOutputs", GenericStack.CODEC.listOf().encodeStart(
                    registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), pendingOutputs).getOrThrow());
        }
        data.putBoolean("networkInteraction", networkInteraction);
        for (int i = 0; i < targets.length; i++) {
            var slot = new CompoundTag();
            if (targets[i] != null) slot.put("target", GenericStack.writeTag(registries, targets[i]));
            orders[i].writeToNBT(slot);
            data.put("networkInput" + i, slot);
        }
    }

    private final class BulkInventory extends AppEngInternalInventory {
        private boolean saving;

        BulkInventory() {
            super(WorldSimulatorBlockEntity.this, INPUT_SLOTS + 1);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64 * capacityMultiplier();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            var stack = super.getStackInSlot(slot);
            return saving && stack.getCount() > stack.getMaxStackSize()
                    ? stack.copyWithCount(stack.getMaxStackSize()) : stack;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack incoming, boolean simulate) {
            if (incoming.isEmpty() || !isItemValid(slot, incoming)) {
                return incoming;
            }
            var current = getStackInSlot(slot);
            if (!current.isEmpty() && !ItemStack.isSameItemSameComponents(current, incoming)) {
                return incoming;
            }
            int space = incoming.getMaxStackSize() * capacityMultiplier() - current.getCount();
            int amount = Math.min(incoming.getCount(), space);
            if (amount <= 0) {
                return incoming;
            }
            if (!simulate) {
                setItemDirect(slot, incoming.copyWithCount(current.getCount() + amount));
            }
            return incoming.copyWithCount(incoming.getCount() - amount);
        }
    }

    private final class FluidPort implements IFluidHandler {
        private final Direction side;
        FluidPort(Direction side) { this.side = side; }
        private boolean allowed() { return side == null || !moving; }
        @Override
        public int getTanks() {
            return tanks.length;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return getFluid(tank).copy();
        }

        @Override
        public int getTankCapacity(int tank) {
            return tankCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && allowed() && tanks[0].isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return allowed() && tanks[0].getFluidAmount() < tankCapacity() ? tanks[0].fill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return allowed() ? tanks[1].drain(resource, action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int amount, FluidAction action) {
            return allowed() ? tanks[1].drain(amount, action) : FluidStack.EMPTY;
        }
    }
}
