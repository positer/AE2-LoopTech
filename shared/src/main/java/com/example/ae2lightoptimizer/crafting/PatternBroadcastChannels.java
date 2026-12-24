package com.example.ae2lightoptimizer.crafting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Pure domain model for multi-channel pattern broadcasting, virtual viewport flattening,
 * member candidate ranking (unbound providers first), and round-robin dispatch.
 */
public final class PatternBroadcastChannels {
    public static final int UNBOUND = 0;
    public static final int CURRENT_CHANNEL = 1;
    public static final int SELF_OTHER_CHANNEL = 2;
    public static final int OTHER_BROADCASTER = 3;

    public static final int VISIBLE_ROWS = 5;
    public static final int SLOTS_PER_ROW = 9;
    public static final int VISIBLE_SLOTS = VISIBLE_ROWS * SLOTS_PER_ROW;
    public static final int MAX_CHANNEL_NAME_LENGTH = 48;

    private PatternBroadcastChannels() {}

    public static String normalizeChannelName(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        StringBuilder clean = new StringBuilder(Math.min(raw.length(), MAX_CHANNEL_NAME_LENGTH));
        int count = 0;
        boolean pendingSpace = false;
        for (int i = 0; i < raw.length(); ) {
            int cp = raw.codePointAt(i);
            i += Character.charCount(cp);
            // Tabs/newlines are ISO controls and are dropped (existing documented behavior).
            if (Character.isISOControl(cp)) continue;
            if (Character.isWhitespace(cp)) {
                if (clean.length() > 0) pendingSpace = true;
                continue;
            }
            if (pendingSpace && count < MAX_CHANNEL_NAME_LENGTH) {
                clean.append(' ');
                count++;
            }
            pendingSpace = false;
            if (count >= MAX_CHANNEL_NAME_LENGTH) break;
            clean.appendCodePoint(cp);
            count++;
        }
        return clean.toString();
    }

    public record EndpointKey(String dimension, int x, int y, int z, String side) {
        public static final Comparator<EndpointKey> ORDER = Comparator
                .comparing(EndpointKey::dimension)
                .thenComparingInt(EndpointKey::x)
                .thenComparingInt(EndpointKey::y)
                .thenComparingInt(EndpointKey::z)
                .thenComparing(EndpointKey::side);

        public EndpointKey {
            dimension = dimension == null ? "" : dimension;
            side = side == null ? "" : side;
        }

        public String coords() {
            return side.isEmpty() ? x + "," + y + "," + z : x + "," + y + "," + z + " (" + side + ")";
        }

        public String encode() {
            return dimension + "|" + x + "|" + y + "|" + z + "|" + side;
        }

