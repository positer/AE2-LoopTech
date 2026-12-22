package com.example.ae2lightoptimizer.client;

import appeng.client.gui.widgets.AE2Button;
import com.example.ae2lightoptimizer.client.visual.VisualAst;
import com.example.ae2lightoptimizer.client.visual.VisualAst.Dialect;
import com.example.ae2lightoptimizer.client.visual.VisualAst.Node;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeChannel;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeCall;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeFunc;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeIf;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeImport;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeInteract;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeName;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeSimple;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeTimed;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeTransfer;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeWhile;
import com.example.ae2lightoptimizer.client.visual.VisualAst.SfmBranch;
import com.example.ae2lightoptimizer.client.visual.VisualAst.SfmClause;
import com.example.ae2lightoptimizer.client.visual.VisualAst.SfmForget;
import com.example.ae2lightoptimizer.client.visual.VisualAst.SfmIf;
import com.example.ae2lightoptimizer.client.visual.VisualAst.SfmLabel;
import com.example.ae2lightoptimizer.client.visual.VisualAst.SfmName;
import com.example.ae2lightoptimizer.client.visual.VisualAst.SfmRoute;
import com.example.ae2lightoptimizer.client.visual.VisualAst.SfmTrigger;
import com.example.ae2lightoptimizer.client.visual.VisualDocument;
import com.example.ae2lightoptimizer.client.visual.VisualDropRules;
import com.example.ae2lightoptimizer.client.visual.VisualExpression;
import com.example.ae2lightoptimizer.client.visual.VisualExpressionLayout;
import com.example.ae2lightoptimizer.client.visual.VisualFamilies;
import com.example.ae2lightoptimizer.client.visual.VisualSelector;
import com.example.ae2lightoptimizer.client.visual.BlockGesture;
import com.example.ae2lightoptimizer.client.visual.VisualDocument.Drop;
import com.example.ae2lightoptimizer.client.visual.VisualUiTheme;
import com.example.ae2lightoptimizer.factory.FactoryCompiler;
import com.example.ae2lightoptimizer.factory.FactoryEditorMenu;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Visual block page for the real loop factory editor. The page edits a VisualDocument, writes exact
 * source back to the parent code page, and only submits saves through FactoryEditorMenu.saveCode.
 * It never simulates or deploys a pattern; deployment remains the existing server-side behavior.
 */
public final class FactoryVisualScreen extends Screen {
    public record ResourceSlot(String key, String nodeId, String fieldPath, String selector, String resolvedSelector,
            boolean acceptsItemDrop, List<String> familyMembers, String currentFamilyMember, String status,
            String familyText, Rect2i area) {
        public String path() { return fieldPath; }
        public Rect2i region() { return area; }
        public Rect2i guiArea() { return area; }
        public String currentMember() { return currentFamilyMember; }
        public String rawSelector() { return selector; }
        public String canonicalSelector() { return resolvedSelector; }
        public String family() { return familyText; }
        public String reason() { return status; }
        public Rect2i visibleArea() { return area; }
        public Rect2i clippedArea() { return area; }
        public boolean visible() { return area.getWidth() > 0 && area.getHeight() > 0; }
    }

    private static final long CAROUSEL_PERIOD_MS = 1200L;
    private static final List<String> FACE_OPTIONS = List.of("", "up", "down", "north", "south", "east", "west");
    private static final List<String> FACE_OPTIONS_REQUIRED = List.of("up", "down", "north", "south", "east", "west");
    private static final List<String> UNIT_NATIVE_OPTIONS = List.of("tick", "s", "min");
    private static final List<String> UNIT_TRIGGER_OPTIONS = List.of("TICKS", "SECONDS");
    private static final List<String> SIDE_OPTIONS = List.of("", "top", "bottom", "north", "south", "east", "west", "null");

    private static final int COLOR_PANEL = VisualUiTheme.AE_PANEL;
    private static final int COLOR_DARK = VisualUiTheme.INK_TEXT;
    private static final int COLOR_WORKSPACE = VisualUiTheme.CANVAS_BG;
    private static final int COLOR_LIGHT = VisualUiTheme.AE_SLOT_BG;
    private static final int COLOR_MID = VisualUiTheme.AE_SH;
    private static final int COLOR_ERROR = VisualUiTheme.INK_ERR;
    private static final int COLOR_OK = VisualUiTheme.INK_OK;

    private final FactoryEditorScreen parent;
    private final FactoryEditorMenu menu;
    private final VisualItemIndex index = new VisualItemIndex();
    private VisualDocument doc;
    private String rawSource = "";
    private boolean rawMode;
    private String parseError = "";
    private MultiLineEditBox rawEditor;
    private AE2Button rawReparseButton, undoButton, redoButton, saveButton;

    private String selectedId;
    private final BlockGesture<String> blockGesture = new BlockGesture<>();
    private boolean selectionOnly;
    private Component statusMessage;
    private boolean statusError;
    private String localError;
    private String validatedSource = "\u0000";
    private boolean validatedRecipe;
    private int validatedMaterials = -1, validatedOutputs = -1;

    private boolean pendingSave;
    private int saveRevisionAtRequest = -1;
    private String lastSaveAttemptSource = "";
    private int saveWaitTicks;

    private float scale = 1f, originX, originY;
    private boolean compact;
    private int canvasRight = 427;
    private int topTitleW = 0;
    private int margin = 4, topBarHeight = 24, bottomHeight = 16, gap = 4;
    private int paletteX, paletteY, paletteW, paletteH;
    private int workX, workY, workW, workH;
    private int inspX, inspY, inspW, inspH;
    private int paletteScroll, workspaceScroll, inspectorScroll;
    private int paletteContentHeight, workspaceContentHeight, inspectorContentHeight;

    private final List<EditBox> inspectorBoxes = new ArrayList<>();
    private final Map<EditBox, FieldBinding> boxBindings = new HashMap<>();
    private final class InsetEditBox extends EditBox {
        InsetEditBox(int x, int y, int width, int height, Component label) {
            super(FactoryVisualScreen.this.font, x, y, width, height, label);
            setBordered(false);
            setTextShadow(false);
            setTextColor(VisualUiTheme.INK_TEXT);
            setTextColorUneditable(VisualUiTheme.INK_MUTED);
        }
        @Override public int getInnerWidth() { return Math.max(1, getWidth() - 6); }
        @Override public void onClick(double x, double y) {
            super.onClick(Math.max(getX(), x - 3), y);
        }
        @Override public void renderWidget(GuiGraphics graphics, int mx, int my, float tick) {
            VisualUiTheme.drawAeFieldWell(graphics, getX(), getY(), getWidth(), getHeight(), isHovered(), isFocused(), false);
            var pose = graphics.pose();
            pose.pushPose();
            try {
                pose.translate(3, (getHeight() - 8) / 2, 0);
                super.renderWidget(graphics, mx - 3, my - 3, tick);
            } finally { pose.popPose(); }
        }
    }

    private record FieldBinding(String nodeId, String path) {}
    private boolean updatingBoxes;
    private List<IRow> currentRows = List.of();

    private static final class PreviewState {
        long elapsedMs; long lastMs; boolean hovering; int index;
    }
    private final Map<String, PreviewState> previews = new HashMap<>();
    private final Map<String, Rect2i> slotAreas = new HashMap<>();
    private final Map<String, Rect2i> slotFullVirtual = new HashMap<>();

    /* Condition block editor (staged AST; source is only patched on confirm). */
    private boolean exprOpen;
    private boolean exprOverview;
    private final BlockGesture<String> operandGesture = new BlockGesture<>();
    private String exprNodeId = "", exprDocPath = "", exprSelected = "root", exprMessage = "";
    private boolean exprMessageError;
    private VisualAst.Dialect exprDialect = VisualAst.Dialect.NATIVE;
    private VisualExpression.Node exprRoot;
    private final java.util.ArrayDeque<ExprSnapshot> exprUndo = new java.util.ArrayDeque<>(), exprRedo = new java.util.ArrayDeque<>();
    private record ExprSnapshot(VisualExpression.Node root, String selected) {}
    private final List<EditBox> exprBoxes = new ArrayList<>();
    private final Map<EditBox, String> exprBindings = new HashMap<>();
    private boolean updatingExprBoxes;
    private int exprScroll;
    private List<ExprRow> exprRows = List.of();
    private VisualExpressionLayout.Layout exprLayout;
    private List<VisualExpressionLayout.Box> exprLayoutBoxes = List.of();
    private final List<ExprHit> exprHits = new ArrayList<>();
    private record ExprRow(String path, VisualExpression.Node expr, VisualExpression.SelNode sel, int depth, int y, int h, String label, String slotKey, boolean leaf) {}
    private record ExprHit(String kind, String arg, Rect2i area, String label) {}
    private Rect2i exprPanel = new Rect2i(0, 0, 0, 0), exprTreeView = new Rect2i(0, 0, 0, 0), exprPropArea = new Rect2i(0, 0, 0, 0);
    private String exprPropBinding = "";
    private String exprDragType, exprDragTargetPath, exprDragMode;
    private boolean exprDragging;
    private double exprDragStartX, exprDragStartY;
    private String mainDragType, mainDragTargetId, mainDragTargetMode;
    private boolean mainDragging;
    private double mainDragStartX, mainDragStartY, mainDragMouseX, mainDragMouseY;
    private Rect2i mainDragSnapRect;
    private record ExprDropTarget(String path, String mode) {}

    private boolean dropdownOpen;
    private String dropdownNodeId, dropdownPath, dropdownKind;
    private List<String> dropdownOptions = List.of();
    private Rect2i dropdownRect = new Rect2i(0, 0, 0, 0);

    private boolean contextOpen;
    private int contextX, contextY;
    private final List<HitAction> contextActions = new ArrayList<>();

    private boolean searchOpen;
    private String searchSlotKey = "";
    private EditBox searchBox;
    private String searchQuery = "";
    private int searchScroll;
    private List<VisualItemIndex.SearchEntry> searchResults = List.of();
    private Rect2i searchRect = new Rect2i(0, 0, 0, 0), searchBoxRect = new Rect2i(0, 0, 0, 0), searchListRect = new Rect2i(0, 0, 0, 0), searchCloseRect = new Rect2i(0, 0, 0, 0);

    private record PaletteRow(String type, String category, int x, int y, int w, int h, boolean header, boolean enabled, int color) {}
    private List<PaletteRow> paletteRows = List.of();
    private record WRow(Node node, int kind, int depth, int y, int h, String label, String summary, boolean selectable) {}
    private List<WRow> workspaceRows = List.of();
    private record InlineField(String id, String path, Rect2i bounds) {}
    private final List<InlineField> inlineFields = new ArrayList<>();
    private record HitAction(String action, String arg, Rect2i area) {}

    private static final int R_LABEL = 0, R_EDIT = 1, R_STEPPER = 2, R_CHECK = 3, R_DROPDOWN = 4, R_PREVIEW = 5,
            R_BUTTON = 6, R_SPACER = 7, R_HEADER = 8, R_NOTE = 9, R_EXPR = 10;
    private static final class IRow {
        int kind, x, y, w, h, absY, arg;
        boolean visible, checked, enabled = true, optional;
        int minValue = 1;
        String text, caption, nodeId, path, slotKey, action, value, dropdownKind;
        List<String> options = List.of();
    }

    public FactoryVisualScreen(FactoryEditorScreen parent, FactoryEditorMenu menu, String initialSource) {
        super(Component.translatable("gui.ae2lpt.visual.title"));
        this.parent = parent;
        this.menu = menu;
        String source = initialSource == null ? "" : initialSource;
        this.rawSource = source;
        VisualDocument parsed = VisualDocument.parse(source);
        if (parsed.parsed()) {
            this.doc = parsed;
        } else {
            this.rawMode = true;
            this.parseError = parsed.parseError() == null ? "" : parsed.parseError();
            this.doc = null;
        }
    }

    private static Component tr(String key, Object... args) { return Component.translatable("gui.ae2lpt.visual." + key, args); }
    private static String trs(String key, Object... args) { return tr(key, args).getString(); }
    private static boolean inside(Rect2i r, double x, double y) { return r != null && r.getWidth() > 0 && r.getHeight() > 0 && x >= r.getX() && y >= r.getY() && x < r.getX() + r.getWidth() && y < r.getY() + r.getHeight(); }
    private static Rect2i rect(int x, int y, int w, int h) { return new Rect2i(x, y, Math.max(0, w), Math.max(0, h)); }

    /* ---------------- Public probe/API surface (stable names shared with the other generation) ---------------- */

    public String visualSource() {
        if (rawMode) return rawEditor != null ? rawEditor.getValue() : rawSource;
        return doc == null ? rawSource : doc.source();
    }
    public String visualStatus() {
        if (pendingSave) return trs("status.saving");
        if (statusMessage != null) return statusMessage.getString();
        return defaultStatus();
    }
    public boolean visualStatusIsError() {
        return !pendingSave && (statusMessage != null ? statusError : localError != null || rawMode);
    }
    public String visualDialect() { return rawMode || doc == null ? "raw" : doc.dialect().name().toLowerCase(Locale.ROOT); }
    public String visualParseError() { return rawMode ? parseError : ""; }
    public String selectedNodeId() { return selectedId; }

    public boolean selectNode(String nodeId) {
        if (rawMode || doc == null) return false;
        if (nodeId != null && doc.findNode(nodeId) == null) return false;
        selectedId = nodeId;
        selectionOnly = false;
        inspectorScroll = 0;
        rebuildInspectorWidgets();
        return true;
    }

    public boolean undoVisual() {
        if (rawMode || doc == null || !doc.undo()) {
            setStatus(tr("status.undo_none"), false);
            return false;
        }
        pendingSave = false;
        afterHistoryChange();
        setStatus(tr("status.undo"), false);
        return true;
    }

    public boolean redoVisual() {
        if (rawMode || doc == null || !doc.redo()) {
            setStatus(tr("status.redo_none"), false);
            return false;
        }
        pendingSave = false;
        afterHistoryChange();
        setStatus(tr("status.redo"), false);
        return true;
    }

    public void refreshVisualIndex() {
        index.refresh();
        previews.clear();
        validatedSource = "\u0000";
        validateNow();
        setStatus(tr("status.index_refreshed"), false);
    }

    public boolean switchToCode() {
        String source = visualSource();
        if (parent != null) parent.applyVisualSource(source);
        if (minecraft != null && parent != null) minecraft.setScreen(parent);
        return true;
    }

    public String visualField(String nodeId, String path) {
        if (rawMode || doc == null) return "";
        Node node = doc.findNode(nodeId);
        if (node == null) return "";
        try { return doc.fieldText(node, path); } catch (RuntimeException e) { return ""; }
    }

    /** Field edit through the same VisualDocument span patch used by the inspector. */
    public boolean setVisualField(String nodeId, String path, String value) {
        if (rawMode || doc == null) return false;
        if (path != null && path.contains("#") && path.contains(".")) return setExpressionPin(nodeId, path, value);
        boolean changed = applyUserFieldEdit(nodeId, path, value, false);
        rebuildInspectorWidgets();
        return changed;
    }

    public String addVisualBlock(String type) {
        if (rawMode || doc == null) return null;
        boolean insideContainer = selectedIsContainer();
        try {
            String id = doc.addBlock(type, selectedId, insideContainer);
            if (id == null) { setStatus(tr("status.add_failed"), true); return null; }
            selectedId = id;
            pendingSave = false;
            afterMutation(true);
            setStatus(tr("status.added"), false);
            return id;
        } catch (RuntimeException e) {
            setStatus(Component.literal(messageOf(e)), true);
            return null;
        }
    }

    public int resourceSlotCount() { return resourceSlots().size(); }

    public List<ResourceSlot> resourceSlots() {
        if (rawMode || doc == null || !doc.parsed()) return List.of();
        refreshRowGeometry();
        var out = new ArrayList<ResourceSlot>();
        for (SlotRef ref : allSlotRefs()) {
            VisualFamilies.Result result = index.resolve(ref.effective());
            String status = result.status();
            List<String> members = result.members();
            String current = currentPreviewMember(ref.key(), status, members);
            Rect2i area = visibleActual(ref.key());
            boolean accepts = VisualDropRules.acceptsItemDrop(ref.effective()) && !status.equals(VisualFamilies.RECIPE_PARAMETER) && !status.equals(VisualFamilies.NON_ITEM);
            String raw = ref.raw();
            out.add(new ResourceSlot(ref.key(), ref.nodeId(), ref.path(), raw, ref.effective(), accepts, List.copyOf(members), current, status, raw.trim(), area));
        }
        collectConditionSlots(out);
        return List.copyOf(out);
    }

    private String currentPreviewMember(String key, String status, List<String> members) {
        if (members == null || members.isEmpty()) return "";
        if (status.equals(VisualFamilies.LITERAL) || status.equals(VisualFamilies.SINGLE)) return members.get(0);
        if (status.equals(VisualFamilies.MULTI)) return currentMember(key, members);
        return "";
    }

    private Rect2i visibleActual(String slotKey) {
        Rect2i v = slotAreas.get(slotKey);
        if (v == null || v.getWidth() <= 0 || v.getHeight() <= 0) return new Rect2i(0, 0, 0, 0);
        Rect2i a = toActual(v);
        return a.getWidth() > 0 && a.getHeight() > 0 ? a : new Rect2i(0, 0, 0, 0);
    }

    /** Intersection of the slot's actual painted rect with its scrolling viewport; null when hidden. */
    public Rect2i visibleDropArea(String slotKey) {
        if (slotKey == null) return null;
        refreshRowGeometry();
        Rect2i v = slotAreas.get(slotKey);
        if (v == null || v.getWidth() <= 0 || v.getHeight() <= 0) return null;
        Rect2i a = toActual(v);
        return a.getWidth() > 0 && a.getHeight() > 0 ? a : null;
    }
    public Rect2i dropAreaForSlot(String slotKey) { return visibleDropArea(slotKey); }
    public Rect2i fullSlotArea(String slotKey) {
        Rect2i v = slotFullVirtual.get(slotKey);
        return v == null ? null : toActual(v);
    }

    /* ---------------- Condition leaf slots (shared key scheme nodeId/condition#root... or nodeId/cond[i]#root...) ---------------- */

    private void collectConditionSlots(List<ResourceSlot> out) {
        if (doc == null) return;
        var fields = new ArrayList<String[]>();
        collectConditionFields(doc.rootNodes(), fields);
        for (String[] field : fields) {
            String nodeId = field[0], docPath = field[1];
            VisualExpression.Node root;
            try {
                String text = doc.fieldText(doc.findNode(nodeId), docPath);
                root = doc.dialect() == VisualAst.Dialect.SFM ? VisualExpression.parseSfm(text) : VisualExpression.parseNative(text);
            } catch (RuntimeException ignored) { continue; }
            collectExprSlots(out, nodeId, docPath, root, "root");
        }
    }

    private void collectConditionFields(List<Node> nodes, List<String[]> out) {
        if (nodes == null) return;
        for (Node n : nodes) {
            if (n instanceof NativeIf nif) out.add(new String[]{n.id, "condition"});
            else if (n instanceof NativeWhile nw) out.add(new String[]{n.id, "condition"});
            else if (n instanceof SfmIf sif) { for (int i = 0; i < sif.branches.size(); i++) out.add(new String[]{n.id, "cond[" + i + "]"}); }
            for (List<Node> child : childLists(n)) collectConditionFields(child, out);
        }
    }

    private void collectExprSlots(List<ResourceSlot> out, String nodeId, String docPath, VisualExpression.Node node, String exprPath) {
        if (node == null) return;
        VisualExpression.SelNode resource = VisualExpression.resourceOf(node);
        if (resource != null) {
            String baseKey = nodeId + "/" + docPath + "#" + exprPath + ".resource";
            if (resource instanceof VisualExpression.SelLeaf leaf) {
                addLeafSlot(out, baseKey, nodeId, docPath + "#" + exprPath + ".resource", leaf.base);
            } else if (!(resource instanceof VisualExpression.SelHole)) {
                addCompoundRootSlot(out, baseKey, nodeId, docPath + "#" + exprPath + ".resource", resource);
                addSelectorLeafSlots(out, baseKey, nodeId, docPath + "#" + exprPath + ".resource", resource, "", true);
            }
        }
        if (node instanceof VisualExpression.Or or) { collectExprSlots(out, nodeId, docPath, or.left, exprPath + ".left"); collectExprSlots(out, nodeId, docPath, or.right, exprPath + ".right"); }
        else if (node instanceof VisualExpression.And and) { collectExprSlots(out, nodeId, docPath, and.left, exprPath + ".left"); collectExprSlots(out, nodeId, docPath, and.right, exprPath + ".right"); }
        else if (node instanceof VisualExpression.Not not) collectExprSlots(out, nodeId, docPath, not.child, exprPath + ".child");
        else if (node instanceof VisualExpression.Group group) collectExprSlots(out, nodeId, docPath, group.child, exprPath + ".child");
        else if (node instanceof VisualExpression.Compare compare) { collectExprSlots(out, nodeId, docPath, compare.left, exprPath + ".left"); collectExprSlots(out, nodeId, docPath, compare.right, exprPath + ".right"); }
    }

    private void addSelectorLeafSlots(List<ResourceSlot> out, String rootKey, String nodeId, String fieldPath, VisualExpression.SelNode sel, String rel, boolean skipRootLeaf) {
        if (sel == null || sel instanceof VisualExpression.SelHole) return;
        if (sel instanceof VisualExpression.SelLeaf leaf) {
            if (skipRootLeaf && rel.isEmpty()) return;
            String key = rel.isEmpty() ? rootKey : rootKey + rel;
            addLeafSlot(out, key, nodeId, fieldPath + rel, leaf.base);
        } else if (sel instanceof VisualExpression.SelUnion u) { addSelectorLeafSlots(out, rootKey, nodeId, fieldPath, u.left, rel + ".left", false); addSelectorLeafSlots(out, rootKey, nodeId, fieldPath, u.right, rel + ".right", false); }
        else if (sel instanceof VisualExpression.SelDiff d) { addSelectorLeafSlots(out, rootKey, nodeId, fieldPath, d.left, rel + ".left", false); addSelectorLeafSlots(out, rootKey, nodeId, fieldPath, d.right, rel + ".right", false); }
        else if (sel instanceof VisualExpression.SelGroup g) addSelectorLeafSlots(out, rootKey, nodeId, fieldPath, g.child, rel + ".child", false);
        else if (sel instanceof VisualExpression.SelMany m) { for (int i = 0; i < m.children.size(); i++) addSelectorLeafSlots(out, rootKey, nodeId, fieldPath, m.children.get(i), rel + ".items[" + i + "]", false); }
    }

    private void addLeafSlot(List<ResourceSlot> out, String key, String nodeId, String fieldPath, String leafBase) {
        var info = VisualSelector.analyze(leafBase);
        String canonical = info.valid && info.canonical != null && !info.canonical.isBlank() ? info.canonical : leafBase.trim();
        VisualFamilies.Result result = index.resolve(canonical);
        String status = result.status();
        List<String> members = result.members();
        String current = currentPreviewMember(key, status, members);
        boolean accepts = VisualDropRules.acceptsItemDrop(leafBase) && !status.equals(VisualFamilies.RECIPE_PARAMETER) && !status.equals(VisualFamilies.NON_ITEM);
        out.add(new ResourceSlot(key, nodeId, fieldPath, leafBase, canonical, accepts, List.copyOf(members), current, status, leafBase.trim(), visibleActual(key)));
    }

    private void addCompoundRootSlot(List<ResourceSlot> out, String key, String nodeId, String fieldPath, VisualExpression.SelNode sel) {
        String rendered;
        try { rendered = VisualExpression.renderSel(sel); } catch (RuntimeException e) { return; }
        var info = VisualSelector.analyze(rendered);
        String canonical = info.valid && info.canonical != null && !info.canonical.isBlank() ? info.canonical : rendered;
        VisualFamilies.Result result = index.resolve(canonical);
        String status = result.status();
        List<String> members = result.members();
        String current = currentPreviewMember(key, status, members);
        // A compound selector is always protected from whole-selector item drops; only leaf slots accept.
        out.add(new ResourceSlot(key, nodeId, fieldPath, rendered, canonical, false, List.copyOf(members), current, status, rendered.trim(), visibleActual(key)));
    }

    /** Alias used by the shared probe contract; identical acceptance and undo behavior. */
    public boolean applyItemSelection(String slotKey, String itemId) { return applyExternalItemDrop(slotKey, itemId); }

    public Component visualStatusComponent() { return Component.literal(visualStatus()); }

    public boolean acceptsItemDropAt(String slotKey, String itemId) {
        if (rawMode || doc == null || !doc.parsed()) return false;
        String normalized = VisualDropRules.normalizeItemId(itemId);
        if (normalized == null || !index.itemExists(normalized)) return false;
        ExprLeafSlot exprSlot = resolveExprLeafSlot(slotKey, false);
        if (exprSlot != null) {
            if (exprSlot.error != null) return false;
            return exprSlot.accepts;
        }
        SlotRef ref = findSlotRef(slotKey);
        if (ref == null) return false;
        VisualFamilies.Result family = index.resolve(ref.effective());
        if (family.status().equals(VisualFamilies.RECIPE_PARAMETER) || family.status().equals(VisualFamilies.NON_ITEM)) return false;
        return VisualDropRules.acceptsItemDrop(ref.effective());
    }

    /**
     * The single replacement path for JEI ghost drops, the search dialog and probes. Rejections
     * leave source, edit buffers and history untouched. Non-expression slots patch the selector
     * span through VisualDocument.setField (pushes undo). Condition leaf slots edit only that leaf
     * in the staged expression tree while the condition editor is open, or patch the condition span
     * as one undoable document edit while it is closed.
     */
    public boolean applyExternalItemDrop(String slotKey, String itemId) {
        operandGesture.cancel();
        blockGesture.cancel();
        if (rawMode || doc == null || !doc.parsed()) {
            setStatus(tr("status.drop_rejected_no_slot"), true);
            return false;
        }
        String normalized = VisualDropRules.normalizeItemId(itemId);
        ExprLeafSlot exprSlot = resolveExprLeafSlot(slotKey, true);
        if (exprSlot != null) {
            if (normalized == null || !index.itemExists(normalized)) { setStatus(tr("status.drop_rejected_invalid"), true); return false; }
            if (exprSlot.error != null) { setStatus(tr("status.drop_rejected_no_slot"), true); return false; }
            if (!exprSlot.accepts) { setStatus(tr("status.drop_rejected_protected"), true); return false; }
            return applyLeafToExpression(exprSlot, normalized);
        }
        SlotRef ref = findSlotRef(slotKey);
        if (ref == null) {
            setStatus(tr("status.drop_rejected_no_slot"), true);
            return false;
        }
        if (normalized == null || !index.itemExists(normalized)) {
            setStatus(tr("status.drop_rejected_invalid"), true);
            return false;
        }
        VisualFamilies.Result family = index.resolve(ref.effective());
        if (!VisualDropRules.acceptsItemDrop(ref.effective())
                || family.status().equals(VisualFamilies.RECIPE_PARAMETER) || family.status().equals(VisualFamilies.NON_ITEM)) {
            setStatus(tr("status.drop_rejected_protected"), true);
            return false;
        }
        try {
            boolean changed = doc.setField(ref.nodeId(), ref.path(), normalized);
            pendingSave = false;
            if (!changed) {
                validateNow();
                setStatus(tr("status.drop_same", normalized), false);
                return true;
            }
            statusMessage = null;
            statusError = false;
            afterMutation(false);
            if (ref.nodeId().equals(selectedId)) {
                syncBoxesAfterExternalEdit(ref.nodeId(), ref.path());
            } else {
                selectedId = ref.nodeId();
                rebuildInspectorWidgets();
            }
            setStatus(tr("status.drop_applied", normalized), false);
            return true;
        } catch (RuntimeException e) {
            setStatus(Component.literal(messageOf(e)), true);
            return false;
        }
    }

