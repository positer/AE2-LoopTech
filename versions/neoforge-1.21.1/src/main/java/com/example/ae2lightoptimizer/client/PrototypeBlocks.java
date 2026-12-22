package com.example.ae2lightoptimizer.client;

import com.example.ae2lightoptimizer.client.visual.BlockGesture;
import com.example.ae2lightoptimizer.client.visual.VisualDocument.Drop;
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

/** In-panel editor. The row model and its hit targets share the same GUI-pixel geometry. */
public final class PrototypeBlocks {
    enum K { IMP, LOOP, GET, PUT, WAIT }
    static final class Row {
        K k; int n; String tag; String res; String tags = "Input,Output";
        Row(K k) { this.k = k; this.n = k == K.WAIT ? 20 : 64; this.tag = k == K.PUT ? "Output" : "Input"; this.res = "#c:ingots"; }
    }

    static final String[] RES_KEYS = {"#c:ingots", "minecraft::item", "minecraft:iron_*", "minecraft:iron_ingot", "minecraft::item/minecraft:iron_ingot"};
    static final int TAG_X = 57, TAG_W = 46, AMOUNT_X = 125, AMOUNT_W = 21;
    static final int ITEM_X = 148, ITEM_W = 75, ARROW_W = 9;
    private String hoverHint = "";
    private int tagPage;
    private int menuRow = -1, menuX, menuY, menuW, menuTop, menuCount;
    private boolean menuItem;
    private List<String> choices = List.of();
    private static final int OPTION_H = 13;
    private record Part(int row, int x, int w, String key) {}
    private final List<Part> parts = new ArrayList<>();
    private int caret;
    private static final int MAX_TEXT = 65536;
    private final java.util.function.BiFunction<String, Object[], String> translator;
    private final java.util.Map<String, String> captions = new java.util.HashMap<>();
    // The selected language code can change before Minecraft installs the new resource pack.
    private Object language;
    private final BlockGesture<Integer> gesture = new BlockGesture<>();
    private int palettePress = -1;
    private int pressX, pressY;
    private boolean paletteDrag;
    private boolean messageError;
    private String sourceCounter;

    final List<Row> rows = new ArrayList<>();
    final Deque<String> undo = new ArrayDeque<>();
    static final class Flat {
        int depth, spanEnd = -1, h = 16, width = 68; boolean foot;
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
    String numBuf = "", message = "";
    String undoSnapshotAtEdit = "";
    boolean textEdit, textAll = true; String textBuf = "", textKey = "", textNodeId = "", textTitle = ""; int textRow = -1, textIndex = 0, textFlatIndex = -1; java.util.List<String> textFields = new ArrayList<>(); java.util.Deque<String> complexUndo = new ArrayDeque<>();
    boolean dirty;

    /** Headless program consumers use translation keys, the screen supplies Minecraft's live language. */
    public PrototypeBlocks() { this((key, args) -> key); }

    PrototypeBlocks(java.util.function.BiFunction<String, Object[], String> translator) {
        this.translator = translator;
        seed();
        inform(tr("help"));
    }

    private String tr(String key) {
        return captions.computeIfAbsent(key, name -> translator.apply(name, new Object[0]));
    }

    private String tr(String key, Object... args) { return translator.apply(key, args); }
    private void inform(String text) { message = text; messageError = false; }
    private void warn(String text) { message = text; messageError = true; }

    void updateLanguage(Object current) {
        if (current == language) return;
        cancelGesture();
        language = current;
        captions.clear();
        if (complexDoc != null) {
            flat.clear();
            for (var node : complexDoc.rootNodes()) flatten(node, 0);
            reindex();
        }
        if (!textEdit && editRow < 0) inform(tr(generic ? flat.isEmpty() ? "help.raw" : "help.complex" : "help"));
    }

    void seed() {
        rows.clear();
        rows.add(new Row(K.IMP)); rows.add(new Row(K.LOOP)); rows.add(new Row(K.GET)); rows.add(new Row(K.PUT)); rows.add(new Row(K.WAIT));
    }

    void addFlat(int depth, String label, String summary, int kind, String id) {
        addFlat(depth, label, summary, kind, id, false);
    }
    void addCommand(int depth, String key, String summary, int kind, String id) {
        addFlat(depth, key, summary, kind, id, true);
    }
    private void addFlat(int depth, String label, String summary, int kind, String id, boolean localized) {
        Flat f = new Flat(); f.depth = Math.min(6, depth); f.label = label == null ? "" : label; f.summary = summary == null ? "" : summary;
        f.fill = KIND_FILL[kind % KIND_FILL.length]; f.ink = KIND_INK[kind % KIND_INK.length]; f.nodeId = id == null ? "" : id; flat.add(f);
        f.icon = switch (f.label) {
            case "import" -> "imp";
            case "get", "INPUT" -> "get";
            case "put", "OUTPUT" -> "put";
            case "wait", "signal" -> "wait";
            case "while", "channel", "EVERY", "EVERY PULSE" -> "loop";
            case "function", "if", "else", "call", "break", "use", "hit", "IF", "ELSE IF", "ELSE", "FORGET" -> "code";
            default -> "blocks";
        };
        // SFM opcodes stay as written. Native commands are localized independently from their type.
        if (localized) f.label = tr(f.label);
    }
    void reindex() { rowTops = new int[flat.size() + 1]; int y = 0; for (int i = 0; i < flat.size(); i++) { rowTops[i] = y; y += flat.get(i).h; } rowTops[flat.size()] = y; totalH = y; }
    int endContainer(int start, int depth, String label, String summary, int kind) { addFlat(depth, label, summary, kind, ""); int end = flat.size() - 1; flat.get(end).h = 5; flat.get(end).foot = true; if (start >= 0 && start < flat.size()) flat.get(start).spanEnd = end; return end; }
    String join(String sep, java.util.Collection<String> xs) { StringBuilder b = new StringBuilder(); for (String x : xs) { if (b.length() > 0) b.append(sep); b.append(x == null ? "" : x); } return b.toString(); }

    /** Full AST-backed visual view for every complex legal native/SFM program; preserves original source verbatim until explicit code edit. */
    void flatten(VisualAst.Node node, int d) {
        if (node == null) return;
        String id = node.id;
        if (node instanceof NativeImport n) {
            addCommand(d, "import", join(", ", n.tags), 0, id);
            Flat fx = flat.get(flat.size() - 1);
            fx.chipA = join(", ", n.tags);
        } else if (node instanceof NativeName n) {
            addCommand(d, "name", n.value, 0, id);
            flat.get(flat.size() - 1).chipA = n.value == null ? "" : n.value;
        } else if (node instanceof SfmName n) {
            addFlat(d, "NAME", n.name, 0, id);
            flat.get(flat.size() - 1).chipA = n.name == null ? "" : n.name;
        } else if (node instanceof NativeFunc n) {
            int at = flat.size(); addCommand(d, "function", n.name == null ? "" : n.name, 1, id);
            flat.get(at).chipA = n.name == null ? "" : n.name;
            for (var c : n.body) flatten(c, d + 1); endContainer(at, d, tr("end"), "]", 4);
        } else if (node instanceof NativeChannel n) {
            int at = flat.size(); addCommand(d, "channel", "channel", 1, id); for (var c : n.body) flatten(c, d + 1); endContainer(at, d, "end", "done", 4);
        } else if (node instanceof NativeWhile n) {
            int at = flat.size(); addCommand(d, "while", n.condition, 1, id);
            flat.get(at).chipA = n.condition == null ? "" : n.condition;
            for (var c : n.body) flatten(c, d + 1); endContainer(at, d, "", "", 4);
        } else if (node instanceof NativeIf n) {
            int at = flat.size(); addCommand(d, "if", n.condition, 1, id);
            flat.get(at).chipA = n.condition == null ? "" : n.condition;
            for (var c : n.body) flatten(c, d + 1);
            if (n.elseBody != null) { int el = flat.size(); addCommand(d, "else", "", 4, ""); for (var c : n.elseBody) flatten(c, d + 1); if (el < flat.size()) flat.get(el).spanEnd = flat.size(); }
            endContainer(at, d, "", "", 4); if (at < flat.size() && flat.get(at).spanEnd > 0 && n.elseBody == null) flat.get(at).spanEnd = flat.size() - 1;
        } else if (node instanceof NativeTransfer n) {
            String sum = (n.must ? tr("must") + " " : "") + (n.amount == null ? "" : n.amount + " ") + (n.selectorRaw == null ? "" : n.selectorRaw)
                    + (n.get ? " ← " : " → ") + (n.dest == null ? "" : n.dest) + (n.face == null || n.face.isBlank() ? "" : " @ " + n.face);
            addCommand(d, n.get ? "get" : "put", sum, n.get ? 2 : 3, id);
            Flat fx = flat.get(flat.size() - 1);
            fx.badge1 = n.must ? tr("must") : (n.amount == null ? "" : n.amount);
            if (n.must && n.amount != null && !n.amount.isBlank()) fx.badge1 = tr("must") + " " + n.amount;
            fx.chipA = n.selectorRaw == null ? "" : n.selectorRaw;
            fx.resIconKey = n.selectorCanonical != null && !n.selectorCanonical.isBlank() ? n.selectorCanonical : fx.chipA;
            fx.arrowSym = n.get ? "←" : "→";
            fx.chipB = (n.dest == null ? "" : n.dest) + (n.face == null || n.face.isBlank() ? "" : " @" + n.face);
        } else if (node instanceof NativeTimed n) {
            addCommand(d, n.redstone ? "signal" : "wait", (n.redstone && n.tag != null ? n.tag + " " : "") + n.value + " " + n.unit, 4, id);
            Flat fx = flat.get(flat.size() - 1);
            if (n.redstone && n.tag != null && !n.tag.isBlank()) fx.badge1 = n.tag;
            fx.chipA = n.value + " " + n.unit;
        } else if (node instanceof NativeInteract n) {
            String sum = (n.target == null ? "" : n.target) + (n.face == null || n.face.isBlank() ? "" : " @ " + n.face)
                    + (n.usingItem == null ? "" : " using " + n.usingItem) + (n.usingContainer == null ? "" : " in " + n.usingContainer)
                    + (n.holdingRaw == null ? "" : " holding " + n.holdingRaw);
            addCommand(d, n.hit ? "hit" : "use", sum, 0, id);
            Flat fx = flat.get(flat.size() - 1);
            fx.chipA = (n.target == null ? "" : n.target) + (n.face == null || n.face.isBlank() ? "" : " @" + n.face);
            if (n.usingItem != null) { fx.chipB = n.usingItem; fx.resIconKey = n.usingItem; fx.arrowSym = tr("using"); }
        } else if (node instanceof NativeCall n) {
            addCommand(d, "call", n.name, 1, id);
            flat.get(flat.size() - 1).chipA = n.name == null ? "" : n.name;
        } else if (node instanceof NativeSimple n) {
            addCommand(d, n.kind.equals("break") ? "break" : "end", n.kind, 4, id);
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
        if (flat.isEmpty()) inform(tr("help.raw"));
        else inform(tr("help.complex"));
    }
    public record SlotBox(String key, int x, int y, int w, int h) {}
    private boolean acceptsItem(String value) {
        return com.example.ae2lightoptimizer.client.visual.VisualSelector.analyze(value).acceptsItemDrop();
    }
    public List<SlotBox> slotBoxes(int ox, int oy) {
        List<SlotBox> out = new ArrayList<>();
        if (menuRow >= 0 || textEdit || editRow >= 0 || palettePress >= 0) return out;
        if (generic) {
            for (Part part : parts) {
                if (!part.key().equals("selector") && !part.key().equals("resources[0].selector")) continue;
                Flat r = flat.get(part.row());
                int y = BOARD_Y + 4 + rowTops[part.row()] - gscroll;
                if (y < BOARD_Y || y + 16 > BOARD_Y + BOARD_H || !acceptsItem(r.chipA)) continue;
                out.add(new SlotBox("node:" + part.row(), ox + part.x(), oy + y + 2, part.w(), 12));
            }
            return out;
        }
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            if (r.k != K.GET && r.k != K.PUT) continue;
            int ry = rowY(i);
            if (ry < BOARD_Y || ry + 16 > BOARD_Y + BOARD_H || !acceptsItem(r.res)) continue;
            out.add(new SlotBox((r.k == K.GET ? "get:" : "put:") + i,
                    ox + rowX(i) + itemX(i), oy + ry + 2, itemWidth(i), 12));
        }
        return out;
    }

