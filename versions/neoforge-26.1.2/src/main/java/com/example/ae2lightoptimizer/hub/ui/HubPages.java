package com.example.ae2lightoptimizer.hub.ui;

/** Fixed-width tickets bound to the server's last published page. */
final class HubPages {
    static final int SIZE = 10;
    private static final int ROW_BITS = 4;
    private static final int ROW_MASK = (1 << ROW_BITS) - 1;
    static final int MAX_REVISION = (Integer.MAX_VALUE >>> ROW_BITS) - 1;
    static int count(int members) { return count(members,SIZE); }
    static int count(int members,int visibleRows) { return members <= 0 ? 1 : 1 + (members - 1) / visibleRows; }
    static int clamp(int page,int pages) { return Math.max(0,Math.min(page,pages-1)); }
    static int advance(int revision) { return revision >= MAX_REVISION ? 1 : revision + 1; }
    static int ticket(int revision,int row) { return (revision << ROW_BITS) | row; }
    static int row(int ticket,int revision) {
        return (ticket >>> ROW_BITS) == revision && (ticket & ROW_MASK) < SIZE ? ticket & ROW_MASK : -1;
    }
    private HubPages() {}
}
