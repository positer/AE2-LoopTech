package com.example.ae2lightoptimizer.hub.ui;

import appeng.menu.AEBaseMenu;
import appeng.menu.guisync.GuiSync;
import appeng.menu.implementations.MenuTypeBuilder;
import com.example.ae2lightoptimizer.hub.*;
import com.example.ae2lightoptimizer.hub.crafting.HubCrafting;
import com.google.gson.Gson;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.registries.*;

public final class HubMenu extends AEBaseMenu {
    public static final int PAGE_SIZE = HubPages.SIZE;
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "ae2lpt");
    public static final DeferredHolder<MenuType<?>, MenuType<HubMenu>> TYPE = MENUS.register("integrated_hub_members",
            () -> MenuTypeBuilder.create(HubMenu::new, HubBlockEntity.class)
                    .withInitialData((be,buf) -> buf.writeByte(initialRows(be)), (be,menu,buf) -> menu.windowRows=Math.clamp(buf.readUnsignedByte(),1,PAGE_SIZE))
                    .buildUnregistered(Identifier.fromNamespaceAndPath("ae2lpt", "integrated_hub_members")));
    private static final Gson JSON = new Gson();
    private static final appeng.menu.guisync.ClientActionKey<Integer> PAGE = new appeng.menu.guisync.ClientActionKey<>("hubPage"), OPEN = new appeng.menu.guisync.ClientActionKey<>("hubOpen");
    public int windowRows = PAGE_SIZE;
    private static int initialRows(HubBlockEntity shell) {
        if (shell.getLevel() instanceof ServerLevel level) {
            var hub=HubStructures.find(level,shell.getBlockPos());
            if (hub!=null) return Math.clamp(hub.members().size(),1,PAGE_SIZE);
        }
        return PAGE_SIZE;
    }
    public record Entry(String blockId, int x, int y, int z, int slots, boolean available, int ticket) {}
    @GuiSync(0) public String rows = "[]";
    @GuiSync(1) public int page;
    @GuiSync(2) public int pages = 1;
    @GuiSync(3) public int memberCount;
    @GuiSync(4) public long patternSlots;
    @GuiSync(5) public int usedChannels;
    @GuiSync(6) public int totalChannels;
    @GuiSync(7) public int channelState;
    private final HubBlockEntity shell;
    private final BlockEntity[] visible = new BlockEntity[PAGE_SIZE];
    private HubStructure snapshot;
    private List<BlockPos> orderedMembers = List.of();
    private int generation = 1;
    private String parsed = "";
    private List<Entry> entries = List.of();
    private long nextSummary, nextRows;
    private boolean dirty = true;
    public HubMenu(MenuType<?> type, int id, Inventory inventory, HubBlockEntity shell) {
        super(type, id, inventory, shell); this.shell = shell; windowRows=initialRows(shell);
        registerClientAction(PAGE, net.minecraft.network.codec.ByteBufCodecs.VAR_INT, this::pageTo);
        registerClientAction(OPEN, net.minecraft.network.codec.ByteBufCodecs.VAR_INT, this::select);
    }
    public List<Entry> entries() {
        if (!rows.equals(parsed)) { entries = List.of(JSON.fromJson(rows, Entry[].class)); parsed = rows; }
        return entries;
    }
    private HubStructure live() {
        return getPlayer() instanceof ServerPlayer actor ? HubUi.accessible(actor, shell) : null;
    }
    @Override public boolean stillValid(Player player) {
        return super.stillValid(player) && (!(player instanceof ServerPlayer actor) || HubUi.accessible(actor, shell) != null);
    }
    public void pageTo(int requested) {
        if (isClientSide()) { sendClientAction(PAGE, requested); return; }
        if (getPlayer().containerMenu != this || live() == null) return;
        int next = HubPages.clamp(requested, pages);
        if (next != page) { page = next; dirty = true; Arrays.fill(visible, null); }
    }
    /** Clients only echo one opaque server-issued row ticket, never BE positions. */
    public void select(int ticket) {
        if (isClientSide()) { sendClientAction(OPEN, ticket); return; }
        if (!(getPlayer() instanceof ServerPlayer actor) || actor.containerMenu != this || dirty) return;
        int row = HubPages.row(ticket, generation);
        if (row < 0 || row >= windowRows || visible[row] == null) return;
        var form = HubUi.validated(actor, shell);
        if (form == null || form != snapshot) return;
        var member = visible[row];
        if (member.isRemoved()) return;
        var pos = member.getBlockPos();
        var level = (ServerLevel)shell.getLevel();
        if (!form.members().contains(pos) || !HubUi.permitted(actor, level, pos)
                || level.getBlockEntity(pos) != member || !HubMemberMenus.hasMenu(member)) return;
        if (HubMemberMenus.open(actor, shell, member)) HubMemberLease.begin(actor, shell, member);
    }
    @Override public void broadcastChanges() {
        if (getPlayer() instanceof ServerPlayer actor) {
            var form = live();
            if (form == null) { setValidMenu(false); return; }
            var level = (ServerLevel)shell.getLevel();
            long now = level.getGameTime();
            if (form != snapshot || now >= nextSummary) {
                boolean changed = snapshot != form;
                snapshot = form;
                memberCount = form.members().size();
                pages = HubPages.count(memberCount,windowRows);
                page = Math.min(page, pages - 1);
                long sum = 0;
                var withMenus = new ArrayList<BlockPos>();
                var withoutMenus = new ArrayList<BlockPos>();
                for (var pos : form.members()) {
                    var be = HubUi.permitted(actor, level, pos) ? level.getBlockEntity(pos) : null;
                    (HubMemberMenus.hasMenu(be) ? withMenus : withoutMenus).add(pos);
                    var patterns = be == null ? null : HubCrafting.patternInventory(be);
                    if (patterns != null) sum += patterns.size();
                }
                withMenus.addAll(withoutMenus);
                dirty |= changed || !orderedMembers.equals(withMenus);
                orderedMembers = withMenus;
                patternSlots = sum;
                nextSummary = now + 100;
            }
            if (dirty || now >= nextRows) {
                var list = new ArrayList<Entry>();
                var active = new BlockEntity[PAGE_SIZE];
                for (int row = 0; row < windowRows && page * windowRows + row < memberCount; row++) {
                    var pos = orderedMembers.get(page * windowRows + row);
                    if(!level.hasChunkAt(pos)) break;
                    var be = level.getBlockEntity(pos);
                    boolean allowed = HubUi.permitted(actor, level, pos);
                    boolean available = allowed && HubMemberMenus.hasMenu(be);
                    if (available) active[row] = be;
                    var inv = allowed && be != null ? HubCrafting.patternInventory(be) : null;
                    var key = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
                    list.add(new Entry(key.toString(),pos.getX(),pos.getY(),pos.getZ(),inv == null ? 0 : inv.size(),available, row));
                }
                if (dirty || !Arrays.equals(visible, active)) generation = HubPages.advance(generation);
                System.arraycopy(active, 0, visible, 0, PAGE_SIZE);
                int g = generation;
                rows = JSON.toJson(list.stream().map(e -> new Entry(e.blockId,e.x,e.y,e.z,e.slots,e.available,HubPages.ticket(g,e.ticket))).toList());
                var ch = com.example.ae2lightoptimizer.hub.network.HubNetwork.channelStatus(level, form);
                usedChannels = ch.controller() ? ch.used() : 0;
                totalChannels = ch.controller() ? ch.total() : 0;
                channelState = ch.controller() ? ch.health().ordinal() : 0;
                nextRows = now + 10; dirty = false;
            }
        }
        super.broadcastChanges();
    }
}