    public boolean dropItemToSlot(String key, String itemId) {
        gesture.cancel();
        if (key == null || itemId == null || !itemId.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                || itemId.equals("minecraft:air") || textEdit || menuRow >= 0 || editRow >= 0) return false;
        int idx;
        try { idx = Integer.parseInt(key.substring(key.indexOf(':') + 1)); }
        catch (NumberFormatException e) { return false; }
        if (generic) {
            if (!key.equals("node:" + idx) || idx < 0 || idx >= flat.size()) return false;
            Flat r = flat.get(idx);
            if (r.nodeId.isEmpty() || !acceptsItem(r.chipA)) return false;
            var node = complexDoc.findNode(r.nodeId);
            if (!(node instanceof NativeTransfer) && !(node instanceof SfmRoute)) return false;
            int top = BOARD_Y + 4 + rowTops[idx] - gscroll;
            if (top < BOARD_Y || top + 16 > BOARD_Y + BOARD_H) return false;
            openComplexText(r.nodeId, idx);
            if (!textEdit) return false;
            textBuf = itemId;
            commitComplexText();
            if (textEdit) { cancelText(); return false; }
            return true;
        }
        if (idx < 0 || idx >= rows.size() || rowY(idx) < BOARD_Y || rowY(idx) + 16 > BOARD_Y + BOARD_H) return false;
        Row r = rows.get(idx);
        if (r.k != K.GET && r.k != K.PUT || !key.equals((r.k == K.GET ? "get:" : "put:") + idx) || !acceptsItem(r.res)) return false;
        if (itemId.equals(r.res)) return true;
        String before = source();
        if ((long) before.length() - r.res.length() + itemId.length() > MAX_TEXT) {
            warn(tr("limit"));
            return false;
        }
        pushSpecific(before);
        r.res = itemId;
        markChanged();
        inform(tr("dropped", itemId));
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
    /** Only a lossless canonical simple template may enter the lightweight editor. Other programs retain their source and expose their parsed fields. */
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
        // A template has one top-level loop. Multiple loops require separate C frames in the AST view.
        int loop = !next.isEmpty() && next.get(0).k == K.IMP ? 1 : 0;
        if (next.size() <= loop || next.get(loop).k != K.LOOP) return false;
        for (int i = loop + 1; i < next.size(); i++) {
            if (next.get(i).k == K.IMP || next.get(i).k == K.LOOP) return false;
        }
        java.util.Set<String> declared = new java.util.HashSet<>();
        for (Row r : next) if (r.k == K.IMP) for (String tag : r.tags.split(",", -1)) if (!tag.strip().isEmpty()) declared.add(tag.strip());
        for (Row r : next) if ((r.k == K.GET || r.k == K.PUT) && !declared.contains(r.tag)) return false;
        if (!templateSource(next).equals(source)) return false;
        out.clear(); out.addAll(next); return true;
    }

