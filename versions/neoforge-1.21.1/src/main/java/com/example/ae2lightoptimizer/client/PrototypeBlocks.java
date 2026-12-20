package com.example.ae2lightoptimizer.client;

import com.example.ae2lightoptimizer.client.visual.VisualAst;
import com.example.ae2lightoptimizer.client.visual.VisualAst.*;
import com.example.ae2lightoptimizer.client.visual.VisualDocument;
import com.example.ae2lightoptimizer.client.visual.VisualFamilies;
import com.example.ae2lightoptimizer.client.visual.VisualUiTheme;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.components.MultiLineEditBox;

/** Lightweight, pixel-matched in-panel prototype blocks page restored from the user's preferred light HTML review. */
public final class PrototypeBlocks {
    enum K { IMP, LOOP, GET, PUT, WAIT }
    static final class Row {
        K k; int n; String tag; String res; String tags = "Input,Output";
        Row(K k) { this.k = k; this.n = k == K.WAIT ? 20 : 64; this.tag = k == K.PUT ? "Output" : "Input"; this.res = "#c:ingots"; }
    }

    static final String[] RES_KEYS = {"#c:ingots", "minecraft::item", "minecraft:iron_*", "minecraft:iron_ingot", "minecraft::item/minecraft:iron_ingot"};
    static final String[] RES_LABELS = {"#c:ingots", "全部物品", "minecraft:iron_*", "铁锭", "铁锭（指定类型）"};

    static final String[][] ICON = {
        {"blocks", "..........", ".####..##.", ".########.", ".########.", ".....##...", ".###....#.", ".########.", ".########.", ".....##...", ".........."},
        {"code", "..........", "..........", "...#..#...", "..##..##..", ".##....##.", "##......##", ".##....##.", "..##..##..", "...#..#...", ".........."},
        {"imp", "..........", "######....", "#######...", "########..", "##..#####.", "##..#####.", "########..", "#######...", "######....", ".........."},
        {"loop", "......#...", "......##..", ".########.", "#########.", "##.#..####", "####..#.##", ".#########", ".########.", "..##......", "...#......"},
        {"get", "....##....", "....##....", "....##....", "....##....", ".#######..", "..#####...", "...###....", "##..#...##", "##########", "##########"},
        {"put", "....#.....", "...###....", "..#####...", ".#######..", "....##....", "....##....", "....##....", "##..##..##", "##########", "##########"},
        {"wait", ".########.", ".########.", "..##..##..", "..##..##..", "...####...", "...####...", "..##..##..", "..##..##..", ".########.", ".########."},
        {"undo", "...#......", "..##......", ".###......", "########..", "#########.", ".###....##", "..##....##", "...#.#####", ".....####.", ".........."},
        {"del", "..........", "....##....", ".########.", "..........", "..######..", "..#.##.#..", "..#.##.#..", "..#.##.#..", "..#.##.#..", "..######.."}
    };

    final List<Row> rows = new ArrayList<>();
    final Deque<String> undo = new ArrayDeque<>();
    static final class Flat {
        int depth, spanEnd = -1, h = 16; boolean foot;
        String label = "", summary = "", nodeId = "", icon = "blocks";
        String badge1 = "", chipA = "", arrowSym = "", chipB = "", resIconKey = "";
        int fill, ink;
    }
    boolean generic;
    VisualDocument complexDoc;
    final List<Flat> flat = new ArrayList<>();
    int gscroll, selectedFlat = -1; int[] rowTops = {0}; int totalH; int tscroll;
    String preservedSource = "";
    private VisualItemIndex itemIndex;
    private VisualItemIndex ensureItemIndex() { if (itemIndex == null) itemIndex = new VisualItemIndex(); return itemIndex; }
    private void refreshItemIndex() { if (itemIndex != null) itemIndex.refresh(); }
    long rotationClock, lastRotationNanos;

    int selected = -1, editRow = -1;
    String numBuf = "", message = "拖入积木或点击添加 · 选中后按 Delete 删除";
    String undoSnapshotAtEdit = "";
    boolean textEdit, textAll = true; String textBuf = "", textKey = "", textNodeId = "", textTitle = ""; int textRow = -1, textIndex = 0, textFlatIndex = -1; java.util.List<String> textFields = new ArrayList<>(); java.util.Deque<String> complexUndo = new ArrayDeque<>();
    boolean dirty;

    public PrototypeBlocks() { seed(); }

    void seed() {
        rows.clear();
        rows.add(new Row(K.IMP)); rows.add(new Row(K.LOOP)); rows.add(new Row(K.GET)); rows.add(new Row(K.PUT)); rows.add(new Row(K.WAIT));
    }

    void addFlat(int depth, String label, String summary, int kind, String id) {
        Flat f = new Flat(); f.depth = Math.min(6, depth); f.label = label == null ? "" : label; f.summary = summary == null ? "" : summary;
        f.fill = KIND_FILL[kind % KIND_FILL.length]; f.ink = KIND_INK[kind % KIND_INK.length]; f.nodeId = id == null ? "" : id; flat.add(f);
        String l = f.label;
        if (l.startsWith("导入")) f.icon = "imp";
        else if (l.startsWith("声明来源") || l.startsWith("INPUT")) f.icon = "get";
        else if (l.startsWith("送入目标") || l.startsWith("OUTPUT")) f.icon = "put";
        else if (l.startsWith("等待") || l.startsWith("红石")) f.icon = "wait";
        else if (l.startsWith("循环") || l.startsWith("频道") || l.startsWith("EVERY")) f.icon = "loop";
        else if (l.startsWith("函数") || l.startsWith("如果") || l.startsWith("否则") || l.startsWith("IF") || l.startsWith("ELSE") || l.startsWith("调用") || l.startsWith("跳出") || l.startsWith("轻触") || l.startsWith("敲击") || l.startsWith("FORGET")) f.icon = "code";
        else f.icon = "blocks";
    }
    void reindex() { rowTops = new int[flat.size() + 1]; int y = 0; for (int i = 0; i < flat.size(); i++) { rowTops[i] = y; y += flat.get(i).h; } rowTops[flat.size()] = y; totalH = y; }
    int endContainer(int start, int depth, String label, String summary, int kind) { addFlat(depth, label, summary, kind, ""); int end = flat.size() - 1; flat.get(end).h = 5; flat.get(end).foot = true; if (start >= 0 && start < flat.size()) flat.get(start).spanEnd = end; return end; }
    String join(String sep, java.util.Collection<String> xs) { StringBuilder b = new StringBuilder(); for (String x : xs) { if (b.length() > 0) b.append(sep); b.append(x == null ? "" : x); } return b.toString(); }