        public static EndpointKey decode(String encoded) {
            if (encoded == null || encoded.isEmpty()) return null;
            String[] parts = encoded.split("\\|", 5);
            if (parts.length < 4) return null;
            try {
                int x = Integer.parseInt(parts[1]);
                int y = Integer.parseInt(parts[2]);
                int z = Integer.parseInt(parts[3]);
                String side = parts.length == 5 ? parts[4] : "";
                return new EndpointKey(parts[0], x, y, z, side);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
    }

    public record ChannelMeta(int id, String name, Set<EndpointKey> members, int cursor) {
        public ChannelMeta {
            name = name == null ? "" : name;
            members = Collections.unmodifiableSet(new LinkedHashSet<>(members == null ? Set.of() : members));
            cursor = Math.max(0, cursor);
        }
    }

    public record ChannelSummary(
            int id,
            String name,
            int patternRows,
            int memberCount,
            int onlineMemberCount,
            int patternCount,
            boolean removable) {}

    public record ViewportRow(
            boolean header,
            int channelId,
            String channelName,
            int rowInChannel,
            int memberCount,
            int onlineMemberCount,
            int patternCount,
            boolean removable) {}

    public record MemberCandidate(
            String encodedKey,
            String displayName,
            String coords,
            String dimension,
            String side,
            String iconItemId,
            boolean online,
            int bindingScope,
            int boundChannelId,
            String family,
            boolean compatible,
            String machineName,
            String machineIds) {
        public MemberCandidate(String key, String name, String coords, String dimension, String side,
                String icon, boolean online, int scope, int bound) {
            this(key, name, coords, dimension, side, icon, online, scope, bound, "standard", true, "", "");
        }
        public MemberCandidate {
            encodedKey = encodedKey == null ? "" : encodedKey;
            displayName = displayName == null ? "" : displayName;
            coords = coords == null ? "" : coords;
            dimension = dimension == null ? "" : dimension;
            side = side == null ? "" : side;
            iconItemId = iconItemId == null ? "" : iconItemId;
        }
    }

    public record DispatchResult(boolean pushed, int nextCursor) {}

    public static List<ViewportRow> buildViewportRows(List<ChannelSummary> channels) {
        if (channels == null || channels.isEmpty()) return List.of();
        List<ViewportRow> rows = new ArrayList<>();
        for (ChannelSummary c : channels) {
            rows.add(new ViewportRow(true, c.id(), c.name(), -1,
                    c.memberCount(), c.onlineMemberCount(), c.patternCount(), c.removable()));
            int slotRows = Math.max(1, c.patternRows());
            for (int r = 0; r < slotRows; r++) {
                rows.add(new ViewportRow(false, c.id(), c.name(), r,
                        c.memberCount(), c.onlineMemberCount(), c.patternCount(), c.removable()));
            }
        }
        return rows;
    }

    public static int clampScroll(int firstRow, int totalRows, int visibleRows) {
        int maxFirst = Math.max(0, totalRows - Math.max(1, visibleRows));
        return Math.max(0, Math.min(firstRow, maxFirst));
    }

    public static int firstViewportRowOfChannel(List<ViewportRow> rows, int channelId) {
        for (int i = 0; i < rows.size(); i++) {
            ViewportRow row = rows.get(i);
            if (row.header() && row.channelId() == channelId) return i;
        }
        return 0;
    }

    /** Missing, offline and ambiguous targets are deliberately represented by null. */
    public static <T> T unanimousTarget(Iterable<T> targets) {
        T result = null;
        for (T target : targets) {
            if (target == null || (result != null && !result.equals(target))) return null;
            result = target;
        }
        return result;
    }

    public static List<MemberCandidate> filterAndSort(List<MemberCandidate> raw, String query, boolean unboundOnly) {
        if (raw == null || raw.isEmpty()) return List.of();
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        // A client can append exact registry IDs matching its localized names on a dedicated server.
        String[] terms = needle.split("\\n", 65);
        needle = terms[0];
        Set<String> aliases = new java.util.HashSet<>();
        for (int i = 1; i < terms.length; i++) aliases.add(terms[i]);
        List<MemberCandidate> filtered = new ArrayList<>();
        for (MemberCandidate c : raw) {
            if (unboundOnly && c.bindingScope() != UNBOUND) continue;
            if (!needle.isEmpty()) {
                boolean matched = c.displayName().toLowerCase(Locale.ROOT).contains(needle)
                        || c.machineName().toLowerCase(Locale.ROOT).contains(needle)
                        || c.machineIds().toLowerCase(Locale.ROOT).contains(needle)
                        || c.coords().toLowerCase(Locale.ROOT).contains(needle)
                        || c.dimension().toLowerCase(Locale.ROOT).contains(needle)
                        || c.iconItemId().toLowerCase(Locale.ROOT).contains(needle);
                if (!matched && !aliases.isEmpty()) {
                    matched = aliases.contains(c.iconItemId());
                    for (var id : c.machineIds().split(" ")) if (aliases.contains(id)) matched = true;
                }
                if (!matched) continue;
            }
            filtered.add(c);
        }
        filtered.sort(Comparator
                .comparingInt(MemberCandidate::bindingScope)
                .thenComparing(c -> !c.online())
                .thenComparing(c -> c.displayName().toLowerCase(Locale.ROOT))
                .thenComparing(MemberCandidate::encodedKey));
        return filtered;
    }

    public static <T> List<T> page(List<T> all, int pageIndex, int pageSize) {
        if (all == null || all.isEmpty() || pageSize <= 0) return List.of();
        int from = Math.max(0, pageIndex) * pageSize;
        if (from >= all.size()) return List.of();
        return all.subList(from, Math.min(all.size(), from + pageSize));
    }

    public static <T> DispatchResult dispatchRoundRobin(List<T> members, int cursor, Predicate<T> push) {
        Objects.requireNonNull(push, "push");
        if (members == null || members.isEmpty()) return new DispatchResult(false, 0);
        int size = members.size();
        int start = Math.floorMod(cursor, size);
        for (int offset = 0; offset < size; offset++) {
            int idx = (start + offset) % size;
            if (push.test(members.get(idx))) {
                return new DispatchResult(true, (idx + 1) % size);
            }
        }
        return new DispatchResult(false, start);
    }
}
