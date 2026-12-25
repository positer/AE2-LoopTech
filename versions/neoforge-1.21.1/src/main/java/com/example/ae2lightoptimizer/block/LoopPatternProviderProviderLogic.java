package com.example.ae2lightoptimizer.block;

import appeng.api.config.LockCraftingMode;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import com.example.ae2lightoptimizer.crafting.BroadcastFamily;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.inventories.BaseInternalInventory;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import appeng.helpers.patternprovider.PatternProviderLogic;
import com.example.ae2lightoptimizer.block.ExternalProviderBridge.DiscoveredProvider;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.ChannelSummary;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.EndpointKey;
import com.example.ae2lightoptimizer.crafting.PatternBroadcastChannels.MemberCandidate;
import com.example.ae2lightoptimizer.hub.ui.HubMemberLease;
import com.example.ae2lightoptimizer.hub.ui.HubMemberMenus;
import com.example.ae2lightoptimizer.mixin.PatternProviderLogicInvoker;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Multi-channel pattern broadcast proxy (循环样板供应器供应器).
 * Each channel owns a dynamically growing pattern library and a set of bound provider endpoints
 * across vanilla AE2 and all compatibility-matrix addons. Jobs are dispatched round-robin across
 * non-busy members of the owning channel.
 */
public final class LoopPatternProviderProviderLogic extends PatternProviderLogic {
    private static final String NBT_NEXT_ID = "nextChannelId";
    private static final String NBT_CHANNELS = "broadcastChannels";
    private static final String NBT_ID = "id";
    private static final String NBT_NAME = "name";
    private static final String NBT_MEMBERS = "members";
    private static final String NBT_CURSOR = "cursor";

    private static final Set<LoopPatternProviderProviderLogic> LOADED =
            Collections.newSetFromMap(new WeakHashMap<>());

    public static void onServerTick(ServerTickEvent.Post event) {
        for (var logic : List.copyOf(LOADED)) {
            var host = logic.host;
            var level = host.getLevel();
            if (host.isRemoved() || level == null || level.getServer() != event.getServer()) continue;
            if (logic.terminalTick != level.getGameTime() && logic.terminalGrid != null) {
                logic.terminalProviders = Map.of();
                logic.terminalGrid = null;
            }
            if (logic.cursorDirty) {
                logic.cursorDirty = false;
                logic.saveChanges();
            }
            host.refreshVisualState();
            long gameTime = level.getGameTime();
            if (gameTime >= logic.nextTargetCheck) {
                logic.nextTargetCheck = gameTime + 20L;
                int fingerprint = logic.computeOnlineFingerprint();
                if (fingerprint != logic.lastOnlineFingerprint) {
                    logic.lastOnlineFingerprint = fingerprint;
                    logic.updatePatterns();
                }
            }
        }
    }

    public static final class ChannelEntry {
        public final int id;
        public String name;
        public final RipperPatternInventory inventory;
        public final LinkedHashSet<EndpointKey> members = new LinkedHashSet<>();
        public int dispatchCursor;
        private BroadcastFamily family = BroadcastFamily.UNKNOWN;
        private int recipeMask = -1;
        private String machineId = "";

        private boolean acceptsMember(DiscoveredProvider candidate) {
            return allows(candidate.family()) && (members.isEmpty() || !candidate.family().needsMachineId()
                    || machineId.equals(candidate.machineKey()));
        }
        private BroadcastTerminalChannel terminal;

        public BroadcastTerminalChannel terminal() { return terminal; }

        private boolean allows(BroadcastFamily candidate) {
            return candidate.canJoin(family, members.isEmpty(), recipeMask);
        }

        ChannelEntry(int id, String name, RipperPatternInventory inventory) {
            this.id = id;
            this.name = name;
            this.inventory = inventory;
        }
    }

    private final class AggregateInventory extends BaseInternalInventory {
        @Override public int size() {
            int total = 0;
            for (var c : channels) total += c.inventory.size();
            return Math.max(9, total);
        }