    /** Full AST-backed visual view for every complex legal native/SFM program; preserves original source verbatim until explicit code edit. */
    void flatten(VisualAst.Node node, int d) {
        if (node == null) return;
        String id = node.id;
        if (node instanceof NativeImport n) {
            addFlat(d, "导入", join(", ", n.tags), 0, id);
            Flat fx = flat.get(flat.size() - 1);
            fx.chipA = join(", ", n.tags);
        } else if (node instanceof NativeName n) {
            addFlat(d, "名称", n.value, 0, id);
            flat.get(flat.size() - 1).chipA = n.value == null ? "" : n.value;
        } else if (node instanceof SfmName n) {
            addFlat(d, "NAME", n.name, 0, id);
            flat.get(flat.size() - 1).chipA = n.name == null ? "" : n.name;
        } else if (node instanceof NativeFunc n) {
            int at = flat.size(); addFlat(d, "函数", n.name == null ? "" : n.name, 1, id);
            flat.get(at).chipA = n.name == null ? "" : n.name;
            for (var c : n.body) flatten(c, d + 1); endContainer(at, d, "结束", "]", 4);
        } else if (node instanceof NativeChannel n) {
            int at = flat.size(); addFlat(d, "频道", "channel", 1, id); for (var c : n.body) flatten(c, d + 1); endContainer(at, d, "结束", "done", 4);
        } else if (node instanceof NativeWhile n) {
            int at = flat.size(); addFlat(d, "循环", n.condition, 1, id);
            flat.get(at).chipA = n.condition == null ? "" : n.condition;
            for (var c : n.body) flatten(c, d + 1); endContainer(at, d, "结束", "循环底脚", 4);
        } else if (node instanceof NativeIf n) {
            int at = flat.size(); addFlat(d, "如果", n.condition, 1, id);
            flat.get(at).chipA = n.condition == null ? "" : n.condition;
            for (var c : n.body) flatten(c, d + 1);
            if (n.elseBody != null) { int el = flat.size(); addFlat(d, "否则", "", 4, ""); for (var c : n.elseBody) flatten(c, d + 1); if (el < flat.size()) flat.get(el).spanEnd = flat.size(); }
            endContainer(at, d, "结束", "if 底脚", 4); if (at < flat.size() && flat.get(at).spanEnd > 0 && n.elseBody == null) flat.get(at).spanEnd = flat.size() - 1;
        } else if (node instanceof NativeTransfer n) {
            String sum = (n.must ? "必须 " : "") + (n.amount == null ? "" : n.amount + " ") + (n.selectorRaw == null ? "" : n.selectorRaw)
                    + (n.get ? " ← " : " → ") + (n.dest == null ? "" : n.dest) + (n.face == null || n.face.isBlank() ? "" : " @ " + n.face);
            addFlat(d, n.get ? "声明来源" : "送入目标", sum, n.get ? 2 : 3, id);
            Flat fx = flat.get(flat.size() - 1);
            fx.badge1 = n.must ? "必须" : (n.amount == null ? "" : n.amount);
            if (n.must && n.amount != null && !n.amount.isBlank()) fx.badge1 = "必须 " + n.amount;
            fx.chipA = n.selectorRaw == null ? "" : n.selectorRaw;
            fx.resIconKey = n.selectorCanonical != null && !n.selectorCanonical.isBlank() ? n.selectorCanonical : fx.chipA;
            fx.arrowSym = n.get ? "←" : "→";
            fx.chipB = (n.dest == null ? "" : n.dest) + (n.face == null || n.face.isBlank() ? "" : " @" + n.face);
        } else if (node instanceof NativeTimed n) {
            addFlat(d, n.redstone ? "红石等待" : "等待", (n.redstone && n.tag != null ? n.tag + " " : "") + n.value + " " + n.unit, 4, id);
            Flat fx = flat.get(flat.size() - 1);
            if (n.redstone && n.tag != null && !n.tag.isBlank()) fx.badge1 = n.tag;
            fx.chipA = n.value + " " + n.unit;
        } else if (node instanceof NativeInteract n) {
            String sum = (n.target == null ? "" : n.target) + (n.face == null || n.face.isBlank() ? "" : " @ " + n.face)
                    + (n.usingItem == null ? "" : " using " + n.usingItem) + (n.usingContainer == null ? "" : " in " + n.usingContainer)
                    + (n.holdingRaw == null ? "" : " holding " + n.holdingRaw);
            addFlat(d, n.hit ? "敲击" : "轻触", sum, 0, id);
            Flat fx = flat.get(flat.size() - 1);
            fx.chipA = (n.target == null ? "" : n.target) + (n.face == null || n.face.isBlank() ? "" : " @" + n.face);
            if (n.usingItem != null) { fx.chipB = n.usingItem; fx.resIconKey = n.usingItem; fx.arrowSym = "用"; }
        } else if (node instanceof NativeCall n) {
            addFlat(d, "调用", n.name, 1, id);
            flat.get(flat.size() - 1).chipA = n.name == null ? "" : n.name;
        } else if (node instanceof NativeSimple n) {
            addFlat(d, n.kind.equals("break") ? "跳出" : "结束", n.kind, 4, id);
        } else if (node instanceof SfmTrigger n) {
            int at = flat.size(); addFlat(d, n.pulse ? "EVERY PULSE" : "EVERY", (n.global ? "[GLOBAL] " : "") + n.intervalRaw + " " + n.unit + (n.offsetRaw == null ? "" : " +" + n.offsetRaw), 1, id);
            flat.get(at).chipA = (n.global ? "GLOBAL " : "") + n.intervalRaw + " " + n.unit + (n.offsetRaw == null ? "" : " +" + n.offsetRaw);
            for (var c : n.body) flatten(c, d + 1); endContainer(at, d, "END", "EVERY", 4);
        } else if (node instanceof SfmIf n) {
            int at = flat.size(); int frameStart = -1;
            for (int i = 0; i < n.branches.size(); i++) {
                var b = n.branches.get(i); if (i == 0) frameStart = flat.size(); else if (flat.size() > 0) { int prev = frameStart; if (prev >= 0) flat.get(prev).spanEnd = flat.size() - 1; frameStart = flat.size(); }
                addFlat(d, i == 0 ? "IF" : "ELSE IF", b.condition, 1, i == 0 ? id : "");
                flat.get(flat.size() - 1).chipA = b.condition == null ? "" : b.condition;
                for (var c : b.body) flatten(c, d + 1);
            }
            if (n.otherwise != null) { if (frameStart >= 0) flat.get(frameStart).spanEnd = flat.size() - 1; frameStart = flat.size(); addFlat(d, "ELSE", "", 4, ""); for (var c : n.otherwise) flatten(c, d + 1); }
            if (frameStart >= 0) flat.get(frameStart).spanEnd = flat.size();
            endContainer(at, d, "END", "IF", 4);
        } else if (node instanceof SfmRoute n) {
            StringBuilder sum = new StringBuilder();
            String firstRes = "", firstBadge = "";
            for (var c : n.clauses) {
                if (sum.length() > 0) sum.append(" & ");
                sum.append(c.must ? "MUST " : "").append(c.amountRaw == null ? "" : c.amountRaw + " ").append(c.rawSelector == null ? "minecraft::item" : c.rawSelector);
                if (firstRes.isEmpty()) {
                    firstRes = c.rawSelector == null ? "minecraft::item" : c.rawSelector;
                    firstBadge = (c.must ? "MUST " : "") + (c.amountRaw == null ? "" : c.amountRaw);
                }
            }
            if (n.exclusionsRaw != null && !n.exclusionsRaw.isBlank()) sum.append(" ! ").append(n.exclusionsRaw);
            StringBuilder dests = new StringBuilder();
            if (!n.destinations.isEmpty()) {
                sum.append(" → "); boolean first = true;
                for (var l : n.destinations) {
                    if (!first) { sum.append('&'); dests.append('&'); }
                    first = false; sum.append(l.text); dests.append(l.text);
                }
            }
            addFlat(d, n.input ? "INPUT" : "OUTPUT", sum.toString(), n.input ? 2 : 3, id);
            Flat fx = flat.get(flat.size() - 1);
            fx.badge1 = firstBadge.strip();
            fx.chipA = firstRes;
            fx.resIconKey = firstRes;
            if (dests.length() > 0) { fx.arrowSym = n.input ? "←" : "→"; fx.chipB = dests.toString(); }
        } else if (node instanceof SfmForget n) {
            String lbls = join(" & ", n.labels.stream().map(l -> l.text).toList());
            addFlat(d, "FORGET", lbls, 4, id);
            flat.get(flat.size() - 1).chipA = lbls;
        } else {
            addFlat(d, node.type(), node.id, 0, id);
        }
    }