    /** Editable lightweight template only when parsing and canonical emission are byte-identical; non-template code is never rewritten. */
    public void loadFromSource(String source) {
        if (source == null) return;
        cancelText();
        complexUndo.clear();
        sourceCounter = null;
        cancelGesture();
        tagPage = 0;
        parts.clear();
        closeChoices();
        hoverHint = "";
        java.util.List<Row> next = new ArrayList<>();
        if (parseCanonicalTemplate(source, next)) {
            generic = false; preservedSource = ""; complexDoc = null; flat.clear(); rows.clear(); rows.addAll(next); refreshItemIndex(); dirty = false; selected = -1; editRow = -1; numBuf = ""; undo.clear(); tscroll = 0; inform(tr("help"));
            return;
        }
        loadGeneric(source);
    }
    public String source() {
        if (generic) return complexDoc != null && complexDoc.parsed() ? complexDoc.source() : preservedSource;
        return templateSource(rows);
    }
    private void markChanged() {
        dirty = true;
        sourceCounter = null;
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
    private static final String[] PAL_GLYPH = {"imp", "loop", "get", "put", "wait"};
    static final String[] PAL_LABEL = {"palette.tags", "palette.loop", "get", "put", "wait"};
    static final int[] KIND_FILL = {0xFFCCCAE3, 0xFFD8C7A9, 0xFFB5CEE9, 0xFFB1D6D2, 0xFFD8C7A9};
    static final int[] KIND_INK = {0xFF7663A6, 0xFFB9893C, 0xFF4477A3, 0xFF35806F, 0xFFB9893C};

    int rowY(int idx) { return 35 + idx * 16 - tscroll; }
    int rowX(int idx) { return rows.get(idx).k == K.IMP || rows.get(idx).k == K.LOOP ? 85 : 96; }
    int rowW(int idx) {
        Row r = rows.get(idx);
        return switch (r.k) { case IMP -> plusX(r) + 17; case LOOP -> 114; case GET, PUT -> itemEnd(idx) + 3;
            case WAIT -> Math.max(82, 61 + numberWidth(idx)); };
    }
    int rowIndexAt(int x, int y) { for (int i = 0; i < rows.size(); i++) { int ry = rowY(i); Row r = rows.get(i); if (y >= ry && y < ry + 16 && x >= rowX(i) && x <= rowX(i) + rowW(i)) return i; } return -1; }
    boolean inside(int x, int y, int rx, int ry, int rw, int rh) { return x >= rx && x < rx + rw && y >= ry && y < ry + rh; }

    private static List<String> labels(Row r) {
        return java.util.Arrays.stream(r.tags.split(",", -1)).map(String::strip).toList();
    }
    private static int plusX(Row row) {
        return 119 + Math.clamp(labels(row).size() - 2, 0, 2) * 42 + (labels(row).size() > 4 ? 18 : 0);
    }
    private static int labelX(int i) { return i == 0 ? 40 : 76 + (i - 1) * 42; }
    private static int labelW(int i) { return i == 0 ? 34 : 40; }

    private int amountWidth(int i) {
        return Math.max(AMOUNT_W, numberWidth(i) - 2);
    }
    private int itemX(int i) { return ITEM_X + amountWidth(i) - AMOUNT_W; }
    // Use the five spare pixels before the undo rail before shrinking the resource field.
    private int itemEnd(int i) { return ITEM_X + ITEM_W + Math.min(5, amountWidth(i) - AMOUNT_W); }
    private int itemWidth(int i) { return itemEnd(i) - itemX(i); }

    private int numberWidth(int i) {
        int digits = i == editRow ? numBuf.length() : Integer.toString(rows.get(i).n).length();
        return Math.max(23, digits * 6 + 7);
    }

    private void closeChoices() {
        menuRow = -1;
        choices = List.of();
    }

    private void openChoices(int i, boolean item) {
        if (menuRow == i && menuItem == item) { closeChoices(); return; }
        cancelText();
        editRow = -1;
        menuRow = i;
        menuItem = item;
        var unique = new java.util.LinkedHashSet<String>();
        if (item) {
            unique.add(rows.get(i).res);
            for (Row row : rows) if (row.k == K.GET || row.k == K.PUT) unique.add(row.res);
            unique.addAll(List.of(RES_KEYS));
        } else unique.addAll(declaredTags());
        choices = List.copyOf(unique);
        if (choices.isEmpty()) { closeChoices(); return; }
        menuW = item ? 154 : 88;
        menuX = rowX(i) + (item ? itemEnd(i) - menuW : TAG_X);
        menuTop = 0;
        int y = rowY(i);
        int room = Math.max(y - BOARD_Y, BOARD_Y + BOARD_H - y - 16);
        menuCount = Math.min(Math.min(4, choices.size()), Math.max(1, (room - 4) / OPTION_H));
        int h = menuCount * OPTION_H + 4;
        menuY = y + 15 + h <= BOARD_Y + BOARD_H ? y + 15 : Math.max(BOARD_Y, y + 1 - h);
        inform(item ? tr("choice.item") : tr("choice.tag"));
    }

    private boolean choose(int x, int y) {
        if (menuRow < 0) return false;
        int offset = y - menuY - 2;
        if (x >= menuX && x < menuX + menuW && offset >= 0 && offset < menuCount * OPTION_H) {
            int row = menuRow;
            String value = choices.get(menuTop + offset / OPTION_H);
            closeChoices();
            openTemplateText(row, menuItem ? "res" : "tag", value, menuItem ? tr("resource") : tr("tag"));
            commitText();
        } else {
            closeChoices();
            inform(tr("help"));
        }
        return true;
    }

    private int blockX(int i) { return generic ? BOARD_X + 8 + flat.get(i).depth * 11 : rowX(i); }
    private int blockY(int i) { return generic ? BOARD_Y + 4 + rowTops[i] - gscroll : rowY(i); }
    private int blockW(int i) { return generic ? flat.get(i).width : rowW(i); }

    private int blockAt(int x, int y, boolean dropping) {
        if (!inside(x, y, BOARD_X, BOARD_Y, 329 - BOARD_X, BOARD_H)) return -1;
        int i;
        if (generic) {
            int rel = y - BOARD_Y - 4 + gscroll;
            i = java.util.Arrays.binarySearch(rowTops, rel);
            if (i < 0) i = -i - 2;
            if (i < 0 || i >= flat.size() || flat.get(i).foot) return -1;
        } else {
            i = Math.floorDiv(y - rowY(0), 16);
            if (i < 0 || i >= rows.size()) return -1;
        }
        // A narrow wait block can be reached vertically from a wide resource slot.
        return x >= blockX(i) && (dropping || x < blockX(i) + blockW(i)) ? i : -1;
    }

    private boolean directButton(int i, int x, int y) {
        if (generic) return false;
        Row r = rows.get(i);
        int dx = x - rowX(i), dy = y - rowY(i);
        if (dy < 2 || dy >= 14) return false;
        if (r.k == K.GET || r.k == K.PUT) {
            return dx >= TAG_X + TAG_W - ARROW_W && dx < TAG_X + TAG_W
                    || dx >= itemEnd(i) - ARROW_W && dx < itemEnd(i);
        }
        if (r.k != K.IMP) return false;
        int plus = plusX(r);
        return dx >= plus && dx < plus + 14 || labels(r).size() > 4 && dx >= plus - 18 && dx < plus - 2;
    }

    void cancelGesture() {
        gesture.cancel();
        cancelPalette();
    }

    void press(int x, int y) {
        if (menuRow >= 0 || x >= 329 || x < BOARD_X) {
            gesture.cancel();
            if (!pressPalette(x, y)) click(x, y);
            return;
        }
        if ((textEdit || editRow >= 0) && !finishEdit()) return;
        int i = blockAt(x, y, false);
        if (i < 0) {
            gesture.cancel();
            selected = selectedFlat = -1;
            inform(tr(generic ? flat.isEmpty() ? "help.raw" : "help.complex" : "help"));
        } else if (directButton(i, x, y)) {
            gesture.cancel();
            click(x, y);
        } else {
            gesture.press(i, x, y);
        }
    }

    boolean drag(int x, int y) {
        if (!gesture.active()) return dragPalette(x, y);
        gesture.move(x, y);
        return true;
    }

    boolean release(int x, int y) {
        if (!gesture.active()) return releasePalette(x, y);
        int i = gesture.id();
        switch (gesture.release(x, y, blockAt(x, y, false))) {
            case TOGGLE -> {
                if (generic) selectedFlat = selectedFlat == i ? -1 : i;
                else selected = selected == i ? -1 : i;
                boolean active = (generic ? selectedFlat : selected) >= 0;
                inform(tr(active ? "help.selection" : generic ? "help.complex" : "help"));
            }
            case EDIT -> editBlock(i, x, y);
            case DROP -> moveBlock(i, x, y);
            case NONE -> { }
        }
        return true;
    }

    private void editBlock(int i, int x, int y) {
        if (generic) { click(x, y); return; }
        selected = i;
        // A direct hit chooses the exact field. The rest of the face opens the primary value.
        if (!directButton(i, x, y)) click(x, y);
        if (textEdit || editRow >= 0) return;
        Row r = rows.get(i);
        switch (r.k) {
            case GET, PUT -> openTemplateText(i, "res", r.res, tr("id"));
            case WAIT -> beginNumber(i);
            case IMP -> openTemplateText(i, "tag" + tagPage, labels(r).get(tagPage), tr("import_status", tagPage + 1));
            case LOOP -> openTemplateText(i, "condition", "true", tr("condition"));
        }
    }

    private Drop dropAt(int from, int to, int y) {
        if (to < 0 || from == to) return null;
        Drop drop = Drop.at(y, blockY(to), 16);
        if (generic) {
            String id = flat.get(from).nodeId, target = flat.get(to).nodeId;
            return complexDoc != null && !id.isEmpty() && !target.isEmpty()
                    && complexDoc.canReorder(id, target, drop) ? drop : null;
        }
        int first = firstStatement();
        if (from < first || to < first) return null;
        if (drop == Drop.BEFORE && from + 1 == to || drop == Drop.AFTER && from == to + 1) return null;
        return drop;
    }

    private void moveBlock(int from, int x, int y) {
        int to = blockAt(x, y, true);
        Drop drop = dropAt(from, to, y);
        if (drop == null) { inform(tr("drag_outside")); return; }
        if (generic) {
            String id = flat.get(from).nodeId;
            String before = complexDoc.source();
            if (!complexDoc.reorder(id, flat.get(to).nodeId, drop)) { inform(tr("drag_outside")); return; }
            rememberComplex(before);
            rebuildComplexView();
            for (int i = 0; i < flat.size(); i++) {
                if (id.equals(flat.get(i).nodeId)) { selectedFlat = i; break; }
            }
        } else {
            pushUndo();
            if (drop == Drop.SWAP) {
                java.util.Collections.swap(rows, from, to);
                selected = to;
            } else {
                selected = to + (drop == Drop.AFTER ? 1 : 0) - (from < to ? 1 : 0);
                rows.add(selected, rows.remove(from));
            }
        }
        markChanged();
        inform(tr("moved"));
    }

    private void rememberComplex(String before) {
        complexUndo.push(before);
        if (complexUndo.size() > 64) complexUndo.removeLast();
    }

    /** Activate a control or an explicitly requested field edit. */
    boolean click(int x, int y) {
        if (choose(x, y)) return true;
        if (!inside(x, y, SEC_X, SEC_Y, SEC_W, SEC_H)) return false;
        if (inside(x, y, 330, 35, 17, 16)) {
            cancelText(); editRow = -1;
            doUndo();
            return true;
        }
        if (inside(x, y, 330, 53, 17, 16)) {
            if (!generic && !textEdit && editRow < 0) doDelete();
            return true;
        }
        if (generic) {
            if (x < BOARD_X || x >= 329) return true;
            for (int i = 0; i < flat.size(); i++) {
                Flat r = flat.get(i);
                int top = BOARD_Y + 4 + rowTops[i] - gscroll;
                if (y < top || y >= top + r.h || x < BOARD_X + 8 + r.depth * 11) continue;
                selectedFlat = i;
                if (r.nodeId.isEmpty() || complexDoc == null || !complexDoc.parsed()) {
                    cancelText(); inform(tr("help.structure")); return true;
                }
                openComplexText(r.nodeId, i);
                for (Part part : parts) {
                    if (part.row() != i || x < part.x() || x >= part.x() + part.w()) continue;
                    int index = textFields.indexOf(part.key());
                    if (index > 0) { textIndex = index; startComplexField(r.nodeId); }
                    break;
                }
                if (textEdit) gscroll = Math.max(0, Math.min(rowTops[i], Math.max(gscroll, rowTops[i] + 16 - (BOARD_H - 8))));
                return true;
            }
            return true;
        }
        cancelText();
        editRow = -1;
        for (int i = 0; i < PALETTE.length; i++) {
            if (inside(x, y, 11, PALETTE_Y0 + i * PALETTE_STEP, 63, 17)) { add(PALETTE[i]); return true; }
        }
        int ri = rowIndexAt(x, y);
        if (ri < 0) { selected = -1; inform(tr("help")); return true; }
        Row r = rows.get(ri);
        int rx = rowX(ri), ry = rowY(ri);
        tscroll = Math.max(0, Math.min(ri * 16, Math.max(tscroll, ri * 16 + 16 - (BOARD_H - 8))));
        if (r.k == K.GET || r.k == K.PUT) {
            if (inside(x, y, rx + TAG_X, ry + 2, TAG_W, 12)) {
                if (x >= rx + TAG_X + TAG_W - ARROW_W) openChoices(ri, false);
                else openTemplateText(ri, "tag", r.tag, tr("device"));
                return true;
            }
            if (inside(x, y, rx + AMOUNT_X, ry + 2, amountWidth(ri), 12)) { beginNumber(ri); return true; }
            if (inside(x, y, rx + itemX(ri), ry + 2, itemWidth(ri), 12)) {
                if (x >= rx + itemEnd(ri) - ARROW_W) openChoices(ri, true);
                else openTemplateText(ri, "res", r.res, tr("id"));
                return true;
            }
        } else if (r.k == K.WAIT && inside(x, y, rx + 40, ry + 2, numberWidth(ri), 12)) {
            beginNumber(ri); return true;
        } else if (r.k == K.IMP) {
            List<String> tags = labels(r);
            int plus = rx + plusX(r);
            if (inside(x, y, plus, ry + 2, 14, 12)) {
                openTemplateText(ri, "tagNew", "", tr("new_tag")); return true;
            }
            if (tags.size() > 4 && inside(x, y, plus - 18, ry + 2, 16, 12)) {
                tagPage = tagPage + 4 < tags.size() ? tagPage + 4 : 0;
                inform(tr("page", tagPage + 1, Math.min(tagPage + 4, tags.size()), tags.size()));
                return true;
            }
            for (int j = 0; j < 4 && tagPage + j < Math.max(2, tags.size()); j++) {
                if (!inside(x, y, rx + labelX(j), ry + 2, labelW(j), 12)) continue;
                int tag = tagPage + j;
                openTemplateText(ri, "tag" + tag, tag < tags.size() ? tags.get(tag) : "", tr("import_status", tag + 1));
                return true;
            }
        }
        selected = ri;
        inform(r.k == K.LOOP || r.k == K.IMP ? tr("help.structure") : tr("help.selection"));
        return true;
    }

    private void beginNumber(int i) {
        editRow = i;
        numBuf = "";
        undoSnapshotAtEdit = encode();
        inform(tr("help.number"));
    }

    java.util.List<String> declaredTags() {
        java.util.List<String> out = new ArrayList<>();
        for (Row r : rows) if (r.k == K.IMP) for (String tg : r.tags.split(",", -1)) { String z = tg.strip(); if (!z.isEmpty() && !out.contains(z)) out.add(z); }
        return out;
    }
    boolean pressPalette(int x, int y) {
        if (generic || menuRow >= 0) return false;
        for (int i = 0; i < PALETTE.length; i++) {
            if (!inside(x, y, 11, PALETTE_Y0 + i * PALETTE_STEP, 63, 17)) continue;
            if (!finishEdit()) return true;
            palettePress = i;
            pressX = x;
            pressY = y;
            return true;
        }
        return false;
    }

    private void cancelPalette() {
        palettePress = -1;
        paletteDrag = false;
    }

    boolean dragPalette(int x, int y) {
        if (palettePress < 0) return false;
        if (Math.abs(x - pressX) >= 3 || Math.abs(y - pressY) >= 3) paletteDrag = true;
        return true;
    }

    boolean releasePalette(int x, int y) {
        if (!dragPalette(x, y)) return false;
        int i = palettePress;
        K kind = PALETTE[i];
        int at = paletteDrag ? insertionSlot(x, y, kind) : rows.size();
        boolean click = inside(x, y, 11, PALETTE_Y0 + i * PALETTE_STEP, 63, 17);
        boolean insert = paletteDrag && at >= 0;
        boolean append = !paletteDrag && click;
        cancelPalette();
        if (insert || append) add(kind, at);
        return true;
    }

    private int firstStatement() {
        int i = 0;
        while (i < rows.size() && (rows.get(i).k == K.IMP || rows.get(i).k == K.LOOP)) i++;
        return i;
    }

    /** A drop and its preview always use the same program boundary. */
    private int insertionSlot(int x, int y, K kind) {
        if (!inside(x, y, BOARD_X, BOARD_Y, 329 - BOARD_X, BOARD_H)) return -1;
        int first = firstStatement();
        boolean imported = first > 0 && rows.get(0).k == K.IMP;
        if (kind == K.IMP) return !imported && rowY(0) >= BOARD_Y ? 0 : -1;
        if (kind == K.LOOP) return first == (imported ? 1 : 0) && rowY(first) >= BOARD_Y ? first : -1;
        if ((kind == K.GET || kind == K.PUT) && !imported) return -1;
        int slot = Math.clamp(Math.floorDiv(y - rowY(0) + 8, 16), first, rows.size());
        if (rowY(slot) < BOARD_Y && slot < rows.size()) slot++;
        if (rowY(slot) >= BOARD_Y + BOARD_H && slot > first) slot--;
        return slot;
    }

    void add(K k) { add(k, rows.size()); }

    private void add(K k, int position) {
        if ((k == K.IMP || k == K.LOOP) && rows.stream().anyMatch(r -> r.k == k)) { warn(tr("unique", tr(k == K.IMP ? "palette.tags" : "palette.loop"))); return; }
        if ((k == K.GET || k == K.PUT) && declaredTags().isEmpty()) { warn(tr("no_tags")); return; }
        Row nr = new Row(k);
        if (k == K.GET || k == K.PUT) { java.util.List<String> dts = declaredTags(); nr.tag = (k == K.PUT && dts.size() > 1) ? dts.get(1) : dts.get(0); }
        java.util.List<Row> test = new ArrayList<>(rows);
        int at;
        if (k == K.IMP) at = 0;
        else if (k == K.LOOP) at = (!test.isEmpty() && test.get(0).k == K.IMP) ? 1 : 0;
        else at = Math.clamp(position, firstStatement(), test.size());
        test.add(at, nr);
        if (templateSource(test).length() > 65536) { warn(tr("limit.add")); return; }
        pushUndo();
        rows.add(at, nr);
        selected = at;
        editRow = -1;
        int bottom = (at + 1) * 16 + (at + 1 == rows.size() ? 5 : 0);
        tscroll = Math.max(0, Math.min(at * 16, Math.max(tscroll, bottom - (BOARD_H - 8))));
        markChanged();
        inform(tr("added"));
    }
    void doUndo() {
        if (generic) { undoComplex(); return; }
        if (undo.isEmpty()) { inform(tr("empty_undo")); return; }
        tagPage = 0; decode(undo.pop()); selected = -1; editRow = -1; markChanged(); inform(tr("undone"));
    }
    void doDelete() {
        if (selected < 0 || selected >= rows.size()) { warn(tr("select_first")); return; }
        if (rows.get(selected).k == K.IMP || rows.get(selected).k == K.LOOP) { warn(tr("protected")); return; }
        pushUndo(); rows.remove(selected); selected = -1; editRow = -1; markChanged(); inform(tr("deleted"));
    }
    public boolean keyPressed(int keyCode, int modifiers) {
        if (gesture.active()) { gesture.cancel(); return true; }
        gesture.cancel();
        if (palettePress >= 0) {
            if (keyCode == 256) cancelPalette();
            return true;
        }
        boolean ctrl0 = (modifiers & 2) != 0;
        if (menuRow >= 0) {
            if (keyCode == 256) escape();
            if (keyCode == 264 || keyCode == 265) scroll(keyCode == 264 ? -1 : 1);
            return true;
        }
        if (textEdit) {
            if (keyCode == 256) { cancelText(); inform(tr("cancel")); return true; }
            if (keyCode == 257 || keyCode == 335) { commitText(); return true; }
            if (ctrl0 && keyCode == 65) { textAll = true; return true; }
            if (ctrl0 && keyCode == 90) { cancelText(); doUndo(); return true; }
            if (keyCode == 258 && generic && textFields.size() > 1) {
                int next = Math.floorMod(textIndex + ((modifiers & 1) != 0 ? -1 : 1), textFields.size());
                commitText();
                if (!textEdit) { textIndex = next; startComplexField(textNodeId); }
                return true;
            }
            if (keyCode == 259 || keyCode == 261) {
                if (textAll) { textBuf = ""; textAll = false; caret = 0; }
                else if (keyCode == 259 && caret > 0) {
                    int previous = textBuf.offsetByCodePoints(caret, -1);
                    textBuf = textBuf.substring(0, previous) + textBuf.substring(caret);
                    caret = previous;
                } else if (keyCode == 261 && caret < textBuf.length()) {
                    textBuf = textBuf.substring(0, caret) + textBuf.substring(textBuf.offsetByCodePoints(caret, 1));
                }
                return true;
            }
            if (keyCode == 263 || keyCode == 262 || keyCode == 268 || keyCode == 269) {
                if (keyCode == 268 || textAll && keyCode == 263) caret = 0;
                else if (keyCode == 269 || textAll && keyCode == 262) caret = textBuf.length();
                else if (keyCode == 263 && caret > 0) caret = textBuf.offsetByCodePoints(caret, -1);
                else if (keyCode == 262 && caret < textBuf.length()) caret = textBuf.offsetByCodePoints(caret, 1);
                textAll = false;
            }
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
            if (keyCode >= 48 && keyCode <= 57 || keyCode >= 320 && keyCode <= 329) {
                // Retain one overflow digit. Truncating to ten digits can silently commit a different number.
                if (numBuf.length() <= 10) numBuf += (char) ('0' + keyCode - (keyCode >= 320 ? 320 : 48));
                if (numBuf.length() > 10 || Long.parseLong(numBuf) > Integer.MAX_VALUE) warn(tr("range"));
                else inform(tr("help.number"));
                return true;
            }
            if (keyCode == 259) {
                if (!numBuf.isEmpty()) numBuf = numBuf.substring(0, numBuf.length() - 1);
                if (numBuf.isEmpty() || Long.parseLong(numBuf) <= Integer.MAX_VALUE) inform(tr("help.number"));
                return true;
            }
            if (keyCode == 257 || keyCode == 335) { commitNumber(); return true; }
            if (keyCode == 256) { editRow = -1; numBuf = ""; inform(tr("number_cancel")); return true; }
            return true;
        }
        if (ctrl && keyCode == 90) { doUndo(); return true; }
        if (keyCode == 261 || keyCode == 259) { doDelete(); return true; }
        return false;
    }
    void commitNumber() {
        long parsed = numBuf.isEmpty() ? 0 : Long.parseLong(numBuf);
        if (numBuf.length() > 10 || parsed < 1 || parsed > Integer.MAX_VALUE) {
            warn(tr("range"));
            return;
        }
        Row row = rows.get(editRow);
        int old = row.n;
        if (old != parsed) {
            row.n = (int) parsed;
            if (source().length() > MAX_TEXT) {
                row.n = old;
                warn(tr("limit"));
                return;
            }
            pushSpecific(undoSnapshotAtEdit);
            markChanged();
        }
        inform(old == parsed ? tr("unchanged") : tr("number_updated"));
        editRow = -1;
        numBuf = "";
    }

    /** The user can change pages without losing a valid draft or hiding a validation error. */
    boolean finishEdit() {
        cancelGesture();
        closeChoices();
        if (textEdit) commitText();
        if (editRow >= 0) {
            if (numBuf.isEmpty()) editRow = -1;
            else commitNumber();
        }
        return !textEdit && editRow < 0;
    }

    public boolean isTextEditing() { return textEdit; }
    void cancelText() { textEdit = false; textAll = false; textBuf = ""; textKey = ""; textNodeId = ""; textFields.clear(); textIndex = 0; textFlatIndex = -1; }
    public boolean charTypedChar(char cp) {
        return textEdit && cp >= 32 && cp != 127 && insertText(String.valueOf(cp));
    }

    public boolean pasteText(String s) {
        if (!textEdit || s == null) return false;
        return insertText(s.replaceAll("[\\p{Cntrl}]", " "));
    }

    private boolean insertText(String s) {
        if ((textAll ? 0L : textBuf.length()) + s.length() > MAX_TEXT) {
            warn(tr("limit"));
            return true;
        }
        if (textAll) { textBuf = ""; textAll = false; caret = 0; }
        textBuf = textBuf.substring(0, caret) + s + textBuf.substring(caret);
        caret += s.length();
        return true;
    }

    void openTemplateText(int ri, String key, String value, String title) {
        cancelText();
        editRow = -1;
        if (ri < 0 || ri >= rows.size()) return;
        textEdit = true;
        textAll = true;
        textRow = ri;
        textKey = key;
        textTitle = title;
        textBuf = value == null ? "" : value;
        caret = textBuf.length();
        selected = ri;
        undoSnapshotAtEdit = source();
        inform(tr("edit", title));
    }

    java.util.List<String> fieldPaths(VisualAst.Node n) { java.util.List<String> out = new ArrayList<>(); if (n instanceof NativeImport) out.add("tags"); else if (n instanceof NativeName) out.add("value"); else if (n instanceof NativeFunc) out.add("name"); else if (n instanceof NativeIf || n instanceof NativeWhile) out.add("condition"); else if (n instanceof NativeTransfer) { out.add("selector"); out.add("dest"); out.add("amount"); out.add("face"); } else if (n instanceof NativeTimed) { out.add("value"); out.add("unit"); out.add("tag"); } else if (n instanceof NativeInteract) { out.add("target"); out.add("face"); out.add("usingItem"); out.add("usingContainer"); out.add("holding"); } else if (n instanceof NativeCall) out.add("name"); else if (n instanceof SfmName) out.add("name"); else if (n instanceof SfmTrigger) { out.add("interval"); out.add("unit"); out.add("offset"); } else if (n instanceof SfmRoute) { out.add("resources[0].selector"); out.add("destinations"); out.add("side"); out.add("exclusions"); } else if (n instanceof SfmForget) out.add("labels"); else if (n instanceof SfmIf si) { for (int i = 0; i < si.branches.size(); i++) out.add("cond[" + i + "]"); } return out; }
    private String fieldTitle(String key) {
        return switch (key) {
            case "selector", "resources[0].selector", "usingItem", "res" -> tr("id");
            case "amount" -> tr("quantity");
            case "tag", "dest", "destinations", "labels" -> tr("device");
            case "tags" -> tr("palette.tags");
            case "face", "side" -> tr("side");
            case "condition" -> tr("condition");
            case "name" -> tr("name");
            case "target" -> tr("destination");
            case "value" -> tr("value");
            case "unit" -> tr("unit");
            case "interval" -> tr("interval");
            case "offset" -> tr("offset");
            case "usingContainer" -> tr("container");
            case "holding" -> tr("held");
            case "exclusions" -> tr("exclude");
            default -> key.startsWith("cond[") ? tr("condition") : key;
        };
    }

    void startComplexField(String nodeId) {
        VisualAst.Node n = complexDoc.findNode(nodeId);
        if (n == null || textIndex >= textFields.size()) { cancelText(); return; }
        textEdit = true;
        textAll = true;
        textKey = textFields.get(textIndex);
        textBuf = complexDoc.fieldText(n, textKey);
        caret = textBuf.length();
        textTitle = fieldTitle(textKey);
        inform(tr(textFields.size() > 1 ? "edit_tab" : "edit", textTitle));
    }

    void openComplexText(String nodeId, int flatIndex) { if (complexDoc == null || !complexDoc.parsed()) { warn(tr("unparsed")); return; } VisualAst.Node n = complexDoc.findNode(nodeId); if (n == null) { warn(tr("missing")); return; } java.util.List<String> fs = fieldPaths(n); if (fs.isEmpty()) { cancelText(); warn(tr("no_fields")); return; } cancelText(); textNodeId = nodeId; textFields = fs; textIndex = 0; textFlatIndex = flatIndex; startComplexField(nodeId); }
    void rebuildComplexView() { parts.clear(); flat.clear(); if (complexDoc != null && complexDoc.parsed()) for (VisualAst.Node n : complexDoc.rootNodes()) flatten(n, 0); reindex(); selectedFlat = -1; gscroll = Math.max(0, Math.min(gscroll, Math.max(0, totalH - (BOARD_H - 8)))); }
    private void commitLoopCondition(String original, String value) {
        if (value.equals("true")) { cancelText(); inform(tr("unchanged")); return; }
        try {
            VisualDocument doc = VisualDocument.parse(original);
            var loop = doc.rootNodes().get(textRow);
            if (!(loop instanceof NativeWhile) || !doc.setField(loop.id, "condition", value)) {
                warn(tr("unparsed"));
                return;
            }
            // A non-constant condition needs the full AST view. Retain the template's undo history.
            complexUndo.addAll(undo);
            rememberComplex(original);
            cancelText();
            loadGeneric(doc.source());
            markChanged();
            inform(tr("updated", tr("condition")));
        } catch (RuntimeException ex) {
            warn(tr("failed", ex.getMessage()));
            textAll = true;
        }
    }

    void undoComplex() {
        if (complexUndo.isEmpty()) { inform(tr("no_param_undo")); return; }
        String previous = complexUndo.peek();
        VisualDocument restored = VisualDocument.parse(previous);
        if (!restored.parsed()) { warn(tr("undo_failed")); return; }
        complexUndo.pop();
        if (parseCanonicalTemplate(previous, new ArrayList<>())) {
            var history = new ArrayDeque<>(complexUndo);
            loadFromSource(previous);
            undo.addAll(history);
        } else {
            complexDoc = restored;
            rebuildComplexView();
        }
        markChanged();
        inform(tr("undone"));
    }
    void commitComplexText() {
        String value = textBuf.strip();
        String before = complexDoc.source();
        try {
            var node = complexDoc.findNode(textNodeId);
            if (node != null && textBuf.equals(complexDoc.fieldText(node, textKey))) {
                textEdit = false;
                textAll = false;
                inform(tr("unchanged"));
                return;
            }
            complexDoc.setField(textNodeId, textKey, value);
            if (complexDoc.source().length() > MAX_TEXT) throw new IllegalArgumentException(tr("limit.short"));
            if (!complexDoc.source().equals(before)) {
                rememberComplex(before);
                rebuildComplexView();
                markChanged();
            }
            inform(tr("updated", textTitle));
            textEdit = false;
            textAll = false;
        } catch (RuntimeException ex) {
            if (!before.equals(complexDoc.source())) {
                complexDoc = VisualDocument.parse(before);
                rebuildComplexView();
                cancelText();
            }
            warn(tr("failed", ex.getMessage()));
            textAll = true;
        }
    }

    void commitText() {
        if (generic) { commitComplexText(); return; }
        if (textRow < 0 || textRow >= rows.size()) { cancelText(); return; }
        Row r = rows.get(textRow);
        String value = textBuf.strip();
        if (value.isEmpty()) { warn(tr("empty")); textAll = true; return; }
        String original = source();
        if (textKey.equals("condition")) { commitLoopCondition(original, value); return; }
        String oldResource = r.res, oldTag = r.tag, oldLabels = r.tags;
        if (textKey.equals("res")) {
            if (value.chars().anyMatch(Character::isWhitespace)) {
                warn(tr("invalid_id")); textAll = true; return;
            }
            r.res = value;
        } else if (textKey.equals("tag")) {
            if (!declaredTags().contains(value)) {
                warn(tr("undeclared", value)); textAll = true; return;
            }
            r.tag = value;
        } else {
            if (!value.matches("[A-Za-z0-9_.:-]+")) {
                warn(tr("tag_rule")); textAll = true; return;
            }
            List<String> parts = new ArrayList<>(labels(r));
            int index = textKey.equals("tagNew") ? parts.size() : Integer.parseInt(textKey.substring(3));
            if (parts.contains(value) && parts.indexOf(value) != index) {
                warn(tr("duplicate", value)); textAll = true; return;
            }
            if (index < parts.size()) {
                String previous = parts.get(index);
                for (Row other : rows) {
                    if ((other.k == K.GET || other.k == K.PUT) && previous.equals(other.tag) && !value.equals(previous)) {
                        warn(tr("referenced", previous)); textAll = true; return;
                    }
                }
                if (!previous.equals(value)) parts.set(index, value);
                else { textEdit = false; inform(tr("unchanged")); return; }
            } else parts.add(value);
            r.tags = String.join(",", parts);
        }
        String updated = source();
        if (updated.length() > MAX_TEXT) {
            r.res = oldResource; r.tag = oldTag; r.tags = oldLabels;
            warn(tr("limit")); textAll = true; return;
        }
        if (!updated.equals(original)) {
            pushSpecific(original);
            if (textKey.equals("tagNew")) tagPage = (labels(r).size() - 1) / 4 * 4;
            markChanged();
            inform(textKey.equals("tagNew") ? tr("tag_added", value) : tr("updated", textTitle));
        } else inform(tr("unchanged"));
        textEdit = false;
        textAll = false;
    }

    public boolean escape() {
        if (gesture.active()) { gesture.cancel(); return true; }
        gesture.cancel();
        if (palettePress >= 0) { cancelPalette(); return true; }
        if (menuRow >= 0) { closeChoices(); inform(tr("help")); return true; }
        if (textEdit) { cancelText(); inform(tr("cancel")); return true; }
        if (editRow >= 0) { editRow = -1; numBuf = ""; inform(tr("number_cancel")); return true; }
        return false;
    }

    private void labelField(GuiGraphics g, Font f, int x, int y, int w, String text, boolean arrow, boolean hot) {
        VisualUiTheme.drawAeFieldWell(g, x, y, w, 12, hot, false, arrow);
        int inside = w - (arrow ? ARROW_W : 0);
        String shown = VisualUiTheme.clipEllipsis(f, text, inside - 4);
        int pad = arrow ? 3 : Math.max(2, (inside - f.width(shown) + 1) / 2);
        g.drawString(f, shown, x + pad, y + 2, VisualUiTheme.INK_TEXT, false);
        if (hot) hoverHint = tr(arrow ? "tag_choice" : "tag_hint", text);
    }

    private void numberField(GuiGraphics g, Font f, int x, int y, int w, int i, boolean hot) {
        boolean editing = editRow == i;
        int rim = editing ? (messageError ? VisualUiTheme.INK_ERR : 0xFF366ABC) : hot ? 0xFF6291B9 : 0xFF9295A4;
        VisualUiTheme.drawGaugePill(g, x, y, w, 12, hot || editing ? VisualUiTheme.AE_SLOT_HOVER : VisualUiTheme.AE_SLOT_BG, rim, false);
        String value = editing ? numBuf : Integer.toString(rows.get(i).n);
        int width = f.width(value);
        int tx = x + (w - width + 1) / 2;
        g.drawString(f, value, tx, y + 2, VisualUiTheme.INK_TEXT, false);
        if (editing) g.fill(tx + width, y + 2, tx + width + 1, y + 10, 0xFF315D99);
        else if (hot) hoverHint = tr("number_hint");
    }

    private void booleanField(GuiGraphics g, Font f, int x, int y, int w, String value, boolean hot) {
        VisualUiTheme.drawHexBox(g, x, y, w, 12, hot ? 0xFFEAFCF5 : 0xFFDFF2EA, 0xFF437E70, 0xFFF4FFFB);
        String shown = VisualUiTheme.conditionLabel(f, value, w - 12);
        g.drawString(f, shown, x + (w - f.width(shown) + 1) / 2, y + 2, 0xFF204E47, false);
    }

    private ItemStack displayItem(String value) {
        if (value == null || value.isEmpty()) return ItemStack.EMPTY;
        var idx = ensureItemIndex();
        var family = idx.resolve(value);
        if (!family.hasIcon() || family.members().isEmpty()) return ItemStack.EMPTY;
        int index = (int) ((rotationClock / 2500L) % family.members().size());
        return idx.stackFor(family.members().get(index));
    }

    private void advanceClock(boolean paused) {
        long now = System.nanoTime();
        if (lastRotationNanos != 0 && !paused) rotationClock += (now - lastRotationNanos) / 1000000L;
        lastRotationNanos = now;
    }

    void drawActionRail(GuiGraphics g, int bx, int by, int mx, int my) {
        boolean canUndo = generic ? !complexUndo.isEmpty() : !undo.isEmpty();
        boolean canDelete = !generic && !textEdit && editRow < 0 && selected >= 0 && selected < rows.size()
                && rows.get(selected).k != K.IMP && rows.get(selected).k != K.LOOP;
        for (int i = 0; i < 2; i++) {
            int x = bx + 330, y = by + (i == 0 ? 35 : 53), w = 17, h = 16;
            boolean enabled = i == 0 ? canUndo : canDelete;
            boolean hov = enabled && inside(mx, my, x, y, w, h);
            VisualUiTheme.drawAeButton(g, x, y, w, h, 0, enabled, hov, false, false);
            if (hov) hoverHint = i == 0 ? tr("undo_hint") : tr("delete_hint");
            int iconColor = !enabled ? 0xFF74788E : (i == 1 && hov ? VisualUiTheme.INK_ERR : VisualUiTheme.INK_TEXT);
            VisualUiTheme.drawGlyph(g, i == 0 ? "undo" : "del", x + 3, y + 3, iconColor);
        }
    }
    void drawFooter(GuiGraphics g, int bx, int by, Font f) {
        int fx = bx + FOOT_X, fy = by + FOOT_Y;
        g.fill(fx, fy, fx + FOOT_W, fy + FOOT_H, VisualUiTheme.AE_PANEL);
        if (sourceCounter == null) sourceCounter = source().length() + "/" + MAX_TEXT;
        String count = sourceCounter;
        int cw = f.width(count);
        int msgMaxW = Math.max(20, FOOT_W - cw - 10);
        String hint = !textEdit && editRow < 0 && !hoverHint.isEmpty() ? hoverHint : message;
        int msgColor = messageError && hint.equals(message) ? VisualUiTheme.INK_ERR
                : textEdit || editRow >= 0 ? 0xFF2B4E85 : VisualUiTheme.INK_TEXT;
        g.drawString(f, VisualUiTheme.clipEllipsis(f, hint, msgMaxW), fx + 1, fy + 2, msgColor, false);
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
            VisualUiTheme.drawTrayKey(g, x, y, w, h, enabled, hov, palettePress == i);
            if (!enabled && inside(mx, my, x, y, w, h)) hoverHint = tr("help.structure");
            if (hov) hoverHint = tr("add_hint", tr(PAL_LABEL[i]));
            VisualUiTheme.drawGlyph(g, PAL_GLYPH[i], x + 6, y + 3, enabled ? KIND_INK[i] : 0xFF8A8EA2);
            g.drawString(f, tr(PAL_LABEL[i]), x + 21, y + 4, enabled ? 0xFF373849 : VisualUiTheme.INK_MUTED, false);
        }
    }
    void drawWorkspaceShell(GuiGraphics g, int bx, int by) {
        VisualUiTheme.drawAeWell(g, bx + SEC_X - 1, by + SEC_Y - 1, SEC_W + 2, SEC_H + 2, VisualUiTheme.CANVAS_BG);
        VisualUiTheme.drawCanvasGrid(g, bx + BOARD_X, by + BOARD_Y, BOARD_W, BOARD_H);
    }