        @Override public int getSlotLimit(int slot) { return 1; }

        @Override public ItemStack getStackInSlot(int slot) {
            int offset = slot;
            for (var c : channels) {
                int s = c.inventory.size();
                if (offset < s) return c.inventory.getStackInSlot(offset);
                offset -= s;
            }
            return ItemStack.EMPTY;
        }

        @Override public void setItemDirect(int slot, ItemStack stack) {
            int offset = slot;
            for (var c : channels) {
                int s = c.inventory.size();
                if (offset < s) {
                    c.inventory.setItemDirect(offset, stack);
                    return;
                }
                offset -= s;
            }
        }

        @Override public boolean isItemValid(int slot, ItemStack stack) {
            if (slot < 0) return false;
            for (var c : channels) {
                if (slot < c.inventory.size()) return c.inventory.isItemValid(slot, stack);
                slot -= c.inventory.size();
            }
            return false;
        }

        @Override public ItemStack addItems(ItemStack stack, boolean simulate) {
            for (var c : channels) {
                if (c.inventory.isItemValid(0, stack)) return c.inventory.addItems(stack, simulate);
            }
            return stack;
        }
    }

    private final LoopPatternProviderProviderBlockEntity host;
    private final List<ChannelEntry> channels = new ArrayList<>();
    private final AggregateInventory aggregateInv = new AggregateInventory();
    private boolean hideMembers;

    public boolean hidesMembers() { return hideMembers; }

    public void setHideMembers(boolean value) {
        if (isClientSide() || hideMembers == value) return;
        hideMembers = value;
        saveChanges();
        refreshVisibility();
    }

    void refreshVisibility() {
        var grid = host.getMainNode().getGrid();
        if (grid == null) return;
        for (var broadcaster : grid.getMachines(LoopPatternProviderProviderBlockEntity.class)) {
            var logic = broadcaster.getLogic();
            logic.terminalTick = Long.MIN_VALUE;
            if (logic != this) logic.updatePatterns();
        }
    }

    static Set<EndpointKey> hiddenKeys(IGrid grid, LoopPatternProviderProviderBlockEntity viewer) {
        Set<EndpointKey> hidden = null;
        for (var broadcaster : grid.getActiveMachines(LoopPatternProviderProviderBlockEntity.class)) {
            if (broadcaster == viewer || broadcaster.isRemoved() || !broadcaster.getMainNode().isActive()) continue;
            var logic = broadcaster.getLogic();
            if (logic == null || !logic.hideMembers) continue;
            for (var channel : logic.channels) {
                if (channel.members.isEmpty()) continue;
                if (hidden == null) hidden = new LinkedHashSet<>();
                hidden.addAll(channel.members);
            }
        }
        return hidden == null ? Set.of() : hidden;
    }

    private int nextChannelId = 1;
    private List<IPatternDetails> available = List.of();
    private Map<IPatternDetails, List<ChannelEntry>> patternChannels = Map.of();
    private int lastOnlineFingerprint = -1;
    private long nextTargetCheck;
    private boolean cursorDirty;

    public LoopPatternProviderProviderLogic(LoopPatternProviderProviderBlockEntity host) {
        super(host.getMainNode(), host, 0);
        this.host = host;
        LOADED.add(this);
        channels.add(newChannel(nextChannelId++, ""));
    }

    private ChannelEntry newChannel(int id, String name) {
        var inv = new RipperPatternInventory(stack -> acceptsIn(channelById(id), stack), () -> {
            if (this.host.getLevel() != null && !isClientSide()) {
                saveChanges();
                updatePatterns();
            }
        });
        var channel = new ChannelEntry(id, PatternBroadcastChannels.normalizeChannelName(name), inv);
        channel.terminal = new BroadcastTerminalChannel(host, channel);
        return channel;
    }