    void loadGeneric(String source) {
        generic = true; preservedSource = source == null ? "" : source; complexDoc = null; flat.clear(); rows.clear(); gscroll = 0; selected = -1; selectedFlat = -1; editRow = -1; numBuf = ""; dirty = false; undo.clear(); tscroll = 0;
        refreshItemIndex();
        try {
            VisualDocument d = VisualDocument.parse(preservedSource);
            if (d != null && d.parsed()) { complexDoc = d; for (VisualAst.Node n : d.rootNodes()) flatten(n, 0); }
        } catch (RuntimeException ignored) {}
        reindex();
        if (flat.isEmpty()) message = "非规范/空程序 · 原文完整保留 · 右键齿轮进入完整编辑";
        else message = "复杂/非规范代码 · " + flat.size() + " 行 · 只读完整视图 · 原文逐字保留";
    }
    public record SlotBox(String key, int x, int y, int w, int h) {}
    public java.util.List<SlotBox> slotBoxes(int ox, int oy) {
        java.util.List<SlotBox> out = new ArrayList<>();
        if (generic) return out;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i); if (r.k != K.GET && r.k != K.PUT) continue;
            int ry = oy + rowY(i), rx = ox + rowX(i) + 147;
            if (ry < oy + BOARD_Y || ry + 16 > oy + BOARD_Y + BOARD_H) continue;
            out.add(new SlotBox((r.k == K.GET ? "get:" : "put:") + i, rx, ry + 2, 76, 12));
        }
        return out;
    }
    public boolean dropItemToSlot(String key, String itemId) {
        if (generic || key == null || itemId == null || itemId.isBlank()) return false;
        int idx; try { idx = Integer.parseInt(key.substring(key.indexOf(':') + 1)); } catch (Exception e) { return false; }
        if (idx < 0 || idx >= rows.size()) return false;
        Row r = rows.get(idx); if (r.k != K.GET && r.k != K.PUT) return false;
        pushUndo(); r.res = itemId;
        if (source().length() > 65536) { undo.pop(); return false; }
        dirty = true; message = "资源槽已设置 " + itemId;
        return true;
    }
    public boolean isGeneric() { return generic; }
    public int genericRowCount() { return flat.size(); }
    public boolean genericParsed() { return complexDoc != null && complexDoc.parsed(); }
    public String preservedSource() { return preservedSource; }

    static Integer parseStrict(String s) { try { long n = Long.parseLong(s); return n >= 1 && n <= Integer.MAX_VALUE ? (int) n : null; } catch (Exception e) { return null; } }
    static String templateSource(java.util.List<Row> rs) {
        StringBuilder b = new StringBuilder(); String pad = ""; boolean first = true;
        for (Row r : rs) {
            if (!first) b.append('\n'); first = false;
            switch (r.k) {
                case IMP -> b.append("import ").append(r.tags);
                case LOOP -> { b.append("while true do"); pad = "    "; }
                case GET -> b.append(pad).append("get ").append(r.n).append(' ').append(r.res).append(" from ").append(r.tag);
                case PUT -> b.append(pad).append("put ").append(r.n).append(' ').append(r.res).append(" into ").append(r.tag);
                case WAIT -> b.append(pad).append("wait ").append(r.n).append(" tick");
            }
        }
        return b.toString();
    }
    /** Only a lossless canonical simple template may enter the lightweight editor. Everything else stays byte-preserved and read-only here. */
    static boolean parseCanonicalTemplate(String source, java.util.List<Row> out) {
        if (source == null || source.isEmpty()) return false;
        java.util.List<Row> next = new ArrayList<>();
        String[] lines = source.split("\n", -1);
        for (String raw : lines) {
            String l = raw.strip(); if (l.isEmpty()) return false;
            if (l.startsWith("import ")) { Row r = new Row(K.IMP); r.tags = l.substring(7).strip(); if (r.tags.isEmpty()) return false; next.add(r); continue; }
            if (l.equals("while true do")) { next.add(new Row(K.LOOP)); continue; }
            java.util.regex.Matcher m;
            if ((m = java.util.regex.Pattern.compile("get (\\d+) (\\S+) from (\\S+)").matcher(l)).matches()) {
                Integer n = parseStrict(m.group(1)); if (n == null) return false; Row r = new Row(K.GET); r.n = n; r.res = m.group(2); r.tag = m.group(3); next.add(r); continue;
            }
            if ((m = java.util.regex.Pattern.compile("put (\\d+) (\\S+) into (\\S+)").matcher(l)).matches()) {
                Integer n = parseStrict(m.group(1)); if (n == null) return false; Row r = new Row(K.PUT); r.n = n; r.res = m.group(2); r.tag = m.group(3); next.add(r); continue;
            }
            if ((m = java.util.regex.Pattern.compile("wait (\\d+) tick").matcher(l)).matches()) {
                Integer n = parseStrict(m.group(1)); if (n == null) return false; Row r = new Row(K.WAIT); r.n = n; next.add(r); continue;
            }
            return false;
        }
        if (next.isEmpty() || next.stream().noneMatch(r -> r.k == K.LOOP)) return false;
        java.util.Set<String> declared = new java.util.HashSet<>();
        for (Row r : next) if (r.k == K.IMP) for (String tag : r.tags.split(",", -1)) if (!tag.strip().isEmpty()) declared.add(tag.strip());
        for (Row r : next) if ((r.k == K.GET || r.k == K.PUT) && !declared.contains(r.tag)) return false;
        if (!templateSource(next).equals(source)) return false;
        out.clear(); out.addAll(next); return true;
    }

    /** Editable lightweight template only when parsing and canonical emission are byte-identical; non-template code is never rewritten. */
    public void loadFromSource(String source) {
        if (source == null) return;
        java.util.List<Row> next = new ArrayList<>();
        if (parseCanonicalTemplate(source, next)) {
            generic = false; preservedSource = ""; complexDoc = null; flat.clear(); rows.clear(); rows.addAll(next); refreshItemIndex(); dirty = false; selected = -1; editRow = -1; numBuf = ""; undo.clear(); tscroll = 0; message = "拖入积木或点击添加 · 选中后按 Delete 删除";
            return;
        }
        loadGeneric(source);
    }
    public String source() {
        if (generic) return complexDoc != null && complexDoc.parsed() ? complexDoc.source() : preservedSource;
        return templateSource(rows);
    }
    public boolean isDirty() { return dirty; }
    public void clearDirty() { dirty = false; }

    String encode() { return generic ? "" : source(); }
    void decode(String s) {
        java.util.List<Row> restored = new ArrayList<>();
        if (parseCanonicalTemplate(s, restored)) { rows.clear(); rows.addAll(restored); }
    }
    void pushUndo() { undo.push(encode()); if (undo.size() > 64) undo.removeLast(); }
    void pushSpecific(String snap) { undo.push(snap); if (undo.size() > 64) undo.removeLast(); }

    static final int SEC_X = 9, SEC_Y = 31, SEC_W = 342, SEC_H = 94;
    static final int PAL_X = 9, PAL_Y = 31, PAL_W = 68, PAL_H = 94;
    static final int BOARD_X = 77, BOARD_Y = 31, BOARD_W = 274, BOARD_H = 94;
    static final int FOOT_X = 8, FOOT_Y = 129, FOOT_W = 345, FOOT_H = 12;
    static final int PALETTE_Y0 = 33, PALETTE_STEP = 18;
    static final K[] PALETTE = {K.IMP, K.LOOP, K.GET, K.PUT, K.WAIT};
    static final String[] PAL_LABEL = {"导入标签", "持续循环", "声明来源", "送入目标", "等待"};
    static final int[] KIND_FILL = {0xFFC9C6E5, 0xFFDBC18C, 0xFFA5CCEE, 0xFFA0D8CB, 0xFFDBC18C};
    static final int[] KIND_INK = {0xFF7663A6, 0xFFB9893C, 0xFF4477A3, 0xFF35806F, 0xFFB9893C};

    Row rowAt(int y) { int yy = 35; for (Row r : rows) { int h = 16; if (y >= yy && y < yy + h) return r; yy += h; } return null; }
    int rowY(int idx) { return 35 + idx * 16 - tscroll; }
    int rowX(int idx) { return rows.get(idx).k == K.IMP || rows.get(idx).k == K.LOOP ? 85 : 96; }
    int rowW(int idx) {
        Row r = rows.get(idx);
        return switch (r.k) { case IMP -> 136; case LOOP -> 114; case GET, PUT -> 226; case WAIT -> 82; };
    }
    int rowIndexAt(int x, int y) { for (int i = 0; i < rows.size(); i++) { int ry = rowY(i); Row r = rows.get(i); if (y >= ry && y < ry + 16 && x >= rowX(i) && x <= rowX(i) + rowW(i)) return i; } return -1; }
    boolean inside(int x, int y, int rx, int ry, int rw, int rh) { return x >= rx && x < rx + rw && y >= ry && y < ry + rh; }

    boolean click(int x, int y) {
        if (generic) {
            if (inside(x, y, BOARD_X, BOARD_Y, BOARD_W, BOARD_H)) {
                for (int i = 0; i < flat.size(); i++) { int top = BOARD_Y + 4 + rowTops[i] - gscroll; if (y >= top && y < top + flat.get(i).h) { selectedFlat = i; Flat fx = flat.get(i); if (!fx.nodeId.isEmpty() && complexDoc != null && complexDoc.parsed()) openComplexText(fx.nodeId, i); else { cancelText(); message = fx.nodeId.isEmpty() ? "该行无可编辑参数" : "原文未解析，请用完整入口"; } break; } }
            }
            return inside(x, y, SEC_X, SEC_Y, SEC_W, SEC_H);
        }
        // palette
        for (int i = 0; i < PALETTE.length; i++) if (inside(x, y, 11, PALETTE_Y0 + i * PALETTE_STEP, 63, 17)) { add(PALETTE[i]); return true; }
        // actions
        if (inside(x, y, 330, 35, 17, 16)) { doUndo(); return true; }
        if (inside(x, y, 330, 53, 17, 16)) { doDelete(); return true; }
        int ri = rowIndexAt(x, y);
        if (ri >= 0) {
            Row r = rows.get(ri); int rx = rowX(ri), ry = rowY(ri);
            if (r.k == K.GET || r.k == K.PUT) {
                if (inside(x, y, rx + 56, ry + 2, 42, 12)) { openTemplateText(ri, "tag", r.tag, "来源/目标标签"); return true; }
                if (inside(x, y, rx + 119, ry + 2, 26, 12)) { cancelText(); editRow = ri; numBuf = ""; undoSnapshotAtEdit = encode(); return true; }
                if (inside(x, y, rx + 147, ry + 2, 76, 12)) { openTemplateText(ri, "res", r.res, "资源选择器（ID/族）"); return true; }
            } else if (r.k == K.WAIT) {
                if (inside(x, y, rx + 40, ry + 2, 25, 12)) { cancelText(); editRow = ri; numBuf = ""; undoSnapshotAtEdit = encode(); return true; }
            } else if (r.k == K.IMP) {
                if (inside(x, y, rx + 117, ry + 2, 16, 12)) { openTemplateText(ri, "tagNew", "", "新增导入标签"); return true; }
                if (inside(x, y, rx + 40, ry + 2, 34, 12)) { openTemplateText(ri, "tag0", declaredTags().size() > 0 ? declaredTags().get(0) : "", "导入标签 1"); return true; }
                if (inside(x, y, rx + 76, ry + 2, 40, 12)) { openTemplateText(ri, "tag1", declaredTags().size() > 1 ? declaredTags().get(1) : "", "导入标签 2"); return true; }
            }
            selected = ri; message = "已选中积木 · Delete 删除 / 撤销可恢复"; return true;
        }
        return inside(x, y, SEC_X, SEC_Y, SEC_W, SEC_H);
    }
    void cycleResource(Row r) { int idx = -1; for (int i = 0; i < RES_KEYS.length; i++) if (RES_KEYS[i].equals(r.res)) idx = i; if (idx < 0) { message = "未知资源选择器保留原文：" + r.res; return; } r.res = RES_KEYS[(idx + 1) % RES_KEYS.length]; }
    java.util.List<String> declaredTags() {
        java.util.List<String> out = new ArrayList<>();
        for (Row r : rows) if (r.k == K.IMP) for (String tg : r.tags.split(",", -1)) { String z = tg.strip(); if (!z.isEmpty() && !out.contains(z)) out.add(z); }
        return out;
    }
    void add(K k) {
        if ((k == K.IMP || k == K.LOOP) && rows.stream().anyMatch(r -> r.k == k)) { message = "仅允许一条" + (k == K.IMP ? "导入标签" : "持续循环"); return; }
        if ((k == K.GET || k == K.PUT) && declaredTags().isEmpty()) { message = "请先添加导入标签再添加来源/目标"; return; }
        Row nr = new Row(k);
        if (k == K.GET || k == K.PUT) { java.util.List<String> dts = declaredTags(); nr.tag = (k == K.PUT && dts.size() > 1) ? dts.get(1) : dts.get(0); }
        java.util.List<Row> test = new ArrayList<>(rows);
        int at;
        if (k == K.IMP) at = 0;
        else if (k == K.LOOP) at = (!test.isEmpty() && test.get(0).k == K.IMP) ? 1 : 0;
        else at = test.size();
        test.add(at, nr);
        if (templateSource(test).length() > 65536) { message = "超过 65536 字符上限，未添加"; return; }
        pushUndo(); rows.clear(); rows.addAll(test); selected = at; editRow = -1; dirty = true; message = "已添加 · Ctrl+Z 撤销";
    }
    void doUndo() {
        if (generic) { undoComplex(); return; }
        if (undo.isEmpty()) { message = "没有可撤销的操作"; return; }
        decode(undo.pop()); selected = -1; editRow = -1; dirty = true; message = "已撤销";
    }
    void doDelete() {
        if (selected < 0 || selected >= rows.size()) { message = "请先选择积木"; return; }
        if (rows.get(selected).k == K.IMP || rows.get(selected).k == K.LOOP) { message = "结构积木不可删除"; return; }
        pushUndo(); rows.remove(selected); selected = -1; editRow = -1; dirty = true; message = "已删除 · Ctrl+Z 撤销";
    }
    public boolean keyPressed(int keyCode, int modifiers) {
        boolean ctrl0 = (modifiers & 2) != 0;
        if (textEdit) {
            if (keyCode == 256) { cancelText(); message = "已取消参数编辑（Esc）"; return true; }
            if (keyCode == 257 || keyCode == 335) { commitText(); return true; }
            if (ctrl0 && keyCode == 65) { textAll = true; return true; }
            if (ctrl0 && keyCode == 90) { cancelText(); if (generic) doUndo(); else doUndo(); return true; }
            if (keyCode == 269) { String node = textNodeId; int idx = textIndex; commitText(); if (generic && textFields.size() > 1 && node.equals(textNodeId) && !textEdit) { textIndex = (idx + 1) % textFields.size(); startComplexField(node); } return true; }
            if (keyCode == 259 || keyCode == 261) { if (textAll) { textBuf = ""; textAll = false; } else if (!textBuf.isEmpty()) textBuf = textBuf.substring(0, textBuf.length() - 1); return true; }
            if (keyCode == 264 || keyCode == 265 || keyCode == 262 || keyCode == 268) { textAll = false; return true; }
            return true;
        }
        if (generic) {
            if (ctrl0 && keyCode == 90) { doUndo(); return true; }
            if (keyCode == 264) { gscroll = Math.min(Math.max(0, totalH - (BOARD_H - 8)), gscroll + 18); return true; }
            if (keyCode == 265) { gscroll = Math.max(0, gscroll - 18); return true; }
            return false;
        }
        boolean ctrl = (modifiers & 2) != 0;
        if (editRow >= 0 && editRow < rows.size()) {
            if (keyCode >= 48 && keyCode <= 57) { if (numBuf.length() < 11) numBuf += (char) ('0' + keyCode - 48); return true; }
            if (keyCode >= 96 && keyCode <= 105) { numBuf += (char) ('0' + keyCode - 96); return true; }
            if (keyCode >= 320 && keyCode <= 329) { numBuf += (char) ('0' + keyCode - 320); return true; }
            if (keyCode == 259) { if (!numBuf.isEmpty()) numBuf = numBuf.substring(0, numBuf.length() - 1); return true; }
            if (keyCode == 257 || keyCode == 335) { commitNumber(); return true; }
            if (keyCode == 256) { editRow = -1; numBuf = ""; message = "已取消数值修改"; return true; }
            return true;
        }
        if (ctrl && keyCode == 90) { doUndo(); return true; }
        if (keyCode == 261 || keyCode == 259) { doDelete(); return true; }
        return false;
    }
    void commitNumber() {
        try {
            long parsed = Long.parseLong(numBuf);
            if (parsed < 1 || parsed > Integer.MAX_VALUE) { message = "请输入 1 至 2147483647"; editRow = -1; numBuf = ""; return; }
            int v = (int) parsed;
            Row r = rows.get(editRow); if (r.n != v) {
                int old = r.n; r.n = v;
                if (source().length() > 65536) { r.n = old; message = "超过 65536 字符上限，未修改"; editRow = -1; numBuf = ""; return; }
                pushSpecific(undoSnapshotAtEdit); dirty = true; message = "已修改数值 · 切回代码可查看";
            } else message = "已修改数值 · 切回代码可查看";
        } catch (Exception e) { message = "请输入 1 至 2147483647"; }
        editRow = -1; numBuf = "";
    }
    public boolean isTextEditing() { return textEdit; }
    void cancelText() { textEdit = false; textAll = false; textBuf = ""; textKey = ""; textNodeId = ""; textFields.clear(); textIndex = 0; textFlatIndex = -1; }
    public boolean charTypedChar(char cp) { if (!textEdit) return false; if (cp < 32 || cp == 127) return false; if (textAll) { textBuf = ""; textAll = false; } if (textBuf.length() < 1024) textBuf += cp; return true; }
    public boolean pasteText(String s) { if (!textEdit || s == null) return false; if (textAll) { textBuf = ""; textAll = false; } for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c < 32 || c == 127) c = ' '; if (textBuf.length() < 1024) textBuf += c; } return true; }
    void openTemplateText(int ri, String key, String value, String title) { cancelText(); if (ri < 0 || ri >= rows.size()) return; textEdit = true; textAll = true; textRow = ri; textKey = key; textTitle = title; textBuf = value == null ? "" : value; selected = ri; undoSnapshotAtEdit = source(); message = "编辑 " + title + " · Enter 确认 / Esc 取消 / Ctrl+A 全选"; }
    java.util.List<String> fieldPaths(VisualAst.Node n) { java.util.List<String> out = new ArrayList<>(); if (n instanceof NativeImport) out.add("tags"); else if (n instanceof NativeName) out.add("value"); else if (n instanceof NativeFunc) out.add("name"); else if (n instanceof NativeIf || n instanceof NativeWhile) out.add("condition"); else if (n instanceof NativeTransfer) { out.add("selector"); out.add("dest"); out.add("amount"); out.add("face"); } else if (n instanceof NativeTimed) { out.add("value"); out.add("unit"); out.add("tag"); } else if (n instanceof NativeInteract) { out.add("target"); out.add("face"); out.add("usingItem"); out.add("usingContainer"); out.add("holding"); } else if (n instanceof NativeCall) out.add("name"); else if (n instanceof SfmName) out.add("name"); else if (n instanceof SfmTrigger) { out.add("interval"); out.add("unit"); out.add("offset"); } else if (n instanceof SfmRoute) { out.add("resources[0].selector"); out.add("destinations"); out.add("side"); out.add("exclusions"); } else if (n instanceof SfmForget) out.add("labels"); else if (n instanceof SfmIf si) { for (int i = 0; i < si.branches.size(); i++) out.add("cond[" + i + "]"); } return out; }
    void startComplexField(String nodeId) { VisualAst.Node n = complexDoc.findNode(nodeId); if (n == null || textIndex >= textFields.size()) { cancelText(); return; } textEdit = true; textAll = true; textKey = textFields.get(textIndex); textBuf = complexDoc.fieldText(n, textKey); textTitle = n.type() + " / " + textKey; message = "编辑 " + textTitle + " · Enter 确认 / Tab 下一项 / Esc 取消"; }
    void openComplexText(String nodeId, int flatIndex) { if (complexDoc == null || !complexDoc.parsed()) { message = "原文未解析，请用完整入口"; return; } VisualAst.Node n = complexDoc.findNode(nodeId); if (n == null) { message = "找不到对应节点，原文保留"; return; } java.util.List<String> fs = fieldPaths(n); if (fs.isEmpty()) { cancelText(); message = "该语句没有可编辑的指代参数"; return; } cancelText(); textNodeId = nodeId; textFields = fs; textIndex = 0; textFlatIndex = flatIndex; startComplexField(nodeId); }
    void rebuildComplexView() { flat.clear(); if (complexDoc != null && complexDoc.parsed()) for (VisualAst.Node n : complexDoc.rootNodes()) flatten(n, 0); reindex(); selectedFlat = -1; gscroll = Math.max(0, Math.min(gscroll, Math.max(0, totalH - (BOARD_H - 8)))); }
    void undoComplex() { if (complexUndo.isEmpty()) { message = "没有可撤销的参数修改"; return; } VisualDocument restored = VisualDocument.parse(complexUndo.pop()); if (restored == null || !restored.parsed()) { message = "撤销恢复失败，原文未改"; return; } complexDoc = restored; rebuildComplexView(); dirty = true; message = "已撤销复杂块参数修改"; }
    void commitComplexText() { String value = textBuf.strip(); try { String before = complexDoc.source(); complexDoc.setField(textNodeId, textKey, value); if (complexDoc.source().length() > 65536) { complexDoc = VisualDocument.parse(before); rebuildComplexView(); throw new RuntimeException("超过 65536 字符上限"); } complexUndo.push(before); if (complexUndo.size() > 64) complexUndo.removeLast(); rebuildComplexView(); dirty = true; message = "已确定 " + textTitle + " = " + value; textEdit = false; textAll = false; } catch (RuntimeException ex) { message = "更新失败（原文保留）：" + ex.getMessage(); textAll = true; } }
    void commitText() { if (generic) { commitComplexText(); return; } if (textRow < 0 || textRow >= rows.size()) { cancelText(); return; } Row r = rows.get(textRow); String value = textBuf.strip(); String oldValue = ""; if (value.isEmpty() || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) { message = "参数不能为空或含换行"; textAll = true; return; } try { if (textKey.equals("res")) { if (value.chars().anyMatch(Character::isWhitespace)) { message = "资源 ID/族名不能含空格；未修改"; textAll = true; return; } oldValue = r.res; r.res = value; } else if (textKey.equals("tag")) { java.util.List<String> dts = declaredTags(); if (!dts.contains(value)) { message = "未声明的标签：" + value + "（可用：" + String.join("/", dts) + "）"; textAll = true; return; } oldValue = r.tag; r.tag = value; } else if (textKey.equals("tagNew")) { if (!value.matches("[A-Za-z0-9_.:-]+")) { message = "标签只能含字母数字下划线点冒号横线"; textAll = true; return; } oldValue = r.tags; java.util.List<String> parts = new ArrayList<>(java.util.Arrays.asList(r.tags.split(",", -1))); if (parts.contains(value)) { message = "标签已存在：" + value; textAll = true; return; } parts.add(value); r.tags = String.join(",", parts); } else if (textKey.equals("tag0") || textKey.equals("tag1")) { if (!value.matches("[A-Za-z0-9_.:-]+")) { message = "标签只能含字母数字下划线点冒号横线"; textAll = true; return; } oldValue = r.tags; java.util.List<String> parts = new ArrayList<>(java.util.Arrays.asList(r.tags.split(",", -1))); int ti = textKey.equals("tag0") ? 0 : 1; while (parts.size() <= ti) parts.add(""); parts.set(ti, value); java.util.List<String> cleaned = new ArrayList<>(); for (String z : parts) if (!z.strip().isEmpty() && !cleaned.contains(z.strip())) cleaned.add(z.strip()); for (Row q : rows) if ((q.k == K.GET || q.k == K.PUT) && !cleaned.contains(q.tag)) { message = "不能改名：仍被引用的标签 " + q.tag; textAll = true; return; } r.tags = String.join(",", cleaned); } if (source().length() > 65536) { if (textKey.equals("res")) r.res = oldValue; else if (textKey.equals("tag")) r.tag = oldValue; else r.tags = oldValue; message = "超过 65536 字符上限，未修改"; textAll = true; return; } boolean changed = !source().equals(undoSnapshotAtEdit); if (changed) { pushSpecific(undoSnapshotAtEdit); dirty = true; message = "已确定 " + textTitle + " = " + value; } else message = "参数未修改"; textEdit = false; textAll = false; } catch (RuntimeException ex) { message = "更新失败（原文保留）：" + ex.getMessage(); textAll = true; } }
    public boolean escape() { if (textEdit) { cancelText(); message = "已取消参数编辑（Esc）"; return true; } if (editRow >= 0) { editRow = -1; numBuf = ""; return true; } return false; }

    static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }
    static int light(int c, int d) { int r = Math.min(255, ((c >> 16) & 255) + d), g = Math.min(255, ((c >> 8) & 255) + d), b = Math.min(255, (c & 255) + d); return 0xFF000000 | r << 16 | g << 8 | b; }
    static int dark(int c, int d) { int r = Math.max(0, ((c >> 16) & 255) - d), g = Math.max(0, ((c >> 8) & 255) - d), b = Math.max(0, (c & 255) - d); return 0xFF000000 | r << 16 | g << 8 | b; }

    void box(GuiGraphics g, int x, int y, int w, int h, int c) { g.renderOutline(x, y, w, h, c); }
    void icon(GuiGraphics g, String name, int x, int y, int color) {
        String[] rowsMask = null; for (String[] pair : ICON) if (pair[0].equals(name)) { rowsMask = pair; break; }
        if (rowsMask == null) return;
        for (int i = 1; i < rowsMask.length; i++) for (int j = 0; j < 10; j++) if (rowsMask[i].charAt(j) == '#') g.fill(x + j, y + (i - 1), x + j + 1, y + i, color);
    }
    void field(GuiGraphics g, Font f, int x, int y, int w, int h, String text, boolean arrow, boolean hovered, boolean focused, boolean centered) {
        VisualUiTheme.drawAeFieldWell(g, x, y, w, h, hovered, focused, arrow);
        int innerW = Math.max(4, w - (arrow ? 13 : 6));
        String shown = text == null ? "" : text;
        if (f.width(shown) > innerW) shown = f.plainSubstrByWidth(shown, innerW);
        int tx = centered ? x + Math.max(2, (innerW - f.width(shown)) / 2 + 2) : x + 3;
        g.drawString(f, shown, tx, y + 2, VisualUiTheme.INK_TEXT, false);
    }
    void field(GuiGraphics g, Font f, int x, int y, int w, int h, String text, boolean arrow) {
        field(g, f, x, y, w, h, text, arrow, false, false, false);
    }
    String clipEllipsis(Font f, String text, int maxW) {
        if (text == null || text.isEmpty() || maxW <= 4) return "";
        if (f.width(text) <= maxW) return text;
        String ell = "…";
        int ew = f.width(ell);
        if (maxW <= ew) return "";
        return f.plainSubstrByWidth(text, maxW - ew) + ell;
    }
    void drawActionRail(GuiGraphics g, int bx, int by, int mx, int my) {
        boolean canUndo = generic ? !complexUndo.isEmpty() : !undo.isEmpty();
        boolean canDelete = !generic && selected >= 0 && selected < rows.size()
                && rows.get(selected).k != K.IMP && rows.get(selected).k != K.LOOP;
        for (int i = 0; i < 2; i++) {
            int x = bx + 330, y = by + (i == 0 ? 35 : 53), w = 17, h = 16;
            boolean enabled = i == 0 ? canUndo : canDelete;
            boolean hov = enabled && inside(mx, my, x, y, w, h);
            VisualUiTheme.drawAeButton(g, x, y, w, h, 0, enabled, hov, false, false);
            int iconColor = !enabled ? 0xFF8C90A4 : (i == 1 && hov ? VisualUiTheme.INK_ERR : VisualUiTheme.INK_TEXT);
            icon(g, i == 0 ? "undo" : "del", x + 3, y + 3, iconColor);
        }
    }
    void drawFooter(GuiGraphics g, int bx, int by, Font f) {
        int fx = bx + FOOT_X, fy = by + FOOT_Y;
        g.fill(fx, fy, fx + FOOT_W, fy + FOOT_H, VisualUiTheme.AE_PANEL);
        String count = source().length() + "/65536";
        int cw = f.width(count);
        int msgMaxW = Math.max(20, FOOT_W - cw - 10);
        int msgColor = message.startsWith("编辑 ") ? 0xFF2B4E85 : (message.contains("失败") || message.contains("拒绝") || message.contains("不能") || message.contains("超过") || message.contains("未声明") || message.contains("已存在") ? VisualUiTheme.INK_ERR : VisualUiTheme.INK_TEXT);
        g.drawString(f, clipEllipsis(f, message, msgMaxW), fx + 1, fy + 2, msgColor, false);
        g.drawString(f, count, fx + FOOT_W - cw - 1, fy + 2, VisualUiTheme.INK_MUTED, false);
    }
    void drawPaletteDrawer(GuiGraphics g, int bx, int by, Font f, int mx, int my, boolean enabled) {
        g.fill(bx + PAL_X, by + PAL_Y, bx + PAL_X + PAL_W, by + PAL_Y + PAL_H, VisualUiTheme.AE_TRAY);
        // 2px 金属凹缝区分抽屉与画布
        g.fill(bx + PAL_X + PAL_W - 2, by + PAL_Y, bx + PAL_X + PAL_W - 1, by + PAL_Y + PAL_H, 0xFF63677B);
        g.fill(bx + PAL_X + PAL_W - 1, by + PAL_Y, bx + PAL_X + PAL_W, by + PAL_Y + PAL_H, VisualUiTheme.CANVAS_EDGE_DARK);
        for (int i = 0; i < PALETTE.length; i++) {
            int x = bx + 11, y = by + PALETTE_Y0 + i * PALETTE_STEP, w = 63, h = 17;
            boolean hov = enabled && inside(mx, my, x, y, w, h);
            VisualUiTheme.drawAeButton(g, x, y, w, h, KIND_INK[i], enabled, hov, false, false);
            icon(g, PALETTE[i] == K.IMP ? "imp" : PALETTE[i] == K.LOOP ? "loop" : PALETTE[i] == K.GET ? "get" : PALETTE[i] == K.PUT ? "put" : "wait", x + 5, y + 3, enabled ? KIND_INK[i] : 0xFF8A8EA2);
            g.drawString(f, PAL_LABEL[i], x + 19, y + 4, enabled ? VisualUiTheme.INK_TEXT : VisualUiTheme.INK_MUTED, false);
        }
    }
    void drawWorkspaceShell(GuiGraphics g, int bx, int by) {
        VisualUiTheme.drawAeWell(g, bx + SEC_X - 1, by + SEC_Y - 1, SEC_W + 2, SEC_H + 2, VisualUiTheme.CANVAS_BG);
        VisualUiTheme.drawCanvasGrid(g, bx + BOARD_X, by + BOARD_Y, BOARD_W, BOARD_H);
    }

    public boolean scroll(double delta) { if (!generic) { int total = rows.size() * 16 + (rows.stream().anyMatch(r -> r.k == K.LOOP) ? 5 : 0); int max = Math.max(0, total - (BOARD_H - 8)); tscroll = Math.max(0, Math.min(max, tscroll + (int) Math.round(-delta * 36))); selected = -1; return true; } int max = Math.max(0, totalH - (BOARD_H - 8)); gscroll = Math.max(0, Math.min(max, gscroll + (int) Math.round(-delta * 36))); selectedFlat = -1; return true; }

    int shadeSeam(int c) { return 0xFF000000 | (Math.round(((c >> 16) & 255) * 0.73f) << 16) | (Math.round(((c >> 8) & 255) * 0.73f) << 8) | Math.round((c & 255) * 0.73f); }
    void drawSeamSocket(GuiGraphics g, int originX, int y, int upperFill) {
        int shadow = shadeSeam(upperFill);
        // Only side wings: no dark underline and nothing at y+2 (one pixel breathing row for the next block icon).
        g.fill(originX + 4, y, originX + 5, y + 1, shadow);
        g.fill(originX + 12, y, originX + 13, y + 1, shadow);
        g.fill(originX + 5, y + 1, originX + 6, y + 2, shadow);
        g.fill(originX + 11, y + 1, originX + 12, y + 2, shadow);
    }
    void drawSeamTongue(GuiGraphics g, int originX, int y, int fill) {
        // Boundary is y: root [x+5,x+12) covers y-1..y+1 in the upper block own colour (erases the lower bevel line);
        // lower row [x+6,x+11) draws exactly one 0.73 shadow line at y+1, never at y+2.
        g.fill(originX + 5, y - 1, originX + 12, y + 1, fill);
        g.fill(originX + 6, y + 1, originX + 11, y + 2, shadeSeam(fill));
    }

    void renderGeneric(GuiGraphics g, int ox, int oy, Font f, int mx, int my) {
        int bx = ox, by = oy;
        boolean resHover = false;
        drawWorkspaceShell(g, bx, by);
        drawPaletteDrawer(g, bx, by, f, mx, my, false);
        int clipX = bx + BOARD_X, clipY = by + BOARD_Y, clipR = bx + BOARD_X + BOARD_W, clipB = by + BOARD_Y + BOARD_H;
        g.enableScissor(clipX, clipY, clipR, clipB);
        try {
            // Pass 0: loop-style C-frame: 11px beige rail and 3px ink beam from header to the 5px high foot.
            for (int i = 0; i < flat.size(); i++) {
                Flat r = flat.get(i); if (r.spanEnd <= i) continue;
                int hx = clipX + 8 + r.depth * 11;
                int headerTop = clipY + 4 + rowTops[i] - gscroll, footTop = clipY + 4 + rowTops[r.spanEnd] - gscroll;
                int y0 = Math.max(clipY - 2, headerTop + 16), y1 = Math.min(clipB + 3, footTop + 5);
                if (y1 > y0) { g.fill(hx, y0, hx + 11, y1, 0xFFD8C7A9); g.fill(hx, y0, hx + 3, y1, r.ink); g.fill(hx, y0, hx + 11, y0 + 2, r.ink); }
            }
            // Pass 1: bodies only. Every row advances by exactly 16px; every solid tail foot advances by exactly 5px.
            int[] axes = new int[flat.size()], fills = new int[flat.size()], tops = new int[flat.size()], heights = new int[flat.size()];
            for (int i = 0; i < flat.size(); i++) {
                Flat r = flat.get(i); int ry = clipY + 4 + rowTops[i] - gscroll;
                int rx = clipX + 8 + r.depth * 11; tops[i] = ry; heights[i] = r.h;
                if (r.foot) {
                    g.fill(rx, ry, rx + 103, ry + 5, 0xFFD8C7A9); g.fill(rx, ry, rx + 3, ry + 5, r.ink);
                    g.fill(rx + 3, ry + 4, rx + 103, ry + 5, 0xFF987645);
                    if (i == selectedFlat) box(g, rx, ry, 103, 5, VisualUiTheme.FOCUS_ACCENT);
                    axes[i] = rx; fills[i] = 0xFFD8C7A9; continue;
                }
                int fill = mix(r.fill, 0xFFD2D3DF, 0.35f); fills[i] = fill;
                String txt = r.summary.isEmpty() ? r.label : r.label + "  " + r.summary;
                int maxW = Math.max(48, (bx + 328) - rx);
                boolean hasChips = !r.badge1.isEmpty() || !r.chipA.isEmpty() || !r.chipB.isEmpty();
                int estW = hasChips ? (24 + f.width(r.label)
                        + (!r.badge1.isEmpty() ? f.width(r.badge1) + 10 : 0)
                        + (!r.chipA.isEmpty() ? f.width(r.chipA) + (r.resIconKey.isEmpty() ? 10 : 22) : 0)
                        + (!r.arrowSym.isEmpty() ? f.width(r.arrowSym) + 6 : 0)
                        + (!r.chipB.isEmpty() ? f.width(r.chipB) + 10 : 0) + 6) : (44 + f.width(txt));
                int w = Math.min(maxW, Math.max(90, estW));
                if (ry + 16 >= clipY && ry <= clipB) {
                    g.fill(rx, ry, rx + w, ry + 16, fill);
                    g.fill(rx, ry, rx + 3, ry + 16, r.ink);
                    g.fill(rx, ry, rx + 3, ry + 1, VisualUiTheme.lighten(r.ink, 0.25f));
                    g.fill(rx, ry + 15, rx + 3, ry + 16, VisualUiTheme.darken(r.ink, 0.18f));
                    g.fill(rx + 3, ry, rx + w, ry + 1, mix(fill, 0xFFFFFFFF, 0.28f));
                    g.fill(rx + 3, ry + 15, rx + w, ry + 16, mix(fill, 0xFF000000, 0.22f));
                    g.fill(rx + w - 1, ry + 1, rx + w, ry + 15, mix(fill, 0xFF000000, 0.18f));
                    if (i == selectedFlat) box(g, rx, ry, w, 16, VisualUiTheme.FOCUS_ACCENT);
                    icon(g, r.icon, rx + 5, ry + 3, VisualUiTheme.INK_TEXT);
                    int rightEdge = rx + w - 3;
                    if (!hasChips) {
                        String drawn = clipEllipsis(f, txt, Math.max(8, rightEdge - (rx + 18)));
                        g.drawString(f, drawn, rx + 18, ry + 4, VisualUiTheme.INK_TEXT, false);
                    } else {
                        int cx = rx + 18;
                        String lbl = clipEllipsis(f, r.label, Math.max(8, rightEdge - cx));
                        g.drawString(f, lbl, cx, ry + 4, VisualUiTheme.INK_TEXT, false);
                        cx += f.width(lbl) + 4;
                        if (!r.badge1.isEmpty() && cx + 14 < rightEdge) {
                            int bw = Math.min(Math.max(14, f.width(r.badge1) + 6), rightEdge - cx);
                            if (bw >= 12) {
                                int bc = mix(r.ink, fill, 0.35f);
                                g.fill(cx, ry + 2, cx + bw, ry + 14, bc);
                                g.fill(cx, ry + 2, cx + bw, ry + 3, VisualUiTheme.lighten(bc, 0.3f));
                                g.drawString(f, clipEllipsis(f, r.badge1, bw - 4), cx + 2, ry + 4, VisualUiTheme.INK_LIGHT, false);
                                cx += bw + 3;
                            }
                        }
                        if (!r.chipA.isEmpty() && cx + 18 < rightEdge) {
                            ItemStack stack = ItemStack.EMPTY;
                            if (!r.resIconKey.isEmpty()) {
                                VisualItemIndex idx = ensureItemIndex();
                                VisualFamilies.Result fam = idx.resolve(r.resIconKey);
                                if (fam.hasIcon() && !fam.members().isEmpty()) {
                                    int mi = fam.members().size() > 1 ? (int) ((rotationClock / 2500L) % fam.members().size()) : 0;
                                    stack = idx.stackFor(fam.members().get(mi));
                                }
                            }
                            boolean editingHere = textEdit && textFlatIndex == i;
                            boolean drawIcon = !stack.isEmpty() && !editingHere;
                            int tailReserve = (!r.chipB.isEmpty() ? Math.min(54, f.width(r.chipB) + 8) + f.width(r.arrowSym) + 8 : 0);
                            int wantW = f.width(r.chipA) + (drawIcon ? 19 : 7);
                            int avail = Math.max(22, rightEdge - cx - tailReserve);
                            int cw = Math.min(Math.max(22, wantW), Math.min(rightEdge - cx, avail));
                            if (cw >= 16) {
                                if (drawIcon && inside(mx, my, cx, ry + 2, cw, 12)) resHover = true;
                                VisualUiTheme.drawAeFieldWell(g, cx, ry + 2, cw, 12, false, editingHere, false);
                                int tx = cx + 3;
                                if (drawIcon && cw >= 20) {
                                    VisualUiTheme.drawMiniItemSlot(g, stack, cx + 1, ry + 3);
                                    tx = cx + 14;
                                }
                                int tMaxW = Math.max(4, cx + cw - tx - 2);
                                g.drawString(f, clipEllipsis(f, r.chipA, tMaxW), tx, ry + 4, VisualUiTheme.INK_TEXT, false);
                                cx += cw + 3;
                            }
                        }
                        if (!r.arrowSym.isEmpty() && cx + 8 < rightEdge) {
                            g.drawString(f, r.arrowSym, cx, ry + 4, VisualUiTheme.darken(r.ink, 0.12f), false);
                            cx += f.width(r.arrowSym) + 3;
                        }
                        if (!r.chipB.isEmpty() && cx + 14 < rightEdge) {
                            int bw = Math.min(Math.max(16, f.width(r.chipB) + 6), rightEdge - cx);
                            if (bw >= 12) {
                                VisualUiTheme.drawAeFieldWell(g, cx, ry + 2, bw, 12, false, false, false);
                                g.drawString(f, clipEllipsis(f, r.chipB, bw - 5), cx + 3, ry + 4, VisualUiTheme.INK_TEXT, false);
                            }
                        }
                    }
                }
                boolean shoulderToChild = i + 1 < flat.size() && !flat.get(i + 1).foot && flat.get(i + 1).depth == r.depth + 1;
                axes[i] = rx + (shoulderToChild ? 11 : 0);
            }
            // Pass 2: one shared seam mask.
            for (int i = 0; i + 1 < flat.size(); i++) {
                int y = tops[i + 1]; if (y > clipB || y + 3 < clipY) continue;
                drawSeamSocket(g, axes[i], y, fills[i]);
            }
            // Pass 3: previous block own-colour trapezoid crosses boundary by exactly 2px into matching socket.
            for (int i = 0; i < flat.size(); i++) {
                int y = tops[i] + heights[i]; if (y > clipB || y + 2 < clipY) continue;
                drawSeamTongue(g, axes[i], y, fills[i]);
            }
            // Full long-text tooltip card on hover (only when not editing text).
            if (!textEdit) {
                int hov = -1;
                for (int i = 0; i < flat.size(); i++) if (mx >= clipX && mx < clipR - 26 && my >= tops[i] && my < tops[i] + heights[i] && !flat.get(i).foot) { hov = i; break; }
                if (hov >= 0) {
                    Flat r = flat.get(hov); int rx = clipX + 8 + r.depth * 11;
                    String full = r.summary.isEmpty() ? r.label : r.label + "  " + r.summary;
                    int wRow = Math.min(Math.max(48, (bx + 328) - rx), Math.max(90, 44 + f.width(full)));
                    if (f.width(full) > wRow - 28 || (!r.chipA.isEmpty() && f.width(r.chipA) > 70)) {
                        int boxL = clipX + 4, boxR = clipR - 28, inner = boxR - boxL - 10;
                        java.util.List<String> lines = new ArrayList<>(); String rem = full;
                        while (!rem.isEmpty()) { String part = f.plainSubstrByWidth(rem, inner); if (part.isEmpty()) break; lines.add(part); rem = rem.substring(part.length()); }
                        int boxT = clipY + 3, boxB = Math.min(clipB - 3, boxT + lines.size() * 10 + 7);
                        VisualUiTheme.drawTooltipCard(g, boxL, boxT, boxR - boxL, boxB - boxT, r.ink);
                        for (int li = 0; li < lines.size() && boxT + 5 + li * 10 + 8 <= boxB; li++) g.drawString(f, lines.get(li), boxL + 5, boxT + 5 + li * 10, VisualUiTheme.INK_LIGHT, false);
                    }
                }
            }
            drawEditOverlay(g, bx, by, f);
        } finally { g.disableScissor(); }
        long nowN = System.nanoTime(); if (lastRotationNanos == 0) lastRotationNanos = nowN; else { if (!resHover) rotationClock += (nowN - lastRotationNanos) / 1000000L; lastRotationNanos = nowN; }
        int max = Math.max(0, totalH - (BOARD_H - 8));
        if (max > 0) VisualUiTheme.drawAeScrollbar(g, bx + BOARD_X + BOARD_W - 6, by + BOARD_Y + 3, BOARD_H - 6, gscroll, max, BOARD_H - 8, totalH);
        drawActionRail(g, bx, by, mx, my);
        drawFooter(g, bx, by, f);
    }

    void drawEditOverlay(GuiGraphics g, int bx, int by, Font f) {
        if (!textEdit) return;
        int x, y, w = 180;
        if (generic) {
            int fi = textFlatIndex; if (fi < 0 || fi >= flat.size()) return;
            w = Math.min(200, Math.max(96, bx + 324 - (bx + BOARD_X + 64)));
            x = Math.min(bx + BOARD_X + 64, bx + 324 - w);
            y = by + BOARD_Y + 4 + rowTops[fi] - gscroll + 1;
        } else {
            if (textRow < 0 || textRow >= rows.size()) return;
            int rx = rowX(textRow);
            int off = textKey.equals("res") ? 147 : textKey.equals("tag") ? 56 : textKey.equals("tag0") ? 40 : textKey.equals("tag1") ? 76 : textKey.equals("tagNew") ? 119 : 147;
            w = textKey.equals("res") ? 88 : (textKey.equals("tagNew") ? 72 : 82);
            x = bx + rx + off;
            int maxRight = bx + BOARD_X + BOARD_W - 28;
            if (x + w > maxRight) x = Math.max(bx + BOARD_X + 2, maxRight - w);
            y = by + rowY(textRow) + 1;
        }
        if (w < 40) return;
        var pose = g.pose();
        pose.pushPose();
        try {
            pose.translate(0f, 0f, 250f);
            // AE2 赛特斯蓝聚焦瓷白输入框（杜绝黑底黄框与 3D 物品穿透）
            g.fill(x - 1, y - 1, x + w + 1, y + 14, 0xFF23324D);
            VisualUiTheme.outline(g, x, y, w, 13, VisualUiTheme.FOCUS_ACCENT);
            g.fill(x + 1, y + 1, x + w - 1, y + 12, VisualUiTheme.AE_SLOT_HOVER);
            String shown = textBuf == null ? "" : textBuf;
            int maxW = w - 6;
            if (f.width(shown) > maxW) {
                String tail = shown;
                while (tail.length() > 1 && f.width("…" + tail) > maxW) tail = tail.substring(1);
                shown = "…" + tail;
            }
            int tw = f.width(shown);
            if (textAll && tw > 0) {
                g.fill(x + 2, y + 2, Math.min(x + w - 2, x + 4 + tw), y + 11, VisualUiTheme.AE_SELECTION);
            }
            g.drawString(f, shown, x + 3, y + 3, 0xFF14192B, false);
            if (!textAll) {
                int caretX = Math.min(x + w - 3, x + 3 + tw);
                g.fill(caretX, y + 2, caretX + 1, y + 11, 0xFF2E66B8);
            }
            if (generic && textKey != null && !textKey.isEmpty()) {
                int bw = Math.min(w, f.width(textKey) + 6);
                int byTag = y - 9 >= by + BOARD_Y ? y - 9 : y + 14;
                int bxTag = x + w - bw;
                g.fill(bxTag, byTag, bxTag + bw, byTag + 9, 0xFF2B4E85);
                g.drawString(f, clipEllipsis(f, textKey, bw - 4), bxTag + 3, byTag + 1, VisualUiTheme.INK_LIGHT, false);
            }
        } finally {
            pose.popPose();
        }
    }
    public void render(GuiGraphics g, int ox, int oy, Font f, int mouseX, int mouseY) {
        if (generic) { renderGeneric(g, ox, oy, f, mouseX, mouseY); return; }
        int bx = ox, by = oy;
        boolean resourceHover = false;
        for (int i = 0; i < rows.size(); i++) { Row rr = rows.get(i); if (rr.k == K.GET || rr.k == K.PUT) { int sx = rowX(i) + 147, sy = rowY(i) + 2; if (mouseX >= bx + sx && mouseX < bx + sx + 76 && mouseY >= by + sy && mouseY < by + sy + 12) resourceHover = true; } }
        long nowN = System.nanoTime(); if (lastRotationNanos == 0) lastRotationNanos = nowN; else { if (!resourceHover) rotationClock += (nowN - lastRotationNanos) / 1000000L; lastRotationNanos = nowN; }
        drawWorkspaceShell(g, bx, by);
        drawPaletteDrawer(g, bx, by, f, mouseX, mouseY, true);
        // loop spine + foot
        int loopIdx = -1; for (int i = 0; i < rows.size(); i++) if (rows.get(i).k == K.LOOP) loopIdx = i;
        int lastInner = -1; for (int i = 0; i < rows.size(); i++) if (rows.get(i).k == K.GET || rows.get(i).k == K.PUT || rows.get(i).k == K.WAIT) lastInner = i;
        int tTemplateH = rows.size() * 16 + (loopIdx >= 0 ? 5 : 0);
        int tMax = Math.max(0, tTemplateH - (BOARD_H - 8)); tscroll = Math.max(0, Math.min(tMax, tscroll));
        g.enableScissor(bx + BOARD_X, by + BOARD_Y, bx + BOARD_X + BOARD_W, by + BOARD_Y + BOARD_H);
        try {
        if (loopIdx >= 0) {
            int ey = (lastInner > loopIdx ? rowY(lastInner) : rowY(loopIdx)) + 16;
            if (lastInner > loopIdx) {
                int sy = rowY(loopIdx + 1);
                g.fill(bx + 85, by + sy, bx + 96, by + ey, 0xFFD8C7A9);
                g.fill(bx + 85, by + sy, bx + 88, by + ey, 0xFFB9893C);
            }
            g.fill(bx + 85, by + ey, bx + 188, by + ey + 5, 0xFFD8C7A9);
            g.fill(bx + 85, by + ey, bx + 88, by + ey + 5, 0xFFB9893C);
            g.fill(bx + 85, by + ey + 4, bx + 188, by + ey + 5, 0xFF987645);
        }
        // rows
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i); int rx = bx + rowX(i), ry = by + rowY(i), rw = rowW(i), rh = 16;
            int kc = switch (r.k) { case IMP -> 0; case LOOP -> 1; case GET -> 2; case PUT -> 3; case WAIT -> 4; };
            int fillc = mix(KIND_FILL[kc], 0xFFD2D3DF, 0.35f);
            g.fill(rx, ry, rx + rw, ry + rh, fillc);
            g.fill(rx, ry, rx + 3, ry + rh, KIND_INK[kc]);
            g.fill(rx, ry, rx + 3, ry + 1, VisualUiTheme.lighten(KIND_INK[kc], 0.25f));
            g.fill(rx, ry + rh - 1, rx + 3, ry + rh, VisualUiTheme.darken(KIND_INK[kc], 0.18f));
            g.fill(rx + 3, ry, rx + rw, ry + 1, mix(fillc, 0xFFFFFFFF, 0.28f));
            g.fill(rx + 3, ry + rh - 1, rx + rw, ry + rh, mix(fillc, 0xFF000000, 0.22f));
            g.fill(rx + rw - 1, ry + 1, rx + rw, ry + rh - 1, mix(fillc, 0xFF000000, 0.18f));
            if (i == selected) { VisualUiTheme.outline(g, rx, ry, rw, rh, VisualUiTheme.FOCUS_ACCENT); }
            int tx = rx + 5; icon(g, r.k == K.IMP ? "imp" : r.k == K.LOOP ? "loop" : r.k == K.GET ? "get" : r.k == K.PUT ? "put" : "wait", tx, ry + 3, VisualUiTheme.INK_TEXT);
            int cx = rx + 19;
            switch (r.k) {
                case IMP -> {
                    g.drawString(f, "导入", cx, ry + 5, VisualUiTheme.INK_TEXT, false);
                    java.util.List<String> dts = declaredTags();
                    field(g, f, cx + 21, ry + 2, 34, 12, dts.size() > 0 ? dts.get(0) : "", false, inside(mouseX, mouseY, cx + 21, ry + 2, 34, 12), textEdit && textRow == i && "tag0".equals(textKey), false);
                    field(g, f, cx + 57, ry + 2, 40, 12, dts.size() > 1 ? dts.get(1) : "", false, inside(mouseX, mouseY, cx + 57, ry + 2, 40, 12), textEdit && textRow == i && "tag1".equals(textKey), false);
                    boolean plusHov = inside(mouseX, mouseY, rx + 119, ry + 2, 14, 12);
                    VisualUiTheme.drawAeButton(g, rx + 119, ry + 2, 14, 12, 0, true, plusHov, false, false);
                    g.drawString(f, "+", rx + 123, ry + 3, plusHov ? VisualUiTheme.FOCUS_ACCENT : KIND_INK[0], false);
                }
                case LOOP -> {
                    g.drawString(f, "当", cx, ry + 5, VisualUiTheme.INK_TEXT, false);
                    field(g, f, cx + 13, ry + 2, 30, 12, "true", false, false, false, true);
                    g.drawString(f, "时重复执行", cx + 47, ry + 5, VisualUiTheme.INK_TEXT, false);
                }
                case GET, PUT -> {
                    g.drawString(f, r.k == K.GET ? "声明来源" : "送入目标", cx, ry + 5, VisualUiTheme.INK_TEXT, false);
                    field(g, f, rx + 56, ry + 2, 42, 12, r.tag, true, inside(mouseX, mouseY, rx + 56, ry + 2, 42, 12), textEdit && textRow == i && "tag".equals(textKey), false);
                    g.drawString(f, r.k == K.GET ? "最多" : "数量", rx + 100, ry + 5, VisualUiTheme.INK_TEXT, false);
                    String nt = editRow == i ? (numBuf.isEmpty() ? "" : numBuf) : Integer.toString(r.n);
                    field(g, f, rx + 119, ry + 2, 26, 12, nt, false, inside(mouseX, mouseY, rx + 119, ry + 2, 26, 12), editRow == i, true);
                    boolean editingThisRes = textEdit && !generic && textRow == i && "res".equals(textKey);
                    boolean resHov = inside(mouseX, mouseY, rx + 147, ry + 2, 76, 12);
                    VisualUiTheme.drawAeFieldWell(g, rx + 147, ry + 2, 76, 12, resHov, editingThisRes, true);
                    VisualItemIndex idx = ensureItemIndex();
                    VisualFamilies.Result fam = idx.resolve(r.res);
                    ItemStack stack = ItemStack.EMPTY;
                    if (!editingThisRes && fam.hasIcon() && !fam.members().isEmpty()) {
                        int mi = fam.members().size() > 1 ? (int) ((rotationClock / 2500L) % fam.members().size()) : 0;
                        stack = idx.stackFor(fam.members().get(mi));
                    }
                    if (!stack.isEmpty()) {
                        VisualUiTheme.drawMiniItemSlot(g, stack, rx + 148, ry + 3);
                        g.drawString(f, clipEllipsis(f, r.res, 50), rx + 161, ry + 4, VisualUiTheme.INK_TEXT, false);
                    } else {
                        g.drawString(f, clipEllipsis(f, r.res, 62), rx + 150, ry + 4, VisualUiTheme.INK_TEXT, false);
                    }
                }
                case WAIT -> {
                    g.drawString(f, "等待", cx, ry + 5, VisualUiTheme.INK_TEXT, false);
                    String nt = editRow == i ? (numBuf.isEmpty() ? "" : numBuf) : Integer.toString(r.n);
                    field(g, f, rx + 40, ry + 2, 25, 12, nt, false, inside(mouseX, mouseY, rx + 40, ry + 2, 25, 12), editRow == i, true);
                    g.drawString(f, "刻", rx + 69, ry + 5, VisualUiTheme.INK_TEXT, false);
                }
            }
        }
        // Same joinery renderer/mask as the full-AST view.
        {
            boolean hasFoot = loopIdx >= 0;
            int tn = rows.size(), total = tn + (hasFoot ? 1 : 0);
            int[] tax = new int[total], tf = new int[total], tby = new int[total], tbh = new int[total];
            for (int i = 0; i < tn; i++) {
                int x = rowX(i), y = rowY(i); tby[i] = y; tbh[i] = 16;
                int kc = switch (rows.get(i).k) { case IMP -> 0; case LOOP -> 1; case GET -> 2; case PUT -> 3; case WAIT -> 4; };
                tf[i] = mix(KIND_FILL[kc], 0xFFD2D3DF, 0.35f);
                tax[i] = (i + 1 < tn && rowX(i + 1) == x + 11) ? x + 11 : x;
            }
            if (hasFoot) { tax[tn] = 85; tf[tn] = 0xFFD8C7A9; tby[tn] = (lastInner > loopIdx ? rowY(lastInner) : rowY(loopIdx)) + 16; tbh[tn] = 5; }
            for (int i = 0; i + 1 < total; i++) drawSeamSocket(g, bx + tax[i], by + tby[i + 1], tf[i]);
            for (int i = 0; i < total; i++) drawSeamTongue(g, bx + tax[i], by + tby[i] + tbh[i], tf[i]);
        }
        } finally { g.disableScissor(); }
        if (tMax > 0) VisualUiTheme.drawAeScrollbar(g, bx + BOARD_X + BOARD_W - 6, by + BOARD_Y + 3, BOARD_H - 6, tscroll, tMax, BOARD_H - 8, tTemplateH);
        drawActionRail(g, bx, by, mouseX, mouseY);
        drawEditOverlay(g, bx, by, f);
        drawFooter(g, bx, by, f);
    }
}