    /* ---------------- Screen lifecycle ---------------- */

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        operandGesture.cancel();
        blockGesture.cancel();
        removeInspectorBoxes();
        removeExprBoxes();
        rawEditor = null;
        rawReparseButton = null;
        undoButton = null;
        redoButton = null;
        saveButton = null;
        recalculateLayout();
        if (rawMode) buildRawWidgets();
        buildTopButtons();
        updateSaveButtons();
        if (rawMode) {
            if (rawEditor != null) { rawEditor.setValue(rawSource); setFocused(rawEditor); }
        } else {
            rebuildInspectorWidgets();
            if (exprOpen) rebuildExprWidgets();
        }
        validateNow();
    }

    private void removeInspectorBoxes() {
        var focused = getFocused();
        if (focused != null && inspectorBoxes.contains(focused)) setFocused(null);
        for (EditBox box : inspectorBoxes) removeWidget(box);
        inspectorBoxes.clear();
        boxBindings.clear();
    }

    private void closeSearchWidget() {
        if (searchBox != null) {
            removeWidget(searchBox);
            if (getFocused() == searchBox) setFocused(null);
            searchBox = null;
        }
        searchOpen = false;
        searchResults = List.of();
    }

    @Override public void tick() {
        super.tick();
        updateContextAndValidation();
        if (rawMode && rawEditor != null) rawSource = rawEditor.getValue();
        if (pendingSave) {
            saveWaitTicks++;
            if (menu.saveRevision != saveRevisionAtRequest) {
                pendingSave = false;
                String server = menu.displayStatus();
                boolean ok = server.startsWith("Saved");
                statusMessage = FactoryMessages.status(server);
                statusError = !ok;
                if (ok && doc != null && Objects.equals(visualSource(), lastSaveAttemptSource)) doc.markSaved();
            } else if (saveWaitTicks > 100) {
                pendingSave = false;
                setStatus(tr("status.save_timeout"), true);
            }
        }
        updateSaveButtons();
    }

    private void buildTopButtons() {
        // Keep native AE2 input and narration while matching the palette button faces.
        for (TopButton spec : topButtons) {
            Component label = tr(spec.labelKey());
            AE2Button button = new AE2Button(spec.x(), spec.y(), spec.w(), 16, label, b -> runTopAction(spec.action())) {
                @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
                    boolean primary = spec.action().equals("save");
                    VisualUiTheme.drawAeButton(g, getX(), getY(), getWidth(), getHeight(), 0,
                            active, isHoveredOrFocused(), false, primary);
                    int color = !active ? VisualUiTheme.INK_MUTED : primary ? VisualUiTheme.INK_LIGHT : VisualUiTheme.INK_TEXT;
                    centered(g, fit(label.getString(), getWidth() - 6), getX() + getWidth() / 2, getY() + 4, color);
                }
            };
            button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(label));
            addRenderableWidget(button);
            if (spec.action().equals("undo")) undoButton = button;
            if (spec.action().equals("redo")) redoButton = button;
            if (spec.action().equals("save")) saveButton = button;
        }
    }

    private record TopButton(String action, String labelKey, int x, int y, int w) {}
    private final List<TopButton> topButtons = new ArrayList<>();

    private void runTopAction(String action) {
        switch (action) {
            case "back" -> switchToCode();
            case "save" -> saveVisual();
            case "undo" -> undoVisual();
            case "redo" -> redoVisual();
            case "refresh" -> refreshVisualIndex();
            default -> { }
        }
    }

    /**
     * The page uses a 427x240 virtual AE2 canvas (palette 4..108, workspace 112..326, inspector
     * 330..423). Narrow windows switch to a compact layout: palette + workspace only, origin at
     * the left edge when needed, with room for JEI on the right. In that mode the
     * inspector becomes an overlay over the workspace when a block is selected.
     */
    private static float compactLeft(int sw, float s) {
        // When the right ingredient strip fits, use surplus width for the left bookmark controls too.
        float free = sw - 330f * s;
        return Math.max(3f, (float) Math.floor(Math.min(free / 2, free - 93f)));
    }

    private void recalculateLayout() {
        boolean jeiTight = net.neoforged.fml.ModList.get().isLoaded("jei") && width < 720;
        compact = width < 520 || jeiTight;
        float s;
        if (compact) {
            s = Math.min(1f, Math.min((width - 96f) / 330f, height / 240f));
            if (s < 0.05f) s = 0.05f;
            scale = s;
            originX = compactLeft(width, s);
            // Reserve the bottom strip for JEI's own lower-left bookmark/config buttons so they never cover status.
            boolean liftForJei = net.neoforged.fml.ModList.get().isLoaded("jei");
            originY = Math.max(0f, (height - 240f * s) / 2f - (liftForJei ? 16f : 0f));
        } else {
            s = Math.min(1f, Math.min(width / 427f, height / 240f));
            if (s < 0.05f) s = 0.05f;
            scale = s;
            originX = (width - 427f * s) / 2f;
            originY = (height - 240f * s) / 2f;
        }
        margin = 4; gap = 4;
        topBarHeight = 24; bottomHeight = 20;
        paletteX = 4; paletteY = 24; paletteW = 104; paletteH = 196;
        workX = 112; workY = 24; workW = 214; workH = 196;
        if (compact) { inspX = 114; inspY = 24; inspW = 210; inspH = 196; canvasRight = 330; }
        else { inspX = 330; inspY = 24; inspW = 93; inspH = 196; canvasRight = 427; }
        var specs = new ArrayList<TopButton>();
        String[][] defs = {
                {"back", "button.back"}, {"save", "button.save"}, {"undo", "button.undo"},
                {"redo", "button.redo"}, {"refresh", "button.refresh"}
        };
        int[] widths = new int[defs.length];
        int buttonsW = 0;
        for (int i = 0; i < defs.length; i++) {
            widths[i] = font.width(trs(defs[i][1])) + 8;
            buttonsW += widths[i] + (i > 0 ? 2 : 0);
        }
        int avail = canvasRight - 2 * margin;
        if (buttonsW > avail) {
            // Very narrow: shrink gaps and cap per-button width so nothing overlaps.
            int cap = Math.max(20, (avail - (defs.length - 1) * 2) / defs.length);
            buttonsW = 0;
            for (int i = 0; i < defs.length; i++) { widths[i] = Math.min(widths[i], cap); buttonsW += widths[i] + (i > 0 ? 2 : 0); }
        }
        String title = trs("title");
        int maxTitle = Math.max(0, avail - buttonsW - 8);
        topTitleW = Math.min(font.width(title), maxTitle);
        if (topTitleW < 20) topTitleW = 0;
        int cx = canvasRight - margin - buttonsW;
        for (int i = 0; i < defs.length; i++) {
            specs.add(new TopButton(defs[i][0], defs[i][1], cx, 4, widths[i]));
            cx += widths[i] + 2;
        }
        topButtons.clear();
        topButtons.addAll(specs);
    }

    private double vx(double actualX) { return (actualX - originX) / scale; }
    private double vy(double actualY) { return (actualY - originY) / scale; }
    private Rect2i toActual(Rect2i virtual) {
        return new Rect2i(Math.round(originX + virtual.getX() * scale), Math.round(originY + virtual.getY() * scale),
                Math.max(0, Math.round(virtual.getWidth() * scale)), Math.max(0, Math.round(virtual.getHeight() * scale)));
    }

    /** 1.21.1 GuiGraphics.enableScissor takes unposed GUI coordinates; convert virtual canvas pixels. */
    private void scissorOn(GuiGraphics graphics, int x1, int y1, int x2, int y2) {
        int ax1 = (int) Math.round(originX + x1 * scale), ay1 = (int) Math.round(originY + y1 * scale);
        int ax2 = (int) Math.round(originX + x2 * scale), ay2 = (int) Math.round(originY + y2 * scale);
        graphics.enableScissor(ax1, ay1, Math.max(ax1, ax2), Math.max(ay1, ay2));
    }

    private static int windowGuiWidth() {
        try { var mc = net.minecraft.client.Minecraft.getInstance(); return mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledWidth() : 0; }
        catch (Throwable ignored) { return 0; }
    }
    private static int windowGuiHeight() {
        try { var mc = net.minecraft.client.Minecraft.getInstance(); return mc != null && mc.getWindow() != null ? mc.getWindow().getGuiScaledHeight() : 0; }
        catch (Throwable ignored) { return 0; }
    }
    private static boolean computeCompact(int sw) {
        return sw < 520 || (net.neoforged.fml.ModList.get().isLoaded("jei") && sw < 720);
    }

    /**
     * Actual drawn panel rectangle in GUI coordinates. JEI may query this before Screen.init, when
     * width/height are still zero, so the layout is derived from the live window GUI size instead.
     */
    public Rect2i visualPanelBounds() {
        int sw = width > 0 ? width : windowGuiWidth();
        int sh = height > 0 ? height : windowGuiHeight();
        if (sw <= 0 || sh <= 0) return new Rect2i(0, 0, 1, 1);
        boolean compactLayout = computeCompact(sw);
        float s;
        float ox, oy;
        if (compactLayout) {
            s = Math.min(1f, Math.min((sw - 96f) / 330f, sh / 240f));
            if (s < 0.05f) s = 0.05f;
            boolean liftForJei = net.neoforged.fml.ModList.get().isLoaded("jei");
            ox = compactLeft(sw, s); oy = Math.max(0f, (sh - 240f * s) / 2f - (liftForJei ? 16f : 0f));
        } else {
            s = Math.min(1f, Math.min(sw / 427f, sh / 240f));
            if (s < 0.05f) s = 0.05f;
            ox = (sw - 427f * s) / 2f; oy = (sh - 240f * s) / 2f;
        }
        return new Rect2i(Math.round(ox), Math.round(oy), Math.max(1, Math.round((compactLayout ? 330 : 427) * s)), Math.max(1, Math.round(240 * s)));
    }
    public int visualGuiLeft() { return visualPanelBounds().getX(); }
    public int visualGuiTop() { return visualPanelBounds().getY(); }
    public int visualGuiWidth() { return visualPanelBounds().getWidth(); }
    public int visualGuiHeight() { return visualPanelBounds().getHeight(); }
    public int visualScreenWidth() { int sw = windowGuiWidth(); return sw > 0 ? sw : width; }
    public int visualScreenHeight() { int sh = windowGuiHeight(); return sh > 0 ? sh : height; }
    public boolean visualCompactLayout() { return compact; }

    private void updateSaveButtons() {
        if (undoButton != null) undoButton.active = !rawMode && doc != null && doc.canUndo();
        if (redoButton != null) redoButton.active = !rawMode && doc != null && doc.canRedo();
        if (saveButton != null) saveButton.active = !pendingSave;
    }

    private void buildRawWidgets() {
        int editorX = 8, editorY = topBarHeight + 22;
        int editorW = Math.max(120, canvasRight - 16), editorH = Math.max(40, 240 - editorY - bottomHeight - 26);
        rawEditor = new MultiLineEditBox(font, editorX, editorY, editorW, editorH, Component.empty(), Component.translatable("gui.ae2lpt.visual.raw_page"));
        rawEditor.setCharacterLimit(FactoryCompiler.MAX_SOURCE_LENGTH);
        rawEditor.setValue(rawSource);
        addRenderableWidget(rawEditor);
        rawReparseButton = new AE2Button(canvasRight - margin - 96, 240 - bottomHeight - 20, 92, 16, tr("button.reparse"), b -> reparseRaw());
        addRenderableWidget(rawReparseButton);
    }

    /* ---------------- Saving and validation ---------------- */

    public boolean saveVisual() {
        String source = visualSource();
        if (parent != null) parent.applyVisualSource(source);
        pendingSave = true;
        saveWaitTicks = 0;
        saveRevisionAtRequest = menu.saveRevision;
        lastSaveAttemptSource = source;
        statusMessage = tr("status.saving");
        statusError = false;
        if (parent != null) parent.triggerSaveFromVisual(); else menu.saveCode(source);
        updateSaveButtons();
        return true;
    }

    private void closeOverlays() {
        if (searchOpen) closeSearchWidget();
        dropdownOpen = false;
        contextOpen = false;
    }

    private void updateContextAndValidation() {
        if (validatedRecipe != menu.recipeBound || validatedMaterials != menu.materialCount || validatedOutputs != menu.outputCount) {
            validateNow();
        }
    }

    private void validateNow() {
        validatedRecipe = menu.recipeBound;
        validatedMaterials = menu.materialCount;
        validatedOutputs = menu.outputCount;
        if (rawMode || doc == null || !doc.parsed()) { localError = null; validatedSource = visualSource(); return; }
        String source = doc.source();
        validatedSource = source;
        try {
            FactoryCompiler.compile(source, menu.recipeBound, Math.max(0, menu.materialCount), Math.max(0, menu.outputCount));
            localError = null;
        } catch (RuntimeException e) {
            localError = messageOf(e);
        }
    }

    private String defaultStatus() {
        if (rawMode) return trs("status.raw_mode", parseError);
        if (localError != null) return trs("status.invalid", FactoryMessages.status(localError).getString());
        String base = trs("status.valid");
        if (doc != null && doc.isDirty()) base += " · " + trs("status.unsaved");
        return base;
    }

    private void setStatus(Component message, boolean error) {
        // Keep the translation key until render, including when the language changes with this screen open.
        statusMessage = message;
        statusError = error;
    }

    private static String messageOf(Throwable error) {
        String message = error.getMessage();
        return message == null || message.isBlank() ? error.getClass().getSimpleName() : message;
    }

    private void reparseRaw() {
        if (!rawMode) return;
        String source = visualSource();
        VisualDocument parsed = VisualDocument.parse(source);
        if (!parsed.parsed()) {
            parseError = parsed.parseError() == null ? "" : parsed.parseError();
            setStatus(tr("status.parse_error", parseError), true);
            return;
        }
        rawMode = false;
        doc = parsed;
        parseError = "";
        rawSource = source;
        selectedId = null;
        previews.clear();
        closeOverlays();
        validatedSource = "\u0000";
        validateNow();
        rebuildWidgets();
        setStatus(tr("status.reparsed"), false);
    }

    /* ---------------- Mutation helpers ---------------- */

    private boolean selectedIsContainer() {
        if (rawMode || doc == null || selectedId == null) return false;
        Node node = doc.findNode(selectedId);
        return node instanceof NativeFunc || node instanceof NativeIf || node instanceof NativeWhile || node instanceof NativeChannel
                || node instanceof SfmTrigger || node instanceof SfmIf;
    }

    private void afterHistoryChange() {
        blockGesture.cancel();
        if (doc == null) return;
        if (selectedId != null && doc.findNode(selectedId) == null) selectedId = null;
        closeOverlays();
        validateNow();
        rebuildInspectorWidgets();
    }

    private void afterMutation(boolean rebuildWidgets) {
        if (doc != null) {
            if (selectedId != null && doc.findNode(selectedId) == null) selectedId = doc.rootNodes().isEmpty() ? null : doc.rootNodes().get(0).id;
        }
        validateNow();
        if (rebuildWidgets) rebuildInspectorWidgets();
    }

    private boolean applyUserFieldEdit(String nodeId, String path, String value, boolean typing) {
        if (rawMode || doc == null || !doc.parsed()) return false;
        try {
            boolean changed = doc.setField(nodeId, path, value);
            pendingSave = false;
            if (changed) {
                statusMessage = null;
                statusError = false;
                afterMutation(false);
                if (selectedId != null) selectedId = selectedId;
                if (nodeId != null && doc.findNode(nodeId) != null) selectedId = nodeId;
            }
            return changed;
        } catch (RuntimeException e) {
            pendingSave = false;
            setStatus(FactoryMessages.status(messageOf(e)), true);
            return false;
        }
    }

    /* ---------------- Slot references ---------------- */

    private record SlotRef(String key, String nodeId, String path, String raw, String effective) {}
    private record ClauseRef(Node node, int clauseIndex) {}

    private List<SlotRef> allSlotRefs() {
        var out = new ArrayList<SlotRef>();
        if (doc == null) return out;
        collectSlots(doc.rootNodes(), out);
        return out;
    }

    private void collectSlots(List<Node> nodes, List<SlotRef> out) {
        if (nodes == null) return;
        for (Node n : nodes) {
            if (n instanceof NativeTransfer t) {
                String raw = doc.fieldText(t, "selector");
                String effective = t.selectorCanonical == null || t.selectorCanonical.isBlank() ? raw : t.selectorCanonical;
                out.add(new SlotRef(t.id + "/selector", t.id, "selector", raw, effective));
            } else if (n instanceof NativeInteract it && it.usingItem != null) {
                out.add(new SlotRef(it.id + "/usingItem", it.id, "usingItem", it.usingItem, it.usingItem));
            } else if (n instanceof SfmRoute r) {
                for (int i = 0; i < r.clauses.size(); i++) {
                    String path = "resources[" + i + "].selector";
                    String raw = doc.fieldText(r, path);
                    String effective = doc.effectiveSelector(r, r.clauses.get(i));
                    out.add(new SlotRef(r.id + "/" + path, r.id, path, raw, effective));
                }
            }
            for (List<Node> child : childLists(n)) collectSlots(child, out);
        }
    }

    private static List<List<Node>> childLists(Node n) {
        var lists = new ArrayList<List<Node>>();
        if (n instanceof NativeFunc x) lists.add(x.body);
        else if (n instanceof NativeIf x) { lists.add(x.body); if (x.elseBody != null) lists.add(x.elseBody); }
        else if (n instanceof NativeWhile x) lists.add(x.body);
        else if (n instanceof NativeChannel x) lists.add(x.body);
        else if (n instanceof SfmTrigger x) lists.add(x.body);
        else if (n instanceof SfmIf x) {
            for (SfmBranch b : x.branches) lists.add(b.body);
            if (x.otherwise != null) lists.add(x.otherwise);
        }
        return lists;
    }

    private SlotRef findSlotRef(String key) {
        if (key == null) return null;
        for (SlotRef ref : allSlotRefs()) if (ref.key().equals(key)) return ref;
        return null;
    }

    private SlotRef findSlotByNode(String nodeId, String path) {
        for (SlotRef ref : allSlotRefs()) if (ref.nodeId().equals(nodeId) && ref.path().equals(path)) return ref;
        return null;
    }

    /* ---------------- Resource preview carousel ---------------- */

    private String currentMember(String slotKey, List<String> members) {
        if (members == null || members.isEmpty()) return "";
        if (members.size() == 1) return members.get(0);
        long now = System.currentTimeMillis();
        PreviewState state = previews.computeIfAbsent(slotKey, k -> { PreviewState s = new PreviewState(); s.lastMs = now; return s; });
        if (!state.hovering && state.lastMs > 0) state.elapsedMs += Math.max(0, now - state.lastMs);
        state.lastMs = now;
        int idx = (int) ((state.elapsedMs / CAROUSEL_PERIOD_MS) % members.size());
        if (idx < 0) idx = 0;
        state.index = idx;
        return members.get(idx);
    }

    private void updatePreviewHover(double mouseX, double mouseY) {
        long now = System.currentTimeMillis();
        boolean overlays = searchOpen || dropdownOpen || contextOpen;
        Set<String> seen = new HashSet<>();
        for (IRow row : currentRows) {
            if (row.kind != R_PREVIEW || row.slotKey == null) continue;
            SlotRef ref = findSlotRef(row.slotKey);
            if (ref == null) continue;
            VisualFamilies.Result result = index.resolve(ref.effective());
            if (!result.status().equals(VisualFamilies.MULTI) || result.members().size() < 2) continue;
            seen.add(row.slotKey);
            PreviewState state = previews.computeIfAbsent(row.slotKey, k -> { PreviewState s = new PreviewState(); s.lastMs = now; return s; });
            boolean hover = row.visible && !overlays && inside(rect(row.x, row.absY, row.w, row.h), mouseX, mouseY);
            if (!hover && state.hovering) {
                // resume from the accumulated elapsed time; the gap while hovering is not counted.
            } else if (!state.hovering && state.lastMs > 0) {
                state.elapsedMs += Math.max(0, now - state.lastMs);
            }
            state.hovering = hover;
            state.lastMs = now;
        }
        // Workspace inline resource previews also pause rotation on hover (same per-slot timer as inspector rows).
        if (!exprOpen && !rawMode && doc != null && !inspectorOverlay()) {
            flattenWorkspace();
            int viewTop = workY + 14, viewBottom = workspaceViewBottom();
            Rect2i viewport = rect(workX + 1, viewTop, workW - 2, Math.max(0, viewBottom - viewTop));
            for (WRow row : workspaceRows) {
                if (row.kind() != 0 || !(row.node() instanceof NativeTransfer t)) continue;
                String key = t.id + "/selector";
                if (seen.contains(key)) continue;
                SlotRef ref = findSlotRef(key);
                if (ref == null) continue;
                VisualFamilies.Result result = index.resolve(ref.effective());
                if (!result.status().equals(VisualFamilies.MULTI) || result.members().size() < 2) continue;
                int[] g = workspaceRowGeom(row);
                int inlineW = nativeInlineWidth(row, g[2]);
                if (inlineW <= 0) continue;
                Rect2i full = rect(g[0] + g[2] - inlineW - 3, g[1] + 2, inlineW, 12);
                Rect2i clip = clipRect(full, viewport);
                if (clip == null) continue;
                PreviewState state = previews.computeIfAbsent(key, k -> { PreviewState s = new PreviewState(); s.lastMs = now; return s; });
                boolean hover = !overlays && inside(clip, mouseX, mouseY);
                if (!hover && state.hovering) {
                    // keep accumulated time frozen while hovered
                } else if (!state.hovering && state.lastMs > 0) {
                    state.elapsedMs += Math.max(0, now - state.lastMs);
                }
                state.hovering = hover;
                state.lastMs = now;
                seen.add(key);
            }
        }
        if (exprOpen) {
            for (VisualExpressionLayout.Box b : exprLayoutBoxes) {
                if (!b.slotLeaf() || !(b.sel() instanceof VisualExpression.SelLeaf leaf)) continue;
                VisualFamilies.Result result = index.resolve(leaf.base);
                if (!result.status().equals(VisualFamilies.MULTI) || result.members().size() < 2) continue;
                int bx = exprTreeView.getX() + 3 + b.x(), by = exprTreeView.getY() + 2 + b.y() - exprScroll;
                Rect2i clip = clipRect(rect(bx, by, b.w(), b.h()), exprTreeView);
                String slotKey = exprNodeId + "/" + exprDocPath + "#" + b.path();
                PreviewState state = previews.computeIfAbsent(slotKey, k -> { PreviewState s = new PreviewState(); s.lastMs = now; return s; });
                boolean hover = clip != null && !searchOpen && inside(clip, mouseX, mouseY);
                if (!hover && state.hovering) {
                } else if (!state.hovering && state.lastMs > 0) {
                    state.elapsedMs += Math.max(0, now - state.lastMs);
                }
                state.hovering = hover;
                state.lastMs = now;
            }
        }
    }

    private int exprRowX(int depth) { return exprTreeView.getX() + 4 + Math.min(depth, 11) * 7; }
    private int exprRowWidth(int depth) { return Math.max(20, exprTreeView.getX() + exprTreeView.getWidth() - 4 - exprRowX(depth)); }

    /* ---------------- Rendering ---------------- */

    @Override public void render(GuiGraphics graphics, int actualMouseX, int actualMouseY, float partialTick) {
        int mouseX = (int) Math.floor(vx(actualMouseX));
        int mouseY = (int) Math.floor(vy(actualMouseY));
        graphics.fill(0, 0, width, height, 0xFF16171F);
        if (rawMode && rawEditor != null) rawSource = rawEditor.getValue();
        if (!rawMode) {
            refreshRowGeometry();
            updatePreviewHover(mouseX, mouseY);
        }
        var pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(originX, originY, 0f);
            pose.scale(scale, scale, 1f);
            if (exprOpen) {
                // The condition modal draws its own fully opaque background; nothing underneath is rendered.
            } else {
                VisualUiTheme.drawAePanel(graphics, 0, 0, canvasRight, 240, VisualUiTheme.AE_PANEL);
                drawBars(graphics);
                drawPalette(graphics, mouseX, mouseY);
                if (rawMode) drawRawMode(graphics);
                else {
                    boolean overlayInspector = inspectorOverlay();
                    // Items render above flat widgets on 1.21. Skip the hidden layer behind the compact inspector.
                if (!overlayInspector) drawWorkspace(graphics, mouseX, mouseY);
                    if (!compact || overlayInspector) drawInspector(graphics, mouseX, mouseY);
                }
            }
            for (Renderable renderable : renderables) {
                if (searchOpen && renderable == searchBox) continue;
                if (exprOpen) continue; // modal renders only its own content on an opaque backdrop
                renderable.render(graphics, mouseX, mouseY, partialTick);
            }
            if (rawMode && rawReparseButton != null) rawReparseButton.render(graphics, mouseX, mouseY, partialTick);
            if (!exprOpen) drawBottomBar(graphics);
            drawOverlays(graphics, mouseX, mouseY);
        } finally {
            pose.popPose();
        }
    }

    private void drawRawMode(GuiGraphics graphics) {
        int right = canvasRight - margin;
        graphics.fill(workX, workY, right, workY + workH, COLOR_PANEL);
        graphics.renderOutline(workX, workY, right - workX, workH, COLOR_MID);
        String message = trs("status.raw_mode", parseError);
        graphics.drawString(font, font.plainSubstrByWidth(message, right - workX - 8), workX + 4, workY + 4, COLOR_DARK, false);
        graphics.drawString(font, font.plainSubstrByWidth(trs("raw.help"), right - workX - 8), workX + 4, workY + 16, 0xFF4A4D60, false);
    }

    private void drawBars(GuiGraphics graphics) {
        graphics.fill(2, 2, canvasRight - 2, topBarHeight - 1, VisualUiTheme.AE_PANEL_ALT);
        graphics.fill(2, 2, canvasRight - 2, 3, VisualUiTheme.AE_HI);
        graphics.fill(2, topBarHeight - 2, canvasRight - 2, topBarHeight - 1, VisualUiTheme.AE_SH);
        graphics.fill(2, topBarHeight - 1, canvasRight - 2, topBarHeight, VisualUiTheme.AE_HI_SOFT);
        if (topTitleW > 0) {
            String title = trs("title");
            graphics.drawString(font, font.plainSubstrByWidth(title, topTitleW), margin + 2, 8, VisualUiTheme.INK_TEXT, false);
        }
    }

    private void drawBottomBar(GuiGraphics graphics) {
        int y = 240 - bottomHeight;
        graphics.fill(2, y, canvasRight - 2, 238, VisualUiTheme.AE_PANEL_ALT);
        graphics.fill(2, y, canvasRight - 2, y + 1, VisualUiTheme.AE_SH);
        graphics.fill(2, y + 1, canvasRight - 2, y + 2, VisualUiTheme.AE_HI_SOFT);
        String status = visualStatus();
        int statusColor = visualStatusIsError() ? VisualUiTheme.INK_ERR : (localError == null ? VisualUiTheme.INK_OK : VisualUiTheme.INK_TEXT);
        String note = tr("boundary.note").getString();
        // JEI may keep its left controls beside the panel after a resize, even away from the bottom edge.
        int leftX = margin + 2;
        if (net.neoforged.fml.ModList.get().isLoaded("jei")) {
            leftX = Math.max(leftX, (int) Math.ceil((37f - originX) / scale));
        }
        int totalAvail = Math.max(40, canvasRight - margin - 2 - leftX);
        int rightMax = Math.min(totalAvail - 60, font.width(note));
        int leftMax = Math.max(40, totalAvail - rightMax - 8);
        String leftText = fit(status, leftMax);
        graphics.drawString(font, leftText, leftX, y + 6, statusColor, false);
        if (rightMax >= 32) {
            String rightText = font.plainSubstrByWidth(note, rightMax);
            if (!rightText.equals(note) && rightMax > 10) rightText = font.plainSubstrByWidth(note, rightMax - font.width("…")) + "…";
            graphics.drawString(font, rightText, canvasRight - margin - 2 - font.width(rightText), y + 6, VisualUiTheme.INK_MUTED, false);
        }
    }

    /* ---------------- Palette ---------------- */

    private record PaletteGroup(String headerKey, int color, String[] types) {}
    private static final PaletteGroup[] NATIVE_GROUPS = {
            new PaletteGroup("palette.cat_setup", 0xFF6C5B9E, new String[]{"import", "name"}),
            new PaletteGroup("palette.cat_resource", 0xFF2F7F73, new String[]{"get", "put", "wait", "redstone"}),
            new PaletteGroup("palette.cat_control", 0xFFB46A2B, new String[]{"if", "ifelse", "while", "func", "channel", "call", "break", "done"}),
            new PaletteGroup("palette.cat_interact", 0xFFA65364, new String[]{"touch", "hit"})
    };
    private static final PaletteGroup[] SFM_GROUPS = {
            new PaletteGroup("palette.cat_setup", 0xFF6C5B9E, new String[]{"name"}),
            new PaletteGroup("palette.cat_trigger", 0xFF9A7B2F, new String[]{"every", "every_pulse"}),
            new PaletteGroup("palette.cat_flow", 0xFF3F6FA8, new String[]{"if", "ifelse", "forget"}),
            new PaletteGroup("palette.cat_data", 0xFF2F7F73, new String[]{"input", "output"})
    };

    private void rebuildPaletteRows() {
        var rows = new ArrayList<PaletteRow>();
        if (doc == null && !rawMode) { paletteRows = rows; paletteContentHeight = 0; return; }
        boolean sfm = doc != null && doc.dialect() == Dialect.SFM;
        boolean hasSfmName = false;
        if (sfm) for (Node n : doc.rootNodes()) if (n instanceof SfmName) hasSfmName = true;
        int y = paletteY + 4;
        for (PaletteGroup group : sfm ? SFM_GROUPS : NATIVE_GROUPS) {
            rows.add(new PaletteRow("", group.headerKey(), paletteX + 4, y, paletteW - 8, 10, true, true, group.color()));
            y += 11;
            String[] types = group.types();
            for (int i = 0; i < types.length; i++) {
                String type = types[i];
                int bx = paletteX + 4 + (i % 2) * 49;
                int by = y + (i / 2) * 15;
                boolean enabled = !(sfm && type.equals("name") && hasSfmName);
                rows.add(new PaletteRow(type, group.headerKey(), bx, by, 48, 14, false, enabled, group.color()));
            }
            y += ((types.length + 1) / 2) * 15 + 3;
        }
        paletteRows = rows;
        paletteContentHeight = Math.max(0, y - (paletteY + 4));
    }

    private void drawPalette(GuiGraphics graphics, int mouseX, int mouseY) {
        VisualUiTheme.drawAePanel(graphics, paletteX, paletteY, paletteW, paletteH, VisualUiTheme.AE_TRAY);
        rebuildPaletteRows();
        int maxScroll = Math.max(0, paletteContentHeight - (paletteH - 8));
        paletteScroll = Math.max(0, Math.min(paletteScroll, maxScroll));
        int top = paletteY + 2, bottom = paletteY + paletteH - 2;
        scissorOn(graphics, paletteX + 1, top, paletteX + paletteW - 2, bottom);
        String hoverTip = null;
        for (PaletteRow row : paletteRows) {
            int y = row.y() - paletteScroll;
            if (y + row.h() < top || y > bottom) continue;
            if (row.header()) {
                graphics.fill(row.x(), y, row.x() + row.w(), y + row.h() - 1, 0xFFCBCDD9);
                graphics.fill(row.x(), y, row.x() + 3, y + row.h() - 1, row.color());
                graphics.fill(row.x() + 3, y + row.h() - 2, row.x() + row.w(), y + row.h() - 1, VisualUiTheme.AE_SH);
                String label = trs(row.category());
                graphics.drawString(font, font.plainSubstrByWidth(label, row.w() - 7), row.x() + 6, y + 1, VisualUiTheme.INK_TEXT, false);
                continue;
            }
            boolean hover = inside(rect(row.x(), y, row.w(), row.h()), mouseX, mouseY);
            if (hover) hoverTip = trs("palette.tip." + row.type());
            VisualUiTheme.drawAeButton(graphics, row.x(), y, row.w(), row.h() - 1, VisualUiTheme.commandInk(row.type(), row.color()), row.enabled(), hover, false, false);
            String label = trs("palette." + row.type());
            graphics.drawString(font, font.plainSubstrByWidth(label, row.w() - 8), row.x() + 6, y + 3, row.enabled() ? VisualUiTheme.INK_TEXT : VisualUiTheme.INK_MUTED, false);
        }
        graphics.disableScissor();
        if (paletteContentHeight > paletteH - 8) {
            VisualUiTheme.drawAeScrollbar(graphics, paletteX + paletteW - 6, top + 1, bottom - top - 2, paletteScroll, maxScroll, paletteH - 8, paletteContentHeight);
        }
        if (inside(rect(paletteX, paletteY, paletteW, paletteH), mouseX, mouseY)) drawHoverTip(graphics, hoverTip, mouseX, mouseY, Math.min(canvasRight - 8, 230));
    }

    private void drawHoverTip(GuiGraphics graphics, String text, int mouseX, int mouseY, int maxWidth) {
        if (text == null || text.isEmpty()) return;
        String shown = font.plainSubstrByWidth(text, Math.max(16, maxWidth - 10));
        int w = font.width(shown) + 10;
        int x = Math.max(margin, Math.min(mouseX + 8, canvasRight - w - 2));
        int y = mouseY + 16;
        if (y + 17 > 240 - bottomHeight) y = Math.max(topBarHeight + 2, mouseY - 18);
        VisualUiTheme.drawTooltipCard(graphics, x, y, w, 17, VisualUiTheme.FOCUS_ACCENT);
        graphics.drawString(font, shown, x + 5, y + 5, VisualUiTheme.INK_LIGHT, false);
    }

    private void handlePaletteClick(double mouseX, double mouseY) {
        if (!inside(rect(paletteX, paletteY, paletteW, paletteH), mouseX, mouseY)) return;
        rebuildPaletteRows();
        for (PaletteRow row : paletteRows) {
            if (row.header()) continue;
            if (inside(rect(row.x(), row.y() - paletteScroll, row.w(), row.h()), mouseX, mouseY)) {
                if (!row.enabled()) { setStatus(tr("status.add_failed"), true); return; }
                if (rawMode || doc == null) { setStatus(tr("status.add_failed"), true); return; }
                addVisualBlock(row.type());
                return;
            }
        }
    }

    /* ---------------- Workspace blocks ---------------- */

    private static VisualUiTheme.BlockTone blockTone(Node node) {
        if (node instanceof NativeImport || node instanceof NativeName || node instanceof SfmName) return VisualUiTheme.TONE_SETUP;
        if (node instanceof NativeTransfer t) return t.get ? VisualUiTheme.TONE_SOURCE : VisualUiTheme.TONE_TARGET;
        if (node instanceof SfmRoute r) return r.input ? VisualUiTheme.TONE_SOURCE : VisualUiTheme.TONE_TARGET;
        if (node instanceof NativeTimed) return VisualUiTheme.TONE_TIMING;
        if (node instanceof SfmTrigger) return VisualUiTheme.TONE_TIMING;
        if (node instanceof NativeInteract) return VisualUiTheme.TONE_INTERACT;
        if (node instanceof SfmForget) return VisualUiTheme.TONE_LOGIC;
        if (node instanceof NativeIf || node instanceof NativeWhile || node instanceof NativeFunc || node instanceof NativeChannel || node instanceof SfmIf) return VisualUiTheme.TONE_CONTROL;
        if (node instanceof NativeCall || node instanceof NativeSimple) return VisualUiTheme.TONE_CONTROL;
        return VisualUiTheme.TONE_NEUTRAL;
    }

    private static int blockColor(Node node) {
        return blockTone(node).ink;
    }

    private String blockLabel(Node node) {
        if (node instanceof SfmTrigger t) return trs(t.pulse ? "block.every_pulse" : "block.every");
        if (node instanceof SfmRoute r) return trs(r.input ? "block.input" : "block.output");
        if (node instanceof SfmIf n) return trs(n.otherwise != null ? "block.ifelse" : "block.if");
        if (node instanceof NativeIf n) return trs(n.elseBody != null ? "block.ifelse" : "block.if");
        return trs("block." + node.type());
    }

    private String workspaceHoverRaw;

    private String sourceLineFor(Node node) {
        if (node == null || doc == null || node.line <= 0) return "";
        String[] lines = doc.source().split("\n", -1);
        return node.line - 1 < lines.length ? lines[node.line - 1].stripTrailing() : "";
    }

    private String summary(Node node) {
        if (node instanceof NativeImport n) return String.join(", ", n.tags);
        if (node instanceof NativeName n) return n.value;
        if (node instanceof NativeFunc n) return n.name;
        if (node instanceof NativeCall n) return n.name;
        if (node instanceof NativeIf n) return n.condition;
        if (node instanceof NativeWhile n) return n.condition;
        if (node instanceof NativeChannel || node instanceof NativeSimple || node instanceof NativeTransfer) return "";
        if (node instanceof NativeTimed n) return (n.redstone ? n.tag + " " : "") + n.value + " " + n.unit;
        if (node instanceof NativeInteract n) {
            var b = new StringBuilder(n.target == null ? "" : n.target);
            if (n.face != null && !n.face.isBlank() && !n.face.equals("up")) b.append(" on ").append(n.face);
            if (n.usingItem != null) b.append(" using ").append(n.usingItem).append(" in ").append(n.usingContainer);
            if (n.holdingRaw != null) b.append(" holding ").append(n.holdingRaw);
            return b.toString();
        }
        if (node instanceof SfmName n) return n.name;
        if (node instanceof SfmTrigger t) {
            if (t.pulse) return "EVERY REDSTONE PULSE DO";
            return "EVERY " + (t.intervalRaw == null || t.intervalRaw.isBlank() ? "1" : t.intervalRaw) + (t.global ? " GLOBAL" : "")
                    + " " + (t.unit.equals("seconds") ? "SECONDS" : "TICKS")
                    + (t.offsetRaw != null && !t.offsetRaw.isBlank() ? " PLUS " + t.offsetRaw : "") + " DO";
        }
        if (node instanceof SfmForget f) {
            var labels = new ArrayList<String>();
            for (SfmLabel l : f.labels) labels.add(l.text);
            return String.join(", ", labels);
        }
        if (node instanceof SfmRoute r) {
            var b = new StringBuilder();
            for (int i = 0; i < r.clauses.size(); i++) {
                SfmClause c = r.clauses.get(i);
                if (i > 0) b.append(',');
                b.append(' ');
                if (c.must) b.append("MUST ");
                if (c.amountRaw != null && !c.amountRaw.isBlank()) b.append(c.amountRaw).append(' ');
                b.append(c.rawSelector == null ? "minecraft::item" : c.rawSelector);
            }
            if (r.exclusionsRaw != null && !r.exclusionsRaw.isBlank()) b.append(" EXCEPT ").append(r.exclusionsRaw);
            b.append(r.input ? " FROM " : " TO ");
            var dest = new ArrayList<String>();
            for (SfmLabel l : r.destinations) dest.add(l.text);
            b.append(String.join(", ", dest));
            if (r.side != null && !r.side.isBlank()) b.append(' ').append(r.side.toUpperCase(Locale.ROOT)).append(" SIDE");
            return b.toString();
        }
        if (node instanceof SfmIf c) return "IF " + (c.branches.isEmpty() ? "" : c.branches.get(0).condition) + " THEN";
        return node.type();
    }

    private void flattenWorkspace() {
        var rows = new ArrayList<WRow>();
        int y = 0;
        if (doc != null && doc.parsed()) y = flattenItems(doc.rootNodes(), rows, 0, 0);
        workspaceRows = rows;
        workspaceContentHeight = y + 3;
    }

    /** Compact, unselected workspace reserves one independent row at the bottom for onboarding guidance. */
    private boolean workspaceGuideVisible() { return compact && !inspectorOverlay() && !exprOpen; }
    private int workspaceViewBottom() { return workY + workH - (workspaceGuideVisible() ? 24 : 2); }

    private int flattenItems(List<Node> items, List<WRow> rows, int depth, int y) {
        if (items != null) for (Node node : items) y = flattenNode(node, rows, depth, y);
        return y;
    }

    private int addWRow(List<WRow> rows, Node node, int kind, int depth, int y, String label, String summary, boolean selectable) {
        int h = kind == 1 ? 5 : 16;
        rows.add(new WRow(node, kind, depth, y, h, label, summary, selectable));
        return y + h;
    }

    private int flattenElseIfChain(NativeIf n, List<WRow> rows, int depth, int y) {
        y = addWRow(rows, n, 2, depth, y, trs("block.elseif"), n.condition, true);
        y = flattenItems(n.body, rows, depth + 1, y);
        if (n.elseBody != null) {
            if (n.elseBody.size() == 1 && n.elseBody.get(0) instanceof NativeIf nested) {
                y = flattenElseIfChain(nested, rows, depth, y);
            } else {
                y = addWRow(rows, n, 2, depth, y, trs("block.else"), "", true);
                y = flattenItems(n.elseBody, rows, depth + 1, y);
            }
        }
        return y;
    }

    private int flattenNode(Node node, List<WRow> rows, int depth, int y) {
        if (node instanceof NativeFunc f) {
            y = addWRow(rows, node, 0, depth, y, blockLabel(node), summary(node), true);
            y = flattenItems(f.body, rows, depth + 1, y);
            return addWRow(rows, node, 1, depth, y, "end", "", false);
        }
        if (node instanceof NativeChannel c) {
            y = addWRow(rows, node, 0, depth, y, blockLabel(node), summary(node), true);
            y = flattenItems(c.body, rows, depth + 1, y);
            return addWRow(rows, node, 1, depth, y, "end", "", false);
        }
        if (node instanceof NativeIf n) {
            y = addWRow(rows, node, 0, depth, y, blockLabel(node), summary(node), true);
            y = flattenItems(n.body, rows, depth + 1, y);
            if (n.elseBody != null) {
                if (n.elseBody.size() == 1 && n.elseBody.get(0) instanceof NativeIf nested) {
                    y = flattenElseIfChain(nested, rows, depth, y);
                } else {
                    y = addWRow(rows, node, 2, depth, y, trs("block.else"), "", true);
                    y = flattenItems(n.elseBody, rows, depth + 1, y);
                }
            }
            return addWRow(rows, node, 1, depth, y, "", "", false);
        }
        if (node instanceof NativeWhile w) {
            y = addWRow(rows, node, 0, depth, y, blockLabel(node), summary(node), true);
            y = flattenItems(w.body, rows, depth + 1, y);
            return addWRow(rows, node, 1, depth, y, "", "", false);
        }
        if (node instanceof SfmTrigger t) {
            y = addWRow(rows, node, 0, depth, y, blockLabel(node), summary(node), true);
            if (t.body.isEmpty()) y = addWRow(rows, node, 3, depth + 1, y, "", trs("workspace.branch_empty"), false);
            else y = flattenItems(t.body, rows, depth + 1, y);
            return addWRow(rows, node, 1, depth, y, "END", "", false);
        }
        if (node instanceof SfmIf c) {
            for (int i = 0; i < c.branches.size(); i++) {
                SfmBranch branch = c.branches.get(i);
                y = addWRow(rows, node, i == 0 ? 0 : 2, depth, y, trs(i == 0 ? "block.if" : "block.elseif"), branch.condition, true);
                if (branch.body.isEmpty()) y = addWRow(rows, node, 3, depth + 1, y, "", trs("workspace.branch_empty"), false);
                else y = flattenItems(branch.body, rows, depth + 1, y);
            }
            if (c.otherwise != null) {
                y = addWRow(rows, node, 2, depth, y, trs("block.else"), "", true);
                if (c.otherwise.isEmpty()) y = addWRow(rows, node, 3, depth + 1, y, "", trs("workspace.branch_empty"), false);
                else y = flattenItems(c.otherwise, rows, depth + 1, y);
            }
            return addWRow(rows, node, 1, depth, y, "END", "", false);
        }
        return addWRow(rows, node, 0, depth, y, blockLabel(node), summary(node), true);
    }

    private void drawWorkspace(GuiGraphics graphics, int mouseX, int mouseY) {
        inlineFields.clear();
        workspaceHoverRaw = null;
        VisualUiTheme.drawAeWell(graphics, workX, workY, workW, workH, VisualUiTheme.CANVAS_BG);
        VisualUiTheme.drawCanvasGrid(graphics, workX + 2, workY + 2, workW - 4, workH - 4);
        graphics.fill(workX + 2, workY + 2, workX + workW - 2, workY + 13, 0xFF1D1F2C);
        graphics.fill(workX + 2, workY + 13, workX + workW - 2, workY + 14, 0xFF33364A);
        String heading = trs("workspace.title") + " · " + (doc != null && doc.dialect() == Dialect.SFM ? trs("dialect.sfm") : trs("dialect.native"));
        graphics.drawString(font, font.plainSubstrByWidth(heading, workW - 10), workX + 5, workY + 3, 0xFFA6ADC2, false);
        int viewTop = workY + 14, viewBottom = workspaceViewBottom();
        int avail = viewBottom - viewTop;
        flattenWorkspace();
        int maxScroll = Math.max(0, workspaceContentHeight - avail);
        workspaceScroll = Math.max(0, Math.min(workspaceScroll, maxScroll));
        if (workspaceRows.isEmpty()) {
            int cy = viewTop + Math.max(10, avail / 2 - 10);
            String empty = trs("workspace.empty");
            centered(graphics, font.plainSubstrByWidth(empty, workW - 12), workX + workW / 2, cy, VisualUiTheme.INK_LIGHT);
            centered(graphics, trs("workspace.empty_hint"), workX + workW / 2, cy + 12, 0xFF8E95AD);
            return;
        }
        scissorOn(graphics, workX + 1, viewTop, workX + workW - 1, viewBottom);
        // Pass 1: continuous C-frame / branch sockets drawn behind child statements.
        for (int i = 0; i < workspaceRows.size(); i++) drawWorkspaceFrameBack(graphics, i, viewTop, viewBottom);
        // Pass 2: mechanical blocks (pastel enamel Scratch x AE2 blocks).
        for (int ri = 0; ri < workspaceRows.size(); ri++) {
            WRow row = workspaceRows.get(ri);
            int[] g = workspaceGeom(row, viewTop);
            int x = g[0], y = g[1], w = g[2];
            if (y + row.h() + 8 < viewTop || y > viewBottom) continue;
            Node node = row.node();
            if (row.kind() == 1) continue;
            if (row.kind() == 3) { drawEmptySocket(graphics, x + 3, y + 1, w - 6, 14, row.summary()); continue; }
            VisualUiTheme.BlockTone tone = blockTone(node);
            boolean hover = inside(rect(workX + 1, viewTop, workW - 2, avail), mouseX, mouseY) && inside(rect(x, y, w, row.h()), mouseX, mouseY)
                    && searchRect.getWidth() == 0 && !exprOpen;
            if (hover) workspaceHoverRaw = sourceLineFor(node);
            drawMechanicalHeader(graphics, row, x, y, w, tone, hover);
        }
        // Draw tongues last. The first child meets the inside shoulder, the foot returns to its own axis.
        for (int i = 0; i < workspaceRows.size(); i++) {
            WRow row = workspaceRows.get(i);
            int boundary = viewTop + row.y() + row.h() - workspaceScroll;
            if (row.kind() == 3 || boundary + 2 < viewTop || boundary > viewBottom) continue;
            int[] at = workspaceGeom(row, viewTop);
            int axis = at[0];
            if (i + 1 < workspaceRows.size() && workspaceRows.get(i + 1).depth() > row.depth()) {
                axis = workspaceGeom(workspaceRows.get(i + 1), viewTop)[0];
            }
            VisualUiTheme.drawJoint(graphics, axis, boundary, blockTone(row.node()).fill);
        }
        drawReorder(graphics, mouseX, mouseY);
        if (mainDragging && mainDragSnapRect != null) {
            int sx = mainDragSnapRect.getX(), sy = mainDragSnapRect.getY(), sw = mainDragSnapRect.getWidth(), sh = mainDragSnapRect.getHeight();
            graphics.fill(sx, sy, sx + sw, sy + sh, 0x444B84D4);
            VisualUiTheme.outline(graphics, sx - 1, sy - 1, sw + 2, sh + 2, 0xFF7CC4FF);
            for (int i = 0; i < 3; i++) {
                int px = sx + sw / 2 - 22 + i * 16;
                graphics.fill(px, sy + 2, px + 10, sy + 4, 0xFFDCEBFF);
                graphics.fill(px + 2, sy + 4, px + 8, sy + 6, 0xFF7CC4FF);
            }
        }
        graphics.disableScissor();
        if (workspaceGuideVisible()) {
            int gy = workY + workH - 21;
            graphics.fill(workX + 2, gy, workX + workW - 2, gy + 17, 0xFF191B28);
            graphics.fill(workX + 2, gy, workX + workW - 2, gy + 1, VisualUiTheme.TONE_CONTROL.ink);
            centered(graphics, font.plainSubstrByWidth(trs("workspace.guide"), workW - 10), workX + workW / 2, gy + 4, 0xFFEDE2CC);
        }
        if (blockGesture.held()) {
            Drop drop = workspaceDrop(blockGesture.id(), workspaceRowAt(mouseX, mouseY), mouseY);
            String key = !blockGesture.dragging() ? "move.held" : drop == null ? "move.cancel"
                    : drop == Drop.SWAP ? "move.swap" : "move.insert";
            drawHoverTip(graphics, Component.translatable("gui.ae2lpt.factory.quick." + key).getString(),
                    mouseX, mouseY + 8, Math.min(canvasRight - 8, 230));
        } else if (mainDragging && mainDragType != null) {
            drawHoverTip(graphics, trs("palette.tip." + mainDragType), (int) mainDragMouseX, (int) mainDragMouseY + 10, Math.min(canvasRight - 8, 230));
        } else if (workspaceHoverRaw != null && !workspaceHoverRaw.isEmpty() && !exprOpen && getFocused() == null) {
            drawHoverTip(graphics, workspaceHoverRaw, mouseX, mouseY, Math.min(workW - 8, 230));
        }
        if (workspaceContentHeight > avail) {
            VisualUiTheme.drawAeScrollbar(graphics, workX + workW - 7, viewTop + 1, avail - 2, workspaceScroll, maxScroll, avail, workspaceContentHeight);
        }
    }

    private static boolean isContainerNode(Node n) {
        return n instanceof NativeWhile || n instanceof NativeFunc || n instanceof NativeChannel || n instanceof SfmTrigger;
    }
    private static boolean isBranchRow(WRow r) {
        return (r.node() instanceof NativeIf || r.node() instanceof SfmIf) && (r.kind() == 0 || r.kind() == 2);
    }
    private int[] workspaceGeom(WRow row, int viewTop) {
        int x = workX + 3 + Math.min(row.depth(), 8) * 11;
        int y = viewTop + row.y() - workspaceScroll;
        int right = workX + workW - 9;
        return new int[]{x, y, Math.max(20, right - x)};
    }
    private void drawWorkspaceFrameBack(GuiGraphics g, int i, int top, int bottom) {
        WRow row = workspaceRows.get(i);
        if (row.kind() != 1 && !isBranchRow(row) && !isContainerNode(row.node())) return;
        int[] at = workspaceGeom(row, top);
        int x = at[0], y = at[1];
        var tone = blockTone(row.node());
        if (row.kind() == 1) {
            if (y + row.h() < top || y > bottom) return;
            int right = x + Math.min(103, at[2]);
            g.fill(x, y, right, y + 5, tone.fill);
            g.fill(x, y, x + 3, y + 5, tone.ink);
            g.fill(x + 3, y + 4, right, y + 5, VisualUiTheme.darken(tone.fill, 0.27f));
            return;
        }
        if (row.kind() == 3 || y > bottom) return;
        int next = i + 1;
        while (next < workspaceRows.size() && workspaceRows.get(next).depth() > row.depth()) next++;
        int from = Math.max(y + row.h(), top);
        int to = Math.min(bottom, top - workspaceScroll
                + (next == workspaceRows.size() ? workspaceContentHeight : workspaceRows.get(next).y()));
        if (to <= from) return;
        g.fill(x, from, x + 11, to, tone.fill);
        g.fill(x, from, x + 3, to, tone.ink);
        g.fill(x + 10, from, x + 11, to, tone.sh);
    }

    private void drawEmptySocket(GuiGraphics g, int x, int y, int w, int h, String text) {
        g.fill(x, y, x + w, y + h, 0xFF1A1C2A);
        VisualUiTheme.outline(g, x, y, w, h, 0xFF4B5068);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xAA0C0D15);
        String shown = trs("workspace.empty_socket");
        centered(g, font.plainSubstrByWidth(shown, w - 8), x + w / 2, y + 3, 0xFF9EA5BC);
    }
    private void centered(GuiGraphics g, String text, int cx, int y, int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, false);
    }

    private String fit(String text, int max) {
        if (text == null || max <= 0) return "";
        if (font.width(text) <= max) return text;
        int room = max - font.width("…");
        return room > 0 ? font.plainSubstrByWidth(text, room) + "…" : "";
    }

    private String displaySelector(String selector, ItemStack stack, int available) {
        if (!stack.isEmpty() && !selector.startsWith("#") && !selector.contains("*")
                && !selector.contains("?") && !selector.contains("&") && !selector.contains("!")) {
            String name = stack.getHoverName().getString();
            if (font.width(name) <= available) return name;
        }
        if (font.width(selector) <= available) return selector;
        int separator = selector.lastIndexOf(':');
        if (separator >= 0 && separator + 1 < selector.length()) {
            String shortName = (selector.startsWith("#") ? "#" : "") + selector.substring(separator + 1);
            return fit(shortName, available);
        }
        return fit(selector, available);
    }

    private static String glyph(Node n) {
        if (n instanceof NativeTransfer t) return t.get ? "get" : "put";
        if (n instanceof SfmRoute r) return r.input ? "get" : "put";
        if (n instanceof NativeImport) return "imp";
        if (n instanceof NativeTimed) return "wait";
        if (n instanceof NativeWhile || n instanceof NativeChannel || n instanceof SfmTrigger) return "loop";
        if (n instanceof NativeName || n instanceof SfmName) return "blocks";
        return "code";
    }

    private void drawMechanicalHeader(GuiGraphics g, WRow row, int x, int y, int w,
            VisualUiTheme.BlockTone tone, boolean hover) {
        int right = x + w;
        int fill = hover ? VisualUiTheme.lighten(tone.fill, 0.13f) : tone.fill;
        boolean selected = row.node().id.equals(selectedId);
        g.fill(x, y, right, y + 16, fill);
        g.fill(x, y, x + 3, y + 16, tone.ink);
        g.fill(x + 3, y, right, y + 1, tone.hi);
        g.fill(right - 1, y + 1, right, y + 15, tone.sh);
        g.fill(x + 3, y + 15, right, y + 16, VisualUiTheme.darken(fill, 0.27f));
        if (selected || hover) VisualUiTheme.outline(g, x, y, w, 16,
                selected ? VisualUiTheme.FOCUS_ACCENT : 0xFF83AFD8);
        VisualUiTheme.drawGlyph(g, glyph(row.node()), x + 5, y + 3, VisualUiTheme.INK_TEXT);
        int tx = x + 18;
        int slot = nativeInlineWidth(row, w);
        String lbl = fit(row.label(), Math.max(16, w - slot - 25));
        g.drawString(font, lbl, tx, y + 4, VisualUiTheme.INK_TEXT, false);
        tx += font.width(lbl) + 4;
        if (row.node() instanceof NativeTransfer t && slot > 0) {
            String raw = t.selectorRaw == null ? "" : t.selectorRaw;
            String selector = t.selectorCanonical == null || t.selectorCanonical.isBlank() ? raw : t.selectorCanonical;
            VisualFamilies.Result result = index.resolve(selector);
            ItemStack stack = ItemStack.EMPTY;
            if (result.hasIcon() && !result.members().isEmpty()) {
                String member = result.status().equals(VisualFamilies.MULTI)
                        ? currentMember(t.id + "/selector", result.members()) : result.members().get(0);
                stack = index.stackFor(member);
            }
            int ix = right - slot - 3;
            VisualUiTheme.drawAeFieldWell(g, ix, y + 2, slot, 12, hover, false, false);
            int pad = 3;
            if (!stack.isEmpty()) {
                VisualUiTheme.drawMiniItemSlot(g, stack, ix + 1, y + 3);
                pad = 14;
            }
            String item = displaySelector(raw.isBlank() ? selector : raw, stack, slot - pad - 2);
            g.drawString(font, item, ix + pad, y + 4, VisualUiTheme.INK_TEXT, false);
            String amount = transferQuantity(t);
            if (!amount.isEmpty() && ix - tx >= 33) {
                int aw = Math.min(ix - tx - 16, Math.max(17, font.width(amount) + 7));
                if (t.must && font.width(amount) > aw - 5 && t.amount != null) amount = t.amount;
                int fillColor = t.must ? tone.ink : VisualUiTheme.AE_SLOT_BG;
                inlineFields.add(new InlineField(t.id, "amount", rect(tx, y + 2, aw, 12)));
                VisualUiTheme.drawGaugePill(g, tx, y + 2, aw, 12, fillColor, tone.ink, false);
                centered(g, fit(amount, aw - 5), tx + aw / 2, y + 4, t.must ? 0xFFFFFFFF : VisualUiTheme.INK_TEXT);
                tx += aw + 3;
            }
            if (ix > tx + 8) {
                String dest = t.dest == null ? "" : t.dest;
                String label = fit(dest, ix - tx - 3);
                inlineFields.add(new InlineField(t.id, "dest", rect(tx, y + 2, font.width(label), 12)));
                g.drawString(font, label, tx, y + 4, VisualUiTheme.INK_TEXT, false);
            }
            return;
        }
        int space = right - tx - 3;
        String value = row.summary();
        if (value == null || value.isEmpty() || space < 12) return;
        if (row.node() instanceof NativeWhile || isBranchRow(row)) {
            int sw = Math.min(space, font.width(value) + 13);
            VisualUiTheme.drawHexBox(g, tx, y + 2, sw, 12, 0xFFDFF2EA, 0xFF437E70, 0xFFF4FFFB);
            g.drawString(font, VisualUiTheme.conditionLabel(font, value, sw - 12), tx + 6, y + 4, 0xFF204E47, false);
        } else if (row.node() instanceof NativeTimed) {
            int sw = Math.min(space, font.width(value) + 10);
            VisualUiTheme.drawGaugePill(g, tx, y + 2, sw, 12, VisualUiTheme.AE_SLOT_BG, tone.ink, false);
            centered(g, fit(value, sw - 6), tx + sw / 2, y + 4, VisualUiTheme.INK_TEXT);
        } else {
            int sw = Math.min(space, font.width(value) + 7);
            VisualUiTheme.drawAeFieldWell(g, tx, y + 2, sw, 12, hover, false, false);
            g.drawString(font, fit(value, sw - 5), tx + 3, y + 4, VisualUiTheme.INK_TEXT, false);
        }
    }

    private WRow workspaceRowAt(double mouseX, double mouseY) {
        if (mouseX < workX || mouseX >= workX + workW || mouseY < workY + 14 || mouseY >= workspaceViewBottom()) return null;
        int viewTop = workY + 14;
        int relY = (int) mouseY - viewTop + workspaceScroll;
        for (WRow row : workspaceRows) {
            if (row.selectable() && relY >= row.y() && relY < row.y() + row.h()) {
                int x = workX + 3 + Math.min(row.depth(), 8) * 11;
                int right = workX + workW - 9;
                if (mouseX >= x && mouseX < right) return row;
            }
        }
        return null;
    }

    /* ---------------- Inspector ---------------- */

    private IRow newRow(int kind, int h) { IRow r = new IRow(); r.kind = kind; r.h = h; return r; }
    private IRow label(String text, int colorKind) { IRow r = newRow(R_LABEL, 10); r.text = text; r.arg = colorKind; return r; }
    private IRow header(String text) { IRow r = newRow(R_HEADER, 13); r.text = text; return r; }
    private IRow note(String text) { IRow r = newRow(R_NOTE, 10); r.text = text; return r; }
    private IRow edit(String nodeId, String path, String caption, int maxLength) { IRow r = newRow(R_EDIT, 26); r.nodeId = nodeId; r.path = path; r.caption = caption; r.arg = maxLength; return r; }
    private IRow stepper(String nodeId, String path, String caption, int minValue, boolean optional) { IRow r = newRow(R_STEPPER, 26); r.nodeId = nodeId; r.path = path; r.caption = caption; r.minValue = minValue; r.optional = optional; return r; }
    private IRow check(String nodeId, String path, String caption, boolean checked) { IRow r = newRow(R_CHECK, 14); r.nodeId = nodeId; r.path = path; r.caption = caption; r.checked = checked; return r; }
    private IRow dropdown(String nodeId, String path, String caption, String value, String kind, List<String> options) { IRow r = newRow(R_DROPDOWN, 25); r.nodeId = nodeId; r.path = path; r.caption = caption; r.value = value; r.dropdownKind = kind; r.options = options; return r; }
    private IRow preview(String slotKey, String nodeId, String path) { IRow r = newRow(R_PREVIEW, 16); r.slotKey = slotKey; r.nodeId = nodeId; r.path = path; return r; }
    private IRow searchButton(String slotKey, String nodeId, String path) { IRow r = newRow(R_BUTTON, 13); r.slotKey = slotKey; r.nodeId = nodeId; r.path = path; r.action = "search"; r.text = trs("search.button"); return r; }
    private IRow button(String action, String text, String arg) { IRow r = newRow(R_BUTTON, 14); r.action = action; r.text = text; r.arg = 0; r.value = arg; return r; }
    private IRow exprRow(String nodeId, String path, String caption, String value) { IRow r = newRow(R_EXPR, 27); r.nodeId = nodeId; r.path = path; r.caption = caption; r.value = value == null ? "" : value; return r; }

    private List<IRow> buildInspectorRows() {
        var rows = new ArrayList<IRow>();
        if (rawMode || doc == null || font == null) return rows;
        int innerW = Math.max(40, inspW - 8);
        int x = inspX + 4;
        int[] y = {0};
        java.util.function.Consumer<IRow> add = r -> { r.x = x; r.w = innerW; r.y = y[0]; y[0] += r.h; rows.add(r); };
        Node node = selectionOnly || selectedId == null ? null : doc.findNode(selectedId);
        if (node == null) {
            add.accept(note(trs("inspector.none")));
            inspectorContentHeight = y[0];
            return rows;
        }
        // Block-level action buttons: duplicate / delete / move up / move down.
        {
            var actions = List.of(
                    new String[]{"duplicate", trs("context.duplicate")},
                    new String[]{"delete", trs("context.delete")},
                    new String[]{"up", trs("context.up")},
                    new String[]{"down", trs("context.down")});
            int bx = x, by = y[0], maxX = x + innerW;
            int used = 0;
            for (String[] a : actions) {
                int bw = Math.min(innerW, font.width(a[1]) + 6);
                if (bx + bw > maxX) { bx = x; by += 13; }
                IRow r = newRow(R_BUTTON, 12); r.action = "block_" + a[0]; r.text = a[1]; r.x = bx; r.w = bw; r.y = by; rows.add(r);
                bx += bw + 2;
            }
            y[0] = by + 14;
        }
        add.accept(header(blockLabel(node) + " · " + node.id));
        String containerHint = selectedIsContainer() ? trs("inspector.container_hint") : "";
        if (node instanceof NativeImport n) {
            add.accept(edit(n.id, "tags", trs("field.tags"), 1024));
            add.accept(note(trs("field.device_note")));
        } else if (node instanceof NativeName n) {
            add.accept(edit(n.id, "value", trs("field.name"), 128));
        } else if (node instanceof NativeFunc n) {
            add.accept(edit(n.id, "name", trs("field.name"), 128));
            add.accept(note(containerHint));
        } else if (node instanceof NativeCall n) {
            add.accept(edit(n.id, "name", trs("field.name"), 128));
        } else if (node instanceof NativeIf n) {
            add.accept(exprRow(n.id, "condition", trs("field.condition"), doc.fieldText(n, "condition")));
            if (n.elseBody == null) add.accept(button("add_else", trs("button.add_else"), ""));
            add.accept(note(containerHint));
        } else if (node instanceof NativeWhile n) {
            add.accept(exprRow(n.id, "condition", trs("field.condition"), doc.fieldText(n, "condition")));
            add.accept(note(containerHint));
        } else if (node instanceof NativeChannel) {
            add.accept(note(containerHint));
        } else if (node instanceof NativeTransfer n) {
            add.accept(check(n.id, "must", trs("field.must"), n.must));
            add.accept(stepper(n.id, "amount", trs("field.amount"), 1, !n.must));
            add.accept(edit(n.id, "selector", trs("field.selector"), 4096));
            add.accept(preview(n.id + "/selector", n.id, "selector"));
            add.accept(searchButton(n.id + "/selector", n.id, "selector"));
            add.accept(edit(n.id, "dest", trs("field.dest"), 128));
            add.accept(note(trs("field.device_note")));
            add.accept(dropdown(n.id, "face", trs("field.face"), n.face == null ? "" : n.face, "face", FACE_OPTIONS));
        } else if (node instanceof NativeTimed n) {
            if (n.redstone) {
                add.accept(edit(n.id, "tag", trs("field.tag"), 128));
                add.accept(note(trs("field.device_note")));
            }
            add.accept(stepper(n.id, "value", n.redstone ? trs("field.value") : trs("field.value_wait"), 1, false));
            add.accept(dropdown(n.id, "unit", trs("field.unit"), n.unit, "unit", UNIT_NATIVE_OPTIONS));
        } else if (node instanceof NativeInteract n) {
            add.accept(edit(n.id, "target", trs("field.target"), 128));
            add.accept(note(trs("field.device_note")));
            add.accept(dropdown(n.id, "face", trs("field.face"), n.face == null ? "up" : n.face, "face", FACE_OPTIONS_REQUIRED));
            if (n.usingItem != null) {
                add.accept(edit(n.id, "usingItem", trs("field.using_item"), 128));
                add.accept(preview(n.id + "/usingItem", n.id, "usingItem"));
                add.accept(searchButton(n.id + "/usingItem", n.id, "usingItem"));
                add.accept(edit(n.id, "usingContainer", trs("field.using_container"), 128));
                add.accept(note(trs("field.device_note")));
            }
            if (n.holdingRaw != null) add.accept(edit(n.id, "holding", trs("field.holding"), 512));
        } else if (node instanceof SfmName n) {
            add.accept(edit(n.id, "name", trs("field.name"), 128));
        } else if (node instanceof SfmTrigger t) {
            add.accept(check(t.id, "pulse", trs("field.pulse"), t.pulse));
            if (!t.pulse) {
                add.accept(stepper(t.id, "interval", trs("field.interval"), 1, false));
                add.accept(dropdown(t.id, "unit", trs("field.unit"), t.unit.equals("seconds") ? "SECONDS" : "TICKS", "trigger_unit", UNIT_TRIGGER_OPTIONS));
                add.accept(check(t.id, "global", trs("field.global"), t.global));
                add.accept(stepper(t.id, "offset", trs("field.offset"), 0, true));
            }
            add.accept(note(containerHint));
        } else if (node instanceof SfmRoute r) {
            add.accept(note(trs("field.resource_note")));
            for (int i = 0; i < r.clauses.size(); i++) {
                SfmClause c = r.clauses.get(i);
                String base = "resources[" + i + "].";
                add.accept(header(trs("field.resource_clause", i + 1)));
                add.accept(check(r.id, base + "must", trs("field.must"), c.must));
                add.accept(stepper(r.id, base + "amount", trs("field.amount"), 1, !c.must));
                add.accept(edit(r.id, base + "selector", trs("field.selector"), 4096));
                add.accept(preview(r.id + "/" + base + "selector", r.id, base + "selector"));
                add.accept(searchButton(r.id + "/" + base + "selector", r.id, base + "selector"));
            }
            add.accept(edit(r.id, "exclusions", trs("field.exclusions"), 4096));
            add.accept(note(trs("field.exclusions_note")));
            add.accept(edit(r.id, "destinations", trs("field.destinations"), 512));
            add.accept(note(trs("field.device_note")));
            add.accept(dropdown(r.id, "side", trs("field.side"), r.side == null ? "" : r.side, "side", SIDE_OPTIONS));
        } else if (node instanceof SfmForget f) {
            add.accept(edit(f.id, "labels", trs("field.labels"), 1024));
            add.accept(note(trs("field.device_note")));
        } else if (node instanceof SfmIf c) {
            for (int i = 0; i < c.branches.size(); i++) {
                String cp = "cond[" + i + "]";
                String raw;
                try { raw = doc.fieldText(c, cp); } catch (RuntimeException e) { raw = ""; }
                add.accept(exprRow(c.id, cp, trs(i == 0 ? "field.branch_if" : "field.branch_elseif"), raw));
            }
            add.accept(button("add_elseif", trs("button.add_elseif"), ""));
            if (c.otherwise == null) add.accept(button("add_else", trs("button.add_else"), ""));
            else add.accept(note(trs("field.else_note")));
            add.accept(note(containerHint));
        }
        y[0] += 4;
        inspectorContentHeight = y[0];
        return rows;
    }

    private void positionRows(List<IRow> rows) {
        int viewTop = inspY + 20, viewBottom = inspY + inspH - 2;
        int avail = Math.max(10, viewBottom - viewTop);
        int maxScroll = Math.max(0, inspectorContentHeight - avail);
        inspectorScroll = Math.max(0, Math.min(inspectorScroll, maxScroll));
        for (IRow r : rows) {
            r.absY = viewTop + r.y - inspectorScroll;
            r.visible = r.absY >= viewTop && r.absY + r.h <= viewBottom;
        }
    }

    private String transferQuantity(NativeTransfer transfer) {
        String amount = transfer.amount == null ? "" : transfer.amount;
        if (!transfer.must) return amount;
        return Component.translatable("gui.ae2lpt.factory.short.must").getString() + " " + amount;
    }

    /** The item preview, its hover timer and JEI all use the exact same selector rectangle. */
    private int nativeInlineWidth(WRow row, int w) {
        if (!(row.node() instanceof NativeTransfer transfer)) return 0;
        String amount = transferQuantity(transfer);
        int number = amount.isEmpty() ? 0 : Math.max(17, font.width(amount) + 7) + 3;
        int label = font.width(row.label());
        int device = transfer.dest == null ? 0 : Math.min(44, font.width(transfer.dest));
        return Math.clamp(w - Math.max(Math.clamp(90 + label, 116, 126), 28 + label + number + device), 44, 76);
    }
    private int[] workspaceRowGeom(WRow row) {
        return workspaceGeom(row, workY + 14);
    }

    private void refreshWorkspaceSlotGeometry() {
        if (rawMode || doc == null || font == null || exprOpen) return;
        if (inspectorOverlay()) return; // inspector overlay covers the workspace
        flattenWorkspace();
        int viewTop = workY + 14, viewBottom = workspaceViewBottom();
        Rect2i viewport = rect(workX + 1, viewTop, workW - 2, Math.max(0, viewBottom - viewTop));
        for (WRow row : workspaceRows) {
            if (row.kind() != 0 || !(row.node() instanceof NativeTransfer t)) continue;
            int[] g = workspaceRowGeom(row);
            int inlineW = nativeInlineWidth(row, g[2]);
            if (inlineW <= 0) continue;
            String key = t.id + "/selector";
            if (slotFullVirtual.containsKey(key)) continue; // inspector preview has priority when visible
            Rect2i full = rect(g[0] + g[2] - inlineW - 3, g[1] + 2, inlineW, 12);
            slotFullVirtual.put(key, full);
            Rect2i clip = clipRect(full, viewport);
            if (clip != null) slotAreas.put(key, clip);
        }
    }

    private void refreshRowGeometry() {
        slotAreas.clear();
        slotFullVirtual.clear();
        if (exprOpen) { currentRows = List.of(); refreshExpressionGeometry(); return; }
        if (rawMode || doc == null || font == null) { currentRows = List.of(); refreshExpressionGeometry(); return; }
        currentRows = buildInspectorRows();
        positionRows(currentRows);
        int viewTop = inspY + 20, viewBottom = inspY + inspH - 2;
        for (IRow r : currentRows) if (r.kind == R_PREVIEW && r.slotKey != null) {
            Rect2i full = rect(r.x, r.absY, r.w, r.h);
            slotFullVirtual.put(r.slotKey, full);
            Rect2i clip = clipRect(full, rect(inspX + 1, viewTop, inspW - 2, viewBottom - viewTop));
            if (clip != null) slotAreas.put(r.slotKey, clip);
        }
        refreshExpressionGeometry();
        if (!exprOpen) refreshWorkspaceSlotGeometry();
    }

    private static Rect2i clipRect(Rect2i a, Rect2i b) {
        if (a == null || b == null) return null;
        int x1 = Math.max(a.getX(), b.getX()), y1 = Math.max(a.getY(), b.getY());
        int x2 = Math.min(a.getX() + a.getWidth(), b.getX() + b.getWidth());
        int y2 = Math.min(a.getY() + a.getHeight(), b.getY() + b.getHeight());
        return x2 > x1 && y2 > y1 ? new Rect2i(x1, y1, x2 - x1, y2 - y1) : null;
    }

    private void rebuildInspectorWidgets() {
        removeInspectorBoxes();
        if (rawMode || doc == null || font == null) return;
        currentRows = buildInspectorRows();
        positionRows(currentRows);
        updatingBoxes = true;
        try {
            for (IRow r : currentRows) {
                if (r.kind != R_EDIT && r.kind != R_STEPPER) continue;
                Node node = doc.findNode(r.nodeId);
                if (node == null) continue;
                String path = r.kind == R_STEPPER && r.action == null ? r.path : r.path;
                String value;
                try { value = doc.fieldText(node, path); } catch (RuntimeException e) { continue; }
                int bx = r.kind == R_EDIT ? r.x : r.x + 15;
                int bw = r.kind == R_EDIT ? r.w : Math.max(20, r.w - 30);
                int by = (r.absY > 0 ? r.absY : inspY + 20) + 10;
                EditBox box = new InsetEditBox(bx, by, bw, 14, Component.empty());
                box.setMaxLength(r.kind == R_EDIT ? Math.max(1, r.arg) : 19);
                box.setValue(value == null ? "" : value);
                box.setVisible(r.visible);
                String bindPath = r.path;
                box.setResponder(text -> onInspectorBoxChanged(box, bindPath, text));
                FieldBinding binding = new FieldBinding(r.nodeId, bindPath);
                boxBindings.put(box, binding);
                inspectorBoxes.add(box);
                addRenderableWidget(box);
            }
        } finally {
            updatingBoxes = false;
        }
        syncInspectorBoxGeometry();
    }

    private void syncInspectorBoxGeometry() {
        if (rawMode || doc == null) return;
        updatingBoxes = true;
        try {
            int boxIndex = 0;
            for (IRow r : currentRows) {
                if (r.kind != R_EDIT && r.kind != R_STEPPER) continue;
                if (boxIndex >= inspectorBoxes.size()) break;
                EditBox box = inspectorBoxes.get(boxIndex++);
                int bx = r.kind == R_EDIT ? r.x : r.x + 15;
                int bw = r.kind == R_EDIT ? r.w : Math.max(20, r.w - 30);
                int by = r.absY + 10;
                box.setX(bx); box.setY(by); box.setWidth(bw); box.setHeight(14);
                box.setVisible(r.visible);
                Node node = doc.findNode(r.nodeId);
                if (node != null) {
                    String value;
                    try { value = doc.fieldText(node, r.path); } catch (RuntimeException e) { value = ""; }
                    if (value == null) value = "";
                    if (!box.isFocused() && !value.equals(box.getValue())) box.setValue(value);
                }
            }
        } finally { updatingBoxes = false; }
    }

    /** Refresh box text after a successful external replacement; rejected drops never call this. */
    private void syncBoxesAfterExternalEdit(String nodeId, String path) {
        if (doc == null) return;
        updatingBoxes = true;
        try {
            for (Map.Entry<EditBox, FieldBinding> entry : boxBindings.entrySet()) {
                EditBox box = entry.getKey();
                FieldBinding binding = entry.getValue();
                Node node = doc.findNode(binding.nodeId());
                if (node == null) continue;
                String value;
                try { value = doc.fieldText(node, binding.path()); } catch (RuntimeException e) { continue; }
                if (value == null) value = "";
                boolean edited = Objects.equals(binding.nodeId(), nodeId) && Objects.equals(binding.path(), path);
                if (edited || !box.isFocused()) {
                    box.setValue(value);
                    if (edited) { box.setCursorPosition(value.length()); box.setHighlightPos(value.length()); }
                }
            }
        } finally { updatingBoxes = false; }
    }

    private void onInspectorBoxChanged(EditBox box, String path, String text) {
        if (updatingBoxes) return;
        FieldBinding binding = boxBindings.get(box);
        if (binding == null) return;
        if (rawMode || doc == null) return;
        boolean changed = applyUserFieldEdit(binding.nodeId(), path, text, true);
        if (changed) syncInspectorBoxGeometry();
    }

    private void drawInspector(GuiGraphics graphics, int mouseX, int mouseY) {
        VisualUiTheme.drawAePanel(graphics, inspX, inspY, inspW, inspH, VisualUiTheme.AE_PANEL);
        String title = trs("inspector.title");
        if (inspectorOverlay()) {
            String back = trs("inspector.overview");
            graphics.drawString(font, back, inspX + inspW - 5 - font.width(back), inspY + 5, VisualUiTheme.INK_MUTED, false);
        }
        graphics.drawString(font, font.plainSubstrByWidth(title, inspW - 8), inspX + 5, inspY + 5, VisualUiTheme.INK_TEXT, false);
        graphics.fill(inspX + 4, inspY + 15, inspX + inspW - 4, inspY + 16, VisualUiTheme.AE_SH);
        graphics.fill(inspX + 4, inspY + 16, inspX + inspW - 4, inspY + 17, VisualUiTheme.AE_HI_SOFT);
        if (rawMode || doc == null) return;
        refreshRowGeometry();
        syncInspectorBoxGeometry();
        int viewTop = inspY + 20, viewBottom = inspY + inspH - 2;
        int maxScroll = Math.max(0, inspectorContentHeight - Math.max(10, viewBottom - viewTop));
        if (inspectorScroll > maxScroll) inspectorScroll = maxScroll;
        scissorOn(graphics, inspX + 1, viewTop, inspX + inspW - 1, viewBottom);
        for (IRow r : currentRows) {
            if (!r.visible) continue;
            int ay = r.absY;
            switch (r.kind) {
                case R_HEADER -> {
                    graphics.fill(r.x, ay, r.x + r.w, ay + 11, 0xFFB5B9C9);
                    graphics.fill(r.x, ay, r.x + 3, ay + 11, VisualUiTheme.FOCUS_ACCENT);
                    graphics.drawString(font, font.plainSubstrByWidth(r.text, r.w - 7), r.x + 5, ay + 2, VisualUiTheme.INK_TEXT, false);
                }
                case R_LABEL, R_NOTE -> graphics.drawString(font, font.plainSubstrByWidth(r.text, r.w), r.x, ay + 1, r.kind == R_NOTE ? VisualUiTheme.INK_MUTED : VisualUiTheme.INK_TEXT, false);
                case R_EDIT -> graphics.drawString(font, font.plainSubstrByWidth(r.caption, r.w), r.x, ay, VisualUiTheme.INK_TEXT, false);
                case R_STEPPER -> {
                    graphics.drawString(font, font.plainSubstrByWidth(r.caption, r.w), r.x, ay, VisualUiTheme.INK_TEXT, false);
                    int by = ay + 10;
                    drawSmallButton(graphics, r.x, by, 14, 14, "-", insideLabel(mouseX, mouseY, r.x, by, 14, 14));
                    drawSmallButton(graphics, r.x + r.w - 14, by, 14, 14, "+", insideLabel(mouseX, mouseY, r.x + r.w - 14, by, 14, 14));
                }
                case R_CHECK -> {
                    boolean hover = inside(rect(r.x, ay, r.w, r.h), mouseX, mouseY);
                    VisualUiTheme.drawAeFieldWell(graphics, r.x, ay, 10, 10, hover, r.checked, false);
                    if (r.checked) { graphics.fill(r.x + 2, ay + 2, r.x + 8, ay + 8, VisualUiTheme.TONE_TARGET.ink); }
                    graphics.drawString(font, font.plainSubstrByWidth(r.caption, r.w - 14), r.x + 13, ay + 1, hover ? VisualUiTheme.INK_TEXT : VisualUiTheme.INK_MUTED, false);
                }
                case R_DROPDOWN -> {
                    graphics.drawString(font, font.plainSubstrByWidth(r.caption, r.w), r.x, ay, VisualUiTheme.INK_TEXT, false);
                    int by = ay + 10;
                    boolean hover = inside(rect(r.x, by, r.w, 14), mouseX, mouseY);
                    VisualUiTheme.drawAeFieldWell(graphics, r.x, by, r.w, 14, hover, false, true);
                    String val = optionLabel(r.dropdownKind, r.value);
                    graphics.drawString(font, font.plainSubstrByWidth(val, Math.max(0, r.w - 14)), r.x + 3, by + 3, VisualUiTheme.INK_TEXT, false);
                }
                case R_PREVIEW -> drawPreviewRow(graphics, r, mouseX, mouseY);
                case R_EXPR -> {
                    graphics.drawString(font, font.plainSubstrByWidth(r.caption, r.w), r.x, ay, VisualUiTheme.INK_TEXT, false);
                    int by = ay + 10;
                    boolean hover = inside(rect(r.x, by, r.w, 14), mouseX, mouseY);
                    VisualUiTheme.drawAeFieldWell(graphics, r.x, by, r.w, 14, hover, false, false);
                    String preview = r.value == null ? "" : r.value;
                    graphics.drawString(font, font.plainSubstrByWidth(preview, Math.max(0, r.w - 6)), r.x + 3, by + 3, VisualUiTheme.TONE_LOGIC.ink, false);
                }
                case R_BUTTON -> {
                    boolean hover = inside(rect(r.x, ay, r.w, r.h - 1), mouseX, mouseY);
                    boolean search = "search".equals(r.action);
                    boolean enabled = !search || searchEnabledFor(r);
                    VisualUiTheme.drawAeButton(graphics, r.x, ay, r.w, r.h - 1, 0, enabled, hover, false, false);
                    int color = enabled ? VisualUiTheme.INK_TEXT : VisualUiTheme.INK_MUTED;
                    int tx = r.x + Math.max(2, (r.w - font.width(r.text)) / 2);
                    graphics.drawString(font, font.plainSubstrByWidth(r.text, r.w - 4), tx, ay + Math.max(1, (r.h - 9) / 2), color, false);
                }
                default -> { }
            }
        }
        graphics.disableScissor();
        if (inspectorContentHeight > Math.max(10, viewBottom - viewTop)) {
            VisualUiTheme.drawAeScrollbar(graphics, inspX + inspW - 6, viewTop + 1, viewBottom - viewTop - 2, inspectorScroll, maxScroll, viewBottom - viewTop, inspectorContentHeight);
        }
    }

    private boolean insideLabel(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    private void drawSmallButton(GuiGraphics graphics, int x, int y, int w, int h, String label, boolean hover) {
        VisualUiTheme.drawAeButton(graphics, x, y, w, h, 0, true, hover, false, false);
        graphics.drawString(font, label, x + Math.max(1, (w - font.width(label)) / 2), y + 3, VisualUiTheme.INK_TEXT, false);
    }

    private boolean searchEnabledFor(IRow r) {
        if (doc == null || rawMode) return false;
        SlotRef ref = findSlotRef(r.slotKey);
        if (ref == null) return false;
        return VisualDropRules.acceptsItemDrop(ref.effective());
    }

    private void drawPreviewRow(GuiGraphics graphics, IRow r, int mouseX, int mouseY) {
        SlotRef ref = findSlotRef(r.slotKey);
        if (ref == null) return;
        VisualFamilies.Result result = index.resolve(ref.effective());
        String status = result.status();
        int x = r.x, y = r.absY, w = r.w, h = r.h;
        if (result.hasIcon()) {
            String member = status.equals(VisualFamilies.MULTI) ? currentMember(r.slotKey, result.members()) : (result.members().isEmpty() ? "" : result.members().get(0));
            ItemStack stack = index.stackFor(member);
            if (!stack.isEmpty()) {
                VisualUiTheme.drawAeFieldWell(graphics, x, y, w, 15, false, false, false);
                VisualUiTheme.drawMiniItemSlot(graphics, stack, x + 2, y + 2);
                int tx = x + 16;
                String text = displaySelector(member, stack, w - 18);
                if (status.equals(VisualFamilies.MULTI)) {
                    int idx = 0;
                    for (int i = 0; i < result.members().size(); i++) if (result.members().get(i).equals(member)) idx = i;
                    String count = " " + (idx + 1) + "/" + result.members().size();
                    text = fit(text, w - 18 - font.width(count)) + count;
                }
                graphics.drawString(font, font.plainSubstrByWidth(text, Math.max(0, x + w - tx - 2)), tx, y + 3, VisualUiTheme.INK_TEXT, false);
                return;
            }
        }
        String text;
        if (status.equals(VisualFamilies.EMPTY)) text = trs("preview.empty");
        else {
            String label = switch (status) {
                case VisualFamilies.LITERAL, VisualFamilies.SINGLE -> trs("preview.single");
                case VisualFamilies.MULTI -> trs("preview.members", result.members().size());
                case VisualFamilies.NO_MEMBERS -> trs("preview.no_members");
                case VisualFamilies.NON_ITEM -> trs("preview.non_item");
                case VisualFamilies.RECIPE_PARAMETER -> trs("preview.recipe_parameter");
                default -> trs("preview.unknown");
            };
            String original = ref.raw().trim();
            text = original.isEmpty() ? label : label + " · " + original;
        }
        graphics.drawString(font, font.plainSubstrByWidth(text, w), x, y + 3, VisualUiTheme.INK_MUTED, false);
    }

    /* ---------------- Option labels ---------------- */

    private String optionLabel(String kind, String value) {
        String key = value == null ? "" : value;
        if (key.isEmpty()) return trs("option.none");
        return switch (kind) {
            case "trigger_unit" -> trs("option." + (key.equalsIgnoreCase("seconds") ? "seconds" : "ticks"));
            case "unit" -> trs("option." + key.toLowerCase(Locale.ROOT));
            case "side" -> key.equalsIgnoreCase("null") ? trs("option.null") : trs("option." + key.toLowerCase(Locale.ROOT));
            default -> trs("option." + key.toLowerCase(Locale.ROOT));
        };
    }

    private String dropdownKindFor(IRow row) { return row.dropdownKind; }

    /* ---------------- Overlays: dropdown, context, search ---------------- */

    private void openDropdown(IRow row) {
        dropdownOpen = true;
        dropdownNodeId = row.nodeId;
        dropdownPath = row.path;
        dropdownKind = row.dropdownKind;
        dropdownOptions = row.options;
        int w = Math.max(70, Math.min(inspW - 8, row.w));
        int h = dropdownOptions.size() * 13 + 2;
        int y = row.absY + 24;
        if (y + h > height - bottomHeight) y = Math.max(2, row.absY - h);
        dropdownRect = rect(row.x, y, w, h);
    }

    private void drawDropdown(GuiGraphics graphics, int mouseX, int mouseY) {
        VisualUiTheme.drawAePanel(graphics, dropdownRect.getX(), dropdownRect.getY(), dropdownRect.getWidth(), dropdownRect.getHeight(), VisualUiTheme.AE_PANEL);
        for (int i = 0; i < dropdownOptions.size(); i++) {
            int ry = dropdownRect.getY() + 1 + i * 13;
            boolean hover = inside(rect(dropdownRect.getX() + 1, ry, dropdownRect.getWidth() - 2, 13), mouseX, mouseY);
            if (hover) graphics.fill(dropdownRect.getX() + 2, ry, dropdownRect.getX() + dropdownRect.getWidth() - 2, ry + 13, VisualUiTheme.AE_BTN_PRIMARY);
            String label = optionLabel(dropdownKind, dropdownOptions.get(i));
            graphics.drawString(font, font.plainSubstrByWidth(label, dropdownRect.getWidth() - 8), dropdownRect.getX() + 4, ry + 2, hover ? VisualUiTheme.INK_LIGHT : VisualUiTheme.INK_TEXT, false);
        }
    }

    private boolean handleDropdownClick(double mouseX, double mouseY) {
        if (!inside(dropdownRect, mouseX, mouseY)) { dropdownOpen = false; return true; }
        int index = (int) ((mouseY - dropdownRect.getY() - 1) / 13);
        if (index >= 0 && index < dropdownOptions.size()) {
            String value = dropdownOptions.get(index);
            String nodeId = dropdownNodeId, path = dropdownPath;
            dropdownOpen = false;
            if (applyUserFieldEdit(nodeId, path, value, false)) {
                statusMessage = null;
                rebuildInspectorWidgets();
            }
        }
        return true;
    }

    private List<HitAction> contextActionsFor(Node node) {
        var list = new ArrayList<HitAction>();
        int w = 0;
        for (String[] def : new String[][]{{"duplicate", trs("context.duplicate")}, {"delete", trs("context.delete")}, {"up", trs("context.up")}, {"down", trs("context.down")}}) {
            int bw = font.width(def[1]) + 10;
            list.add(new HitAction("block_" + def[0], node.id, rect(0, 0, bw, 14)));
            w = Math.max(w, bw);
        }
        // normalize widths
        var normalized = new ArrayList<HitAction>();
        int y = 0;
        for (HitAction a : list) { normalized.add(new HitAction(a.action(), a.arg(), rect(0, y, w, 14))); y += 14; }
        return normalized;
    }

    private void openContextMenu(Node node, double mouseX, double mouseY) {
        contextOpen = true;
        int w = 10;
        for (String label : List.of(trs("context.duplicate"), trs("context.delete"), trs("context.up"), trs("context.down"))) w = Math.max(w, font.width(label) + 10);
        int h = 56;
        contextX = (int) Math.min(mouseX, width - w - 2);
        contextY = (int) Math.min(mouseY, height - bottomHeight - h - 2);
        contextActions.clear();
        int y = contextY;
        int lastW = w;
        for (String[] def : new String[][]{{"duplicate", trs("context.duplicate")}, {"delete", trs("context.delete")}, {"up", trs("context.up")}, {"down", trs("context.down")}}) {
            contextActions.add(new HitAction("block_" + def[0], node.id, rect(contextX, y, lastW, 14)));
            y += 14;
        }
    }

    private void drawContextMenu(GuiGraphics graphics, int mouseX, int mouseY) {
        int maxX = contextX + 10, maxY = contextY;
        for (HitAction action : contextActions) { maxX = Math.max(maxX, action.area().getX() + action.area().getWidth()); maxY = Math.max(maxY, action.area().getY() + action.area().getHeight()); }
        VisualUiTheme.drawAePanel(graphics, contextX, contextY, maxX - contextX, maxY - contextY, VisualUiTheme.AE_PANEL);
        for (int i = 0; i < contextActions.size(); i++) {
            HitAction action = contextActions.get(i);
            Rect2i r = action.area();
            boolean hover = inside(r, mouseX, mouseY);
            if (hover) graphics.fill(r.getX() + 2, r.getY() + 1, r.getX() + r.getWidth() - 2, r.getY() + r.getHeight() - 1, VisualUiTheme.AE_BTN_PRIMARY);
            String label = switch (action.action()) {
                case "block_duplicate" -> trs("context.duplicate");
                case "block_delete" -> trs("context.delete");
                case "block_up" -> trs("context.up");
                default -> trs("context.down");
            };
            graphics.drawString(font, label, r.getX() + 5, r.getY() + 3, hover ? VisualUiTheme.INK_LIGHT : VisualUiTheme.INK_TEXT, false);
        }
    }

    private boolean handleContextClick(double mouseX, double mouseY) {
        for (HitAction action : contextActions) {
            if (inside(action.area(), mouseX, mouseY)) {
                contextOpen = false;
                performBlockAction(action.action(), action.arg());
                return true;
            }
        }
        contextOpen = false;
        return true;
    }

    private void openSearch(IRow row) { openSearchForSlot(row.slotKey); }

    private boolean openSearchForSlot(String slotKey) {
        if (slotKey == null || !slotAcceptsDrop(slotKey)) { setStatus(tr("search.pick_protected"), true); return false; }
        searchOpen = true;
        searchSlotKey = slotKey;
        searchQuery = "";
        searchScroll = 0;
        searchResults = index.search("");
        int w = Math.min(260, canvasRight - 16), h = Math.min(204, 224);
        int x = (canvasRight - w) / 2, y = (240 - h) / 2;
        searchRect = rect(x, y, w, h);
        searchBoxRect = rect(x + 8, y + 22, w - 16, 14);
        searchListRect = rect(x + 8, y + 42, w - 16, h - 70);
        searchCloseRect = rect(x + w - 54, y + h - 20, 46, 14);
        searchBox = new InsetEditBox(searchBoxRect.getX(), searchBoxRect.getY(), searchBoxRect.getWidth(), searchBoxRect.getHeight(), Component.translatable("gui.ae2lpt.visual.search.placeholder"));
        searchBox.setMaxLength(128);
        searchBox.setValue("");
        searchBox.setResponder(text -> { searchQuery = text; searchScroll = 0; searchResults = index.search(text); });
        addRenderableWidget(searchBox);
        setFocused(searchBox);
        searchBox.setFocused(true);
        return true;
    }

    private void drawSearchOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.fill(0, 0, canvasRight, 240, 0x8814151E);
        int x = searchRect.getX(), y = searchRect.getY(), w = searchRect.getWidth(), h = searchRect.getHeight();
        VisualUiTheme.drawAePanel(graphics, x, y, w, h, VisualUiTheme.AE_PANEL);
        graphics.fill(x + 2, y + 2, x + w - 2, y + 17, VisualUiTheme.AE_PANEL_ALT);
        graphics.fill(x + 2, y + 17, x + w - 2, y + 18, VisualUiTheme.AE_SH);
        graphics.drawString(font, font.plainSubstrByWidth(trs("search.title") + " · " + trs("field.selector"), w - 12), x + 6, y + 6, VisualUiTheme.INK_TEXT, false);
        VisualUiTheme.outline(graphics, searchBoxRect.getX() - 1, searchBoxRect.getY() - 1, searchBoxRect.getWidth() + 2, searchBoxRect.getHeight() + 2, VisualUiTheme.FOCUS_ACCENT);
        if (searchBox != null) searchBox.render(graphics, mouseX, mouseY, 0);
        int lx = searchListRect.getX(), ly = searchListRect.getY(), lw = searchListRect.getWidth(), lh = searchListRect.getHeight();
        VisualUiTheme.drawAeWell(graphics, lx - 1, ly - 1, lw + 2, lh + 2, VisualUiTheme.AE_SLOT_BG);
        int rowH = 18, visible = Math.max(1, lh / rowH);
        int maxScroll = Math.max(0, searchResults.size() - visible);
        searchScroll = Math.max(0, Math.min(searchScroll, maxScroll));
        if (searchResults.isEmpty()) {
            centered(graphics, font.plainSubstrByWidth(trs("search.empty"), lw - 6), lx + lw / 2, ly + 10, VisualUiTheme.INK_MUTED);
        } else {
            scissorOn(graphics, lx, ly, lx + lw, ly + lh);
            for (int i = 0; i < visible && searchScroll + i < searchResults.size(); i++) {
                var entry = searchResults.get(searchScroll + i);
                int ry = ly + i * rowH;
                boolean hover = inside(rect(lx, ry, lw - 6, rowH - 1), mouseX, mouseY);
                if (hover) graphics.fill(lx, ry, lx + lw - 6, ry + rowH - 1, VisualUiTheme.AE_SELECTION);
                graphics.renderItem(entry.stack(), lx + 2, ry + 1);
                String id = entry.id();
                String name = entry.name();
                int textX = lx + 22;
                graphics.drawString(font, font.plainSubstrByWidth(name, Math.max(0, lw - 30)), textX, ry + 1, VisualUiTheme.INK_TEXT, false);
                graphics.drawString(font, font.plainSubstrByWidth(id, Math.max(0, lw - 30)), textX, ry + 10, hover ? 0xFF284878 : VisualUiTheme.INK_MUTED, false);
            }
            graphics.disableScissor();
            if (searchResults.size() > visible) {
                VisualUiTheme.drawAeScrollbar(graphics, lx + lw - 6, ly + 1, lh - 2, searchScroll, maxScroll, visible, searchResults.size());
            }
        }
        boolean closeHover = inside(searchCloseRect, mouseX, mouseY);
        VisualUiTheme.drawAeButton(graphics, searchCloseRect.getX(), searchCloseRect.getY(), searchCloseRect.getWidth(), searchCloseRect.getHeight(), 0, true, closeHover, false, false);
        String close = trs("search.close");
        graphics.drawString(font, close, searchCloseRect.getX() + Math.max(2, (searchCloseRect.getWidth() - font.width(close)) / 2), searchCloseRect.getY() + 3, VisualUiTheme.INK_TEXT, false);
        String hint = trs("search.hint");
        graphics.drawString(font, font.plainSubstrByWidth(hint, w - 70), x + 8, y + h - 16, VisualUiTheme.INK_MUTED, false);
    }

    private boolean handleSearchClick(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (inside(searchBoxRect, mouseX, mouseY)) { setFocused(searchBox); if (searchBox != null) searchBox.setFocused(true); return true; }
            if (inside(searchCloseRect, mouseX, mouseY)) { closeOverlays(); return true; }
            if (inside(searchListRect, mouseX, mouseY)) {
                int rowH = 18, visible = Math.max(1, searchListRect.getHeight() / rowH);
                int idx = (int) ((mouseY - searchListRect.getY()) / rowH);
                if (idx >= 0 && idx < visible && searchScroll + idx < searchResults.size()) {
                    var entry = searchResults.get(searchScroll + idx);
                    String slotKey = searchSlotKey;
                    closeOverlays();
                    applyExternalItemDrop(slotKey, entry.id());
                    return true;
                }
            }
        }
        return true;
    }

    private void drawOverlays(GuiGraphics graphics, int mouseX, int mouseY) {
        if (dropdownOpen) drawDropdown(graphics, mouseX, mouseY);
        if (contextOpen) drawContextMenu(graphics, mouseX, mouseY);
        if (exprOpen) {
            drawExpressionModal(graphics, mouseX, mouseY);
            for (EditBox box : exprBoxes) if (box.visible) box.render(graphics, mouseX, mouseY, 0);
        }
        if (searchOpen) drawSearchOverlay(graphics, mouseX, mouseY);
    }

    /* ---------------- Condition expression block editor ---------------- */

    private record ExprBoxDef(String kind, int x, int y, int w, String value) {}
    private record ExprLeafSlot(String slotKey, String nodeId, String docPath, String exprPath, VisualExpression.Node ownerExpr,
            VisualExpression.SelNode resourceRoot, String relSelPath, VisualExpression.SelLeaf leaf, String base,
            boolean accepts, String error, boolean staged) {}
    private final List<ExprBoxDef> exprBoxDefs = new ArrayList<>();
    private String exprTreeSlotPrefix = "";

    public boolean clickCondition(String nodeId, String path) { return openExpressionEditor(nodeId, path); }
    public boolean expressionOpen() { return exprOpen; }
    public String expressionSelectedPath() { return exprOpen ? exprSelected : ""; }

    public boolean openExpressionEditor(String nodeId, String path) {
        if (rawMode || doc == null || !doc.parsed()) return false;
        Node node = doc.findNode(nodeId);
        if (node == null) return false;
        String p = path == null ? "" : path.strip();
        VisualAst.Dialect dialect = doc.dialect();
        if (dialect == VisualAst.Dialect.SFM) {
            if (!(node instanceof SfmIf) || !p.matches("cond\\[[0-9]+\\]")) return false;
        } else {
            if (!(node instanceof NativeIf || node instanceof NativeWhile) || !p.equals("condition")) return false;
        }
        String text;
        try { text = doc.fieldText(node, p); } catch (RuntimeException e) { setStatus(Component.literal(messageOf(e)), true); return false; }
        VisualExpression.Node root;
        try { root = dialect == VisualAst.Dialect.SFM ? VisualExpression.parseSfm(text) : VisualExpression.parseNative(text); }
        catch (RuntimeException e) { setStatus(tr("status.expr_parse_error", messageOf(e)), true); return false; }
        if (exprOpen) closeExpression();
        removeExprBoxes();
        closeSearchWidget();
        dropdownOpen = false; contextOpen = false;
        exprOverview = true;
        exprOpen = true; exprNodeId = nodeId; exprDocPath = p; exprDialect = dialect; exprRoot = root;
        exprSelected = "root"; exprScroll = 0; exprMessage = ""; exprMessageError = false;
        // Drop any hovered widget tooltip/focus from the underlying page so nothing leaks over the modal.
        setFocused(null);
        exprUndo.clear(); exprRedo.clear();
        rebuildExprWidgets();
        setStatus(tr("status.expr_open"), false);
        return true;
    }

    private boolean exprAlive() {
        if (!exprOpen || exprRoot == null) { setStatus(tr("status.expr_not_open"), true); return false; }
        return true;
    }

    private void removeExprBoxes() {
        var focused = getFocused();
        if (focused != null && exprBoxes.contains(focused)) setFocused(null);
        for (EditBox box : exprBoxes) removeWidget(box);
        exprBoxes.clear();
        exprBindings.clear();
        exprBoxDefs.clear();
    }

    private void closeExpression() {
        operandGesture.cancel();
        removeExprBoxes();
        if (exprOpen) {
            String prefix = exprNodeId + "/" + exprDocPath + "#";
            slotAreas.keySet().removeIf(k -> k.startsWith(prefix));
            slotFullVirtual.keySet().removeIf(k -> k.startsWith(prefix));
        }
        exprOpen = false; exprRoot = null; exprSelected = "root"; exprNodeId = ""; exprDocPath = "";
        exprDragType = null; exprDragTargetPath = null; exprDragMode = null; exprDragging = false;
        exprMessage = ""; exprMessageError = false; exprScroll = 0; exprRows = List.of(); exprHits.clear();
        exprLayout = null; exprLayoutBoxes = List.of();
        exprUndo.clear(); exprRedo.clear();
        if (searchOpen) closeSearchWidget();
    }

    private void exprPushUndo() {
        exprUndo.push(new ExprSnapshot(exprRoot.copy(), exprSelected));
        exprRedo.clear();
    }

    private void exprRestore(ExprSnapshot snap) {
        exprRoot = snap.root().copy();
        exprOverview = false;
        exprSelected = snap.selected();
        exprMessage = ""; exprMessageError = false;
        rebuildExprWidgets();
    }

    public boolean expressionUndo() {
        if (!exprAlive()) return false;
        if (exprUndo.isEmpty()) { exprMessage = trs("status.expr_undo_none"); exprMessageError = false; return false; }
        exprRedo.push(new ExprSnapshot(exprRoot.copy(), exprSelected));
        exprRestore(exprUndo.pop());
        return true;
    }

    public boolean expressionRedo() {
        if (!exprAlive()) return false;
        if (exprRedo.isEmpty()) { exprMessage = trs("status.expr_redo_none"); exprMessageError = false; return false; }
        exprUndo.push(new ExprSnapshot(exprRoot.copy(), exprSelected));
        exprRestore(exprRedo.pop());
        return true;
    }

    public boolean expressionCancel() {
        if (!exprOpen) return false;
        closeExpression();
        rebuildInspectorWidgets();
        setStatus(tr("status.expr_cancel"), false);
        return true;
    }

    public String expressionEmittedText() {
        if (!exprOpen || exprRoot == null) return "";
        try { return VisualExpression.emit(exprDialect, exprRoot); } catch (RuntimeException e) { return ""; }
    }

    public boolean expressionConfirm() {
        if (!exprAlive()) return false;
        String emitted;
        try { emitted = VisualExpression.emit(exprDialect, exprRoot); }
        catch (RuntimeException e) {
            exprMessage = messageOf(e); exprMessageError = true;
            setStatus(tr("status.expr_invalid", exprMessage), true);
            return false;
        }
        try {
            boolean changed = doc.setField(exprNodeId, exprDocPath, emitted);
            pendingSave = false;
            String nodeId = exprNodeId;
            closeExpression();
            if (nodeId != null && doc.findNode(nodeId) != null) selectedId = nodeId;
            afterMutation(true);
            statusMessage = null; statusError = false;
            validateNow();
            setStatus(tr(changed ? "status.expr_applied" : "status.expr_unchanged"), false);
            return true;
        } catch (RuntimeException e) {
            exprMessage = messageOf(e); exprMessageError = true;
            setStatus(FactoryMessages.status(messageOf(e)), true);
            return false;
        }
    }

    public String expressionState() {
        if (!exprOpen || exprRoot == null) return "{\"open\":false}";
        VisualExpression.Target target = VisualExpression.resolve(exprRoot, exprSelected);
        boolean selector = target != null && (target.sel != null || "resource".equals(target.pinField));
        String mode = selector ? "selector" : "expression";
        String error = ""; boolean valid = true; String emitted = "";
        try { emitted = VisualExpression.emit(exprDialect, exprRoot); }
        catch (RuntimeException e) { valid = false; error = messageOf(e); }
        var sb = new StringBuilder();
        sb.append("{\"open\":true,\"nodeId\":").append(jsonQuote(exprNodeId)).append(",\"path\":").append(jsonQuote(exprDocPath))
                .append(",\"target\":").append(jsonQuote(exprNodeId + "/" + exprDocPath))
                .append(",\"dialect\":").append(jsonQuote(exprDialect == VisualAst.Dialect.SFM ? "SFM" : "NATIVE"))
                .append(",\"mode\":").append(jsonQuote(mode))
                .append(",\"selected\":").append(jsonQuote(exprSelected))
                .append(",\"selectedKind\":").append(jsonQuote(target == null ? "none" : (target.sel != null ? target.sel.kind() : (target.expr == null ? "none" : target.expr.kind()))))
                .append(",\"valid\":").append(valid)
                .append(",\"error\":").append(jsonQuote(error))
                .append(",\"emitted\":").append(jsonQuote(emitted))
                .append(",\"canUndo\":").append(!exprUndo.isEmpty())
                .append(",\"canRedo\":").append(!exprRedo.isEmpty())
                .append(",\"message\":").append(jsonQuote(exprMessage))
                .append(",\"tree\":").append(VisualExpression.treeJson(exprDialect, exprRoot)).append('}');
        return sb.toString();
    }

    private static String jsonQuote(String value) {
        if (value == null) return "\"\"";
        var sb = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> { if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c); }
            }
        }
        return sb.append('"').toString();
    }

    private static String exprNormalizePath(String path) {
        if (path == null) return "root";
        String p = path.strip();
        if (p.isEmpty() || p.equals("root")) return "root";
        return p.startsWith("root") ? p : "root." + p;
    }

    public boolean expressionSelect(String path) {
        if (!exprAlive()) return false;
        String full = exprNormalizePath(path);
        VisualExpression.Target target = VisualExpression.resolve(exprRoot, full);
        if (target == null) {
            // Accept selector-relative paths while inside a resource: e.g. "left" or ".right".
            VisualExpression.Target current = VisualExpression.resolve(exprRoot, exprSelected);
            if (current != null && current.resourceRoot != null) {
                String base = current.exprPath + "." + (current.pinField == null ? "resource" : current.pinField);
                String rel = path == null ? "" : path.strip();
                if (rel.startsWith(".")) rel = rel.substring(1);
                String candidate = rel.isEmpty() ? base : base + "." + rel;
                target = VisualExpression.resolve(exprRoot, candidate);
                if (target != null) full = candidate;
            }
        }
        if (target == null) return false;
        exprOverview = false;
        exprSelected = full;
        exprMessage = ""; exprMessageError = false;
        rebuildExprWidgets();
        ensureExprRowVisible(full);
        return true;
    }

    private void ensureExprRowVisible(String path) {
        int viewH = Math.max(10, exprTreeView.getHeight() - 4);
        for (VisualExpressionLayout.Box b : exprLayoutBoxes) {
            if (b.path().equals(path) || b.targetPath().equals(path)) {
                if (b.y() < exprScroll) exprScroll = Math.max(0, b.y() - 2);
                else if (b.y() + b.h() + 2 > exprScroll + viewH) exprScroll = Math.max(0, b.y() + b.h() + 2 - viewH);
                refreshExpressionGeometry();
                return;
            }
        }
    }

    private boolean isSelectorBlock(String type) {
        return type != null && (type.startsWith("selector_") || type.equals("union") || type.equals("diff") || type.equals("exclude_list") || type.equals("many"));
    }

    private boolean isExpressionOperator(String type) {
        return type != null && Set.of("and", "or", "not", "group", "paren", "compare", "selector_union", "selector_diff", "selector_exclude_list", "selector_group", "selector_paren").contains(type);
    }

    /** Replace the selected block outright. */
    public boolean expressionReplace(String blockType, String value) {
        return applyExpressionBlock(blockType, value, false);
    }

    /** Fill the selected hole, or wrap/replace the selected block (palette click semantics). */
    public boolean expressionInsert(String blockType, String value) {
        return applyExpressionBlock(blockType, value, true);
    }

    private boolean applyExpressionBlock(String rawType, String value, boolean paletteClick) {
        if (!exprAlive()) return false;
        String type = rawType == null ? "" : rawType.strip().toLowerCase(Locale.ROOT);
        VisualExpression.Target target = VisualExpression.resolve(exprRoot, exprSelected);
        if (target == null) return false;
        String v = value == null ? "" : value.strip();
        boolean selectorSelected = target.sel != null || "resource".equals(target.pinField);
        boolean selectorBlock = isSelectorBlock(type);
        if (selectorSelected) {
            if (!selectorBlock && !(type.equals("group") || type.equals("paren"))) {
                exprMessage = trs("status.expr_type_mismatch"); exprMessageError = true; return false;
            }
            return applySelectorBlock(type.equals("group") || type.equals("paren") ? "selector_group" : type, v, paletteClick);
        }
        if (selectorBlock) {
            if (target.resourceRoot == null) { exprMessage = trs("status.expr_type_mismatch"); exprMessageError = true; return false; }
            // Treat the owning expression node's resource selector as selected.
            exprSelected = target.exprPath + "." + (target.pinField == null ? "resource" : target.pinField);
            return applySelectorBlock(type, v, paletteClick);
        }
        if (type.equals("paren")) type = "group";
        boolean sfm = exprDialect == VisualAst.Dialect.SFM;
        Set<String> allowed = sfm ? Set.of("and", "or", "not", "group", "sfm_compare", "true", "false")
                : Set.of("and", "or", "not", "group", "compare", "true", "false", "number", "has_all", "has", "has_in", "has_resource_in_tag", "tag_has", "tag_has_resource");
        if (!allowed.contains(type)) {
            exprMessage = trs("status.expr_block_not_allowed", rawType == null ? "" : rawType);
            exprMessageError = true;
            return false;
        }
        String path = target.exprPath;
        VisualExpression.Node current = target.expr;
        if (current == null) return false;
        boolean hole = current instanceof VisualExpression.Hole;
        boolean wrap = paletteClick && !hole && isExpressionOperator(type);
        VisualExpression.Node replacement;
        String newSelected;
        if (wrap && (type.equals("not") || type.equals("group"))) {
            replacement = type.equals("not") ? new VisualExpression.Not(current) : new VisualExpression.Group(current);
            newSelected = path;
        } else if (wrap && (type.equals("and") || type.equals("or"))) {
            VisualExpression.Node holeNode = new VisualExpression.Hole("bool");
            replacement = type.equals("and") ? new VisualExpression.And(current, holeNode) : new VisualExpression.Or(current, holeNode);
            newSelected = path + ".right";
        } else if (wrap && type.equals("compare")) {
            boolean scalar = current instanceof VisualExpression.Bool || current instanceof VisualExpression.Number || current instanceof VisualExpression.HasAll
                    || current instanceof VisualExpression.HasIn || current instanceof VisualExpression.TagHas || current instanceof VisualExpression.Hole;
            if (scalar) { replacement = new VisualExpression.Compare(current, "=", new VisualExpression.Number("0")); newSelected = path; }
            else { replacement = new VisualExpression.Compare(new VisualExpression.Hole("scalar"), "=", new VisualExpression.Number("0")); newSelected = path + ".left"; }
        } else {
            try { replacement = VisualExpression.newNode(null, type, v); }
            catch (RuntimeException e) { exprMessage = messageOf(e); exprMessageError = true; return false; }
            String holeRel = VisualExpression.firstHole(replacement, "");
            newSelected = holeRel == null || holeRel.isEmpty() ? path : path + "." + holeRel;
        }
        exprPushUndo();
        try { exprRoot = VisualExpression.replaceExpr(exprRoot, path, replacement); }
        catch (RuntimeException e) { exprUndo.pop(); exprMessage = messageOf(e); exprMessageError = true; return false; }
        exprSelected = newSelected;
        exprMessage = ""; exprMessageError = false;
        rebuildExprWidgets();
        ensureExprRowVisible(exprSelected);
        return true;
    }

    /** Wrap the selection: expression not/group/and/or/compare, or selector union/diff/exclude_list/group. */
    public boolean expressionWrap(String operator) {
        if (!exprAlive()) return false;
        String op = operator == null ? "" : operator.strip().toLowerCase(Locale.ROOT);
        if (op.equals("paren") || op.equals("selector_paren")) op = op.startsWith("selector_") ? "selector_group" : "group";
        VisualExpression.Target target = VisualExpression.resolve(exprRoot, exprSelected);
        if (target == null) return false;
        boolean selectorSelected = target.sel != null || "resource".equals(target.pinField);
        if (selectorSelected || isSelectorBlock(op)) {
            String type = switch (op) {
                case "union", "&", "selector_union" -> "selector_union";
                case "diff", "!", "selector_diff" -> "selector_diff";
                case "exclude", "exclude_list", "selector_exclude_list", "many" -> "selector_exclude_list";
                case "group", "paren", "selector_group" -> "selector_group";
                default -> op;
            };
            if (selectorSelected) return applySelectorBlock(type, "", true);
        }
        if (op.equals("compare") && exprDialect == VisualAst.Dialect.SFM) return false;
        if (op.equals("wrap_and")) op = "and";
        return applyExpressionBlock(op, "", true);
    }

    public boolean expressionUnwrap() {
        if (!exprAlive()) return false;
        VisualExpression.Target target = VisualExpression.resolve(exprRoot, exprSelected);
        if (target == null) return false;
        if (target.sel != null || "resource".equals(target.pinField)) return unwrapSelector(target);
        String path = target.exprPath;
        VisualExpression.Node node = target.expr;
        if (node instanceof VisualExpression.Group g) {
            exprPushUndo(); exprRoot = VisualExpression.replaceExpr(exprRoot, path, g.child); exprSelected = childPath(path, g.child);
            exprMessage = ""; rebuildExprWidgets(); return true;
        }
        if (node instanceof VisualExpression.Not n) {
            exprPushUndo(); exprRoot = VisualExpression.replaceExpr(exprRoot, path, n.child); exprSelected = childPath(path, n.child);
            exprMessage = ""; rebuildExprWidgets(); return true;
        }
        // Unwrap a parenthesised/negated parent around the selected node.
        int dot = path.lastIndexOf('.');
        if (dot > 0) {
            String parentPath = path.substring(0, dot);
            VisualExpression.Target parent = VisualExpression.resolve(exprRoot, parentPath);
            if (parent != null && parent.sel == null && (parent.expr instanceof VisualExpression.Group || parent.expr instanceof VisualExpression.Not)) {
                VisualExpression.Node inner = parent.expr instanceof VisualExpression.Group g ? g.child : ((VisualExpression.Not) parent.expr).child;
                exprPushUndo(); exprRoot = VisualExpression.replaceExpr(exprRoot, parentPath, inner); exprSelected = parentPath;
                exprMessage = ""; rebuildExprWidgets(); return true;
            }
        }
        return false;
    }

    private static String childPath(String nodePath, VisualExpression.Node child) {
        return nodePath + ".child";
    }

    public boolean expressionDelete() {
        if (!exprAlive()) return false;
        VisualExpression.Target target = VisualExpression.resolve(exprRoot, exprSelected);
        if (target == null) return false;
        if (target.sel != null || "resource".equals(target.pinField)) {
            VisualExpression.SelNode sel = target.sel;
            if (sel == null || sel instanceof VisualExpression.SelHole) return false;
            String rel = target.relSelPath == null ? "" : target.relSelPath;
            exprPushUndo();
            try {
                // Replace only the selected selector subtree with an empty selector slot; siblings and brackets survive.
                VisualExpression.replaceSelAt(exprRoot, target, new VisualExpression.SelHole());
            } catch (RuntimeException e) { exprUndo.pop(); return false; }
            exprSelected = target.exprPath + "." + (target.pinField == null ? "resource" : target.pinField) + rel;
            exprMessage = ""; exprMessageError = false; rebuildExprWidgets(); return true;
        }
        if (target.expr instanceof VisualExpression.Hole) return false;
        String path = target.exprPath;
        String expected = "bool";
        int dot = path.lastIndexOf('.');
        if (dot > 0) {
            String parentPath = path.substring(0, dot);
            VisualExpression.Target parent = VisualExpression.resolve(exprRoot, parentPath);
            if (parent != null && parent.expr instanceof VisualExpression.Compare) expected = "scalar";
        }
        exprPushUndo();
        try { exprRoot = VisualExpression.replaceExpr(exprRoot, path, new VisualExpression.Hole(expected)); }
        catch (RuntimeException e) { exprUndo.pop(); return false; }
        exprSelected = path;
        exprMessage = ""; rebuildExprWidgets(); return true;
    }

    private VisualExpression.SelNode resolveSelPath(VisualExpression.SelNode root, String relPath) {
        // Used only for structural checks in delete; resolve through a temporary expression wrapper.
        var probe = new VisualExpression.HasAll(root);
        var t = VisualExpression.resolve(probe, "root.resource" + (relPath == null || relPath.isEmpty() ? "" : (relPath.startsWith(".") ? relPath : "." + relPath)));
        return t == null ? null : t.sel;
    }

    private VisualExpression.Node replaceSelInRoot(VisualExpression.Target target, VisualExpression.SelNode newRootSel) {
        VisualExpression.setResourceOf(target.expr, newRootSel);
        return exprRoot;
    }

    private VisualExpression.SelNode replaceSelKeeping(VisualExpression.SelNode root, String relPath, VisualExpression.SelNode replacement) {
        return VisualExpression.replaceSel(root, relPath, replacement);
    }

    public boolean expressionAddListItem() {
        if (!exprAlive()) return false;
        VisualExpression.Target target = VisualExpression.resolve(exprRoot, exprSelected);
        if (target == null) return false;
        VisualExpression.SelNode sel = target.sel;
        String rel = target.relSelPath == null ? "" : target.relSelPath;
        VisualExpression.SelMany many = null;
        String manyRel = rel;
        if (sel instanceof VisualExpression.SelMany m) many = m;
        else if (sel instanceof VisualExpression.SelDiff d && d.right instanceof VisualExpression.SelMany m) { many = m; manyRel = rel + ".right"; }
        if (many == null) return false;
        exprPushUndo();
        many.children.add(new VisualExpression.SelHole());
        exprSelected = target.exprPath + "." + (target.pinField == null ? "resource" : target.pinField) + manyRel + ".items[" + (many.children.size() - 1) + "]";
        exprMessage = ""; rebuildExprWidgets(); return true;
    }

    private boolean applySelectorBlock(String rawType, String value, boolean wrapIfOccupied) {
        String type = rawType == null ? "" : rawType.strip().toLowerCase(Locale.ROOT);
        VisualExpression.Target target = VisualExpression.resolve(exprRoot, exprSelected);
        if (target == null) return false;
        VisualExpression.SelNode ownerRoot = target.resourceRoot;
        VisualExpression.SelNode sel = target.sel;
        if (ownerRoot == null || sel == null) return false;
        String pin = target.pinField == null ? "resource" : target.pinField;
        String basePath = target.exprPath + "." + pin;
        if (type.equals("union")) type = "selector_union";
        if (type.equals("diff")) type = "selector_diff";
        if (type.equals("exclude_list")) type = "selector_exclude_list";
        if (type.equals("group") || type.equals("paren")) type = "selector_group";
        boolean hole = sel instanceof VisualExpression.SelHole;
        String rel = target.relSelPath == null ? "" : target.relSelPath;
        if (type.equals("selector_many_item") || type.equals("add_list_item")) {
            return expressionAddListItem();
        }
        VisualExpression.SelNode replacement;
        String newSelected;
        try {
            if (isSelectorLeafType(type)) {
                replacement = VisualExpression.newSelNode(type, value);
                newSelected = basePath + rel;
            } else if (type.equals("selector_union") || type.equals("selector_diff")) {
                boolean union = type.equals("selector_union");
                if (hole || !wrapIfOccupied) {
                    replacement = union ? new VisualExpression.SelUnion(new VisualExpression.SelHole(), new VisualExpression.SelHole())
                            : new VisualExpression.SelDiff(new VisualExpression.SelHole(), new VisualExpression.SelHole());
                    newSelected = basePath + rel + ".left";
                } else {
                    replacement = union ? new VisualExpression.SelUnion(sel, new VisualExpression.SelHole())
                            : new VisualExpression.SelDiff(sel, new VisualExpression.SelHole());
                    newSelected = basePath + rel + ".right";
                }
            } else if (type.equals("selector_exclude_list")) {
                var many = new VisualExpression.SelMany();
                many.children.add(new VisualExpression.SelHole());
                VisualExpression.SelNode left = hole || !wrapIfOccupied ? new VisualExpression.SelHole() : sel;
                replacement = new VisualExpression.SelDiff(left, many);
                newSelected = basePath + rel + ".right.items[0]";
            } else if (type.equals("selector_group")) {
                replacement = hole || !wrapIfOccupied ? new VisualExpression.SelGroup(new VisualExpression.SelHole()) : new VisualExpression.SelGroup(sel);
                newSelected = hole || !wrapIfOccupied ? basePath + rel + ".child" : basePath + rel;
            } else {
                exprMessage = trs("status.expr_block_not_allowed", rawType == null ? "" : rawType); exprMessageError = true;
                return false;
            }
            exprPushUndo();
            if (rel.isEmpty()) VisualExpression.setResourceOf(target.expr, replacement);
            else VisualExpression.setResourceOf(target.expr, VisualExpression.replaceSel(ownerRoot, rel, replacement));
        } catch (RuntimeException e) {
            if (!exprUndo.isEmpty()) exprUndo.pop();
            exprMessage = messageOf(e); exprMessageError = true;
            return false;
        }
        exprSelected = newSelected;
        exprMessage = ""; exprMessageError = false;
        rebuildExprWidgets();
        ensureExprRowVisible(exprSelected);
        return true;
    }

    private static boolean isSelectorLeafType(String type) {
        return switch (type) {
            case "selector_item", "selector_leaf", "selector_literal", "selector_wildcard", "selector_tag", "selector_typed",
                    "selector_recipe_p", "selector_recipe_o", "selector_recipe_pn", "selector_recipe_on", "selector_recipe" -> true;
            default -> false;
        };
    }

    private boolean unwrapSelector(VisualExpression.Target target) {
        VisualExpression.SelNode sel = target.sel;
        String rel = target.relSelPath == null ? "" : target.relSelPath;
        String basePath = target.exprPath + "." + (target.pinField == null ? "resource" : target.pinField);
        VisualExpression.SelNode replacement = null;
        if (sel instanceof VisualExpression.SelGroup g) replacement = g.child;
        else if (sel instanceof VisualExpression.SelMany m && m.children.size() == 1) replacement = m.children.get(0);
        if (replacement != null) {
            exprPushUndo();
            try {
                if (rel.isEmpty()) VisualExpression.setResourceOf(target.expr, replacement);
                else VisualExpression.setResourceOf(target.expr, VisualExpression.replaceSel(target.resourceRoot, rel, replacement));
            } catch (RuntimeException e) { exprUndo.pop(); exprMessage = messageOf(e); exprMessageError = true; return false; }
            exprSelected = basePath + rel;
            exprMessage = ""; rebuildExprWidgets(); return true;
        }
        int dot = rel.lastIndexOf('.');
        if (dot >= 0) {
            String parentRel = rel.substring(0, dot);
            VisualExpression.SelNode parent = resolveSelPath(target.resourceRoot, parentRel);
            if (parent instanceof VisualExpression.SelGroup g && g.child == sel) {
                exprPushUndo();
                VisualExpression.setResourceOf(target.expr, VisualExpression.replaceSel(target.resourceRoot, parentRel, sel));
                exprSelected = basePath + parentRel;
                exprMessage = ""; rebuildExprWidgets(); return true;
            }
        }
        return false;
    }

    public boolean expressionSetField(String field, String value) {
        return exprSetField(field, value, true);
    }

    private boolean exprSetField(String field, String value, boolean rebuild) {
        if (!exprAlive()) return false;
        VisualExpression.Target target = VisualExpression.resolve(exprRoot, exprSelected);
        if (target == null) return false;
        String f = field == null ? "" : field.strip().toLowerCase(Locale.ROOT);
        String v = value == null ? "" : value;
        String rel = target.relSelPath == null ? "" : target.relSelPath;
        try {
            if (target.sel instanceof VisualExpression.SelLeaf leaf && (f.equals("base") || f.equals("leaf") || f.equals("selector") || f.equals("text"))) {
                var parsed = VisualExpression.parseSelector(v);
                if (!(parsed instanceof VisualExpression.SelLeaf leafParsed)) throw new VisualExpression.ExpressionEditException("Expected a single resource leaf");
                if (leaf.base.equals(leafParsed.base)) return false;
                exprPushUndo();
                leaf.base = leafParsed.base;
            } else if (target.sel == null && target.expr instanceof VisualExpression.TagHas th && f.equals("tag")) {
                String tag = v.strip();
                if (tag.isEmpty()) throw new VisualExpression.ExpressionEditException("Missing device tag");
                if (tag.equals(th.tag)) return false;
                exprPushUndo(); th.tag = tag;
            } else if (target.sel == null && target.expr instanceof VisualExpression.HasIn hi && f.equals("tag")) {
                String tag = v.strip();
                if (tag.isEmpty()) throw new VisualExpression.ExpressionEditException("Missing device tag");
                if (tag.equals(hi.tag)) return false;
                exprPushUndo(); hi.tag = tag;
            } else if (target.sel == null && target.expr instanceof VisualExpression.SfmCompare sc && f.equals("label")) {
                String label = v.strip();
                if (label.isEmpty()) throw new VisualExpression.ExpressionEditException("Invalid or reserved SFM label: " + label);
                if (label.equals(sc.label)) return false;
                exprPushUndo(); sc.label = label; sc.labelQuoted = false;
            } else if (target.sel == null && target.expr instanceof VisualExpression.SfmCompare sc && f.equals("op")) {
                String op = normalizeOp(v);
                if (op.equals(sc.op)) return false;
                exprPushUndo(); sc.op = op;
            } else if (target.sel == null && target.expr instanceof VisualExpression.SfmCompare sc && f.equals("amount")) {
                long parsed = Long.parseLong(v.strip());
                if (parsed < 0) throw new VisualExpression.ExpressionEditException("Expected nonnegative 64-bit quantity");
                String amount = Long.toString(parsed);
                if (amount.equals(sc.amountRaw)) return false;
                exprPushUndo(); sc.amountRaw = amount;
            } else if (target.sel == null && target.expr instanceof VisualExpression.SfmCompare sc && f.equals("overall")) {
                boolean flag = Boolean.parseBoolean(v.strip());
                if (flag == sc.overall) return false;
                exprPushUndo(); sc.overall = flag;
            } else if (target.sel == null && target.expr instanceof VisualExpression.Compare cmp && f.equals("op")) {
                String op = normalizeOp(v);
                if (op.equals(cmp.op)) return false;
                exprPushUndo(); cmp.op = op;
            } else if (target.sel == null && target.expr instanceof VisualExpression.Number num && (f.equals("number") || f.equals("raw"))) {
                String raw = v.strip();
                if (!raw.matches("[+-]?[0-9]+")) throw new VisualExpression.ExpressionEditException("Invalid expression: " + raw);
                Long.parseLong(raw);
                if (raw.equals(num.raw)) return false;
                exprPushUndo(); num.raw = raw;
            } else {
                return false;
            }
        } catch (NumberFormatException e) {
            exprMessage = trs("status.expr_invalid_number"); exprMessageError = true; return false;
        } catch (RuntimeException e) {
            exprMessage = messageOf(e); exprMessageError = true; return false;
        }
        exprMessage = ""; exprMessageError = false;
        if (rebuild) rebuildExprWidgets(); else refreshExpressionGeometry();
        return true;
    }

    private static String normalizeOp(String value) {
        String op = value == null ? "" : value.strip();
        return switch (op.toLowerCase(Locale.ROOT)) {
            case "gt", ">" -> ">";
            case "lt", "<" -> "<";
            case "ge", ">=" -> ">=";
            case "le", "<=" -> "<=";
            case "eq", "=" -> "=";
            default -> throw new VisualExpression.ExpressionEditException("Invalid comparison operator");
        };
    }

    /* ---------------- Condition leaf pins (resourceSlots / JEI / setVisualField) ---------------- */

    private ExprLeafSlot resolveExprLeafSlot(String slotKey, boolean forEdit) {
        if (slotKey == null || doc == null) return null;
        int slash = slotKey.indexOf('/');
        if (slash <= 0) return null;
        String nodeId = slotKey.substring(0, slash);
        String rest = slotKey.substring(slash + 1);
        int hash = rest.indexOf('#');
        if (hash <= 0) return null;
        String basePath = rest.substring(0, hash), exprPath = rest.substring(hash + 1);
        boolean conditionPath = basePath.equals("condition") || basePath.matches("cond\\[[0-9]+\\]");
        if (!conditionPath) return null;
        VisualExpression.Node root;
        boolean staged = exprOpen && nodeId.equals(exprNodeId) && basePath.equals(exprDocPath);
        if (staged) root = exprRoot;
        else {
            Node node = doc.findNode(nodeId);
            if (node == null) return new ExprLeafSlot(slotKey, nodeId, basePath, exprPath, null, null, null, null, "", false, "Unknown condition block", false);
            try {
                String text = doc.fieldText(node, basePath);
                root = doc.dialect() == VisualAst.Dialect.SFM ? VisualExpression.parseSfm(text) : VisualExpression.parseNative(text);
            } catch (RuntimeException e) {
                return new ExprLeafSlot(slotKey, nodeId, basePath, exprPath, null, null, null, null, "", false, messageOf(e), false);
            }
        }
        VisualExpression.Target target = VisualExpression.resolve(root, exprPath);
        if (target == null || target.resourceRoot == null) return new ExprLeafSlot(slotKey, nodeId, basePath, exprPath, target == null ? null : target.expr, null, "", null, "", false, "Unknown selector path", staged);
        if (!(target.sel instanceof VisualExpression.SelLeaf leaf)) {
            return new ExprLeafSlot(slotKey, nodeId, basePath, exprPath, target.expr, target.resourceRoot, target.relSelPath, null, "", false, null, staged);
        }
        var info = VisualSelector.analyze(leaf.base);
        String canonical = info.valid && info.canonical != null && !info.canonical.isBlank() ? info.canonical : leaf.base;
        var result = index.resolve(canonical);
        boolean accepts = VisualDropRules.acceptsItemDrop(leaf.base) && !result.status().equals(VisualFamilies.RECIPE_PARAMETER) && !result.status().equals(VisualFamilies.NON_ITEM);
        return new ExprLeafSlot(slotKey, nodeId, basePath, exprPath, target.expr, target.resourceRoot, target.relSelPath, leaf, leaf.base, accepts, null, staged);
    }

    private boolean applyLeafToExpression(ExprLeafSlot slot, String normalized) {
        if (slot.leaf == null) { setStatus(tr("status.drop_rejected_protected"), true); return false; }
        if (slot.base.equals(normalized)) { setStatus(tr("status.drop_same", normalized), false); return true; }
        if (slot.staged) {
            exprPushUndo();
            var target = VisualExpression.resolve(exprRoot, slot.exprPath);
            if (target == null) { exprUndo.pop(); setStatus(tr("status.drop_rejected_no_slot"), true); return false; }
            VisualExpression.replaceSelAt(exprRoot, target, new VisualExpression.SelLeaf(normalized));
            exprSelected = slot.exprPath;
            exprMessage = ""; exprMessageError = false;
            rebuildExprWidgets();
            setStatus(tr("status.drop_applied", normalized), false);
            return true;
        }
        try {
            Node node = doc.findNode(slot.nodeId);
            if (node == null) { setStatus(tr("status.drop_rejected_no_slot"), true); return false; }
            String text = doc.fieldText(node, slot.docPath);
            VisualExpression.Node root = doc.dialect() == VisualAst.Dialect.SFM ? VisualExpression.parseSfm(text) : VisualExpression.parseNative(text);
            var target = VisualExpression.resolve(root, slot.exprPath);
            if (target == null) { setStatus(tr("status.drop_rejected_no_slot"), true); return false; }
            VisualExpression.replaceSelAt(root, target, new VisualExpression.SelLeaf(normalized));
            String emitted = VisualExpression.emit(doc.dialect() == VisualAst.Dialect.SFM ? VisualAst.Dialect.SFM : VisualAst.Dialect.NATIVE, root);
            boolean changed = doc.setField(slot.nodeId, slot.docPath, emitted);
            pendingSave = false;
            validateNow();
            rebuildInspectorWidgets();
            setStatus(tr(changed ? "status.drop_applied" : "status.drop_same", normalized), false);
            return true;
        } catch (RuntimeException e) {
            setStatus(Component.literal(messageOf(e)), true);
            return false;
        }
    }

    private boolean setExpressionPin(String nodeId, String pinPath, String value) {
        if (rawMode || doc == null) return false;
        int hash = pinPath.indexOf('#');
        if (hash <= 0) return false;
        String basePath = pinPath.substring(0, hash), exprPath = pinPath.substring(hash + 1);
        VisualExpression.SelNode parsed;
        try { parsed = VisualExpression.parseSelector(value); }
        catch (RuntimeException e) { setStatus(Component.literal(messageOf(e)), true); return false; }
        if (exprOpen && nodeId.equals(exprNodeId) && basePath.equals(exprDocPath)) {
            var target = VisualExpression.resolve(exprRoot, exprPath);
            if (target == null || target.resourceRoot == null) return false;
            exprPushUndo();
            try {
                VisualExpression.replaceSelAt(exprRoot, target, parsed);
            } catch (RuntimeException e) { exprUndo.pop(); setStatus(Component.literal(messageOf(e)), true); return false; }
            exprMessage = ""; exprMessageError = false;
            rebuildExprWidgets();
            return true;
        }
        try {
            Node node = doc.findNode(nodeId);
            if (node == null) return false;
            String text = doc.fieldText(node, basePath);
            VisualExpression.Node root = doc.dialect() == VisualAst.Dialect.SFM ? VisualExpression.parseSfm(text) : VisualExpression.parseNative(text);
            var target = VisualExpression.resolve(root, exprPath);
            if (target == null || target.resourceRoot == null) return false;
            VisualExpression.replaceSelAt(root, target, parsed);
            String emitted = doc.dialect() == VisualAst.Dialect.SFM ? VisualExpression.emitSfm(root) : VisualExpression.emitNative(root);
            boolean changed = doc.setField(nodeId, basePath, emitted);
            pendingSave = false;
            validateNow();
            return changed;
        } catch (RuntimeException e) {
            setStatus(Component.literal(messageOf(e)), true);
            return false;
        }
    }

    private boolean slotAcceptsDrop(String slotKey) {
        if (slotKey == null) return false;
        ExprLeafSlot exprSlot = resolveExprLeafSlot(slotKey, false);
        if (exprSlot != null) return exprSlot.error == null && exprSlot.accepts;
        SlotRef ref = findSlotRef(slotKey);
        if (ref == null) return false;
        VisualFamilies.Result family = index.resolve(ref.effective());
        return VisualDropRules.acceptsItemDrop(ref.effective()) && !family.status().equals(VisualFamilies.RECIPE_PARAMETER) && !family.status().equals(VisualFamilies.NON_ITEM);
    }

    /* ---------------- Expression modal layout, widgets, drawing and clicks ---------------- */

    private static int exprBlockColor(String type) {
        if (type == null) return 0xFF6C5B9E;
        if (type.startsWith("selector_")) return 0xFF2F7F73;
        return switch (type) {
            case "and", "or", "not", "group", "paren" -> 0xFF6C5B9E;
            case "compare", "sfm_compare" -> 0xFF3F6FA8;
            case "true", "false", "number" -> 0xFF9A7B2F;
            case "has_all", "has_in", "tag_has" -> 0xFF2F7F73;
            default -> 0xFF878FA5;
        };
    }

    private List<String> expressionPaletteTypes() {
        VisualExpression.Target target = exprRoot == null ? null : VisualExpression.resolve(exprRoot, exprSelected);
        boolean selectorMode = target != null && (target.sel != null || "resource".equals(target.pinField));
        if (selectorMode) return List.of("selector_item", "selector_tag", "selector_typed", "selector_wildcard", "selector_recipe_p", "selector_recipe_o", "selector_recipe_pn", "selector_recipe_on", "selector_union", "selector_diff", "selector_exclude_list", "selector_group", "selector_many_item");
        if (exprDialect == VisualAst.Dialect.SFM) return List.of("and", "or", "not", "group", "sfm_compare", "true", "false");
        return List.of("and", "or", "not", "group", "compare", "true", "false", "number", "has_all", "has_in", "tag_has");
    }

    private void flattenExpr(VisualExpression.Node node, String path, int depth, int[] y, List<ExprRow> rows) {
        if (node == null) return;
        String label;
        if (node instanceof VisualExpression.Or) label = trs("expr.block.or");
        else if (node instanceof VisualExpression.And) label = trs("expr.block.and");
        else if (node instanceof VisualExpression.Not) label = trs("expr.block.not");
        else if (node instanceof VisualExpression.Group) label = trs("expr.block.group");
        else if (node instanceof VisualExpression.Compare c) label = trs("expr.block.compare") + " " + c.op;
        else if (node instanceof VisualExpression.Bool b) label = b.value ? "true" : "false";
        else if (node instanceof VisualExpression.Number n) label = trs("expr.prop.number") + " " + n.raw;
        else if (node instanceof VisualExpression.HasAll) label = trs("expr.block.has_all");
        else if (node instanceof VisualExpression.HasIn h) label = trs("expr.block.has_in") + " [" + h.tag + "]";
        else if (node instanceof VisualExpression.TagHas h) label = h.tag + " " + trs("expr.block.tag_has");
        else if (node instanceof VisualExpression.SfmCompare c) {
            String selPreview; try { selPreview = VisualExpression.renderSel(c.resource); } catch (RuntimeException e) { selPreview = ""; }
            label = (c.overall ? "overall " : "") + c.label + " HAS " + sfmOpWord(c.op) + " " + c.amountRaw + (selPreview.isEmpty() ? "" : " " + selPreview);
        }
        else if (node instanceof VisualExpression.Hole h) label = trs("expr.hole", h.expected);
        else label = node.kind();
        rows.add(new ExprRow(path, node, null, depth, y[0], 16, label, null, false));
        y[0] += 17;
        if (node instanceof VisualExpression.Or or) { flattenExpr(or.left, path + ".left", depth + 1, y, rows); flattenExpr(or.right, path + ".right", depth + 1, y, rows); }
        else if (node instanceof VisualExpression.And and) { flattenExpr(and.left, path + ".left", depth + 1, y, rows); flattenExpr(and.right, path + ".right", depth + 1, y, rows); }
        else if (node instanceof VisualExpression.Not not) flattenExpr(not.child, path + ".child", depth + 1, y, rows);
        else if (node instanceof VisualExpression.Group group) flattenExpr(group.child, path + ".child", depth + 1, y, rows);
        else if (node instanceof VisualExpression.Compare cmp) { flattenExpr(cmp.left, path + ".left", depth + 1, y, rows); flattenExpr(cmp.right, path + ".right", depth + 1, y, rows); }
        else if (node instanceof VisualExpression.HasAll h) flattenSel(h.resource, path + ".resource", depth + 1, y, rows, true, false);
        else if (node instanceof VisualExpression.HasIn h) flattenSel(h.resource, path + ".resource", depth + 1, y, rows, true, false);
        else if (node instanceof VisualExpression.TagHas h) flattenSel(h.resource, path + ".resource", depth + 1, y, rows, true, false);
        else if (node instanceof VisualExpression.SfmCompare c) flattenSel(c.resource, path + ".resource", depth + 1, y, rows, true, false);
    }

    private void flattenSel(VisualExpression.SelNode sel, String path, int depth, int[] y, List<ExprRow> rows, boolean resourceRoot, boolean leaf) {
        if (sel == null) return;
        String label;
        boolean isLeaf = sel instanceof VisualExpression.SelLeaf;
        boolean isRoot = resourceRoot;
        if (sel instanceof VisualExpression.SelLeaf l) label = l.base;
        else if (sel instanceof VisualExpression.SelUnion) label = trs("expr.block.selector_union");
        else if (sel instanceof VisualExpression.SelDiff) label = trs("expr.block.selector_diff");
        else if (sel instanceof VisualExpression.SelMany) label = trs("expr.block.selector_exclude_list");
        else if (sel instanceof VisualExpression.SelGroup) label = trs("expr.block.selector_group");
        else if (sel instanceof VisualExpression.SelHole) label = trs("expr.block.selector_hole");
        else label = sel.kind();
        String slotKey = (isLeaf || isRoot) && !(sel instanceof VisualExpression.SelHole) ? exprNodeId + "/" + exprDocPath + "#" + path : null;
        rows.add(new ExprRow(path, null, sel, depth, y[0], 16, label, slotKey, isLeaf));
        y[0] += 17;
        if (sel instanceof VisualExpression.SelUnion u) { flattenSel(u.left, path + ".left", depth + 1, y, rows, false, false); flattenSel(u.right, path + ".right", depth + 1, y, rows, false, false); }
        else if (sel instanceof VisualExpression.SelDiff d) { flattenSel(d.left, path + ".left", depth + 1, y, rows, false, false); flattenSel(d.right, path + ".right", depth + 1, y, rows, false, false); }
        else if (sel instanceof VisualExpression.SelGroup g) flattenSel(g.child, path + ".child", depth + 1, y, rows, false, false);
        else if (sel instanceof VisualExpression.SelMany m) { for (int i = 0; i < m.children.size(); i++) flattenSel(m.children.get(i), path + ".items[" + i + "]", depth + 1, y, rows, false, false); }
    }

    private void refreshExpressionGeometry() {
        exprBoxDefs.clear();
        if (!exprOpen || exprRoot == null || font == null) { exprRows = List.of(); exprHits.clear(); return; }
        int px = compact ? 6 : 18, py = 18, pw = compact ? 316 : 390, ph = 216;
        exprPanel = rect(px, py, pw, ph);
        int paletteX = px + 4, paletteY = py + 33, paletteW = 120, paletteH = ph - 37;
        exprTreeView = rect(px + 130, py + 33, pw - 134, 112);
        exprPropArea = rect(px + 130, py + 147, pw - 134, ph - 152);
        exprHits.clear();
        // Header action buttons.
        String[][] buttons = {{"confirm", trs("expr.btn.confirm")}, {"cancel", trs("expr.btn.cancel")}, {"undo", trs("expr.btn.undo")},
                {"redo", trs("expr.btn.redo")}, {"wrap", trs("expr.btn.wrap")}, {"unwrap", trs("expr.btn.unwrap")}, {"delete", trs("expr.btn.delete")}};
        int bx = px + 4, by = py + 15;
        for (String[] def : buttons) {
            int bw = font.width(def[1]) + 7;
            if (bx + bw > px + pw - 4) break;
            exprHits.add(new ExprHit("expr_btn", def[0], rect(bx, by, bw, 13), def[1]));
            bx += bw + 2;
        }
        // Palette blocks.
        List<String> paletteTypes = expressionPaletteTypes();
        int itemW = 56, sx = paletteX + 3, sy = paletteY + 16;
        int[] colCount = {0, 0};
        for (String type : paletteTypes) {
            // fill first column then second for narrow two-column shelf
            int colIndex = colCount[0] <= colCount[1] ? 0 : 1;
            int rx = sx + colIndex * (itemW + 2);
            int ry = sy + colCount[colIndex] * 15;
            colCount[colIndex]++;
            String label = trs("expr.block." + type);
            exprHits.add(new ExprHit("expr_palette", type, rect(rx, ry, itemW, 14), label));
        }
        // Recursive mechanical tree layout (real parent frames wrapping child slots).
        String prefix = exprNodeId + "/" + exprDocPath + "#";
        slotAreas.keySet().removeIf(k -> k.startsWith(prefix));
        slotFullVirtual.keySet().removeIf(k -> k.startsWith(prefix));
        exprLayout = VisualExpressionLayout.layout(exprRoot, Math.max(80, exprTreeView.getWidth() - 12));
        exprLayoutBoxes = exprLayout.boxes;
        int contentH = exprLayout.height;
        int maxScroll = Math.max(0, contentH - (exprTreeView.getHeight() - 4));
        exprScroll = Math.max(0, Math.min(exprScroll, maxScroll));
        for (VisualExpressionLayout.Box b : exprLayoutBoxes) {
            int lbx = exprTreeView.getX() + 3 + b.x();
            int lby = exprTreeView.getY() + 2 + b.y() - exprScroll;
            Rect2i full = rect(lbx, lby, b.w(), b.h());
            Rect2i clip = clipRect(full, exprTreeView);
            if (b.selectable() && clip != null) exprHits.add(new ExprHit("row", b.targetPath(), clip, ""));
            if (b.slotLeaf() || b.slotRoot()) {
                String slotKey = exprNodeId + "/" + exprDocPath + "#" + b.path();
                slotFullVirtual.put(slotKey, full);
                if (clip != null) slotAreas.put(slotKey, clip);
            }
        }
        // Property editors for the selected block.
        VisualExpression.Target target = VisualExpression.resolve(exprRoot, exprSelected);
        exprPropBinding = "";
        if (exprOverview || target == null) return;
        int propX = exprPropArea.getX() + 2, propY = exprPropArea.getY() + 2, propW = exprPropArea.getWidth() - 4;
        if (target.sel instanceof VisualExpression.SelLeaf leaf) {
            exprPropBinding = "leaf";
            exprBoxDefs.add(new ExprBoxDef("leaf", propX, propY + 12, Math.max(30, propW - 58), leaf.base));
            if (VisualDropRules.acceptsItemDrop(leaf.base) && slotAcceptsDrop(exprSlotKeyOf(target))) {
                exprHits.add(new ExprHit("expr_search", "", rect(propX + propW - 55, propY + 12, 55, 14), trs("search.button")));
            }
        } else if (target.sel == null && target.expr instanceof VisualExpression.TagHas th) {
            exprPropBinding = "tag";
            exprBoxDefs.add(new ExprBoxDef("tag", propX, propY + 12, propW, th.tag));
        } else if (target.sel == null && target.expr instanceof VisualExpression.HasIn hi) {
            exprPropBinding = "tag";
            exprBoxDefs.add(new ExprBoxDef("tag", propX, propY + 12, propW, hi.tag));
        } else if (target.sel == null && target.expr instanceof VisualExpression.SfmCompare sc) {
            exprPropBinding = "sfm_compare";
            int half = Math.max(24, propW / 2 - 3);
            exprBoxDefs.add(new ExprBoxDef("label", propX, propY + 12, half, sc.label));
            exprBoxDefs.add(new ExprBoxDef("amount", propX + half + 4, propY + 12, Math.max(24, propW - half - 4), sc.amountRaw == null ? "0" : sc.amountRaw));
            exprHits.add(new ExprHit("expr_op", "", rect(propX, propY + 28, 46, 13), trs("expr.prop.op") + " " + opSymbol(sc.op)));
            exprHits.add(new ExprHit("expr_overall", "", rect(propX + 50, propY + 28, Math.max(20, propW - 50), 13), trs("expr.prop.overall") + (sc.overall ? " ✓" : " —")));
        } else if (target.sel == null && target.expr instanceof VisualExpression.Compare cmp) {
            exprPropBinding = "compare";
            exprHits.add(new ExprHit("expr_op", "", rect(propX, propY + 12, 64, 14), trs("expr.prop.op") + " " + cmp.op));
        } else if (target.sel == null && target.expr instanceof VisualExpression.Number num) {
            exprPropBinding = "number";
            exprBoxDefs.add(new ExprBoxDef("number", propX, propY + 12, propW, num.raw));
        }
    }

    private String exprSlotKeyOf(VisualExpression.Target target) {
        if (target == null || target.resourceRoot == null) return "";
        String pin = target.pinField == null ? "resource" : target.pinField;
        return exprNodeId + "/" + exprDocPath + "#" + target.exprPath + "." + pin + (target.relSelPath == null ? "" : target.relSelPath);
    }

    private static String sfmOpWord(String op) {
        if (op == null) return "EQ";
        return switch (op) {
            case ">", "gt", "GT" -> "GT";
            case "<", "lt", "LT" -> "LT";
            case ">=", "ge", "GE" -> "GE";
            case "<=", "le", "LE" -> "LE";
            default -> "EQ";
        };
    }

    private static String opSymbol(String op) {
        if (op == null) return "=";
        return switch (op) {
            case "gt" -> ">"; case "lt" -> "<"; case "ge" -> ">="; case "le" -> "<="; case "eq" -> "="; default -> op;
        };
    }

    private void rebuildExprWidgets() {
        removeExprBoxes();
        if (!exprOpen || exprRoot == null || font == null) return;
        refreshExpressionGeometry();
        updatingExprBoxes = true;
        try {
            for (ExprBoxDef def : exprBoxDefs) {
                EditBox box = new InsetEditBox(def.x(), def.y(), Math.max(16, def.w()), 14, Component.empty());
                box.setMaxLength(512);
                box.setValue(def.value() == null ? "" : def.value());
                box.setVisible(false);
                box.setResponder(text -> onExprBoxChanged(box, def.kind(), text));
                exprBindings.put(box, def.kind());
                exprBoxes.add(box);
                addRenderableWidget(box);
            }
        } finally { updatingExprBoxes = false; }
        positionExprBoxes();
    }

    private void positionExprBoxes() {
        if (!exprOpen) return;
        updatingExprBoxes = true;
        try {
            int i = 0;
            for (ExprBoxDef def : exprBoxDefs) {
                if (i >= exprBoxes.size()) break;
                EditBox box = exprBoxes.get(i++);
                box.setX(def.x()); box.setY(def.y()); box.setWidth(Math.max(16, def.w())); box.setHeight(14);
                box.setVisible(inside(exprPanel, def.x() + 2, def.y() + 2) && def.y() + 14 < exprPanel.getY() + exprPanel.getHeight() - 2);
                if (!box.isFocused() && !Objects.equals(box.getValue(), def.value())) box.setValue(def.value() == null ? "" : def.value());
            }
        } finally { updatingExprBoxes = false; }
    }

    private void onExprBoxChanged(EditBox box, String kind, String text) {
        if (updatingExprBoxes) return;
        if (!exprOpen || exprRoot == null) return;
        boolean changed = exprSetField(kind, text, false);
        if (changed) syncExprRowOnlyGeometry();
    }

    private void syncExprRowOnlyGeometry() {
        // Rows and hit rects depend on texts, so refresh geometry without rebuilding widgets.
        refreshExpressionGeometry();
        positionExprBoxes();
    }

    private boolean handleExprAction(String action) {
        if (action == null) return false;
        return switch (action) {
            case "confirm" -> expressionConfirm();
            case "cancel" -> expressionCancel();
            case "undo" -> expressionUndo();
            case "redo" -> expressionRedo();
            case "wrap" -> expressionWrap("group");
            case "unwrap" -> expressionUnwrap();
            case "delete" -> expressionDelete();
            default -> false;
        };
    }

    private void drawExpressionModal(GuiGraphics graphics, int mouseX, int mouseY) {
        refreshExpressionGeometry();
        positionExprBoxes();
        graphics.fill(0, 0, canvasRight, 240, 0xFF161822);
        VisualUiTheme.drawAePanel(graphics, exprPanel.getX(), exprPanel.getY(), exprPanel.getWidth(), exprPanel.getHeight(), VisualUiTheme.AE_PANEL);
        graphics.fill(exprPanel.getX() + 2, exprPanel.getY() + 2, exprPanel.getX() + exprPanel.getWidth() - 2, exprPanel.getY() + 14, VisualUiTheme.AE_PANEL_ALT);
        graphics.fill(exprPanel.getX() + 2, exprPanel.getY() + 14, exprPanel.getX() + exprPanel.getWidth() - 2, exprPanel.getY() + 15, VisualUiTheme.AE_SH);
        graphics.drawString(font, font.plainSubstrByWidth(trs("expr.title"), exprPanel.getWidth() - 10), exprPanel.getX() + 6, exprPanel.getY() + 4, VisualUiTheme.INK_TEXT, false);
        for (ExprHit hit : exprHits) {
            if (!hit.kind().equals("expr_btn")) continue;
            boolean hover = inside(hit.area(), mouseX, mouseY);
            boolean primary = hit.arg().equals("confirm");
            boolean enabled = !(hit.arg().equals("undo") && exprUndo.isEmpty()) && !(hit.arg().equals("redo") && exprRedo.isEmpty());
            VisualUiTheme.drawAeButton(graphics, hit.area().getX(), hit.area().getY(), hit.area().getWidth(), hit.area().getHeight(), 0, enabled, hover, false, primary);
            int tc = primary && enabled ? VisualUiTheme.INK_LIGHT : (enabled ? VisualUiTheme.INK_TEXT : VisualUiTheme.INK_MUTED);
            centered(graphics, hit.label(), hit.area().getX() + hit.area().getWidth() / 2, hit.area().getY() + 3, tc);
        }
        // Palette shelf.
        int paletteX = exprPanel.getX() + 4, paletteY = exprPanel.getY() + 33, paletteW = 120, paletteH = exprPanel.getHeight() - 37;
        VisualUiTheme.drawAePanel(graphics, paletteX, paletteY, paletteW, paletteH, VisualUiTheme.AE_TRAY);
        boolean selectorMode = exprRoot != null && VisualExpression.resolve(exprRoot, exprSelected) != null
                && (VisualExpression.resolve(exprRoot, exprSelected).sel != null || "resource".equals(VisualExpression.resolve(exprRoot, exprSelected).pinField));
        String shelfTitle = trs(selectorMode ? "expr.mode.selector" : "expr.mode.expression");
        graphics.drawString(font, font.plainSubstrByWidth(shelfTitle, paletteW - 8), paletteX + 4, paletteY + 3, VisualUiTheme.INK_TEXT, false);
        for (ExprHit hit : exprHits) {
            if (!hit.kind().equals("expr_palette")) continue;
            boolean hover = inside(hit.area(), mouseX, mouseY);
            int color = exprBlockColor(hit.arg());
            VisualUiTheme.drawAeButton(graphics, hit.area().getX(), hit.area().getY(), hit.area().getWidth(), hit.area().getHeight() - 1, color, true, hover, false, false);
            graphics.drawString(font, font.plainSubstrByWidth(hit.label(), hit.area().getWidth() - 8), hit.area().getX() + 6, hit.area().getY() + 3, VisualUiTheme.INK_TEXT, false);
        }
        // Tree viewport.
        VisualUiTheme.drawAeWell(graphics, exprTreeView.getX(), exprTreeView.getY(), exprTreeView.getWidth(), exprTreeView.getHeight(), VisualUiTheme.CANVAS_BG);
        VisualUiTheme.drawCanvasGrid(graphics, exprTreeView.getX() + 2, exprTreeView.getY() + 2, exprTreeView.getWidth() - 4, exprTreeView.getHeight() - 4);
        scissorOn(graphics, exprTreeView.getX() + 1, exprTreeView.getY() + 1, exprTreeView.getX() + exprTreeView.getWidth() - 1, exprTreeView.getY() + exprTreeView.getHeight() - 1);
        for (VisualExpressionLayout.Box b : exprLayoutBoxes) {
            int bx = exprTreeView.getX() + 3 + b.x(), by = exprTreeView.getY() + 2 + b.y() - exprScroll;
            if (by + b.h() < exprTreeView.getY() || by > exprTreeView.getY() + exprTreeView.getHeight()) continue;
            drawExprBox(graphics, b, bx, by, mouseX, mouseY);
        }
        drawOperandDrag(graphics, mouseX, mouseY);
        graphics.disableScissor();
        int contentH = exprLayout == null ? 0 : exprLayout.height;
        int viewH = exprTreeView.getHeight() - 4;
        if (contentH > viewH) {
            VisualUiTheme.drawAeScrollbar(graphics, exprTreeView.getX() + exprTreeView.getWidth() - 7, exprTreeView.getY() + 2, exprTreeView.getHeight() - 4, exprScroll, Math.max(1, contentH - viewH), viewH, contentH);
        }
        // Property area.
        VisualUiTheme.drawAePanel(graphics, exprPropArea.getX(), exprPropArea.getY(), exprPropArea.getWidth(), exprPropArea.getHeight(), VisualUiTheme.AE_PANEL_ALT);
        String caption = switch (exprPropBinding) {
            case "leaf" -> trs("expr.prop.leaf");
            case "tag" -> trs("expr.prop.tag");
            case "sfm_compare" -> trs("expr.prop.sfm_compare");
            case "compare" -> trs("expr.prop.compare");
            case "number" -> trs("expr.prop.number");
            default -> trs("expr.prop.info");
        };
        graphics.drawString(font, font.plainSubstrByWidth(caption, exprPropArea.getWidth() - 8), exprPropArea.getX() + 4, exprPropArea.getY() + 3, VisualUiTheme.INK_TEXT, false);
        for (ExprHit hit : exprHits) {
            if (!(hit.kind().equals("expr_search") || hit.kind().equals("expr_op") || hit.kind().equals("expr_overall"))) continue;
            boolean hover = inside(hit.area(), mouseX, mouseY);
            VisualUiTheme.drawAeButton(graphics, hit.area().getX(), hit.area().getY(), hit.area().getWidth(), hit.area().getHeight() - 1, 0, true, hover, false, false);
            graphics.drawString(font, font.plainSubstrByWidth(hit.label(), hit.area().getWidth() - 6), hit.area().getX() + 3, hit.area().getY() + 3, VisualUiTheme.INK_TEXT, false);
        }
        String note = exprMessage != null && !exprMessage.isEmpty() ? exprMessage : propNote();
        if (operandGesture.held()) {
            ExprHit target = operandAt(mouseX, mouseY);
            boolean swap = target != null && VisualExpression.canSwap(exprRoot, operandGesture.id(), target.arg());
            String key = !operandGesture.dragging() ? "operand" : swap ? "swap" : "cancel";
            note = Component.translatable("gui.ae2lpt.factory.quick.move." + key).getString();
        }
        int noteY = "sfm_compare".equals(exprPropBinding) ? exprPropArea.getY() + 43
                : (exprPropBinding.isEmpty() ? exprPropArea.getY() + 13 : exprPropArea.getY() + 30);
        int maxLines = "sfm_compare".equals(exprPropBinding) ? 1 : (exprPropBinding.isEmpty() ? 4 : 2);
        drawWrapped(graphics, note, exprPropArea.getX() + 4, noteY, exprPropArea.getWidth() - 8, maxLines,
                operandGesture.held() ? VisualUiTheme.INK_TEXT : exprMessageError ? VisualUiTheme.INK_ERR : VisualUiTheme.INK_MUTED);
        for (ExprHit hit : exprHits) {
            if (hit.kind().equals("expr_palette") && inside(hit.area(), mouseX, mouseY))
                drawHoverTip(graphics, trs("expr.block.tip." + hit.arg()), mouseX, mouseY, Math.min(exprPanel.getWidth() - 8, 280));
        }
        if (exprDragging && exprDragType != null) {
            String label = trs("expr.block." + exprDragType);
            int lw = Math.min(exprPanel.getWidth() - 8, font.width(label) + 10);
            int lx = Math.max(exprPanel.getX() + 2, Math.min(mouseX + 8, exprPanel.getX() + exprPanel.getWidth() - lw - 2));
            int ly = Math.max(exprPanel.getY() + 2, Math.min(mouseY - 12, exprPanel.getY() + exprPanel.getHeight() - 16));
            VisualUiTheme.drawAeButton(graphics, lx, ly, lw, 15, exprBlockColor(exprDragType), true, exprDragTargetPath != null, false, false);
            graphics.drawString(font, font.plainSubstrByWidth(label, lw - 8), lx + 6, ly + 3, VisualUiTheme.INK_TEXT, false);
        }
    }

    private void drawWrapped(GuiGraphics graphics, String text, int x, int y, int maxWidth, int maxLines, int color) {
        if (text == null || text.isEmpty() || maxWidth <= 8) return;
        var lines = font.split(Component.literal(text), maxWidth);
        int shown = 0;
        for (var line : lines) {
            if (shown >= maxLines) break;
            graphics.drawString(font, line, x, y + shown * 10, color, false);
            shown++;
        }
    }

    private static VisualUiTheme.BlockTone exprTone(VisualExpressionLayout.Shape shape) {
        return switch (shape) {
            case BOOLEAN_AND, BOOLEAN_OR, BOOLEAN_NOT, BOOLEAN_GROUP -> VisualUiTheme.TONE_SETUP;
            case COMPARE, LITERAL_BOOL -> VisualUiTheme.TONE_LOGIC;
            case DIAMOND_OP, NUMBER_GAUGE -> VisualUiTheme.TONE_TIMING;
            case HAS_ALL, HAS_IN, TAG_HAS, SFM_COMPARE, SELECTOR_LEAF, SELECTOR_HOLE, SELECTOR_UNION, SELECTOR_DIFF, SELECTOR_GROUP, SELECTOR_EXCLUDE_LIST -> VisualUiTheme.TONE_TARGET;
            case DEVICE_TAG -> VisualUiTheme.TONE_SOURCE;
            case HOLE_BOOL, HOLE_SCALAR -> VisualUiTheme.TONE_NEUTRAL;
        };
    }

    private void drawExprBox(GuiGraphics g, VisualExpressionLayout.Box b, int x, int y, int mouseX, int mouseY) {
        int w = b.w(), h = b.h();
        boolean selected = !exprOverview && (exprSelected.equals(b.path()) || exprSelected.equals(b.targetPath()));
        boolean hover = inside(exprTreeView, mouseX, mouseY) && inside(rect(x, y, w, h), mouseX, mouseY) && !exprDragging;
        boolean drop = exprDragging && b.dropTarget() && (b.path().equals(exprDragTargetPath) || b.targetPath().equals(exprDragTargetPath));
        VisualExpressionLayout.Shape shape = b.shape();
        VisualUiTheme.BlockTone tone = exprTone(shape);
        switch (shape) {
            case BOOLEAN_AND, BOOLEAN_OR, BOOLEAN_NOT, BOOLEAN_GROUP, COMPARE, HAS_ALL, HAS_IN, TAG_HAS, SFM_COMPARE,
                    SELECTOR_UNION, SELECTOR_DIFF, SELECTOR_GROUP, SELECTOR_EXCLUDE_LIST -> {
                String label = switch (shape) {
                    case BOOLEAN_AND -> trs("expr.block.and");
                    case BOOLEAN_OR -> trs("expr.block.or");
                    case BOOLEAN_NOT -> trs("expr.block.not");
                    case BOOLEAN_GROUP -> trs("expr.block.group");
                    case COMPARE -> trs("expr.block.compare") + " " + b.text();
                    case HAS_ALL -> trs("expr.block.has_all");
                    case HAS_IN -> trs("expr.block.has_in");
                    case TAG_HAS -> trs("expr.block.tag_has");
                    case SFM_COMPARE -> b.text();
                    case SELECTOR_UNION -> trs("expr.block.selector_union");
                    case SELECTOR_DIFF -> trs("expr.block.selector_diff");
                    case SELECTOR_GROUP -> trs("expr.block.selector_group");
                    default -> trs("expr.block.selector_exclude_list");
                };
                drawExprFrame(g, b, x, y, w, h, tone, label, hover, selected);
                if (exprLayout != null) for (VisualExpressionLayout.Seam s : exprLayout.seams) {
                    if (!s.parentPath().equals(b.path())) continue;
                    int sx = x - b.x() + s.x() - 2, sy = y - b.y() + s.y() - 2, sw = (s.w() > 0 ? s.w() : 20) + 4, sh = s.h() > 0 ? s.h() + 4 : 14;
                    if (sx < x + w && sy < y + h && sx + sw > x && sy + sh > y) {
                        int cx1 = Math.max(x, sx), cy1 = Math.max(y, sy), cx2 = Math.min(x + w, sx + sw), cy2 = Math.min(y + h, sy + sh);
                        if (cx2 > cx1 && cy2 > cy1) {
                            g.fill(cx1, cy1, cx2, cy2, VisualUiTheme.darken(tone.fill, 0.13f));
                            VisualUiTheme.outline(g, cx1, cy1, cx2 - cx1, cy2 - cy1, drop ? 0xFF7CC4FF : tone.sh);
                        }
                    }
                }
            }
            case DIAMOND_OP -> {
                VisualUiTheme.drawDiamondOp(g, x, y, w, h, 0xFFE6C87E, 0xFF7D5D22);
                centered(g, fit(b.text(), w - 6), x + w / 2, y + (h - 8) / 2, VisualUiTheme.INK_TEXT);
            }
            case LITERAL_BOOL -> {
                int fill = hover ? VisualUiTheme.lighten(VisualUiTheme.TONE_LOGIC.fill, 0.25f) : VisualUiTheme.TONE_LOGIC.fill;
                VisualUiTheme.drawHexBox(g, x, y, w, h, fill, VisualUiTheme.TONE_LOGIC.ink, VisualUiTheme.TONE_LOGIC.hi);
                centered(g, fit(b.text(), w - 10), x + w / 2, y + (h - 8) / 2, VisualUiTheme.INK_TEXT);
            }
            case NUMBER_GAUGE -> drawGauge(g, x, y, w, h, b.text(), hover);
            case HOLE_BOOL, HOLE_SCALAR -> {
                if (shape == VisualExpressionLayout.Shape.HOLE_SCALAR) {
                    VisualUiTheme.drawGaugePill(g, x, y, w, h, 0xFF262A38, 0xFF8389A0, false);
                    centered(g, "?", x + w / 2, y + 4, 0xFFB0B6CC);
                } else {
                    VisualUiTheme.drawHexBox(g, x, y, w, h, 0xFF262A38, 0xFF8389A0, 0xFF3E4356);
                    centered(g, trs("expr.block.selector_hole"), x + w / 2, y + 4, 0xFFB0B6CC);
                }
            }
            case DEVICE_TAG -> {
                int fill = hover ? VisualUiTheme.lighten(VisualUiTheme.TONE_SOURCE.fill, 0.22f) : VisualUiTheme.TONE_SOURCE.fill;
                VisualUiTheme.drawTagTenon(g, x, y, w, h, fill, VisualUiTheme.TONE_SOURCE.ink);
                centered(g, fit(b.text(), w - 6), x + w / 2, y + (h - 8) / 2, VisualUiTheme.INK_TEXT);
            }
            case SELECTOR_LEAF -> {
                VisualExpression.SelLeaf leaf = (VisualExpression.SelLeaf) b.sel();
                String base = leaf == null || leaf.base == null ? b.text() : leaf.base;
                boolean protectedLeaf = !VisualDropRules.acceptsItemDrop(base);
                int fill = protectedLeaf ? 0xFFC8CBD6 : (hover ? VisualUiTheme.AE_SLOT_HOVER : VisualUiTheme.AE_SLOT_BG);
                VisualUiTheme.drawResourceGroove(g, x, y, w, h, fill, protectedLeaf ? 0xFF6B7188 : VisualUiTheme.TONE_TARGET.ink, selected || drop);
                String slotKey = exprNodeId + "/" + exprDocPath + "#" + b.path();
                VisualFamilies.Result result = index.resolve(base);
                ItemStack stack = ItemStack.EMPTY;
                if (result.hasIcon() && !result.members().isEmpty()) {
                    String member = result.status().equals(VisualFamilies.MULTI) ? currentMember(slotKey, result.members()) : result.members().get(0);
                    stack = index.stackFor(member);
                }
                if (!stack.isEmpty()) {
                    VisualUiTheme.drawMiniItemSlot(g, stack, x + 3, y + 3);
                    g.drawString(font, displaySelector(base, stack, w - 19), x + 16, y + 4, VisualUiTheme.INK_TEXT, false);
                } else {
                    g.drawString(font, displaySelector(base, stack, w - 8), x + 4, y + 4, VisualUiTheme.INK_TEXT, false);
                }
            }
            case SELECTOR_HOLE -> {
                fillResourceHole(g, x, y, w, h);
                centered(g, "?", x + w / 2, y + 4, 0xFFB0B6CC);
            }
        }
        if (drop && shape != VisualExpressionLayout.Shape.DIAMOND_OP) {
            g.fill(x, y, x + w, y + h, 0x334B84D4);
            VisualUiTheme.outline(g, x - 1, y - 1, w + 2, h + 2, 0xFF7CC4FF);
        } else if (selected) {
            VisualUiTheme.outline(g, x - 1, y - 1, w + 2, h + 2, VisualUiTheme.FOCUS_ACCENT);
        } else if (hover && b.dropTarget()) {
            VisualUiTheme.outline(g, x, y, w, h, 0x997CC4FF);
        }
    }

    private void drawExprFrame(GuiGraphics g, VisualExpressionLayout.Box b, int x, int y, int w, int h,
            VisualUiTheme.BlockTone tone, String label, boolean hover, boolean selected) {
        int fill = hover ? VisualUiTheme.lighten(tone.fill, 0.16f) : tone.fill;
        int edge = selected ? VisualUiTheme.FOCUS_ACCENT : tone.ink;
        g.fill(x + 1, y, x + w - 1, y + h, edge);
        g.fill(x, y + 1, x + w, y + h - 1, edge);
        g.fill(x + 3, y + 1, x + w - 1, y + h - 1, fill);
        g.fill(x + 3, y + 1, x + w - 2, y + 2, tone.hi);
        g.fill(x + 3, y + h - 2, x + w - 1, y + h - 1, tone.sh);
        g.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, tone.sh);
        if (b.shape() == VisualExpressionLayout.Shape.COMPARE) return;
        switch (b.shape()) {
            case BOOLEAN_OR, BOOLEAN_AND, BOOLEAN_NOT, BOOLEAN_GROUP -> {
                int sw = Math.min(w - 12, font.width(label) + 13);
                VisualUiTheme.drawHexBox(g, x + 5, y + 2, sw, 12, 0xFFECE9FA, 0xFF7769A3, 0xFFF8F7FF);
                g.drawString(font, fit(label, sw - 11), x + 11, y + 4, VisualUiTheme.INK_TEXT, false);
            }
            default -> g.drawString(font, fit(label, w - 12), x + 7, y + 4, VisualUiTheme.INK_TEXT, false);
        }
    }

    private void drawGauge(GuiGraphics g, int x, int y, int w, int h, String text, boolean hover) {
        VisualUiTheme.drawGaugePill(g, x, y, w, h, hover ? VisualUiTheme.AE_SLOT_HOVER : VisualUiTheme.AE_SLOT_BG,
                VisualUiTheme.TONE_TIMING.ink, false);
        centered(g, fit(text, w - 6), x + w / 2, y + (h - 8) / 2, VisualUiTheme.INK_TEXT);
    }

    private void fillResourceHole(GuiGraphics g, int x, int y, int w, int h) {
        VisualUiTheme.drawResourceGroove(g, x, y, w, h, 0xFF262A38, 0xFF7B839C, false);
    }

    private static int exprNodeColor(VisualExpression.Node node) {
        if (node == null) return 0xFF2F7F73;
        if (node instanceof VisualExpression.HasAll || node instanceof VisualExpression.HasIn || node instanceof VisualExpression.TagHas || node instanceof VisualExpression.SfmCompare) return 0xFF2F7F73;
        if (node instanceof VisualExpression.Bool || node instanceof VisualExpression.Number) return 0xFF9A7B2F;
        return 0xFF6C5B9E;
    }

    private String propNote() {
        if (exprOverview) return trs("expr.prop.hint");
        VisualExpression.Target target = exprRoot == null ? null : VisualExpression.resolve(exprRoot, exprSelected);
        if (target == null) return trs("expr.prop.hint");
        if (target.sel instanceof VisualExpression.SelLeaf leaf) {
            var info = VisualSelector.analyze(leaf.base);
            if (!VisualDropRules.acceptsItemDrop(leaf.base) || info.usesParameters || info.nonItem) return trs("expr.protected");
            return trs("expr.drop_hint");
        }
        if ("sfm_compare".equals(exprPropBinding) || "compare".equals(exprPropBinding)) return trs("expr.prop.compare_hint");
        if ("tag".equals(exprPropBinding)) return trs("field.device_note");
        if ("leaf".equals(exprPropBinding)) return trs("expr.drop_hint");
        if ("number".equals(exprPropBinding)) return trs("expr.prop.number_hint");
        return trs("expr.prop.hint");
    }

    /** Tree parents are drawn before their children. Pick the innermost visible operand. */
    private ExprHit operandAt(double mx, double my) {
        for (int i = exprHits.size() - 1; i >= 0; i--) {
            ExprHit hit = exprHits.get(i);
            if (hit.kind().equals("row") && inside(hit.area(), mx, my)) return hit;
        }
        return null;
    }

    private void releaseOperand(double mx, double my) {
        refreshExpressionGeometry();
        ExprHit hit = operandAt(mx, my);
        String from = operandGesture.id(), to = hit == null ? null : hit.arg();
        switch (operandGesture.release(mx, my, to)) {
            case TOGGLE -> {
                exprOverview = !exprOverview && from.equals(exprSelected);
                exprSelected = exprOverview ? "root" : from;
                exprMessage = "";
                exprMessageError = false;
                rebuildExprWidgets();
            }
            case EDIT -> {
                if (!expressionSelect(from)) return;
                if (!exprBoxes.isEmpty()) {
                    EditBox box = exprBoxes.getFirst();
                    setFocused(box);
                    box.setCursorPosition(box.getValue().length());
                    box.setHighlightPos(0);
                }
            }
            case DROP -> {
                var next = VisualExpression.swap(exprRoot, from, to);
                if (next == null) return;
                exprPushUndo();
                exprRoot = next;
                expressionSelect(to);
            }
            case NONE -> { }
        }
    }

    private void drawOperandDrag(GuiGraphics graphics, int mx, int my) {
        if (!operandGesture.held()) return;
        String from = operandGesture.id();
        for (ExprHit hit : exprHits) {
            if (!hit.kind().equals("row") || !from.equals(hit.arg())) continue;
            Rect2i r = hit.area();
            VisualUiTheme.outline(graphics, r.getX(), r.getY(), r.getWidth(), r.getHeight(), 0xFFFFDC79);
            break;
        }
        if (!operandGesture.dragging()) return;
        ExprHit target = operandAt(mx, my);
        if (target != null && VisualExpression.canSwap(exprRoot, from, target.arg())) {
            Rect2i r = target.area();
            VisualUiTheme.drawReorderTarget(graphics, r.getX(), r.getY(), r.getWidth(), r.getHeight(), Drop.SWAP);
        }
    }

    private boolean handleExpressionClick(double mouseX, double mouseY, int button) {
        if (button != 0) return true;
        refreshExpressionGeometry();
        positionExprBoxes();
        if (inside(exprTreeView, mouseX, mouseY)) {
            ExprHit row = operandAt(mouseX, mouseY);
            if (row != null) operandGesture.press(row.arg(), mouseX, mouseY);
            else {
                operandGesture.cancel();
                exprOverview = true;
                exprSelected = "root";
                rebuildExprWidgets();
            }
            return true;
        }
        operandGesture.cancel();
        exprOverview = false;
        // EditBox clicks go through normal widget routing first when over a box.
        for (EditBox box : exprBoxes) {
            if (box.visible && inside(rect(box.getX(), box.getY(), box.getWidth(), box.getHeight()), mouseX, mouseY)) {
                return super.mouseClicked(mouseX, mouseY, button);
            }
        }
        for (ExprHit hit : exprHits) {
            if (!inside(hit.area(), mouseX, mouseY)) continue;
            switch (hit.kind()) {
                case "expr_btn" -> { handleExprAction(hit.arg()); return true; }
                case "expr_palette" -> {
                    // Press starts a real drag; a release without movement still acts as a click.
                    exprDragType = hit.arg();
                    exprDragStartX = mouseX; exprDragStartY = mouseY;
                    exprDragging = false; exprDragTargetPath = null; exprDragMode = null;
                    return true;
                }
                case "expr_search" -> {
                    VisualExpression.Target target = VisualExpression.resolve(exprRoot, exprSelected);
                    if (target != null && target.sel instanceof VisualExpression.SelLeaf) openSearchForSlot(exprSlotKeyOf(target));
                    return true;
                }
                case "expr_op" -> {
                    VisualExpression.Target target = VisualExpression.resolve(exprRoot, exprSelected);
                    if (target != null && target.expr instanceof VisualExpression.SfmCompare sc) {
                        String[] ops = {">", "<", ">=", "<=", "="};
                        int idx = 0;
                        for (int i = 0; i < ops.length; i++) if (ops[i].equals(opSymbol(sc.op))) idx = i;
                        exprSetField("op", ops[(idx + 1) % ops.length], true);
                    } else if (target != null && target.expr instanceof VisualExpression.Compare cmp) {
                        String[] ops = {"=", "<=", ">=", "<", ">"};
                        int idx = 0;
                        for (int i = 0; i < ops.length; i++) if (ops[i].equals(cmp.op)) idx = i;
                        exprSetField("op", ops[(idx + 1) % ops.length], true);
                    }
                    return true;
                }
                case "expr_overall" -> {
                    VisualExpression.Target target = VisualExpression.resolve(exprRoot, exprSelected);
                    if (target != null && target.expr instanceof VisualExpression.SfmCompare sc) exprSetField("overall", Boolean.toString(!sc.overall), true);
                    return true;
                }
                default -> { }
            }
        }
        // Clicking anywhere inside the property panel goes to widget routing for focused boxes/caret.
        if (inside(exprPropArea, mouseX, mouseY)) return super.mouseClicked(mouseX, mouseY, button);
        return true;
    }

    /* ---------------- Input ---------------- */

    private boolean inspectorOverlay() {
        return compact && !selectionOnly && selectedId != null && doc != null && doc.findNode(selectedId) != null;
    }

    private Drop workspaceDrop(String id, WRow row, double my) {
        if (row == null || row.kind() != 0) return null;
        Drop drop = Drop.at(my, workY + 14 + row.y() - workspaceScroll, row.h());
        return doc.canReorder(id, row.node().id, drop) ? drop : null;
    }

    private void drawReorder(GuiGraphics g, int mx, int my) {
        if (!blockGesture.held()) return;
        String id = blockGesture.id();
        for (WRow row : workspaceRows) {
            if (row.kind() != 0 || !id.equals(row.node().id)) continue;
            int[] box = workspaceGeom(row, workY + 14);
            VisualUiTheme.outline(g, box[0], box[1], box[2], row.h(), 0xFFFFDC79);
            break;
        }
        if (!blockGesture.dragging()) return;
        WRow target = workspaceRowAt(mx, my);
        Drop drop = workspaceDrop(id, target, my);
        if (drop == null) return;
        int[] box = workspaceGeom(target, workY + 14);
        int height = target.h();
        if (drop == Drop.AFTER) {
            for (WRow row : workspaceRows) {
                if (row.node() == target.node() && row.kind() == 1) height = row.y() + row.h() - target.y();
            }
        }
        VisualUiTheme.drawReorderTarget(g, box[0], box[1], box[2], height, drop);
    }

    private void releaseBlock(double mx, double my) {
        String id = blockGesture.id();
        WRow row = workspaceRowAt(mx, my);
        switch (blockGesture.release(mx, my, row == null ? null : row.node().id)) {
            case TOGGLE -> {
                selectedId = id.equals(selectedId) ? null : id;
                selectionOnly = selectedId != null;
                inspectorScroll = 0;
                rebuildInspectorWidgets();
            }
            case EDIT -> {
                if (!selectNode(id)) return;
                Node node = row.node();
                if (node instanceof NativeIf || node instanceof NativeWhile) {
                    openExpressionEditor(id, "condition");
                } else if (node instanceof SfmIf sfm && !sfm.branches.isEmpty()) {
                    int branch = 0;
                    for (WRow candidate : workspaceRows) {
                        if (candidate == row) break;
                        if (candidate.node() == node && candidate.kind() != 1 && candidate.selectable()) branch++;
                    }
                    openExpressionEditor(id, "cond[" + Math.min(branch, sfm.branches.size() - 1) + "]");
                } else {
                    String preferred = "selector";
                    for (InlineField field : inlineFields) {
                        if (id.equals(field.id()) && inside(field.bounds(), mx, my)) { preferred = field.path(); break; }
                    }
                    EditBox first = null;
                    for (EditBox box : inspectorBoxes) {
                        if (!box.visible) continue;
                        if (first == null) first = box;
                        if (boxBindings.get(box).path().endsWith(preferred)) { first = box; break; }
                    }
                    if (first != null) {
                        setFocused(first);
                        first.setCursorPosition(first.getValue().length());
                        first.setHighlightPos(0);
                    }
                }
            }
            case DROP -> {
                Drop drop = workspaceDrop(id, row, my);
                if (drop == null) return;
                if (!doc.reorder(id, row.node().id, drop)) {
                    setStatus(tr("status.action_failed"), true);
                    return;
                }
                selectedId = id;
                selectionOnly = true;
                pendingSave = false;
                afterMutation(true);
                setStatus(tr("status.moved"), false);
            }
            case NONE -> { }
        }
    }

    @Override public boolean mouseClicked(double actualX, double actualY, int button) {
        double mouseX = vx(actualX), mouseY = vy(actualY);
        if (button != 0 || exprOpen || searchOpen || dropdownOpen || contextOpen || rawMode
                || !inside(rect(workX, workY + 14, workW, workspaceViewBottom() - workY - 14), mouseX, mouseY)) {
            blockGesture.cancel();
        }
        if (searchOpen) return handleSearchClick(mouseX, mouseY, button);
        if (exprOpen) return handleExpressionClick(mouseX, mouseY, button);
        if (dropdownOpen) return handleDropdownClick(mouseX, mouseY);
        if (contextOpen) return handleContextClick(mouseX, mouseY);
        if (rawMode) return super.mouseClicked(mouseX, mouseY, button);
        if (button == 0 && inside(rect(paletteX, paletteY, paletteW, paletteH), mouseX, mouseY)) {
            // Press starts a real drag; releasing without movement keeps the click-add behavior.
            rebuildPaletteRows();
            boolean overItem = false;
            for (PaletteRow row : paletteRows) {
                if (row.header()) continue;
                if (inside(rect(row.x(), row.y() - paletteScroll, row.w(), row.h()), mouseX, mouseY)) {
                    overItem = true;
                    if (row.enabled() && !rawMode && doc != null) {
                        mainDragType = row.type(); mainDragStartX = mouseX; mainDragStartY = mouseY; mainDragMouseX = mouseX; mainDragMouseY = mouseY;
                        mainDragging = false; mainDragTargetId = null; mainDragTargetMode = null; mainDragSnapRect = null;
                    }
                    break;
                }
            }
            if (!overItem) { /* header / empty palette area */ }
            return true;
        }
        refreshRowGeometry();
        boolean compactOverlay = inspectorOverlay();
        if (compactOverlay) {
            if (inside(rect(inspX, inspY, inspW, inspH), mouseX, mouseY)) {
                if (button == 0 && mouseY < inspY + 17) { selectNode(null); return true; }
                if (handleInspectorClick(mouseX, mouseY, button)) return true;
                return super.mouseClicked(mouseX, mouseY, button);
            }
            if (inside(rect(workX, workY, workW, workH), mouseX, mouseY)) {
                if (button == 0) { selectedId = null; inspectorScroll = 0; rebuildInspectorWidgets(); }
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
        WRow wrow = workspaceRowAt(mouseX, mouseY);
        if (button == 1 && wrow != null) {
            selectionOnly = true;
            selectedId = wrow.node().id;
            inspectorScroll = 0;
            rebuildInspectorWidgets();
            openContextMenu(wrow.node(), mouseX, mouseY);
            return true;
        }
        if (button == 0 && inside(rect(workX, workY + 14, workW, workH - 14), mouseX, mouseY)) {
            if (wrow != null) {
                blockGesture.press(wrow.node().id, mouseX, mouseY);
            } else {
                blockGesture.cancel();
                selectNode(null);
            }
            return true;
        }
        if (!compact && inside(rect(inspX, inspY, inspW, inspH), mouseX, mouseY)) {
            if (handleInspectorClick(mouseX, mouseY, button)) return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override public boolean mouseReleased(double actualX, double actualY, int button) {
        double mx = vx(actualX), my = vy(actualY);
        if (button == 0 && exprOpen && operandGesture.active()) { releaseOperand(mx, my); return true; }
        if (button == 0 && blockGesture.active()) { releaseBlock(mx, my); return true; }
        if (exprOpen && exprDragType != null && button == 0) {
            String type = exprDragType;
            boolean dragged = exprDragging;
            String target = exprDragTargetPath;
            exprDragType = null; exprDragging = false; exprDragTargetPath = null; exprDragMode = null;
            if (dragged) {
                if (target != null) applyExprDrop(type, target);
                else { exprMessage = trs("status.expr_drop_cancelled"); exprMessageError = false; }
            } else {
                // Plain click on the palette block keeps the original click-to-insert behavior.
                if (type.equals("selector_many_item")) expressionAddListItem();
                else expressionInsert(type, "");
            }
            return true;
        }
        if (!exprOpen && mainDragType != null && button == 0) {
            String type = mainDragType, target = mainDragTargetId, mode = mainDragTargetMode;
            boolean dragged = mainDragging;
            mainDragType = null; mainDragging = false; mainDragTargetId = null; mainDragTargetMode = null; mainDragSnapRect = null;
            if (dragged) {
                if (target != null) applyMainDrop(type, target, mode);
            } else {
                handlePaletteClick(mx, my);
            }
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override public boolean mouseDragged(double actualX, double actualY, int button, double dx, double dy) {
        double mx = vx(actualX), my = vy(actualY);
        if (button == 0 && exprOpen && operandGesture.active()) { operandGesture.move(mx, my); return true; }
        if (button == 0 && blockGesture.active()) { blockGesture.move(mx, my); return true; }
        if (exprOpen && exprDragType != null && button == 0) {
            if (!exprDragging && (Math.abs(mx - exprDragStartX) > 3 || Math.abs(my - exprDragStartY) > 3)) exprDragging = true;
            if (exprDragging) {
                refreshExpressionGeometry();
                ExprDropTarget target = resolveExprDropTarget(exprDragType, mx, my);
                exprDragTargetPath = target == null ? null : target.path();
                exprDragMode = target == null ? null : target.mode();
            }
            return true;
        }
        if (!exprOpen && mainDragType != null && button == 0) {
            mainDragMouseX = mx; mainDragMouseY = my;
            if (!mainDragging && (Math.abs(mx - mainDragStartX) > 3 || Math.abs(my - mainDragStartY) > 3)) mainDragging = true;
            if (mainDragging) updateMainDragTarget(mx, my);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx / scale, dy / scale);
    }

    private boolean mainAllowedAtRoot(String type) {
        if (doc == null) return false;
        if (doc.dialect() == VisualAst.Dialect.SFM) return Set.of("every", "every_pulse", "name").contains(type);
        return Set.of("import", "name", "get", "put", "wait", "redstone", "touch", "hit", "if", "ifelse", "while", "func", "channel", "call", "break", "done").contains(type);
    }
    private boolean mainAllowedInside(Node parent, String type) {
        if (doc == null || parent == null) return false;
        if (doc.dialect() == VisualAst.Dialect.SFM) return (parent instanceof SfmTrigger || parent instanceof SfmIf) && Set.of("input", "output", "forget", "if", "ifelse").contains(type);
        if (!(parent instanceof NativeFunc || parent instanceof NativeIf || parent instanceof NativeWhile || parent instanceof NativeChannel)) return false;
        return Set.of("get", "put", "wait", "redstone", "touch", "hit", "if", "ifelse", "while", "call", "break", "done").contains(type);
    }
    private void updateMainDragTarget(double mx, double my) {
        mainDragTargetId = null; mainDragTargetMode = null; mainDragSnapRect = null;
        if (doc == null || mainDragType == null || !inside(rect(workX, workY + 14, workW, workspaceViewBottom() - (workY + 14)), mx, my)) return;
        flattenWorkspace();
        int viewTop = workY + 14, viewBottom = workspaceViewBottom();
        Rect2i viewport = rect(workX + 1, viewTop, workW - 2, viewBottom - viewTop);
        WRow row = workspaceRowAt(mx, my);
        if (row == null) {
            if (!mainAllowedAtRoot(mainDragType)) return;
            mainDragTargetId = ""; mainDragTargetMode = "root";
            int y = workspaceRows.isEmpty() ? viewTop + 2 : viewTop + workspaceRows.get(workspaceRows.size() - 1).y() + workspaceRows.get(workspaceRows.size() - 1).h() - workspaceScroll + 2;
            mainDragSnapRect = rect(workX + 8, Math.max(viewTop, Math.min(viewBottom - 12, y)), workW - 20, 10);
            return;
        }
        Node node = row.node();
        if (node == null) return;
        int[] gm = workspaceGeom(row, viewTop);
        int rowRight = gm[0] + gm[2];
        if (isContainerNode(node) && mainAllowedInside(node, mainDragType)) {
            int insertY;
            if (node instanceof SfmTrigger) {
                int f = -1;
                for (int j = 0; j < workspaceRows.size(); j++) if (workspaceRows.get(j).node() == node && workspaceRows.get(j).kind() == 1) { f = j; break; }
                insertY = f >= 0 ? viewTop + workspaceRows.get(f).y() - workspaceScroll : gm[1] + 18;
            } else {
                int end = workspaceRows.size();
                for (int j = 0; j < workspaceRows.size(); j++) if (workspaceRows.get(j).y() > row.y() && workspaceRows.get(j).depth() <= row.depth()) { end = j; break; }
                insertY = end < workspaceRows.size() ? viewTop + workspaceRows.get(end).y() - workspaceScroll : gm[1] + 18;
            }
            int sx = gm[0] + 7, sw = Math.max(24, rowRight - sx - 2);
            mainDragTargetId = node.id; mainDragTargetMode = "inside";
            mainDragSnapRect = rect(sx, Math.max(viewTop, Math.min(viewBottom - 12, insertY - 16)), sw, 14);
            return;
        }
        boolean allowed;
        if (row.depth() == 0) allowed = mainAllowedAtRoot(mainDragType);
        else {
            Node parent = null;
            for (int j = riIndex(row) - 1; j >= 0; j--) {
                WRow p = workspaceRows.get(j);
                if (p.depth() < row.depth() && (p.node() instanceof NativeWhile || p.node() instanceof NativeFunc || p.node() instanceof NativeChannel || p.node() instanceof NativeIf || p.node() instanceof SfmTrigger || p.node() instanceof SfmIf)) { parent = p.node(); break; }
            }
            allowed = mainAllowedInside(parent, mainDragType);
        }
        if (!allowed) return;
        mainDragTargetId = node.id; mainDragTargetMode = "after";
        int seamY = gm[1] + 18 - 3;
        mainDragSnapRect = rect(gm[0], Math.max(viewTop, Math.min(viewBottom - 10, seamY)), gm[2], 10);
    }
    private int riIndex(WRow row) { for (int i = 0; i < workspaceRows.size(); i++) if (workspaceRows.get(i) == row) return i; return -1; }
    private void applyMainDrop(String type, String targetId, String mode) {
        if (doc == null || type == null) return;
        try {
            String id = doc.addBlock(type, targetId == null || targetId.isEmpty() ? null : targetId, "inside".equals(mode));
            if (id == null) { setStatus(tr("status.add_failed"), true); return; }
            selectedId = id; pendingSave = false; afterMutation(true); setStatus(tr("status.added"), false);
        } catch (RuntimeException e) {
            setStatus(Component.literal(messageOf(e)), true);
        }
    }

    private boolean exprBlockAllowedInDialect(String type) {
        if (type == null) return false;
        String t = type.strip().toLowerCase(Locale.ROOT);
        if (t.equals("paren")) t = "group";
        if (exprDialect == VisualAst.Dialect.SFM) return Set.of("and", "or", "not", "group", "sfm_compare", "true", "false").contains(t);
        return Set.of("and", "or", "not", "group", "compare", "true", "false", "number", "has_all", "has", "has_in", "has_resource_in_tag", "tag_has", "tag_has_resource").contains(t);
    }

    /** Resolves the visible tree row under the pointer to a legal drop target for the dragged block type. */
    private ExprDropTarget resolveExprDropTarget(String type, double mouseX, double mouseY) {
        if (type == null || exprRoot == null) return null;
        String t = type.strip().toLowerCase(Locale.ROOT);
        boolean selectorBlock = isSelectorBlock(t);
        boolean listItem = t.equals("selector_many_item") || t.equals("add_list_item");
        if (!selectorBlock && !exprBlockAllowedInDialect(t)) return null;
        for (int i = exprLayoutBoxes.size() - 1; i >= 0; i--) {
            VisualExpressionLayout.Box b = exprLayoutBoxes.get(i);
            if (!b.dropTarget()) continue;
            Rect2i full = rect(exprTreeView.getX() + 3 + b.x(), exprTreeView.getY() + 2 + b.y() - exprScroll, b.w(), b.h());
            Rect2i clip = clipRect(full, exprTreeView);
            if (clip == null || !inside(clip, mouseX, mouseY)) continue;
            if (listItem) {
                if (b.sel() instanceof VisualExpression.SelMany || (b.sel() instanceof VisualExpression.SelDiff d && d.right instanceof VisualExpression.SelMany))
                    return new ExprDropTarget(b.path(), "list");
                continue;
            }
            if (selectorBlock) {
                if (b.sel() != null) return new ExprDropTarget(b.path(), b.sel() instanceof VisualExpression.SelHole ? "fill" : "wrap-or-replace");
                if (b.expr() != null && VisualExpression.resourceOf(b.expr()) != null) return new ExprDropTarget(b.path() + ".resource", "selector-root");
                continue;
            }
            // An expression block lands on an expression box: holes fill, blocks wrap (operators) or replace (atoms).
            if (b.expr() != null) return new ExprDropTarget(b.path(), b.expr() instanceof VisualExpression.Hole ? "fill" : "wrap-or-replace");
            return null;
        }
        return null;
    }

    /** Release target handling: goes through the same expressionSelect/expressionInsert path as clicks. */
    private boolean applyExprDrop(String type, String targetPath) {
        if (!exprAlive()) return false;
        String t = type == null ? "" : type.strip().toLowerCase(Locale.ROOT);
        if (t.equals("selector_many_item") || t.equals("add_list_item")) {
            if (!expressionSelect(targetPath)) return false;
            return expressionAddListItem();
        }
        if (!exprBlockAllowedInDialect(t) && !isSelectorBlock(t)) {
            exprMessage = trs("status.expr_block_not_allowed", type); exprMessageError = true;
            return false;
        }
        if (!expressionSelect(targetPath)) return false;
        boolean ok = expressionInsert(t, "");
        if (!ok && exprMessage.isEmpty()) { exprMessage = trs("status.expr_type_mismatch"); exprMessageError = true; }
        return ok;
    }

    private boolean handleInspectorClick(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        if (currentRows == null) return false;
        // Precompute absolute coordinates because rows were refreshed before this call.
        for (IRow r : currentRows) {
            if (!r.visible) continue;
            int ay = r.absY;
            switch (r.kind) {
                case R_CHECK -> {
                    if (inside(rect(r.x, ay, r.w, r.h), mouseX, mouseY)) {
                        toggleCheck(r);
                        return true;
                    }
                }
                case R_STEPPER -> {
                    int by = ay + 10;
                    if (inside(rect(r.x, by, 14, 14), mouseX, mouseY)) { stepField(r, -1); return true; }
                    if (inside(rect(r.x + r.w - 14, by, 14, 14), mouseX, mouseY)) { stepField(r, 1); return true; }
                }
                case R_DROPDOWN -> {
                    if (inside(rect(r.x, ay + 10, r.w, 14), mouseX, mouseY)) { openDropdown(r); return true; }
                }
                case R_EXPR -> {
                    if (inside(rect(r.x, ay + 10, r.w, 14), mouseX, mouseY)) {
                        openExpressionEditor(r.nodeId, r.path);
                        return true;
                    }
                }
                case R_BUTTON -> {
                    if (inside(rect(r.x, ay, r.w, r.h), mouseX, mouseY)) {
                        if ("search".equals(r.action)) {
                            if (!searchEnabledFor(r)) setStatus(tr("search.pick_protected"), true);
                            else openSearch(r);
                        } else {
                            performBlockAction(r.action, selectedId);
                        }
                        return true;
                    }
                }
                default -> { }
            }
        }
        return false;
    }

    private void toggleCheck(IRow r) {
        boolean next = !r.checked;
        if (applyUserFieldEdit(r.nodeId, r.path, Boolean.toString(next), false)) {
            rebuildInspectorWidgets();
        } else {
            rebuildInspectorWidgets();
        }
    }

    private void stepField(IRow r, int delta) {
        if (doc == null) return;
        Node node = doc.findNode(r.nodeId);
        if (node == null) return;
        String cur = doc.fieldText(node, r.path);
        cur = cur == null ? "" : cur.trim();
        boolean empty = cur.isEmpty();
        long value;
        try { value = empty ? 0 : Long.parseLong(cur); } catch (NumberFormatException e) { value = 0; }
        String next;
        if (delta > 0) {
            long n = empty ? Math.max(1, r.minValue) : (value >= Long.MAX_VALUE ? Long.MAX_VALUE : value + 1);
            if (n < r.minValue) n = r.minValue;
            next = Long.toString(n);
        } else {
            if (empty) next = r.optional ? "" : Integer.toString(Math.max(1, r.minValue));
            else {
                long n = value - 1;
                if (n < r.minValue) next = r.optional ? "" : Integer.toString(r.minValue);
                else next = Long.toString(n);
            }
        }
        if (next.equals(cur)) return;
        applyUserFieldEdit(r.nodeId, r.path, next, false);
        rebuildInspectorWidgets();
    }

    private void performBlockAction(String action, String nodeIdArg) {
        if (rawMode || doc == null) return;
        String target = nodeIdArg != null ? nodeIdArg : selectedId;
        if (target == null) return;
        try {
            boolean done = false;
            switch (action) {
                case "block_duplicate" -> {
                    String id = doc.duplicateNode(target);
                    if (id != null) { selectedId = id; done = true; }
                    setStatus(tr(done ? "status.duplicated" : "status.action_failed"), !done);
                }
                case "block_delete" -> {
                    done = doc.deleteNode(target);
                    if (done) { selectedId = null; }
                    setStatus(tr(done ? "status.deleted" : "status.action_failed"), !done);
                }
                case "block_up" -> {
                    done = doc.moveNode(target, -1);
                    setStatus(tr(done ? "status.moved" : "status.move_failed"), !done);
                }
                case "block_down" -> {
                    done = doc.moveNode(target, 1);
                    setStatus(tr(done ? "status.moved" : "status.move_failed"), !done);
                }
                case "add_else" -> {
                    done = doc.addElseBranch(target);
                    if (!done) setStatus(tr("status.action_failed"), true);
                    else statusMessage = null;
                }
                case "add_elseif" -> {
                    done = doc.addElseIfBranch(target);
                    if (!done) setStatus(tr("status.action_failed"), true);
                    else statusMessage = null;
                }
                default -> { }
            }
            if (done) {
                pendingSave = false;
                afterMutation(true);
            } else {
                rebuildInspectorWidgets();
            }
        } catch (RuntimeException e) {
            setStatus(FactoryMessages.status(messageOf(e)), true);
            rebuildInspectorWidgets();
        }
    }

    @Override public boolean mouseScrolled(double actualX, double actualY, double scrollX, double scrollY) {
        if (!operandGesture.dragging()) operandGesture.cancel();
        if (!blockGesture.dragging()) blockGesture.cancel();
        double mouseX = vx(actualX), mouseY = vy(actualY);
        if (searchOpen) {
            int rowH = 18, visible = Math.max(1, searchListRect.getHeight() / rowH);
            searchScroll = Math.max(0, Math.min(Math.max(0, searchResults.size() - visible), searchScroll - (int) Math.signum(scrollY) * 2));
            return true;
        }
        if (exprOpen) {
            if (inside(exprTreeView, mouseX, mouseY)) {
                exprScroll = Math.max(0, exprScroll - (int) Math.signum(scrollY) * 18);
                refreshExpressionGeometry();
            }
            return true;
        }
        if (dropdownOpen || contextOpen) return true;
        if (rawMode) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        if (inside(rect(paletteX, paletteY, paletteW, paletteH), mouseX, mouseY)) {
            paletteScroll = Math.max(0, paletteScroll - (int) Math.signum(scrollY) * 16);
            return true;
        }
        if (!inspectorOverlay() && inside(rect(workX, workY, workW, workH), mouseX, mouseY)) {
            workspaceScroll = Math.max(0, workspaceScroll - (int) Math.signum(scrollY) * 18);
            return true;
        }
        if (inside(rect(inspX, inspY, inspW, inspH), mouseX, mouseY)) {
            int viewH = Math.max(10, inspH - 22);
            int max = Math.max(0, inspectorContentHeight - viewH);
            inspectorScroll = Math.max(0, Math.min(max, inspectorScroll - (int) Math.signum(scrollY) * 18));
            refreshRowGeometry();
            syncInspectorBoxGeometry();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (operandGesture.active()) { operandGesture.cancel(); return true; }
        operandGesture.cancel();
        if (blockGesture.active()) { blockGesture.cancel(); return true; }
        blockGesture.cancel();
        // The open condition has its own draft history. Do not mutate the underlying program.
        if ((modifiers & 2) != 0 && !rawMode && doc != null && !(getFocused() instanceof EditBox)
                && (keyCode == 90 || keyCode == 89)) {
            boolean redo = keyCode == 89 || (modifiers & 1) != 0;
            if (exprOpen) {
                if (redo) expressionRedo(); else expressionUndo();
            } else if (redo) redoVisual(); else undoVisual();
            return true;
        }
        if (keyCode == 256) { // GLFW_KEY_ESCAPE
            if (searchOpen) { closeOverlays(); return true; }
            if (exprOpen) { expressionCancel(); return true; }
            if (dropdownOpen) { dropdownOpen = false; return true; }
            if (contextOpen) { contextOpen = false; return true; }
            if (inspectorOverlay()) { selectNode(null); return true; }
        }
        if (searchOpen) {
            if (getFocused() != searchBox && searchBox != null) { setFocused(searchBox); searchBox.setFocused(true); }
            if (searchBox != null && searchBox.keyPressed(keyCode, scanCode, modifiers)) return true;
            return true;
        }
        if (dropdownOpen || contextOpen) { dropdownOpen = false; contextOpen = false; return true; }
        // Let focused text inputs own the inventory letter too; Escape remains the close key.
        if (minecraft != null && minecraft.options.keyInventory.matches(keyCode, scanCode)
                && (rawMode || searchOpen || exprOpen || getFocused() instanceof EditBox)) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean charTyped(char codePoint, int modifiers) {
        if (searchOpen && searchBox != null) return searchBox.charTyped(codePoint, modifiers);
        return super.charTyped(codePoint, modifiers);
    }

    @Override public void onClose() {
        switchToCode();
    }

    /* ---------------- Color helpers ---------------- */

    private static int lighten(int color) {
        int r = Math.min(255, ((color >> 16) & 0xFF) + 22);
        int g = Math.min(255, ((color >> 8) & 0xFF) + 22);
        int b = Math.min(255, (color & 0xFF) + 22);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int darken(int color) {
        int r = Math.max(0, ((color >> 16) & 0xFF) - 34);
        int g = Math.max(0, ((color >> 8) & 0xFF) - 34);
        int b = Math.max(0, (color & 0xFF) - 34);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int dim(int color) {
        int r = ((color >> 16) & 0xFF) * 3 / 4;
        int g = ((color >> 8) & 0xFF) * 3 / 4;
        int b = (color & 0xFF) * 3 / 4;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