    private IPatternDetails decode(ItemStack stack) {
        var level = host.getLevel();
        if (level == null || stack.isEmpty()) return null;
        try {
            return PatternDetailsHelper.decodePattern(stack, level);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static int candidates(IPatternDetails pattern) {
        return pattern == null ? 0 : BroadcastFamily.candidates(BroadcastFamily.recipe(pattern.getClass().getName()));
    }

    public boolean acceptsPattern(ItemStack stack) {
        return candidates(decode(stack)) != 0;
    }

    private boolean acceptsIn(ChannelEntry channel, ItemStack stack) {
        if (channel == null) return false;
        int possible = channel.recipeMask & candidates(decode(stack));
        return (channel.members.isEmpty() ? possible : possible & channel.family.bit()) != 0;
    }

    public List<ChannelEntry> channels() { return Collections.unmodifiableList(channels); }

    public ChannelEntry channelById(int id) {
        for (var c : channels) if (c.id == id) return c;
        return null;
    }

    public int addChannel() {
        int id = nextChannelId++;
        channels.add(newChannel(id, ""));
        saveChanges();
        updatePatterns();
        return id;
    }

    public boolean removeChannel(int channelId) {
        if (channels.size() <= 1) return false;
        var target = channelById(channelId);
        if (target == null || !target.inventory.nonEmptyStacks().isEmpty()) return false;
        channels.remove(target);
        membersChanged();
        return true;
    }

    public boolean renameChannel(int channelId, String rawName) {
        if (isClientSide()) return false;
        var channel = channelById(channelId);
        if (channel == null) return false;
        String normalized = PatternBroadcastChannels.normalizeChannelName(rawName);
        if (channel.name.equals(normalized)) return false;
        channel.name = normalized;
        terminalTick = Long.MIN_VALUE;
        saveChanges();
        return true;
    }

    public void setMember(int channelId, String encodedKey, boolean remove) {
        var channel = channelById(channelId);
        var key = EndpointKey.decode(encodedKey);
        if (channel == null || key == null) return;
        if (remove) {
            if (!channel.members.remove(key)) return;
            if (channel.members.isEmpty()) {
                channel.family = BroadcastFamily.UNKNOWN;
                channel.machineId = "";
            }
        } else {
            // Never trust an endpoint or a compatibility flag from a stale client snapshot.
            if (!host.getMainNode().isActive()) return;
            var target = liveProviderMap().get(key);
            if (target == null || channel.members.contains(key) || !channel.acceptsMember(target)) return;
            channel.family = target.family();
            channel.machineId = channel.family.needsMachineId() ? target.machineKey() : "";
            channel.members.add(key);
        }
        membersChanged();
    }

    public void clearChannelMembers(int channelId) {
        var channel = channelById(channelId);
        if (channel == null || channel.members.isEmpty()) return;
        channel.members.clear();
        channel.family = BroadcastFamily.UNKNOWN;
        channel.machineId = "";
        channel.dispatchCursor = 0;
        membersChanged();
    }

    private void membersChanged() {
        terminalTick = Long.MIN_VALUE;
        if (hideMembers) refreshVisibility();
        lastOnlineFingerprint = computeOnlineFingerprint();
        saveChanges();
        updatePatterns();
    }

    public List<ChannelSummary> summarizeChannels() {
        Map<EndpointKey, DiscoveredProvider> live = displayProviders();
        boolean canRemove = channels.size() > 1;
        List<ChannelSummary> out = new ArrayList<>(channels.size());
        for (var c : channels) {
            int online = 0;
            for (var key : c.members) {
                var tp = live.get(key);
                if (tp != null && tp.online()) online++;
            }
            int patternCount = c.inventory.patternCount();
            int rows = Math.max(1, c.inventory.size() / 9);
            out.add(new ChannelSummary(
                    c.id,
                    c.name,
                    rows,
                    c.members.size(),
                    online,
                    patternCount,
                    canRemove && patternCount == 0));
        }
        return out;
    }

    /** Opens a bound member's own native UI, keeping its remote access valid while the player stays near this broadcaster. */
    public boolean openMemberUi(ServerPlayer actor, int channelId, String encodedKey) {
        if (actor == null || actor.level().isClientSide()) return false;
        var channel = channelById(channelId);
        var key = EndpointKey.decode(encodedKey);
        if (channel == null || key == null || !channel.members.contains(key)) return false;
        if (!host.getMainNode().isActive()) return false;
        IGrid grid = host.getMainNode().getGrid();
        if (grid == null) return false;
        for (var target : ExternalProviderBridge.discoverProviders(grid, host)) {
            if (!target.key().equals(key)) continue;
            var member = ExternalProviderBridge.resolveBlockEntity(target.owner());
            if (member == null || member.isRemoved() || member.getLevel() == null) return false;
            if (!HubMemberMenus.hasMenu(member)) return false;
            if (HubMemberMenus.open(actor, host, member)) {
                HubMemberLease.begin(actor, host, member);
                return true;
            }
            return false;
        }
        return false;
    }
    public List<MemberCandidate> channelMembers(int channelId, String query) {
        var channel = channelById(channelId);
        if (channel == null) return List.of();
        var live = displayProviders();
        List<MemberCandidate> rows = new ArrayList<>();
        // Iterate the saved bindings, including unloaded chunks and removed machines.
        for (var key : channel.members) {
            var target = live.get(key);
            var machines = target == null ? ExternalProviderBridge.MachineTargets.EMPTY : target.targets();
            rows.add(new MemberCandidate(key.encode(), target == null ? key.dimension() : target.displayName(),
                    key.coords(), key.dimension(), key.side(), target == null ? "" : target.iconItemId(),
                    target != null && target.online(), PatternBroadcastChannels.CURRENT_CHANNEL, channel.id,
                    (target == null ? channel.family : target.family()).key(), true, machines.names(), machines.ids()));
        }
        return PatternBroadcastChannels.filterAndSort(rows, query, false);
    }

    public List<MemberCandidate> discoverMemberCandidates(int editingChannelId, String query, boolean unboundOnly) {
        IGrid grid = host.getMainNode().getGrid();
        if (grid == null || !host.getMainNode().isActive()) return List.of();
        Map<EndpointKey, Integer> foreignBound = new HashMap<>();
        for (var broadcaster : grid.getMachines(LoopPatternProviderProviderBlockEntity.class)) {
            if (broadcaster == host || broadcaster.isRemoved()) continue;
            var other = broadcaster.getLogic();
            for (var c : other.channels) {
                for (var key : c.members) foreignBound.putIfAbsent(key, c.id);
            }
        }
        var editing = channelById(editingChannelId);
        List<MemberCandidate> raw = new ArrayList<>();
        for (var tp : displayProviders().values()) {
            int scope = PatternBroadcastChannels.UNBOUND;
            int boundId = 0;
            if (editing != null && editing.members.contains(tp.key())) {
                scope = PatternBroadcastChannels.CURRENT_CHANNEL;
                boundId = editing.id;
            } else {
                for (var c : channels) {
                    if (c.id != editingChannelId && c.members.contains(tp.key())) {
                        scope = PatternBroadcastChannels.SELF_OTHER_CHANNEL;
                        boundId = c.id;
                        break;
                    }
                }
                if (scope == PatternBroadcastChannels.UNBOUND && foreignBound.containsKey(tp.key())) {
                    scope = PatternBroadcastChannels.OTHER_BROADCASTER;
                    boundId = foreignBound.get(tp.key());
                }
            }
            var machines = tp.targets();
            raw.add(new MemberCandidate(
                    tp.key().encode(),
                    tp.displayName(),
                    tp.key().coords(),
                    tp.key().dimension(),
                    tp.key().side(),
                    tp.iconItemId(),
                    tp.online(),
                    scope,
                    boundId,
                    tp.family().key(),
                    editing != null && editing.acceptsMember(tp), machines.names(), machines.ids()));
        }
        return PatternBroadcastChannels.filterAndSort(raw, query, unboundOnly);
    }

    public int[] countChannelMembers(int channelId) {
        var c = channelById(channelId);
        if (c == null) return new int[]{0, 0};
        var live = displayProviders();
        int online = 0;
        for (var key : c.members) {
            var tp = live.get(key);
            if (tp != null && tp.online()) online++;
        }
        return new int[]{c.members.size(), online};
    }

    private Map<EndpointKey, DiscoveredProvider> boundProviderMap(Collection<EndpointKey> keys) {
        IGrid grid = host.getMainNode().getGrid();
        if (grid == null || keys.isEmpty()) return Map.of();
        return ExternalProviderBridge.resolveBoundProviders(grid, host, keys);
    }

    private Map<EndpointKey, DiscoveredProvider> allBoundProviderMap() {
        IGrid grid = host.getMainNode().getGrid();
        if (grid == null) return Map.of();
        if (channels.size() == 1) return boundProviderMap(channels.getFirst().members);
        Set<EndpointKey> keys = null;
        for (var c : channels) {
            if (c.members.isEmpty()) continue;
            if (keys == null) keys = new LinkedHashSet<>();
            keys.addAll(c.members);
        }
        return keys == null ? Map.of() : ExternalProviderBridge.resolveBoundProviders(grid, host, keys);
    }

    private Map<EndpointKey, DiscoveredProvider> liveProviderMap() {
        IGrid grid = host.getMainNode().getGrid();
        if (grid == null) return Map.of();
        Map<EndpointKey, DiscoveredProvider> map = new LinkedHashMap<>();
        for (var tp : ExternalProviderBridge.discoverProviders(grid, host)) {
            map.put(tp.key(), tp);
        }
        return map;
    }

    // The terminal asks about each channel separately. Only the presentation snapshot is shared
    // for this owner and tick. Binding changes and actual dispatch always re-read the grid.
    private long terminalTick = Long.MIN_VALUE;
    private IGrid terminalGrid;
    private Map<EndpointKey, DiscoveredProvider> terminalProviders = Map.of();

    private Map<EndpointKey, DiscoveredProvider> displayProviders() {
        var level = host.getLevel();
        var grid = host.getMainNode().getGrid();
        if (level == null || grid == null) return Map.of();
        if (terminalTick != level.getGameTime() || terminalGrid != grid) {
            terminalTick = level.getGameTime();
            terminalGrid = grid;
            terminalProviders = liveProviderMap();
        }
        return terminalProviders;
    }

    PatternContainerGroup uniformMachine(ChannelEntry channel) {
        var level = host.getLevel();
        var grid = host.getMainNode().getGrid();
        if (grid == null || level == null || channel.members.isEmpty() || !channel.allows(channel.family)) return null;
        var providers = displayProviders();
        var targets = new ArrayList<PatternContainerGroup>();
        for (var key : channel.members) {
            var tp = providers.get(key);
            if (tp == null || !tp.online() || !channel.acceptsMember(tp)) return null;
            targets.add(tp.targets().single());
        }
        return PatternBroadcastChannels.unanimousTarget(targets);
    }

    private int computeOnlineFingerprint() {
        Map<EndpointKey, DiscoveredProvider> live = allBoundProviderMap();
        int hash = host.getMainNode().isActive() ? 1 : 0;
        for (var c : channels) {
            int online = 0;
            for (var key : c.members) {
                var tp = live.get(key);
                if (tp != null && tp.online()) online++;
            }
            for (var key : c.members) {
                var target = live.get(key);
                hash = 31 * hash + (target == null ? 0 : 31 * target.family().ordinal() + target.machineKey().hashCode());
            }
            hash = 31 * hash + c.id;
            hash = 31 * hash + online;
        }
        return hash;
    }

    private List<DiscoveredProvider> matchedOnlineMembers(ChannelEntry channel, Map<EndpointKey, DiscoveredProvider> live) {
        if (channel == null || channel.members.isEmpty() || !channel.allows(channel.family)) return List.of();
        List<DiscoveredProvider> out = new ArrayList<>();
        for (var key : channel.members) {
            var tp = live.get(key);
            if (tp == null) continue;
            // A replacement at the same address must not inherit an incompatible binding.
            if (!channel.acceptsMember(tp)) return List.of();
            if (tp.online()) out.add(tp);
        }
        return out;
    }

    @Override public InternalInventory getPatternInv() { return aggregateInv; }

    @Override public void updatePatterns() {
        if (host == null || host.getLevel() == null || isClientSide()) return;
        Map<EndpointKey, DiscoveredProvider> live = host.getMainNode().isActive() ? allBoundProviderMap() : Map.of();
        Set<IPatternDetails> unique = new LinkedHashSet<>();
        Map<IPatternDetails, List<ChannelEntry>> map = new HashMap<>();
        for (var channel : channels) {
            // Legacy bindings have no persisted family. Require all addresses to resolve consistently.
            if (channel.family == BroadcastFamily.UNKNOWN && !channel.members.isEmpty()) {
                BroadcastFamily inferred = null;
                String machine = "";
                for (var key : channel.members) {
                    var target = live.get(key);
                    if (target == null || (inferred != null && inferred != target.family())) {
                        inferred = null;
                        break;
                    }
                    if (inferred != null && inferred.needsMachineId() && !machine.equals(target.machineKey())) {
                        inferred = null;
                        break;
                    }
                    inferred = target.family();
                    machine = target.machineKey();
                }
                if (inferred != null && inferred != BroadcastFamily.UNKNOWN) {
                    channel.family = inferred;
                    channel.machineId = inferred.needsMachineId() ? machine : "";
                    saveChanges();
                }
            }
            channel.recipeMask = -1;
            var decoded = new LinkedHashSet<IPatternDetails>();
            for (var stack : channel.inventory.nonEmptyStacks()) {
                var pattern = decode(stack);
                channel.recipeMask &= candidates(pattern);
                if (pattern != null) decoded.add(pattern);
            }
            var members = matchedOnlineMembers(channel, live);
            if (members.isEmpty()) continue;
            for (var pattern : decoded) {
                unique.add(pattern);
                map.computeIfAbsent(pattern, k -> new ArrayList<>()).add(channel);
            }
        }
        available = List.copyOf(unique);
        patternChannels = map;
        ICraftingProvider.requestUpdate(host.getMainNode());
    }

    @Override public List<IPatternDetails> getAvailablePatterns() {
        return host != null && host.getMainNode().isActive() ? available : List.of();
    }

    @Override public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) {
        if (!host.getMainNode().isActive() || getCraftingLockedReason() != LockCraftingMode.NONE) {
            return false;
        }
        var owning = patternChannels.get(pattern);
        if (owning == null || owning.isEmpty()) return false;
        Map<EndpointKey, DiscoveredProvider> live;
        if (owning.size() == 1) {
            live = boundProviderMap(owning.getFirst().members);
        } else {
            Set<EndpointKey> keys = new LinkedHashSet<>();
            for (var c : owning) keys.addAll(c.members);
            live = boundProviderMap(keys);
        }
        for (var channel : owning) {
            var members = matchedOnlineMembers(channel, live);
            if (members.isEmpty()) continue;
            if (!channel.family.accepts(BroadcastFamily.recipe(pattern.getClass().getName()))) continue;
            var res = PatternBroadcastChannels.dispatchRoundRobin(members, channel.dispatchCursor,
                    tp -> ExternalProviderBridge.dispatch(tp, pattern, inputs));
            channel.dispatchCursor = res.nextCursor();
            if (res.pushed()) {
                host.markBroadcasting();
                ((PatternProviderLogicInvoker) (Object) this).ae2lightoptimizer$onPushPatternSuccess(pattern);
                cursorDirty = true;
                return true;
            }
        }
        return false;
    }

    @Override public LockCraftingMode getCraftingLockedReason() {
        // A broadcaster never owns physical result returns: every member/machine settles its own
        // RESULT lock through its own return path. If the proxy waited for its own unlock stack,
        // one successful dispatch would leave it busy forever and stop all later samples.
        var reason = super.getCraftingLockedReason();
        return reason == LockCraftingMode.LOCK_UNTIL_RESULT ? LockCraftingMode.NONE : reason;
    }

    @Override public boolean isBusy() {
        if (!host.getMainNode().isActive() || getCraftingLockedReason() != LockCraftingMode.NONE) return true;
        if (patternChannels.isEmpty()) return true;
        Map<EndpointKey, DiscoveredProvider> live = allBoundProviderMap();
        for (var channel : channels) {
            if (channel.inventory.patternCount() == 0) continue;
            for (var tp : matchedOnlineMembers(channel, live)) {
                try {
                    if (!tp.provider().isBusy()) return false;
                } catch (RuntimeException | LinkageError ignored) {
                    // Treat a provider with a broken busy probe as unavailable; try its siblings.
                }
            }
        }
        return true;
    }

    @Override public void addDrops(List<ItemStack> drops) {
        super.addDrops(drops);
        for (var c : channels) {
            for (var stack : c.inventory.nonEmptyStacks()) drops.add(stack.copy());
        }
    }

    @Override public void clearContent() {
        super.clearContent();
        channels.clear();
        nextChannelId = 1;
        channels.add(newChannel(nextChannelId++, ""));
    }

    @Override public void writeToNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeToNBT(tag, registries);
        tag.putBoolean("hideMembers", hideMembers);
        tag.putInt(NBT_NEXT_ID, nextChannelId);
        var list = new ListTag();
        for (var c : channels) {
            var entry = new CompoundTag();
            entry.putInt(NBT_ID, c.id);
            entry.putString(NBT_NAME, c.name);
            entry.putInt(NBT_CURSOR, c.dispatchCursor);
            entry.putString("providerFamily", c.family.name());
            entry.putString("memberMachine", c.machineId);
            var memList = new ListTag();
            for (var key : c.members) memList.add(StringTag.valueOf(key.encode()));
            entry.put(NBT_MEMBERS, memList);
            c.inventory.write(entry, registries);
            list.add(entry);
        }
        tag.put(NBT_CHANNELS, list);
    }