    public boolean scroll(double delta) {
        if (!gesture.dragging()) gesture.cancel();
        if (menuRow >= 0) {
            menuTop = Math.clamp(menuTop - (int) Math.signum(delta), 0, choices.size() - menuCount);
            return true;
        }
        if (textEdit || editRow >= 0) return true;
        if (!generic) { int total = rows.size() * 16 + (rows.stream().anyMatch(r -> r.k == K.LOOP) ? 5 : 0); int max = Math.max(0, total - (BOARD_H - 8)); tscroll = Math.max(0, Math.min(max, tscroll + (int) Math.round(-delta * 36))); selected = -1; return true; } int max = Math.max(0, totalH - (BOARD_H - 8)); gscroll = Math.max(0, Math.min(max, gscroll + (int) Math.round(-delta * 36))); selectedFlat = -1; return true; }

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
        parts.clear();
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
                if (y1 > y0) { g.fill(hx, y0, hx + 11, y1, 0xFFD8C7A9); g.fill(hx, y0, hx + 3, y1, r.ink); g.fill(hx + 10, y0, hx + 11, y1, 0xFFBEA374); }
            }
            // Pass 1: bodies only. Every row advances by exactly 16px; every solid tail foot advances by exactly 5px.
            for (int i = 0; i < flat.size(); i++) {
                Flat r = flat.get(i); int ry = clipY + 4 + rowTops[i] - gscroll;
                if (ry >= clipB) break;
                if (ry + r.h <= clipY) continue;
                int rx = clipX + 8 + r.depth * 11;
                if (r.foot) {
                    g.fill(rx, ry, rx + 103, ry + 5, 0xFFD8C7A9); g.fill(rx, ry, rx + 3, ry + 5, r.ink);
                    g.fill(rx + 3, ry + 4, rx + 103, ry + 5, 0xFF987645);
                    if (i == selectedFlat) VisualUiTheme.outline(g, rx, ry, 103, 5, VisualUiTheme.FOCUS_ACCENT);
                    continue;
                }
                int fill = r.fill;
                String txt = r.summary.isEmpty() ? r.label : r.label + "  " + r.summary;
                int maxW = Math.max(48, (bx + 328) - rx);
                boolean hasChips = !r.badge1.isEmpty() || !r.chipA.isEmpty() || !r.chipB.isEmpty();
                int estW = hasChips ? (24 + f.width(r.label)
                        + (!r.badge1.isEmpty() ? f.width(r.badge1) + 10 : 0)
                        + (!r.chipA.isEmpty() ? f.width(r.chipA) + (r.resIconKey.isEmpty() ? 10 : 22) : 0)
                        + (!r.arrowSym.isEmpty() ? f.width(r.arrowSym) + 6 : 0)
                        + (!r.chipB.isEmpty() ? f.width(r.chipB) + 10 : 0) + 6) : (44 + f.width(txt));
                boolean editing = textEdit && textFlatIndex == i;
                int w = editing ? maxW : Math.min(maxW, Math.max(r.spanEnd > i ? 103 : 68, estW));
                r.width = w;
                if (ry + 16 >= clipY && ry <= clipB) {
                    drawBody(g, rx, ry, w, fill, r.ink, r.icon, i == selectedFlat || editing);
                    int rightEdge = rx + w - 3;
                    int cx = rx + 18;
                    if (editing) {
                        drawInline(g, f, rx, ry, w, r.label);
                    } else if (!hasChips) {
                        String drawn = VisualUiTheme.clipEllipsis(f, r.label, rightEdge - cx);
                        g.drawString(f, drawn, cx, ry + 4, VisualUiTheme.INK_TEXT, false);
                    } else {
                        String lbl = VisualUiTheme.clipEllipsis(f, r.label, Math.max(8, rightEdge - cx));
                        g.drawString(f, lbl, cx, ry + 4, VisualUiTheme.INK_TEXT, false);
                        cx += f.width(lbl) + 4;
                        var node = r.nodeId.isEmpty() ? null : complexDoc.findNode(r.nodeId);
                        boolean transfer = node instanceof NativeTransfer || node instanceof SfmRoute;
                        boolean logic = node instanceof NativeWhile || node instanceof NativeIf || node instanceof SfmIf;
                        if (!r.badge1.isEmpty() && cx + 14 < rightEdge) {
                            int bw = Math.min(Math.max(18, f.width(r.badge1) + 8), rightEdge - cx);
                            boolean hot = inside(mx, my, cx, ry + 2, bw, 12);
                            int bc = VisualUiTheme.darken(r.ink, hot ? 0.03f : 0.15f);
                            VisualUiTheme.drawGaugePill(g, cx, ry + 2, bw, 12, bc, VisualUiTheme.darken(bc, 0.2f), false);
                            String badge = VisualUiTheme.clipEllipsis(f, r.badge1, bw - 6);
                            g.drawString(f, badge, cx + (bw - f.width(badge) + 1) / 2, ry + 4, VisualUiTheme.INK_LIGHT, false);
                            parts.add(new Part(i, cx - bx, bw, node instanceof NativeTimed ? "tag" : "amount"));
                            cx += bw + 3;
                        }
                        if (!r.chipA.isEmpty() && cx + 18 < rightEdge) {
                            ItemStack stack = transfer ? displayItem(r.resIconKey) : ItemStack.EMPTY;
                            int tail = r.chipB.isEmpty() ? 0 : Math.min(54, f.width(r.chipB) + 6) + f.width(r.arrowSym) + 9;
                            int need = f.width(r.chipA) + (logic ? 13 : stack.isEmpty() ? 7 : 18);
                            int free = rightEdge - cx;
                            int cw = Math.min(Math.max(22, need), Math.min(free, Math.max(22, free - tail)));
                            boolean hot = inside(mx, my, cx, ry + 2, cw, 12);
                            if (hot && !stack.isEmpty()) resHover = true;
                            if (logic) {
                                booleanField(g, f, cx, ry + 2, cw, r.chipA, hot);
                            } else {
                                VisualUiTheme.drawAeFieldWell(g, cx, ry + 2, cw, 12, hot, false, false);
                                int tx = cx + 3;
                                if (!stack.isEmpty() && cw >= 22) {
                                    VisualUiTheme.drawMiniItemSlot(g, stack, cx + 1, ry + 3);
                                    tx = cx + 14;
                                }
                                int space = Math.max(4, cx + cw - tx - 2);
                                String shown = transfer ? VisualUiTheme.resourceLabel(f, r.chipA, space) : VisualUiTheme.clipEllipsis(f, r.chipA, space);
                                g.drawString(f, shown, tx, ry + 4, VisualUiTheme.INK_TEXT, false);
                            }
                            String key = node instanceof SfmRoute ? "resources[0].selector" : transfer ? "selector" : "";
                            parts.add(new Part(i, cx - bx, cw, key));
                            if (hot) hoverHint = r.chipA;
                            cx += cw + 3;
                        }
                        if (!r.arrowSym.isEmpty() && cx + 8 < rightEdge) {
                            g.drawString(f, r.arrowSym, cx, ry + 4, VisualUiTheme.darken(r.ink, 0.12f), false);
                            cx += f.width(r.arrowSym) + 3;
                        }
                        if (!r.chipB.isEmpty() && cx + 14 < rightEdge) {
                            int bw = Math.min(Math.max(16, f.width(r.chipB) + 6), rightEdge - cx);
                            boolean hot = inside(mx, my, cx, ry + 2, bw, 12);
                            VisualUiTheme.drawAeFieldWell(g, cx, ry + 2, bw, 12, hot, false, false);
                            g.drawString(f, VisualUiTheme.clipEllipsis(f, r.chipB, bw - 5), cx + 3, ry + 4, VisualUiTheme.INK_TEXT, false);
                            parts.add(new Part(i, cx - bx, bw, node instanceof SfmRoute ? "destinations" : transfer ? "dest" : "usingItem"));
                            if (hot) hoverHint = r.chipB;
                        }
                    }
                    if (hoverHint.isEmpty() && !textEdit && inside(mx, my, rx, ry, w, r.h)) hoverHint = txt;
                }
            }
            // Draw the seam on top of both surfaces. Do not measure or paint offscreen rows.
            for (int i = 0; i < flat.size(); i++) {
                int seam = clipY + 4 + rowTops[i + 1] - gscroll;
                if (seam > clipB) break;
                if (seam + 2 <= clipY) continue;
                Flat r = flat.get(i);
                Flat next = i + 1 < flat.size() ? flat.get(i + 1) : null;
                boolean inside = next != null && !next.foot && next.depth == r.depth + 1;
                int axis = clipX + 8 + (r.depth + (inside ? 1 : 0)) * 11;
                if (next != null) drawSeamSocket(g, axis, seam, r.fill);
                drawSeamTongue(g, axis, seam, r.fill);
            }
        } finally { g.disableScissor(); }
        advanceClock(resHover || textEdit);
        int max = Math.max(0, totalH - (BOARD_H - 8));
        if (max > 0) VisualUiTheme.drawAeScrollbar(g, bx + BOARD_X + BOARD_W - 6, by + BOARD_Y + 3, BOARD_H - 6, gscroll, max, BOARD_H - 8, totalH);
        drawActionRail(g, bx, by, mx, my);
        drawBlockDrag(g, f, bx, by, mx, my);
        drawFooter(g, bx, by, f);
    }

    // Inline focus replaces only this row's fields. The name, neighbors and connecting pegs remain visible.
    private void drawInline(GuiGraphics g, Font f, int rx, int ry, int rw, String label) {
        int nameX = rx + 18;
        String name = VisualUiTheme.clipEllipsis(f, label, Math.min(60, rw - 65));
        g.drawString(f, name, nameX, ry + 4, VisualUiTheme.INK_TEXT, false);
        int x = nameX + f.width(name) + 4;
        int w = rx + rw - x - 3;
        int y = ry + 2, available = w - 7;
        VisualUiTheme.drawAeFieldWell(g, x, y, w, 12, false, true, false);
        int cursor = Math.min(caret, textBuf.length());
        String left = textBuf.substring(0, cursor);
        if (f.width(left) > available) {
            left = "…" + f.plainSubstrByWidth(left, Math.max(1, available - f.width("…")), true);
        }
        int leftW = f.width(left);
        String shown = left + f.plainSubstrByWidth(textBuf.substring(cursor), Math.max(0, available - leftW));
        if (textAll && !shown.isEmpty()) {
            g.fill(x + 2, y + 1, x + 4 + f.width(shown), y + 11, VisualUiTheme.AE_SELECTION);
        }
        g.drawString(f, shown, x + 3, y + 2, 0xFF14192B, false);
        if (!textAll || shown.isEmpty()) {
            g.fill(x + 3 + leftW, y + 2, x + 4 + leftW, y + 10, 0xFF2E66B8);
        }
    }

    private void drawChoices(GuiGraphics g, Font f, int bx, int by, int mx, int my) {
        if (menuRow < 0) return;
        hoverHint = "";
        int x = bx + menuX, y = by + menuY;
        int h = menuCount * OPTION_H + 4;
        VisualUiTheme.drawAePanel(g, x, y, menuW, h, VisualUiTheme.AE_SLOT_BG);
        Row row = rows.get(menuRow);
        for (int i = 0; i < menuCount; i++) {
            String value = choices.get(menuTop + i);
            boolean active = value.equals(menuItem ? row.res : row.tag);
            int top = y + 2 + i * OPTION_H;
            boolean hot = inside(mx, my, x, top, menuW, OPTION_H);
            if (hot || active) g.fill(x + 2, top, x + menuW - 2, top + OPTION_H,
                    hot ? VisualUiTheme.AE_SELECTION : 0xFFE1E6F4);
            if (active) g.fill(x + 2, top, x + 4, top + OPTION_H, VisualUiTheme.FOCUS_ACCENT);
            if (hot) hoverHint = value;
            String shown = VisualUiTheme.clipEllipsis(f, value, menuW - 14);
            g.drawString(f, shown, x + 6, top + 2, VisualUiTheme.INK_TEXT, false);
        }
        if (choices.size() > menuCount) {
            VisualUiTheme.drawAeScrollbar(g, x + menuW - 7, y + 2, h - 4, menuTop,
                    choices.size() - menuCount, menuCount, choices.size());
        }
    }

    private void drawBody(GuiGraphics g, int x, int y, int w, int fill, int ink, String glyph, boolean focus) {
        g.fill(x, y, x + w, y + 16, fill);
        g.fill(x, y, x + 3, y + 16, ink);
        g.fill(x, y, x + 3, y + 1, VisualUiTheme.lighten(ink, 0.26f));
        g.fill(x, y + 15, x + 3, y + 16, VisualUiTheme.darken(ink, 0.18f));
        g.fill(x + 3, y, x + w, y + 1, VisualUiTheme.lighten(fill, 0.34f));
        g.fill(x + 3, y + 15, x + w, y + 16, VisualUiTheme.darken(fill, 0.27f));
        g.fill(x + w - 1, y + 1, x + w, y + 15, VisualUiTheme.darken(fill, 0.19f));
        if (focus) {
            g.fill(x, y, x + 3, y + 16, 0xFF3263A9);
            g.fill(x + 1, y + 2, x + 2, y + 14, 0xFFBBE5FF);
            g.fill(x + 3, y, x + w, y + 1, VisualUiTheme.FOCUS_ACCENT);
            g.fill(x + 3, y + 15, x + w, y + 16, 0xFF3263A9);
            g.fill(x + w - 1, y, x + w, y + 16, 0xFF3263A9);
        }
        VisualUiTheme.drawGlyph(g, glyph, x + 5, y + 3, VisualUiTheme.INK_TEXT);
    }

    private int ghostX(int origin, int mouse, int width) {
        return Math.clamp(mouse + 6, origin + BOARD_X + 2, origin + 326 - width);
    }

    private int ghostY(int origin, int mouse) {
        return Math.clamp(mouse + (mouse - origin < 96 ? 10 : -25), origin + BOARD_Y + 1, origin + BOARD_Y + BOARD_H - 19);
    }

    private void drawBlockDrag(GuiGraphics g, Font f, int bx, int by, int mx, int my) {
        if (!gesture.held()) return;
        int from = gesture.id();
        if (generic ? flat.get(from).nodeId.isEmpty() : from < firstStatement()) {
            hoverHint = tr("help.structure");
            return;
        }
        int to = blockAt(mx - bx, my - by, true);
        Drop drop = dropAt(from, to, my - by);
        boolean dragging = gesture.dragging();
        hoverHint = tr(!dragging ? "move.held" : drop == null ? "move.cancel" : drop == Drop.SWAP ? "move.swap" : "move.insert");
        g.enableScissor(bx + BOARD_X, by + BOARD_Y, bx + 329, by + BOARD_Y + BOARD_H);
        g.pose().pushPose();
        try {
            g.pose().translate(0, 0, 220);
            int sx = bx + blockX(from), sy = by + blockY(from);
            VisualUiTheme.outline(g, sx, sy, blockW(from), 16, 0xFFFFDC79);
            if (!dragging) return;
            if (drop != null) {
                int height = 16;
                if (generic && drop == Drop.AFTER && flat.get(to).spanEnd > to) {
                    height = rowTops[flat.get(to).spanEnd + 1] - rowTops[to];
                }
                VisualUiTheme.drawReorderTarget(g, bx + blockX(to), by + blockY(to), blockW(to), height, drop);
            }
            Flat r = generic ? flat.get(from) : null;
            int k = generic ? 0 : rows.get(from).k.ordinal();
            String label = VisualUiTheme.clipEllipsis(f, generic ? r.label : tr(PAL_LABEL[k]), 110);
            int w = f.width(label) + 24, x = ghostX(bx, mx, w), y = ghostY(by, my);
            int fill = generic ? r.fill : KIND_FILL[k];
            g.fill(x + 1, y + 2, x + w + 2, y + 18, 0x770A1026);
            drawBody(g, x, y, w, fill, generic ? r.ink : KIND_INK[k], generic ? r.icon : PAL_GLYPH[k], false);
            g.drawString(f, label, x + 18, y + 4, VisualUiTheme.INK_TEXT, false);
            drawSeamTongue(g, x, y + 16, fill);
        } finally { g.pose().popPose(); g.disableScissor(); }
    }

    private void drawPaletteDrag(GuiGraphics g, Font f, int bx, int by, int mx, int my) {
        if (!paletteDrag || palettePress < 0) return;
        int i = palettePress;
        K kind = PALETTE[i];
        int slot = insertionSlot(mx - bx, my - by, kind);
        boolean allowed = slot >= 0;
        hoverHint = allowed ? tr("drag_here", tr(PAL_LABEL[i])) : tr("drag_outside");
        if (allowed) {
            int x = bx + (kind == K.IMP || kind == K.LOOP ? 85 : 96);
            int y = by + rowY(slot);
            int width = kind == K.GET || kind == K.PUT ? 226 : kind == K.WAIT ? 84 : 103;
            VisualUiTheme.drawReorderTarget(g, x, y, width, 16, Drop.BEFORE);
        }
        int w = f.width(tr(PAL_LABEL[i])) + 24;
        int x = ghostX(bx, mx, w);
        int y = ghostY(by, my);
        g.fill(x + 1, y + 2, x + w + 2, y + 18, 0x770A1026);
        drawBody(g, x, y, w, KIND_FILL[i], KIND_INK[i], PAL_GLYPH[i], false);
        g.drawString(f, tr(PAL_LABEL[i]), x + 18, y + 4, VisualUiTheme.INK_TEXT, false);
        drawSeamTongue(g, x, y + 16, KIND_FILL[i]);
    }

    public void render(GuiGraphics g, int ox, int oy, Font f, int mouseX, int mouseY) {
        hoverHint = "";
        if (generic) { renderGeneric(g, ox, oy, f, mouseX, mouseY); return; }
        int bx = ox, by = oy;
        boolean resourceHover = false;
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
                g.fill(bx + 95, by + sy, bx + 96, by + ey, 0xFFBEA374);
            }
            g.fill(bx + 85, by + ey, bx + 188, by + ey + 5, 0xFFD8C7A9);
            g.fill(bx + 85, by + ey, bx + 88, by + ey + 5, 0xFFB9893C);
            g.fill(bx + 85, by + ey + 4, bx + 188, by + ey + 5, 0xFF987645);
        }
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int rx = bx + rowX(i), ry = by + rowY(i);
            if (ry + 16 <= by + BOARD_Y || ry >= by + BOARD_Y + BOARD_H) continue;
            boolean editing = textEdit && textRow == i;
            int rw = editing ? bx + 322 - rx : rowW(i);
            int kc = r.k.ordinal();
            String glyph = switch (r.k) { case IMP -> "imp"; case LOOP -> "loop"; case GET -> "get"; case PUT -> "put"; case WAIT -> "wait"; };
            drawBody(g, rx, ry, rw, KIND_FILL[kc], KIND_INK[kc], glyph, selected == i || editRow == i);
            int cx = rx + 18;
            if (editing) {
                drawInline(g, f, rx, ry, rw, r.k == K.IMP ? tr("import") : tr(PAL_LABEL[kc]));
                continue;
            }
            switch (r.k) {
                case IMP -> {
                    g.drawString(f, tr("import"), cx, ry + 4, VisualUiTheme.INK_TEXT, false);
                    List<String> tags = labels(r);
                    if (tagPage >= tags.size()) tagPage = 0;
                    for (int j = 0; j < 4 && tagPage + j < Math.max(2, tags.size()); j++) {
                        int x = rx + labelX(j);
                        labelField(g, f, x, ry + 2, labelW(j), tagPage + j < tags.size() ? tags.get(tagPage + j) : "", false,
                                inside(mouseX, mouseY, x, ry + 2, labelW(j), 12));
                    }
                    int plus = rx + plusX(r);
                    if (tags.size() > 4) {
                        boolean more = inside(mouseX, mouseY, plus - 18, ry + 2, 16, 12);
                        VisualUiTheme.drawAeButton(g, plus - 18, ry + 2, 16, 12, 0, true, more, false, false);
                        g.drawString(f, "…", plus - 13, ry + 3, VisualUiTheme.INK_TEXT, false);
                        if (more) hoverHint = tr("next_tags");
                    }
                    boolean hot = inside(mouseX, mouseY, plus, ry + 2, 14, 12);
                    VisualUiTheme.drawAeButton(g, plus, ry + 2, 14, 12, 0, true, hot, false, false);
                    int color = hot ? VisualUiTheme.FOCUS_ACCENT : 0xFF62538E;
                    g.fill(plus + 4, ry + 7, plus + 10, ry + 9, color);
                    g.fill(plus + 6, ry + 5, plus + 8, ry + 11, color);
                    if (hot) hoverHint = tr("new_hint", String.join(", ", tags));
                }
                case LOOP -> {
                    String start = tr("while_start");
                    int pointer = cx + f.width(start) + 3;
                    g.drawString(f, start, cx, ry + 4, VisualUiTheme.INK_TEXT, false);
                    booleanField(g, f, pointer, ry + 2, 35, "true", false);
                    g.drawString(f, tr("while_end"), pointer + 37, ry + 4, VisualUiTheme.INK_TEXT, false);
                    if (inside(mouseX, mouseY, pointer, ry + 2, 35, 12)) hoverHint = tr("logic_hint");
                }
                case GET, PUT -> {
                    g.drawString(f, tr(PAL_LABEL[kc]), cx, ry + 4, VisualUiTheme.INK_TEXT, false);
                    labelField(g, f, rx + TAG_X, ry + 2, TAG_W, r.tag, true,
                            inside(mouseX, mouseY, rx + TAG_X, ry + 2, TAG_W, 12));
                    g.drawString(f, r.k == K.GET ? tr("max") : tr("quantity"), rx + 105, ry + 4, VisualUiTheme.INK_TEXT, false);
                    numberField(g, f, rx + AMOUNT_X, ry + 2, amountWidth(i), i,
                            inside(mouseX, mouseY, rx + AMOUNT_X, ry + 2, amountWidth(i), 12));
                    int x = rx + itemX(i), w = itemWidth(i);
                    boolean hot = inside(mouseX, mouseY, x, ry + 2, w, 12);
                    resourceHover |= hot;
                    if (hot) hoverHint = tr("item_hint", r.res);
                    VisualUiTheme.drawAeFieldWell(g, x, ry + 2, w, 12, hot, false, true);
                    ItemStack stack = displayItem(r.res);
                    int pad = 3;
                    // The 1.21 item pass sits above flat primitives. Suppress only icons covered by an open list.
                    boolean covered = menuRow >= 0 && x < bx + menuX + menuW && x + 12 > bx + menuX
                            && ry + 13 > by + menuY && ry + 3 < by + menuY + menuCount * OPTION_H + 4;
                    if (!stack.isEmpty()) {
                        if (paletteDrag && palettePress >= 0) {
                            int width = f.width(tr(PAL_LABEL[palettePress])) + 24;
                            int dx = ghostX(bx, mouseX, width), dy = ghostY(by, mouseY);
                            covered |= x < dx + width + 2 && x + 12 > dx && ry + 13 > dy && ry + 3 < dy + 18;
                        }
                        if (!covered) VisualUiTheme.drawMiniItemSlot(g, stack, x + 1, ry + 3);
                        pad = 14;
                    }
                    g.drawString(f, VisualUiTheme.resourceLabel(f, r.res, w - pad - ARROW_W - 1), x + pad, ry + 4, VisualUiTheme.INK_TEXT, false);
                }
                case WAIT -> {
                    g.drawString(f, tr("wait"), cx, ry + 4, VisualUiTheme.INK_TEXT, false);
                    int w = numberWidth(i);
                    numberField(g, f, rx + 40, ry + 2, w, i, inside(mouseX, mouseY, rx + 40, ry + 2, w, 12));
                    g.drawString(f, tr("ticks"), rx + 44 + w, ry + 4, VisualUiTheme.INK_TEXT, false);
                }
            }
        }
            // Only the seams in view need drawing, including the last row immediately above the viewport.
            int first = Math.max(0, Math.floorDiv(BOARD_Y - rowY(0), 16) - 1);
            for (int i = first; i < rows.size(); i++) {
                int y = rowY(i) + 16;
                if (y > BOARD_Y + BOARD_H) break;
                int axis = rowX(i);
                if (i + 1 < rows.size() && rowX(i + 1) == axis + 11) axis += 11;
                int fill = KIND_FILL[rows.get(i).k.ordinal()];
                if (i + 1 < rows.size() || loopIdx >= 0) drawSeamSocket(g, bx + axis, by + y, fill);
                drawSeamTongue(g, bx + axis, by + y, fill);
            }
            if (loopIdx >= 0) drawSeamTongue(g, bx + 85, by + rowY(rows.size()) + 5, KIND_FILL[K.LOOP.ordinal()]);
        } finally { g.disableScissor(); }
        if (tMax > 0) VisualUiTheme.drawAeScrollbar(g, bx + BOARD_X + BOARD_W - 6, by + BOARD_Y + 3, BOARD_H - 6, tscroll, tMax, BOARD_H - 8, tTemplateH);
        drawActionRail(g, bx, by, mouseX, mouseY);
        drawPaletteDrag(g, f, bx, by, mouseX, mouseY);
        drawBlockDrag(g, f, bx, by, mouseX, mouseY);
        advanceClock(resourceHover || menuRow >= 0 || textEdit || paletteDrag);
        drawChoices(g, f, bx, by, mouseX, mouseY);
        drawFooter(g, bx, by, f);
    }
}