package com.example.ae2lightoptimizer.hub.ui;

import java.util.Map;
import java.util.WeakHashMap;
import appeng.menu.AEBaseMenu;
import com.example.ae2lightoptimizer.hub.HubBlockEntity;
import com.example.ae2lightoptimizer.hub.HubStructure;
import com.example.ae2lightoptimizer.hub.HubStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Native menus keep their own host and inventory; the shell additionally limits their lifetime
 * and allows remote member access while the player remains within reach of the integrated hub shell. */
public final class HubMemberLease {
    private record Access(HubBlockEntity shell, BlockEntity member, int menuId) {}
    private record Opening(HubBlockEntity shell, BlockEntity member) {}

    private static final Map<ServerPlayer, Access> ACTIVE = new WeakHashMap<>();
    private static final Map<ServerPlayer, Opening> OPENING = new WeakHashMap<>();
    private static final ThreadLocal<Integer> STILL_VALID_DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final ThreadLocal<Boolean> RESOLVING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private HubMemberLease() {}

    static void begin(ServerPlayer actor, HubBlockEntity shell, BlockEntity member) {
        ACTIVE.put(actor, new Access(shell, member, actor.containerMenu.containerId));
    }

    static void beginOpening(ServerPlayer actor, HubBlockEntity shell, BlockEntity member) {
        if (actor != null && member != null) {
            OPENING.put(actor, new Opening(shell, member));
        }
    }

    static void endOpening(ServerPlayer actor) {
        if (actor != null) {
            OPENING.remove(actor);
        }
    }

    public static void beginStillValid() {
        STILL_VALID_DEPTH.set(STILL_VALID_DEPTH.get() + 1);
    }

    public static void endStillValid() {
        int next = STILL_VALID_DEPTH.get() - 1;
        if (next <= 0) {
            STILL_VALID_DEPTH.remove();
        } else {
            STILL_VALID_DEPTH.set(next);
        }
    }

    public static boolean isWithinStillValid() {
        return STILL_VALID_DEPTH.get() > 0;
    }

    public static boolean shouldBypassDistance(ServerPlayer player, BlockPos pos) {
        if (player == null || pos == null || player.isRemoved() || Boolean.TRUE.equals(RESOLVING.get())) return false;
        if (!OPENING.containsKey(player) && !ACTIVE.containsKey(player)) return false;
        RESOLVING.set(Boolean.TRUE);
        try {
            var lease = resolveTarget(player);
            return lease != null && matchesLeasedPos(lease.shell, lease.member, pos);
        } finally {
            RESOLVING.remove();
        }
    }

    public static boolean shouldBypassDistance(ServerPlayer player, double x, double y, double z) {
        if (player == null || player.isRemoved() || Boolean.TRUE.equals(RESOLVING.get())) return false;
        if (!OPENING.containsKey(player) && !ACTIVE.containsKey(player)) return false;
        RESOLVING.set(Boolean.TRUE);
        try {
            var lease = resolveTarget(player);
            return lease != null && matchesLeasedCoords(lease.shell, lease.member, x, y, z);
        } finally {
            RESOLVING.remove();
        }
    }

    private static Opening resolveTarget(ServerPlayer player) {
        var opening = OPENING.get(player);
        if (opening != null) {
            return validateShellAndMember(player, opening.shell, opening.member) ? opening : null;
        }
        var active = ACTIVE.get(player);
        if (active == null) return null;
        if (player.containerMenu == player.inventoryMenu
                || (player.containerMenu.containerId != active.menuId
                && !(player.containerMenu instanceof AEBaseMenu ae && ae.getBlockEntity() == active.member))) {
            return null;
        }
        return validateShellAndMember(player, active.shell, active.member)
                ? new Opening(active.shell, active.member)
                : null;
    }

    /** Must NOT call player.distanceToSqr or HubUi.accessible here to prevent infinite recursion via DistanceMixin. */
    private static boolean validateShellAndMember(ServerPlayer player, HubBlockEntity shell, BlockEntity member) {
        if (member == null || member.isRemoved() || player.level() != member.getLevel()) return false;
        if (shell == null) return true;
        if (shell.isRemoved() || player.level() != shell.getLevel()) return false;
        if (!isWithinShellReach(player.getX(), player.getY(), player.getZ(), shell.getBlockPos())) return false;
        if (player.level() instanceof ServerLevel sl) {
            if (sl.getBlockEntity(shell.getBlockPos()) != shell || sl.getBlockEntity(member.getBlockPos()) != member) {
                return false;
            }
            HubStructure form = HubStructures.find(sl, shell.getBlockPos());
            return form != null && form.contains(member.getBlockPos());
        }
        return true;
    }

    private static boolean matchesLeasedPos(HubBlockEntity shell, BlockEntity member, BlockPos pos) {
        BlockPos memberPos = member.getBlockPos();
        if (pos.equals(memberPos)) return true;
        if (shell != null && shell.getLevel() instanceof ServerLevel sl) {
            HubStructure form = HubStructures.find(sl, shell.getBlockPos());
            return form != null && form.contains(pos);
        }
        return false;
    }

    private static boolean matchesLeasedCoords(HubBlockEntity shell, BlockEntity member, double x, double y, double z) {
        BlockPos memberPos = member.getBlockPos();
        if (matchesBlockCoords(memberPos, x, y, z)) return true;
        if (shell != null && shell.getLevel() instanceof ServerLevel sl) {
            HubStructure form = HubStructures.find(sl, shell.getBlockPos());
            if (form != null) {
                return form.contains(BlockPos.containing(x, y, z));
            }
        }
        return false;
    }

    static boolean isWithinShellReach(double px, double py, double pz, BlockPos shellPos) {
        double dx = px - (shellPos.getX() + 0.5D);
        double dy = py - (shellPos.getY() + 0.5D);
        double dz = pz - (shellPos.getZ() + 0.5D);
        return dx * dx + dy * dy + dz * dz <= 64.0D;
    }

    static boolean matchesBlockCoords(BlockPos target, double x, double y, double z) {
        return Math.abs(x - (target.getX() + 0.5D)) <= 1.0D
                && Math.abs(y - (target.getY() + 0.5D)) <= 1.0D
                && Math.abs(z - (target.getZ() + 0.5D)) <= 1.0D;
    }

    static void tick(ServerTickEvent.Post event) {
        var it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next(); var actor = e.getKey(); var a = e.getValue();
            if (actor == null || actor.isRemoved() || actor.containerMenu == actor.inventoryMenu
                    || (actor.containerMenu.containerId != a.menuId && !(actor.containerMenu instanceof AEBaseMenu ae && ae.getBlockEntity() == a.member))) {
                it.remove(); continue;
            }
            var form = HubUi.accessible(actor, a.shell); var pos = a.member.getBlockPos();
            if (form == null || a.member.isRemoved() || !form.contains(pos)
                    || !(a.shell.getLevel() instanceof ServerLevel level)
                    || !HubUi.permitted(actor, level, pos) || level.getBlockEntity(pos) != a.member) {
                it.remove(); actor.closeContainer();
            }
        }
    }
}