    @Override public void readFromNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.readFromNBT(tag, registries);
        channels.clear();
        int maxId = 0;
        if (tag.contains(NBT_CHANNELS, Tag.TAG_LIST)) {
            for (var raw : tag.getList(NBT_CHANNELS, Tag.TAG_COMPOUND)) {
                var entry = (CompoundTag) raw;
                int id = Math.max(1, entry.getInt(NBT_ID));
                if (id > maxId) maxId = id;
                var channel = newChannel(id, entry.getString(NBT_NAME));
                channel.machineId = entry.getString("memberMachine");
                channel.family = BroadcastFamily.saved(entry.getString("providerFamily"));
                channel.dispatchCursor = Math.max(0, entry.getInt(NBT_CURSOR));
                for (var m : entry.getList(NBT_MEMBERS, Tag.TAG_STRING)) {
                    var decoded = EndpointKey.decode(m.getAsString());
                    if (decoded != null) channel.members.add(decoded);
                }
                channel.inventory.read(entry, registries);
                channels.add(channel);
            }
        }
        if (channels.isEmpty()) {
            channels.add(newChannel(1, ""));
            maxId = 1;
        }
        hideMembers = tag.getBoolean("hideMembers");
        nextChannelId = Math.max(maxId + 1, tag.getInt(NBT_NEXT_ID));
        lastOnlineFingerprint = -1;
    }

    @Override public void exportSettings(DataComponentMap.Builder settings) {
        // Leave memory cards free of unbounded multi-channel pattern libraries.
    }

    @Override public void importSettings(DataComponentMap settings, Player player) {
        // Channel bindings are configured explicitly through the member picker screen.
    }
}
