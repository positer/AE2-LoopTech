package com.example.ae2lightoptimizer.client;

import com.example.ae2lightoptimizer.client.visual.ConditionEditor;
import com.example.ae2lightoptimizer.client.visual.ConditionExpr;
import com.example.ae2lightoptimizer.client.visual.VisualAst.Dialect;
import com.example.ae2lightoptimizer.client.visual.VisualAst.Node;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeCall;
import com.example.ae2lightoptimizer.client.visual.VisualAst.NativeChannel;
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
import com.example.ae2lightoptimizer.client.visual.VisualAst.SfmName;
import com.example.ae2lightoptimizer.client.visual.VisualAst.SfmRoute;
import com.example.ae2lightoptimizer.client.visual.VisualAst.SfmTrigger;
import com.example.ae2lightoptimizer.client.visual.VisualDocument;
import com.example.ae2lightoptimizer.client.visual.VisualGeometry;
import com.example.ae2lightoptimizer.client.visual.VisualResourceIndex;
import com.example.ae2lightoptimizer.client.visual.BlockGesture;
import com.example.ae2lightoptimizer.client.visual.VisualDocument.Drop;
import com.example.ae2lightoptimizer.client.visual.VisualUiTheme;
import com.example.ae2lightoptimizer.factory.FactoryCompiler;
import com.example.ae2lightoptimizer.factory.FactoryEditorMenu;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import org.lwjgl.glfw.GLFW;

/**
 * Native AE2-styled visual factory editor. All drawing uses the GUI extractor; item icons are
 * rendered only through Minecraft's native ItemStack renderer. The code page remains authoritative
 * until the real server save path accepts the source.
 */
public final class FactoryVisualScreen extends Screen {
    /* AE2 工业瓷灰控件 × Scratch 莫兰迪瓷釉积木 统一色板（委托 VisualUiTheme）。 */
    private static final int INK = VisualUiTheme.INK_TEXT;
    private static final int PANEL = VisualUiTheme.AE_PANEL;
    private static final int LIGHT = VisualUiTheme.AE_SLOT_BG;
    private static final int MID = VisualUiTheme.AE_SH;
    private static final int WORK = VisualUiTheme.CANVAS_BG;
    private static final int WORK_EDGE = VisualUiTheme.CANVAS_EDGE_DARK;
    private static final int SELECT = VisualUiTheme.FOCUS_ACCENT;
    private static final int OK = VisualUiTheme.INK_OK;
    private static final int ERR = VisualUiTheme.INK_ERR;
    private static final int SETUP = VisualUiTheme.TONE_SETUP.ink;
    private static final int RESOURCE = VisualUiTheme.TONE_TARGET.ink;
    private static final int CONTROL = VisualUiTheme.TONE_CONTROL.ink;
    private static final int FLOW = VisualUiTheme.TONE_LOGIC.ink;
    private static final int INTERACT = VisualUiTheme.TONE_INTERACT.ink;
    private static final int EVENT = VisualUiTheme.TONE_TIMING.ink;
    private static final int DEVICE = VisualUiTheme.TONE_SOURCE.ink;

    private static final int VW = 427, VH = 240;
    private static final int PALETTE_X = 4, PALETTE_Y = 24, PALETTE_W = 104, PALETTE_H = 200;
    private static final int WORK_X = 112, WORK_Y = 24, WORK_W = 214, WORK_H = 200;
    private static final int INSP_X = 330, INSP_Y = 24, INSP_W = 93, INSP_H = 200;
    private static final int MODAL_ROWS = 6;
    private static final long CAROUSEL_MS = 1200L;

    private final FactoryEditorScreen parent;
    private final FactoryEditorMenu menu;
    private final VisualDocument document;
    private final VisualResourceIndex index = new VisualResourceIndex();

    public record ResourceSlot(String key, String nodeId, String path, Rect2i area, String selector, String rawSelector,
            String canonicalSelector, boolean acceptsItemDrop, List<String> familyMembers,
            String currentFamilyMember, String status, String family, String reason,
            Rect2i visibleArea, boolean expressionLeaf, boolean expressionComposite) {
        public ResourceSlot { familyMembers = List.copyOf(familyMembers); }
        public Rect2i region() { return area; }
        public Rect2i guiArea() { return area; }
        public Rect2i clippedArea() { return visibleArea; }
        public boolean visible() { return visibleArea != null && visibleArea.getWidth() > 0 && visibleArea.getHeight() > 0; }
        public String currentMember() { return currentFamilyMember; }
    }

    private static final class SlotMeta {
        String key, nodeId, path, raw, canonical, display, familyText;
        boolean accepts;
        int x, y, w, h;
        VisualResourceIndex.Family family;
        boolean expressionSlot, expressionLeaf, expressionComposite;
        String condNodeId, condPath, exprPath;
    }

    private static final class Hit {
        String kind, nodeId, path, arg, label = "", text = "", placeholder = "", colorHex;
        int x, y, w, h, color;
        boolean enabled = true, protectedSlot, active;
        Component tooltip;
        Hit(String kind, int x, int y, int w, int h) { this.kind = kind; this.x = x; this.y = y; this.w = w; this.h = h; }
        boolean contains(double px, double py) { return px >= x && px < x + w && py >= y && py < y + h; }
    }

    private static final class Card {
        String nodeId, glyph; int x, y, w, h, color, depth; boolean container;
        VisualUiTheme.BlockTone tone = VisualUiTheme.TONE_NEUTRAL;
        final List<int[]> rails = new ArrayList<>();
    }

    private static final class Chrome {
        boolean bar; int x, y, w, h, color, textColor; String text; boolean centered, shadow;
    }

    private static final class TextEdit {
        String nodeId, path, buffer; int cursor; boolean selectAll;
        String exprPath, exprField;
        String key() { return nodeId + ":" + path; }
        boolean expression() { return exprPath != null; }
    }

    private static final class ExprRow {
        int x, y, w, h, color; String path, label; boolean selected;
    }

    private static final class DragState {
        String type; int startX, startY, vx, vy; boolean dragging;
    }

    private static final class DragPlan {
        final String anchorId; final boolean inside, rootAppend; final VisualGeometry.Rect snap;
        DragPlan(String anchorId, boolean inside, boolean rootAppend, VisualGeometry.Rect snap) { this.anchorId = anchorId; this.inside = inside; this.rootAppend = rootAppend; this.snap = snap; }
    }
    private DragPlan dragPlan;

    private static final class ContextState {
        String nodeId; int vx, vy; int x, y, w, h;
    }

    /* Status is kept bilingual: the UI renders statusComponent, while visualStatus() is stable English for automation. */
    private String statusCode = "ready";
    private String statusEnglish = "Ready";
    private Component statusComponent = Component.empty();
    private boolean statusError;

    private final List<Hit> topHits = new ArrayList<>();
    private final List<Hit> paletteHits = new ArrayList<>();
    private final List<Chrome> paletteHeaders = new ArrayList<>();
    private final List<Chrome> paletteNotes = new ArrayList<>();
    private final List<Hit> fieldHits = new ArrayList<>();
    private final List<Hit> blockSelectHits = new ArrayList<>();
    private final List<Hit> inspectorHits = new ArrayList<>();
    private final List<Chrome> inspectorChrome = new ArrayList<>();
    private final List<Chrome> workspaceChrome = new ArrayList<>();
    private final List<Hit> contextHits = new ArrayList<>();
    private final List<Hit> modalHits = new ArrayList<>();
    private final List<Card> cards = new ArrayList<>();
    private final Map<String, SlotMeta> slotMetas = new LinkedHashMap<>();

    private boolean layoutDirty = true;
    private boolean compact;
    private int panelWidth = 423;
    private int layoutWidth = -1, layoutHeight = -1;
    private float scale = 1f, originX, originY;
    private int scroll, maxScroll;
    private String selectedId;
    private final BlockGesture<String> blockGesture = new BlockGesture<>();
    private TextEdit edit;
    private DragState drag;
    private ContextState context;
    private boolean modalOpen;
    private String modalSlotKey;
    private String searchQuery = "";
    private int searchCursor, modalScroll;
    private List<VisualResourceIndex.Entry> modalResults = List.of();
    private int modalX, modalY, modalW, modalH;
    private String hoverSlotKey;
    private int hoverPausedIndex;
    private List<Component> pendingTooltip = List.of();
    private int saveCountdown = -1;
    private String saveBaseline = "";
    private String saveLocalError;

    /* Condition block builder state. Document source/history change only on expressionConfirm(). */
    private ConditionEditor condEditor;
    private final BlockGesture<String> operandGesture = new BlockGesture<>();
    private boolean exprOverview;
    private TextEdit exprEdit;
    private final List<Hit> exprTopHits = new ArrayList<>();
    private final List<Hit> exprPaletteHits = new ArrayList<>();
    private final List<Hit> exprTreeHits = new ArrayList<>();
    private final List<ExprRow> exprRows = new ArrayList<>();
    private final Map<String, VisualGeometry.Rect> exprBounds = new LinkedHashMap<>();
    private final List<Chrome> exprChrome = new ArrayList<>();
    private final Map<String, SlotMeta> exprSlots = new LinkedHashMap<>();
    private int exprX, exprY, exprW, exprH, exprTreeX, exprTreeY, exprTreeW, exprTreeH;
    private int exprScroll, exprMaxScroll;
    private String exprDragType;
    private int exprDragStartX, exprDragStartY, exprDragVX, exprDragVY;
    private boolean exprDragging;

    public FactoryVisualScreen(FactoryEditorScreen parent, FactoryEditorMenu menu, String initialSource) {
        super(Component.translatable("gui.ae2lpt.factory.visual.title"));
        this.parent = parent;
        this.menu = menu;
        this.document = VisualDocument.parse(initialSource == null ? "" : initialSource);
        if (!document.parsed()) setStatus("parse-failed", true, "Cannot open blocks: source parse failed: %s", document.parseError());
        else setStatus("ready", false, "Ready");
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() {
        operandGesture.cancel();
        blockGesture.cancel();
        layoutDirty = true;
        ensureLayout();
    }

    @Override public void tick() {
        super.tick();
        if (saveCountdown >= 0) {
            saveCountdown++;
            if (saveCountdown >= 3) {
                String server = menu == null ? "" : menu.status;
                boolean changed = !java.util.Objects.equals(server, saveBaseline);
                if (changed || saveCountdown >= 8) {
                    finishSave(server, changed);
                }
            }
        }
    }

    private void finishSave(String server, boolean changed) {
        saveCountdown = -1;
        if (saveLocalError != null && (!changed || "Saved".equals(server) || server.startsWith("Saved warning "))) {
            setStatus("local-compile-failed", true, "Not saved: local compile failed: %s", saveLocalError);
            return;
        }
        if ("Saved".equals(server)) {
            document.markSaved();
            setStatus("saved", false, "Saved");
        } else if (server != null && server.startsWith("Saved warning ")) {
            document.markSaved();
            statusCode = "saved-warning";
            statusEnglish = "Saved with warning: " + server;
            statusComponent = FactoryMessages.status(server);
            statusError = true;
        } else if (server == null || server.isEmpty()) {
            setStatus("save-unconfirmed", true, "Save not confirmed by server");
        } else {
            statusCode = "save-failed";
            statusEnglish = "Save failed: " + server;
            statusComponent = Component.translatable("gui.ae2lpt.factory.visual.status.save-failed", FactoryMessages.status(server));
            statusError = true;
        }
    }

    private void setStatus(String code, boolean error, String englishFormat, Object... args) {
        statusCode = code; statusError = error;
        String key = "gui.ae2lpt.factory.visual.status." + code;
        if (args.length == 0) {
            statusEnglish = englishFormat;
            statusComponent = Component.translatable(key);
        } else {
            statusEnglish = String.format(Locale.ROOT, englishFormat, args);
            if (args.length == 1 && args[0] instanceof String detail
                    && (code.equals("parse-failed") || code.equals("local-compile-failed") || code.equals("field-rejected")
                        || code.equals("edit-rejected") || code.equals("drop-rejected"))) {
                statusComponent = Component.translatable(key, localErrorDetail(detail));
            } else {
                statusComponent = Component.translatable(key, args);
            }
        }
    }

    private Component localErrorDetail(String message) {
        if (message == null) return Component.empty();
        String text = message;
        if (text.startsWith("Line ") && text.contains(": ")) {
            // Parser/compiler diagnostics keep their line prefix; localize the reason while preserving the line number.
            int colon = text.indexOf(": ");
            String line = text.substring(0, colon);
            String reason = text.substring(colon + 2);
            return Component.translatable("gui.ae2lpt.factory.visual.error.line", line.replace("Line ", ""), localErrorDetail(reason));
        }
        switch (text) {
            case "Missing resource selector" -> { return tr("error.missing_selector"); }
            case "Invalid device tag" -> { return tr("error.invalid_device_tag"); }
            case "Invalid tag", "Missing tag", "Missing machine tag" -> { return tr("error.missing_tag"); }
            case "Invalid SFM label", "Invalid SFM destination label" -> { return tr("error.invalid_label"); }
            case "using is not present" -> { return tr("error.using_absent"); }
            case "holding is not present" -> { return tr("error.holding_absent"); }
            case "A field cannot contain a line break" -> { return tr("error.line_break"); }
            case "Edit would change the block structure; use a block operation" -> { return tr("error.structure_change"); }
            case "Edit would change the language" -> { return tr("error.language_change"); }
            case "Field has no exact source span" -> { return tr("error.missing_span"); }
            case "Cannot rebuild emitted structure", "Structure is not valid for this language", "Cannot emit source" -> { return tr("error.emit_failed"); }
            default -> { }
        }
        if (text.startsWith("Invalid held key: ")) return tr("error.held_key", text.substring(18));
        if (text.startsWith("Unknown field: ")) return tr("error.unknown_field", text.substring(15));
        if (text.startsWith("Unknown block: ")) return tr("error.unknown_block", text.substring(15));
        if (text.startsWith("Unknown block type: ")) return tr("error.unknown_block_type", text.substring(20));
        if (text.startsWith("Source cannot be parsed: ")) return tr("error.parse_detail", text.substring(25));
        if (text.equals("Source cannot be parsed")) return tr("error.parse_detail", "");
        return FactoryMessages.status(text);
    }

    /* =====================================================================
       Public automation API. These methods use the same paths as mouse/JEI input.
       ===================================================================== */

    public String visualSource() { return document.source(); }
    public String visualOriginalSource() { return document.originalSource(); }
    public Dialect visualDialect() { return document.dialect(); }
    public boolean visualDirty() { return document.isDirty(); }
    public String visualStatus() { return statusEnglish; }
    public Component visualStatusComponent() { return statusComponent; }
    public boolean visualCanUndo() { return document.canUndo(); }
    public boolean visualCanRedo() { return document.canRedo(); }
    public String visualParseError() { return document.parseError(); }
    public String selectedBlockKey() { return selectedId; }
    public boolean visualCompactLayout() { ensureLayout(); return compact; }

    /** Actual drawn panel rectangle in GUI coordinates; used by JEI screen properties and automation. */
    public Rect2i visualPanelArea() {
        ensureLayout();
        return new Rect2i(Math.round(originX + 2 * scale), Math.round(originY + 2 * scale),
                Math.max(1, Math.round(panelWidth * scale)), Math.max(1, Math.round(236 * scale)));
    }

    public boolean undoVisual() {
        edit = null; context = null; modalOpen = false; condEditor = null; exprEdit = null; exprSlots.clear();
        boolean changed = document.undo();
        if (changed) {
            if (selectedId != null && document.findNode(selectedId) == null) selectedId = null;
            setStatus("undo", false, "Undid the last edit");
            layoutDirty = true; ensureLayout();
        } else setStatus("nothing-to-undo", false, "Nothing to undo");
        return changed;
    }

    public boolean redoVisual() {
        edit = null; context = null; modalOpen = false; condEditor = null; exprEdit = null; exprSlots.clear();
        boolean changed = document.redo();
        if (changed) {
            if (selectedId != null && document.findNode(selectedId) == null) selectedId = null;
            setStatus("redo", false, "Redid the edit");
            layoutDirty = true; ensureLayout();
        } else setStatus("nothing-to-redo", false, "Nothing to redo");
        return changed;
    }

    public boolean setVisualField(String nodeId, String path, String value) {
        ensureLayout();
        try {
            if (path != null && path.contains("@") && path.indexOf('@') > 0) {
                // Condition leaf cell path: "<condPath>@<exprPath>". Only the leaf changes, using the same span patch as JEI.
                int at = path.indexOf('@');
                String condPath = path.substring(0, at), exprPath = path.substring(at + 1);
                String normalized = VisualResourceIndex.normalizeItemId(value);
                if (normalized == null) throw new VisualDocument.VisualEditException("Not a registered item: " + value);
                boolean changed;
                if (condEditor != null && condEditor.nodeId().equals(nodeId) && condEditor.fieldPath().equals(condPath)) {
                    changed = condEditor.setField(exprPath, "text", normalized);
                    if (changed) exprEdit = null;
                } else changed = document.replaceConditionLeaf(nodeId, condPath, exprPath, normalized);
                if (changed) {
                    edit = null; setStatus("field-updated", false, "Updated %s", nodeId + ":" + path);
                    selectedId = nodeId; layoutDirty = true; ensureLayout();
                }
                return changed;
            }
            boolean changed = document.setField(nodeId, path, value);
            if (changed) {
                edit = null;
                setStatus("field-updated", false, "Updated %s", nodeId + ":" + path);
                if (document.findNode(nodeId) != null) selectedId = nodeId;
                layoutDirty = true; ensureLayout();
            }
            return changed;
        } catch (RuntimeException e) {
            setStatus("field-rejected", true, "Edit rejected: %s", e.getMessage());
            layoutDirty = true; ensureLayout();
            return false;
        }
    }

    /* =====================================================================
       Public condition builder API (same replacement/undo semantics as UI clicks)
       ===================================================================== */

    public boolean clickCondition(String nodeId, String path) { return openExpressionEditor(nodeId, path); }
    public boolean visualExpressionOpen() { return condEditor != null; }
    public boolean expressionOpen() { return condEditor != null; }
    public String expressionSelected() { return expressionSelectedPath(); }
    public boolean expressionReplace(String blockType, String value) { return expressionPaletteClick(blockType); }
    public boolean expressionInsert(String blockType, String value) { return expressionPaletteClick(blockType); }
    public boolean expressionAddListItem() { return expressionAddExclusion(); }
    public String expressionSelectedPath() { return condEditor == null ? "" : condEditor.selectedPath(); }
    public String expressionStateJson() { return expressionState(); }
    public String expressionEmittedText() { try { return condEditor == null ? "" : condEditor.emitted(); } catch (RuntimeException e) { return ""; } }

    public boolean openExpressionEditor(String nodeId, String path) {
        ensureLayout();
        if (edit != null) commitEdit();
        try {
            ConditionExpr.Node root = document.conditionExpression(nodeId, path);
            operandGesture.cancel();
            exprOverview = true;
            condEditor = new ConditionEditor(document.dialect(), nodeId, path, root);
            exprEdit = null; exprScroll = 0; exprMaxScroll = 0; context = null; modalOpen = false; drag = null;
            selectedId = nodeId;
            setStatus("expression-opened", false, "Condition builder opened");
            layoutDirty = true; ensureLayout();
            return true;
        } catch (RuntimeException e) {
            setStatus("expression-open-failed", true, "Cannot open condition builder: %s", e.getMessage());
            return false;
        }
    }

    public String expressionState() {
        return condEditor == null ? "{\"open\":false}" : condEditor.stateJson();
    }

    public boolean expressionSelect(String path) {
        if (condEditor == null) return false;
        boolean ok = condEditor.select(path);
        if (ok) { exprOverview = false; setStatus("expression-selected", false, "Selected %s", condEditor.selectedPath()); layoutDirty = true; ensureLayout(); }
        return ok;
    }

    private boolean applyExpressionMutation(java.util.function.BooleanSupplier action, String english, String code) {
        if (condEditor == null) return false;
        try {
            boolean changed = action.getAsBoolean();
            if (changed) { setStatus(code, false, english); layoutDirty = true; ensureLayout(); }
            else setStatus("expression-unavailable", false, "Condition block action is not available here");
            return changed;
        } catch (RuntimeException e) {
            setStatus("expression-rejected", true, "Condition edit rejected: %s", e.getMessage());
            layoutDirty = true; ensureLayout();
            return false;
        }
    }

    public boolean expressionReplace(String blockType) { return expressionPaletteClick(blockType); }
    public boolean expressionPaletteClick(String blockType) { return applyExpressionMutation(() -> condEditor.applyPalette(blockType), "Condition block placed", "expression-updated"); }
    public boolean expressionInsert(String blockType) { return expressionPaletteClick(blockType); }
    public boolean expressionWrap(String wrapperType) { return applyExpressionMutation(() -> condEditor.wrapSelected(wrapperType), "Condition block wrapped", "expression-updated"); }
    public boolean expressionUnwrap() { return applyExpressionMutation(() -> condEditor.unwrapSelected(), "Condition block unwrapped", "expression-updated"); }
    public boolean expressionDelete() { return applyExpressionMutation(() -> condEditor.deleteSelected(), "Condition subtree deleted", "expression-updated"); }
    public boolean expressionAddExclusion() { return applyExpressionMutation(() -> condEditor.addExclusion(), "Exclusion slot added", "expression-updated"); }
    public boolean expressionMoveChild(int delta) { return applyExpressionMutation(() -> condEditor.moveSelected(delta), "Exclusion operand moved", "expression-updated"); }
    public boolean expressionUndo() { return applyExpressionMutation(() -> condEditor.undo(), "Condition builder undo", "expression-undo"); }
    public boolean expressionRedo() { return applyExpressionMutation(() -> condEditor.redo(), "Condition builder redo", "expression-redo"); }
    public boolean expressionCycleOperator() { return applyExpressionMutation(() -> condEditor.cycleOperator(), "Comparison operator changed", "expression-updated"); }
    public boolean expressionToggleOverall() { return applyExpressionMutation(() -> condEditor.toggleOverall(), "overall label toggled", "expression-updated"); }
    public boolean expressionToggleBool() { return applyExpressionMutation(() -> condEditor.toggleBool(), "Boolean literal toggled", "expression-updated"); }

    public boolean expressionSetField(String path, String field, String value) {
        if (condEditor == null) return false;
        try {
            boolean changed = condEditor.setField(path, field, value);
            if (changed) { setStatus("expression-updated", false, "Condition field updated"); layoutDirty = true; ensureLayout(); }
            return changed;
        } catch (RuntimeException e) {
            setStatus("expression-rejected", true, "Condition edit rejected: %s", e.getMessage());
            layoutDirty = true; ensureLayout();
            return false;
        }
    }

    public boolean expressionSetField(String field, String value) {
        return condEditor == null ? false : expressionSetField(condEditor.selectedPath(), field, value);
    }

    public boolean expressionSetText(String value) {
        if (condEditor == null) return false;
        try {
            boolean changed = condEditor.setSelectedText(value);
            if (changed) { setStatus("expression-updated", false, "Condition field updated"); layoutDirty = true; ensureLayout(); }
            return changed;
        } catch (RuntimeException e) {
            setStatus("expression-rejected", true, "Condition edit rejected: %s", e.getMessage());
            layoutDirty = true; ensureLayout();
            return false;
        }
    }

    public boolean expressionCancel() {
        if (condEditor == null) return false;
        condEditor = null; exprEdit = null; exprSlots.clear();
        setStatus("expression-cancelled", false, "Condition edit cancelled");
        layoutDirty = true; ensureLayout();
        return true;
    }

    public boolean expressionConfirm() { return expressionCommit(); }
    public boolean expressionCommit() {
        if (condEditor == null) return false;
        if (condEditor.hasHoles()) {
            setStatus("expression-incomplete", true, "Condition has empty block slots");
            return false;
        }
        if (!condEditor.dirty()) {
            condEditor = null; exprEdit = null; exprSlots.clear();
            setStatus("expression-no-change", false, "Condition unchanged");
            layoutDirty = true; ensureLayout();
            return true;
        }
        try {
            String emitted = condEditor.emitted();
            String nodeId = condEditor.nodeId(), path = condEditor.fieldPath();
            boolean changed = document.setField(nodeId, path, emitted);
            condEditor = null; exprEdit = null; exprSlots.clear(); selectedId = nodeId;
            layoutDirty = true; ensureLayout();
            if (changed) setStatus("expression-updated", false, "Condition updated from blocks");
            else setStatus("expression-no-change", false, "Condition unchanged");
            return true;
        } catch (RuntimeException e) {
            setStatus("expression-rejected", true, "Condition edit rejected: %s", e.getMessage());
            layoutDirty = true; ensureLayout();
            return false;
        }
    }

    public void refreshVisualIndex() {
        index.refresh();
        hoverSlotKey = null; hoverPausedIndex = 0;
        setStatus("index-refreshed", false, "Item index refreshed");
        layoutDirty = true; ensureLayout();
    }

    public int resourceSlotCount() { return resourceSlots().size(); }

    public List<ResourceSlot> resourceSlots() {
        ensureLayout();
        long now = System.currentTimeMillis();
        var result = new ArrayList<ResourceSlot>();
        Map<String, SlotMeta> source = condEditor != null ? exprSlots : slotMetas;
        for (SlotMeta sm : source.values()) {
            List<String> members = sm.family.members();
            String current = memberFor(sm, now);
            Rect2i area = actualRect(sm);
            Rect2i visible = clippedArea(sm, condEditor != null);
            result.add(new ResourceSlot(sm.key, sm.nodeId, sm.path, area, sm.display, sm.raw, sm.canonical, sm.accepts,
                    members, current, sm.family.status(), sm.familyText, sm.family.reason(), visible, sm.expressionLeaf, sm.expressionComposite));
        }
        return List.copyOf(result);
    }

    private Rect2i actualRect(SlotMeta sm) {
        return new Rect2i(Math.round(originX + sm.x * scale), Math.round(originY + sm.y * scale),
                Math.max(1, Math.round(sm.w * scale)), Math.max(1, Math.round(sm.h * scale)));
    }

    private Rect2i actualViewport(int vx, int vy, int vw, int vh) {
        return new Rect2i(Math.round(originX + vx * scale), Math.round(originY + vy * scale),
                Math.max(0, Math.round(vw * scale)), Math.max(0, Math.round(vh * scale)));
    }

    private Rect2i clippedArea(SlotMeta sm, boolean expressionContext) {
        if (sm == null) return null;
        if (sm.expressionSlot && condEditor == null) return null;
        Rect2i area = actualRect(sm);
        Rect2i view = expressionContext ? actualViewport(exprTreeX + 1, exprTreeY + 1, exprTreeW - 2, exprTreeH - 2)
                : actualViewport(WORK_X + 2, WORK_Y + 2, WORK_W - 4, WORK_H - 4);
        int x0 = Math.max(area.getX(), view.getX()), y0 = Math.max(area.getY(), view.getY());
        int x1 = Math.min(area.getX() + area.getWidth(), view.getX() + view.getWidth());
        int y1 = Math.min(area.getY() + area.getHeight(), view.getY() + view.getHeight());
        if (x1 <= x0 || y1 <= y0) return null;
        return new Rect2i(x0, y0, x1 - x0, y1 - y0);
    }

    /** Visible intersection of a slot with the workspace (or expression tree) viewport; null when fully offscreen. */
    public Rect2i visibleDropArea(String slotKey) {
        ensureLayout();
        if (slotKey == null) return null;
        if (condEditor != null) return clippedArea(exprSlots.get(slotKey), true);
        SlotMeta sm = slotMetas.get(slotKey);
        if (sm == null || sm.expressionSlot) return null;
        return clippedArea(sm, false);
    }

    public Rect2i dropAreaForSlot(String slotKey) { return visibleDropArea(slotKey); }

    /** Unclipped actual slot rectangle in GUI coordinates (null for an unknown key). */
    public Rect2i fullSlotArea(String slotKey) {
        ensureLayout();
        if (slotKey == null) return null;
        SlotMeta sm = condEditor != null ? exprSlots.get(slotKey) : slotMetas.get(slotKey);
        return sm == null ? null : actualRect(sm);
    }

    private String memberFor(SlotMeta sm, long now) {
        List<String> members = sm.family.members();
        if (members.isEmpty()) return null;
        if (members.size() == 1) return members.get(0);
        int index;
        if (sm.key.equals(hoverSlotKey)) index = hoverPausedIndex;
        else index = (int) Math.floorDiv(now, CAROUSEL_MS) % members.size();
        index = Math.max(0, Math.min(members.size() - 1, index));
        return members.get(index);
    }

    /** The single replacement path used by JEI ghost accept, the picker modal, and automation. */
    public boolean applyExternalItemDrop(String slotKey, String itemId) {
        operandGesture.cancel();
        blockGesture.cancel();
        // Rejections must leave any active field buffer, selection, source and undo stack untouched.
        ensureLayout();
        String normalized = VisualResourceIndex.normalizeItemId(itemId);
        if (normalized == null) {
            setStatus("drop-invalid-item", true, "Drop rejected: not a registered item: %s", String.valueOf(itemId));
            return false;
        }
        if (condEditor != null) {
            SlotMeta exprSlot = exprSlots.get(slotKey);
            if (exprSlot == null) {
                setStatus("drop-unknown-slot", true, "Drop rejected: unknown resource field: %s", String.valueOf(slotKey));
                return false;
            }
            if (!exprSlot.accepts || !exprSlot.expressionLeaf) {
                setStatus("drop-protected", true, "Drop rejected: protected selector field: %s", slotKey);
                return false;
            }
            try {
                boolean changed = condEditor.setField(exprSlot.exprPath, "text", normalized);
                if (changed) { exprEdit = null; setStatus("drop-updated", false, "Updated selector %s to %s", slotKey, normalized); }
                else setStatus("drop-unchanged", false, "Selector %s already uses %s", slotKey, normalized);
                layoutDirty = true; ensureLayout();
                return true;
            } catch (RuntimeException e) {
                setStatus("drop-rejected", true, "Drop rejected: %s", e.getMessage());
                return false;
            }
        }
        SlotMeta slot = slotMetas.get(slotKey);
        if (slot == null) {
            setStatus("drop-unknown-slot", true, "Drop rejected: unknown resource field: %s", String.valueOf(slotKey));
            return false;
        }
        if (!slot.accepts || !acceptsItemDropAt(slotKey, normalized)) {
            setStatus("drop-protected", true, "Drop rejected: protected selector field: %s", slotKey);
            return false;
        }
        try {
            if (slot.expressionSlot) {
                // Condition leaf drop below: only that leaf's characters are patched via the document span.
                boolean changed = document.replaceConditionLeaf(slot.condNodeId, slot.condPath, slot.exprPath, normalized);
                if (changed) { edit = null; selectedId = slot.condNodeId; }
                layoutDirty = true; ensureLayout();
                if (changed) setStatus("drop-updated", false, "Updated selector %s to %s", slotKey, normalized);
                else setStatus("drop-unchanged", false, "Selector %s already uses %s", slotKey, normalized);
                return true;
            }
            // The drop is legal: flush a pending field buffer first, then replace through the same span path.
            if (edit != null) {
                commitEdit();
                ensureLayout();
                slot = slotMetas.get(slotKey);
                if (slot == null || !slot.accepts) {
                    setStatus("drop-protected", true, "Drop rejected: protected selector field: %s", slotKey);
                    return false;
                }
            }
            boolean changed = document.setField(slot.nodeId, slot.path, normalized);
            edit = null;
            selectedId = slot.nodeId;
            layoutDirty = true; ensureLayout();
            if (changed) setStatus("drop-updated", false, "Updated selector %s to %s", slotKey, normalized);
            else setStatus("drop-unchanged", false, "Selector %s already uses %s", slotKey, normalized);
            return true;
        } catch (RuntimeException e) {
            setStatus("drop-protected", true, "Drop rejected: %s", e.getMessage());
            layoutDirty = true; ensureLayout();
            return false;
        }
    }

    public boolean applyItemSelection(String slotKey, String itemId) { return applyExternalItemDrop(slotKey, itemId); }

    /** True only for a registered item ID and an existing single-leaf item-compatible resource slot. */
    public boolean acceptsItemDropAt(String slotKey, String itemId) {
        if (VisualResourceIndex.normalizeItemId(itemId) == null) return false;
        ensureLayout();
        SlotMeta slot = condEditor != null ? exprSlots.get(slotKey) : slotMetas.get(slotKey);
        return slot != null && slot.accepts;
    }


    public boolean switchToCode() {
        if (edit != null) commitEdit();
        context = null; modalOpen = false; drag = null; condEditor = null; exprEdit = null; exprSlots.clear();
        if (parent != null) parent.setEditorSource(document.source());
        if (minecraft != null && parent != null) minecraft.setScreen(parent);
        return true;
    }

    public boolean saveVisual() {
        if (edit != null) commitEdit();
        context = null; drag = null;
        saveLocalError = localCompileError();
        boolean written = parent != null && parent.setEditorSource(document.source());
        saveBaseline = menu == null ? "" : menu.status;
        saveCountdown = 0;
        if (saveLocalError != null) setStatus("local-compile-failed", true, "Not saved: local compile failed: %s", saveLocalError);
        else setStatus("saving", false, "Save requested; waiting for server validation");
        if (written) parent.requestSave();
        else if (menu != null) menu.saveCode(document.source());
        return true;
    }

    public boolean deleteSelected() {
        edit = null; ensureLayout();
        if (selectedId == null) { setStatus("no-selection", false, "Select a block first"); return false; }
        try {
            boolean changed = document.deleteNode(selectedId);
            if (changed) { setStatus("block-deleted", false, "Deleted block %s", selectedId); selectedId = null; layoutDirty = true; ensureLayout(); }
            else setStatus("action-unavailable", true, "Action not available for this block");
            return changed;
        } catch (RuntimeException e) { setStatus("edit-rejected", true, "Action rejected: %s", e.getMessage()); return false; }
    }

    public boolean duplicateSelected() {
        edit = null; ensureLayout();
        if (selectedId == null) { setStatus("no-selection", false, "Select a block first"); return false; }
        try {
            String created = document.duplicateNode(selectedId);
            if (created != null) { selectedId = created; setStatus("block-duplicated", false, "Duplicated block as %s", created); layoutDirty = true; ensureLayout(); return true; }
            setStatus("action-unavailable", true, "Action not available for this block"); return false;
        } catch (RuntimeException e) { setStatus("edit-rejected", true, "Action rejected: %s", e.getMessage()); return false; }
    }

    public boolean moveSelected(int delta) {
        edit = null; ensureLayout();
        if (selectedId == null) { setStatus("no-selection", false, "Select a block first"); return false; }
        try {
            boolean changed = document.moveNode(selectedId, delta);
            if (changed) { setStatus("block-moved", false, delta < 0 ? "Moved block up" : "Moved block down"); layoutDirty = true; ensureLayout(); }
            else setStatus("action-unavailable", true, "Action not available for this block");
            return changed;
        } catch (RuntimeException e) { setStatus("edit-rejected", true, "Action rejected: %s", e.getMessage()); return false; }
    }

    /** Add a block from automation or the palette. preferInside appends into a selected container when legal. */
    public String addVisualBlock(String type, String selected, boolean preferInside) {
        ensureLayout();
        try {
            String created = document.addBlock(type, selected, preferInside);
            if (created != null) {
                edit = null;
                selectedId = created;
                setStatus("block-added", false, "Added block %s", type);
                layoutDirty = true; ensureLayout();
            } else setStatus("illegal-placement", true, "Block placement is not legal here");
            return created;
        } catch (RuntimeException e) { setStatus("edit-rejected", true, "Action rejected: %s", e.getMessage()); return null; }
    }

    /* =====================================================================
       Layout
       ===================================================================== */

    private void ensureLayout() {
        if (layoutDirty || layoutWidth != width || layoutHeight != height) rebuildLayout();
    }

    private static Component tr(String suffix, Object... args) {
        String key = "gui.ae2lpt.factory.visual." + suffix;
        return args.length == 0 ? Component.translatable(key) : Component.translatable(key, args);
    }
    private static String ts(String suffix) { return tr(suffix).getString(); }

    private void rebuildLayout() {
        layoutDirty = false; layoutWidth = width; layoutHeight = height;
        // Narrow logical windows leave room on the right for JEI by hiding the inspector and anchoring left.
        compact = width < 520;
        if (compact) {
            panelWidth = 326;
            scale = Math.min(1f, Math.min(width / 330f, height / (float) VH));
            if (scale <= 0f) scale = 1f;
            boolean liftForJei = ModList.get().isLoaded("jei");
            float free = width - 330f * scale;
            originX = liftForJei ? Math.max(3f, (float) Math.floor(Math.min(free / 2, free - 93f))) : 3f;
            originY = Math.max(0f, (height - VH * scale) / 2f - (liftForJei ? 16f : 0f));
        } else {
            panelWidth = 423;
            scale = Math.min(1f, Math.min(width / (float) VW, height / (float) VH));
            if (scale <= 0f) scale = 1f;
            originX = (width - VW * scale) / 2f; originY = (height - VH * scale) / 2f;
        }
        topHits.clear(); paletteHits.clear(); paletteHeaders.clear(); paletteNotes.clear(); fieldHits.clear(); blockSelectHits.clear();
        inspectorHits.clear(); inspectorChrome.clear(); workspaceChrome.clear(); contextHits.clear(); modalHits.clear();
        cards.clear(); slotMetas.clear();
        exprTopHits.clear(); exprPaletteHits.clear(); exprTreeHits.clear(); exprRows.clear(); exprBounds.clear(); exprChrome.clear(); exprSlots.clear();
        if (selectedId != null && document.findNode(selectedId) == null) selectedId = null;
        if (context != null && document.findNode(context.nodeId) == null) context = null;

        layoutTopBar();
        layoutPalette();
        layoutPaletteNotes();
        if (!compact) layoutInspector();
        layoutWorkspace();
        if (condEditor != null) layoutExpression();
        if (context != null) layoutContext();
        if (modalOpen) layoutModal();
    }

    private Hit addButton(List<Hit> list, String kind, String arg, int x, int y, int w, int h, String label, boolean enabled) {
        var hit = new Hit(kind, x, y, w, h); hit.arg = arg; hit.label = label; hit.enabled = enabled; list.add(hit); return hit;
    }

    private void layoutTopBar() {
        String[] actions = { "refresh", "redo", "undo", "save", "back" };
        String[] labels = { ts("refresh_index"), ts("redo"), ts("undo"), ts("save"), ts("back_to_code") };
        int x = panelWidth - 2;
        for (int i = 0; i < actions.length; i++) {
            int w = Math.max(20, font.width(labels[i]) + 8);
            x -= w;
            boolean enabled = switch (actions[i]) {
                case "undo" -> document.canUndo();
                case "redo" -> document.canRedo();
                default -> true;
            };
            var hit = addButton(topHits, "top", actions[i], x, 4, w, 16, labels[i], enabled);
            if (actions[i].equals("save")) hit.color = 1;
            if (actions[i].equals("back")) hit.color = 2;
            x -= 2;
        }
    }

    private void layoutPalette() {
        paletteY = 0;
        if (document.dialect() == Dialect.SFM) {
            addPaletteCategory("cat_setup", SETUP, new String[] { "name" });
            addPaletteCategory("cat_trigger", EVENT, new String[] { "every", "every_pulse" });
            addPaletteCategory("cat_flow", FLOW, new String[] { "if", "ifelse", "forget" });
            addPaletteCategory("cat_data", RESOURCE, new String[] { "input", "output" });
        } else {
            addPaletteCategory("cat_setup", SETUP, new String[] { "import", "name" });
            addPaletteCategory("cat_resource", RESOURCE, new String[] { "get", "put", "wait", "redstone" });
            addPaletteCategory("cat_control", CONTROL, new String[] { "if", "ifelse", "while", "func", "channel", "call", "break", "done" });
            addPaletteCategory("cat_interact", INTERACT, new String[] { "touch", "hit" });
        }
    }

    private int paletteY;
    private void addPaletteCategory(String headerKey, int color, String[] types) {
        if (paletteY == 0) paletteY = PALETTE_Y + 4;
        var header = new Chrome(); header.x = PALETTE_X + 4; header.y = paletteY; header.w = PALETTE_W - 8; header.h = 10;
        header.color = color; header.text = ts(headerKey); paletteHeaders.add(header);
        paletteY += 11;
        for (int i = 0; i < types.length; i++) {
            int col = i % 2, row = i / 2;
            int bx = PALETTE_X + 4 + col * 49, by = paletteY + row * 15;
            String label = ts("block." + types[i]);
            var hit = new Hit("palette", bx, by, 48, 14); hit.arg = types[i]; hit.label = label; hit.color = VisualUiTheme.commandInk(types[i], color); hit.tooltip = tr("palette_hint." + types[i]);
            paletteHits.add(hit);
        }
        paletteY += ((types.length + 1) / 2) * 15 + 3;
    }

    private void layoutPaletteNotes() {
        // Onboarding uses the free row below the last palette button (inside the palette column, never over controls).
        paletteNotes.clear();
        int y = paletteY + 1;
        int maxBottom = PALETTE_Y + PALETTE_H - 8;
        for (String line : wrap(ts("onboarding_hint"), PALETTE_W - 10)) {
            if (y + 9 > maxBottom) break;
            var note = new Chrome();
            note.x = PALETTE_X + 5; note.y = y; note.text = line; note.textColor = VisualUiTheme.INK_MUTED;
            paletteNotes.add(note); y += 10;
        }
    }

    private void layoutInspector() {
        chromeText(inspectorChrome, INSP_X + 5, INSP_Y + 5, ts("inspector"), INK, false);
        Node node = selectedId == null ? null : document.findNode(selectedId);
        if (node == null) {
            int y = INSP_Y + 20;
            for (String line : wrap(ts("inspector_none"), INSP_W - 10)) {
                chromeText(inspectorChrome, INSP_X + 5, y, line, INK, false); y += 10;
            }
            y += 4;
            for (String line : wrap(ts("inspector_guide"), INSP_W - 10)) {
                chromeText(inspectorChrome, INSP_X + 5, y, line, INK, false); y += 10;
            }
        } else {
            int y = INSP_Y + 17;
            String typeLabel = blockTitle(node);
            chromeText(inspectorChrome, INSP_X + 5, y, clip(typeLabel, INSP_W - 10), INK, false); y += 11;
            chromeText(inspectorChrome, INSP_X + 5, y, clip(node.id, INSP_W - 10), 0xFF555A70, false); y += 12;
            int bx = INSP_X + 5, bw = 40, gap = 2, by = y;
            addButton(inspectorHits, "inspector", "duplicate", bx, by, bw, 15, ts("action_copy"), document.canDuplicate(node.id));
            addButton(inspectorHits, "inspector", "delete", bx + bw + gap, by, bw, 15, ts("action_delete"), document.canDelete(node.id));
            by += 17;
            addButton(inspectorHits, "inspector", "up", bx, by, bw, 15, ts("action_up"), document.canMove(node.id, -1));
            addButton(inspectorHits, "inspector", "down", bx + bw + gap, by, bw, 15, ts("action_down"), document.canMove(node.id, 1));
            by += 18;
            if (node instanceof NativeIf nif && nif.elseBody == null) {
                addButton(inspectorHits, "inspector", "add_else", bx, by, INSP_W - 10, 15, ts("action_add_else"), true); by += 17;
            }
            if (node instanceof SfmIf sif) {
                if (sif.otherwise == null) { addButton(inspectorHits, "inspector", "add_else", bx, by, INSP_W - 10, 15, ts("action_add_else"), true); by += 17; }
                addButton(inspectorHits, "inspector", "add_elseif", bx, by, INSP_W - 10, 15, ts("action_add_elseif"), true); by += 17;
            }
            y = by + 3;
            int remaining = INSP_Y + INSP_H - 6 - y;
            if (remaining > 20) {
                var lines = new ArrayList<String>();
                if (node instanceof NativeTransfer transfer) {
                    lines.addAll(wrap(ts(transfer.get ? "palette_hint.get" : "palette_hint.put"), INSP_W - 10));
                    lines.add("");
                } else if (node instanceof SfmRoute route) {
                    lines.addAll(wrap(ts(route.input ? "palette_hint.input" : "palette_hint.output"), INSP_W - 10));
                    lines.add("");
                }
                lines.addAll(wrap(ts("legend_resource"), INSP_W - 10));
                lines.add("");
                lines.addAll(wrap(ts("legend_device"), INSP_W - 10));
                lines.add("");
                lines.addAll(wrap(ts("legend_boundary"), INSP_W - 10));
                for (String line : lines) {
                    if (y > INSP_Y + INSP_H - 12) break;
                    chromeText(inspectorChrome, INSP_X + 5, y, line, line.startsWith(ts("legend_device")) || line.startsWith(ts("legend_resource")) ? INK : 0xFF555A70, false);
                    y += 10;
                }
            }
        }
    }

    private void chromeText(List<Chrome> list, int x, int y, String text, int color, boolean shadow) {
        var c = new Chrome(); c.x = x; c.y = y; c.text = text; c.textColor = color; c.shadow = shadow; list.add(c);
    }
    private void chromeBar(int x, int y, int w, int h, int color) {
        var c = new Chrome(); c.bar = true; c.x = x; c.y = y; c.w = w; c.h = h; c.color = color; workspaceChrome.add(c);
    }
    private void chromeLabel(int x, int y, String text, int color) {
        var c = new Chrome(); c.x = x; c.y = y; c.text = text; c.textColor = color; c.shadow = false; workspaceChrome.add(c);
    }
    private void chromeCentered(int x, int y, int w, String text, int color) {
        var c = new Chrome(); c.x = x; c.y = y; c.w = w; c.text = text; c.textColor = color; c.centered = true; workspaceChrome.add(c);
    }

    private int layoutWorkspace() {
        workspaceChrome.clear();
        int top = WORK_Y + 3 - scroll;
        int end = layoutList(document.rootNodes(), 0, top);
        int contentEnd = end + scroll;
        int newMax = Math.max(0, contentEnd - (WORK_Y + WORK_H - 4));
        if (newMax != maxScroll || scroll > newMax) {
            maxScroll = newMax;
            if (scroll > maxScroll) {
                scroll = maxScroll;
                // Re-layout at the clamped scroll; this is bounded to one extra pass.
                workspaceChrome.clear(); cards.clear(); fieldHits.clear(); blockSelectHits.clear(); slotMetas.clear();
                top = WORK_Y + 3 - scroll;
                layoutList(document.rootNodes(), 0, top);
            }
        }
        if (document.rootNodes().isEmpty() && document.parsed()) {
            int cy = WORK_Y + 70;
            for (String line : wrap(ts("empty_workspace"), WORK_W - 36)) {
                chromeCentered(WORK_X + 12, cy, WORK_W - 24, line, 0xFFC5CBE0); cy += 11;
            }
            chromeCentered(WORK_X + 12, cy + 8, WORK_W - 24, ts("empty_workspace_hint"), 0xFF9EA6BF);
        } else if (!document.parsed()) {
            int cy = WORK_Y + 62;
            for (String line : wrap(ts("parse_error_workspace"), WORK_W - 30)) {
                chromeCentered(WORK_X + 10, cy, WORK_W - 20, line, 0xFFF2A7A7); cy += 11;
            }
            cy += 4;
            for (String line : wrap(String.valueOf(document.parseError()), WORK_W - 30)) {
                chromeCentered(WORK_X + 10, cy, WORK_W - 20, line, 0xFFC5CBE0); cy += 11;
            }
        }
        return end;
    }

    private int layoutList(List<Node> nodes, int depth, int y) {
        if (nodes == null) return y;
        for (Node node : nodes) y = layoutNode(node, depth, y);
        return y;
    }

    private void addHint(int x, int y, int w, int h, String key) {
        chromeCentered(x, y, w, ts(key), 0xFFAEB6CE);
    }

    private int layoutNode(Node node, int depth, int y) {
        int indent = Math.min(depth, 5) * VisualGeometry.BEAM_W;
        int x = WORK_X + 3 + indent, w = WORK_W - 12 - indent;
        int innerX = x + 6, innerW = w - 10;
        VisualUiTheme.BlockTone tone = blockTone(node);
        int color = tone.ink;
        boolean container = node instanceof NativeFunc || node instanceof NativeIf || node instanceof NativeWhile || node instanceof NativeChannel
                || node instanceof SfmTrigger || node instanceof SfmIf;
        var card = new Card(); card.nodeId = node.id; card.x = x; card.y = y; card.w = w; card.color = color; card.tone = tone; card.depth = depth; card.container = container;
        card.glyph = commandGlyph(node);
        cards.add(card);
        // Reserve the top seam band: the previous sibling's tongue is drawn into this mortise.
        y += VisualGeometry.SEAM;

        if (node instanceof NativeImport || node instanceof NativeName || node instanceof SfmName || node instanceof NativeFunc || node instanceof NativeCall) {
            String path = node instanceof NativeImport ? "tags" : node instanceof NativeName ? "value" : "name";
            String hint = node instanceof NativeImport ? "hint_tags" :
                    node instanceof NativeName || node instanceof SfmName ? "hint_name" : "hint_func_name";
            String title = blockTitle(node);
            int field = x + 22 + font.width(title);
            chromeLabel(x + 18, y + 2, title, INK);
            addTextHit(node.id, path, field, y, x + w - field - 3, 12, ts(hint));
            int top = y;
            y += 14;
            if (node instanceof NativeFunc n) {
                card.rails.add(new int[] { top, 14, color });
                y = bodyOrHint(n.body, depth, innerX, innerW, y);
                y = containerFooter(card, y);
            }
            card.h = y - card.y;
            return y;
        }
        if (node instanceof NativeChannel n) {
            int hy = y; containerHeader(x, y, w, ts("block.channel"), tone); card.rails.add(new int[] { hy, 14, color }); y += 14;
            y = bodyOrHint(n.body, depth, innerX, innerW, y);
            y = containerFooter(card, y); card.h = y - card.y; return y;
        }
        if (node instanceof NativeWhile n) {
            int hy = y; y = conditionHeader(n.id, "condition", x, y, w, ts("block.while"), tone); card.rails.add(new int[] { hy, 16, color });
            y = bodyOrHint(n.body, depth, innerX, innerW, y);
            y = containerFooter(card, y); card.h = y - card.y; return y;
        }
        if (node instanceof NativeIf n) {
            int hy = y; y = conditionHeader(n.id, "condition", x, y, w, ts("block.if"), tone); card.rails.add(new int[] { hy, 16, color });
            y = bodyOrHint(n.body, depth, innerX, innerW, y);
            if (n.elseBody != null) {
                boolean compactIf = n.elseBody.size() == 1 && n.elseBody.get(0) instanceof NativeIf;
                int divFill = VisualUiTheme.mix(tone.fill, tone.sh, 0.35f);
                chromeBar(x + 3, y, w - 3, 13, divFill);
                chromeLabel(x + 18, y + 3, compactIf ? ts("branch_else_if") : ts("branch_else"), INK);
                card.rails.add(new int[] { y, 13, color });
                y += 13;
                y = bodyOrHint(n.elseBody, depth, innerX, innerW, y);
            }
            y = containerFooter(card, y); card.h = y - card.y; return y;
        }
        if (node instanceof NativeTransfer n) {
            // Put endpoint and side together. A deeply nested block can wrap its selector to a third row.
            String title = blockTitle(node);
            int endpoint = x + 22 + font.width(title);
            int must = Math.max(26, font.width(ts("field_must")) + 6);
            int step = Math.clamp(innerW - must - 113, 46, 56);
            boolean compactTransfer = innerW - step - must >= 94 && x + w - endpoint >= 100;
            int right = innerX + innerW;
            int sideWidth = Math.min(68, Math.max(45, right - endpoint - 52));
            int side = right - sideWidth;
            chromeLabel(x + 18, y + 3, title, INK);
            addTextHit(n.id, "dest", endpoint, y, (compactTransfer ? side - 2 : right) - endpoint, 14, ts("hint_dest"));
            if (compactTransfer) addDropdown(n.id, "face", side, y, sideWidth, "face", ts("any_face"));
            y += 16;
            addToggle(n.id, "must", innerX, y, must, 14, ts("field_must"));
            addStepper(n.id, "amount", innerX + must + 2, y, step, ts("hint_amount"));
            int item = innerX + must + step + 4;
            if (!compactTransfer) {
                addDropdown(n.id, "face", item, y, right - item, "face", ts("any_face"));
                y += 16;
                item = innerX;
            }
            y += addSelectorRow(n.id, "selector", n.selectorRaw, n.selectorCanonical, n.selectorRaw, item, y, right - item) + 2;
            card.h = y - card.y;
            return y;
        }
        if (node instanceof NativeTimed n) {
            String title = blockTitle(node);
            chromeLabel(x + 18, y + 3, title, INK);
            int start = x + 22 + font.width(title);
            if (n.redstone) {
                addTextHit(n.id, "tag", start, y, x + w - start - 4, 14, ts("hint_dest"));
                y += 16;
                start = innerX;
            }
            int step = Math.min(58, x + w - start - 48);
            addStepper(n.id, "value", start, y, step, ts("hint_value"));
            int unit = start + step + 2;
            addDropdown(n.id, "unit", unit, y, x + w - unit - 4, "unit", "");
            y += 16;
            card.h = y - card.y;
            return y;
        }
        if (node instanceof NativeInteract n) {
            header(x, y, w, blockTitle(node), tone); y += 14;
            int faceW = Math.max(54, font.width(ts("field_face") + ": north") + 10);
            addBadge(innerX, y + 1, 24, 12, ts("badge_dev"), DEVICE);
            int tx = innerX + 26, tw = innerW - 26 - 2 - faceW;
            if (tw < 36) { faceW = Math.max(44, tw + faceW - 36); tw = 36; }
            addTextHit(n.id, "target", tx, y, tw, 14, ts("hint_dest"));
            addDropdown(n.id, "face", tx + tw + 2, y, faceW, "face", "up");
            y += 16;
            if (n.usingItem != null) {
                addBadge(innerX, y + 1, 24, 12, ts("badge_item"), RESOURCE);
                addTextHit(n.id, "usingItem", innerX + 26, y, innerW - 26, 14, ts("hint_item")); y += 16;
                addBadge(innerX, y + 1, 24, 12, ts("badge_dev"), DEVICE);
                addTextHit(n.id, "usingContainer", innerX + 26, y, innerW - 26, 14, ts("hint_dest")); y += 16;
            }
            if (n.holdingRaw != null) {
                addBadge(innerX, y + 1, 24, 12, ts("badge_keys"), FLOW);
                addTextHit(n.id, "holding", innerX + 26, y, innerW - 26, 14, ts("hint_holding")); y += 16;
            }
            y += 3; card.h = y - card.y; return y;
        }
        if (node instanceof NativeSimple n) {
            header(x, y, w, blockTitle(node), tone); y += 14;
            card.h = y - card.y; return y;
        }
        if (node instanceof SfmTrigger n) {
            int hy = y; containerHeader(x, y, w, n.pulse ? "EVERY PULSE" : "EVERY", tone); card.rails.add(new int[] { hy, 14, color }); y += 14;
            if (n.pulse) {
                addToggle(n.id, "pulse", innerX, y, Math.max(46, font.width(ts("field_pulse")) + 10), 14, ts("field_pulse"));
                y += 16;
            } else {
                addStepper(n.id, "interval", innerX, y, 58, ts("hint_interval"));
                int gx = innerX + 60;
                int gw = font.width(ts("field_global")) + 10;
                addToggle(n.id, "global", gx, y, gw, 14, ts("field_global"));
                int px = gx + gw + 2;
                addToggle(n.id, "pulse", px, y, Math.max(32, innerX + innerW - px), 14, ts("field_pulse"));
                y += 16;
                addStepper(n.id, "offset", innerX, y, 58, "0");
                int ux = innerX + 60;
                addDropdown(n.id, "unit", ux, y, Math.max(46, innerX + innerW - ux), "unit", "");
                y += 16;
            }
            card.rails.getFirst()[1] = y - hy;
            y = bodyOrHint(n.body, depth, innerX, innerW, y);
            y = containerFooter(card, y);
            card.h = y - card.y; return y;
        }
        if (node instanceof SfmRoute n) {
            header(x, y, w, n.input ? "INPUT" : "OUTPUT", tone); y += 14;
            for (int i = 0; i < n.clauses.size(); i++) {
                SfmClause clause = n.clauses.get(i);
                String path = "resources[" + i + "]";
                int row = y;
                int mw = Math.max(28, font.width(ts("field_must")) + 10);
                addToggle(n.id, path + ".must", innerX, row, mw, 14, ts("field_must"));
                int ax = innerX + mw + 2;
                addStepper(n.id, path + ".amount", ax, row, 58, ts("hint_amount"));
                y += 16;
                String canonical = document.effectiveSelector(n, clause);
                String raw = clause.rawSelector == null ? "" : clause.rawSelector;
                String display = raw.isBlank() ? canonical : raw;
                y += addSelectorRow(n.id, path + ".selector", raw, canonical, display, innerX, y, innerW) + 2;
            }
            if (n.exclusionsRaw != null && !n.exclusionsRaw.isBlank()) {
                int bw = font.width(ts("field_except")) + 8;
                addBadge(innerX, y + 1, bw, 12, ts("field_except"), INTERACT);
                addTextHit(n.id, "exclusions", innerX + bw + 2, y, innerW - bw - 2, 14, ts("hint_except")); y += 16;
            }
            addBadge(innerX, y + 1, 24, 12, ts("badge_dev"), DEVICE);
            addTextHit(n.id, "destinations", innerX + 26, y, innerW - 26, 14, ts("hint_dest")); y += 16;
            addDropdown(n.id, "side", innerX, y, Math.min(innerW, Math.max(72, font.width(ts("field_side") + ": bottom") + 12)), "side", ts("any_side")); y += 16;
            y += 2; card.h = y - card.y; return y;
        }
        if (node instanceof SfmForget n) {
            header(x, y, w, "FORGET", tone); y += 14;
            addBadge(innerX, y + 1, 24, 12, ts("badge_dev"), DEVICE);
            addTextHit(n.id, "labels", innerX + 26, y, innerW - 26, 14, ts("hint_labels")); y += 14 + 3;
            card.h = y - card.y; return y;
        }
        if (node instanceof SfmIf n) {
            for (int i = 0; i < n.branches.size(); i++) {
                SfmBranch branch = n.branches.get(i);
                String label = i == 0 ? "IF" : "ELSE IF";
                int barFill = i == 0 ? VisualUiTheme.mix(tone.fill, tone.hi, 0.35f) : VisualUiTheme.mix(tone.fill, tone.sh, 0.2f);
                chromeBar(x + 3, y, w - 3, 17, barFill);
                card.rails.add(new int[] { y, 17, color });
                chromeLabel(x + 18, y + 4, label, INK);
                int lw = font.width(label) + 6;
                addConditionHit(n.id, "cond[" + i + "]", x + 18 + lw, y + 2, w - 22 - lw, 13);
                y += 17;
                y = bodyOrHint(branch.body, depth, innerX, innerW, y);
            }
            if (n.otherwise != null) {
                int divFill = VisualUiTheme.mix(tone.fill, tone.sh, 0.35f);
                chromeBar(x + 3, y, w - 3, 13, divFill); chromeLabel(x + 18, y + 3, "ELSE", INK); card.rails.add(new int[] { y, 13, color }); y += 13;
                y = bodyOrHint(n.otherwise, depth, innerX, innerW, y);
            }
            y = containerFooter(card, y); card.h = y - card.y; return y;
        }
        card.h = 16; return y + 16;
    }

    private int bodyOrHint(List<Node> body, int depth, int innerX, int innerW, int y) {
        if (body == null || body.isEmpty()) {
            addHint(innerX, y + 1, innerW, 13, "empty_branch");
            return y + 15;
        }
        return layoutList(body, depth + 1, y);
    }

    private int containerFooter(Card card, int y) {
        card.rails.add(new int[] { y, VisualGeometry.FOOT_H, card.color });
        return y + VisualGeometry.FOOT_H;
    }

    private static String commandGlyph(Node n) {
        if (n instanceof NativeTransfer t) return t.get ? "get" : "put";
        if (n instanceof SfmRoute r) return r.input ? "get" : "put";
        if (n instanceof NativeImport) return "imp";
        if (n instanceof NativeTimed) return "wait";
        if (n instanceof NativeWhile || n instanceof NativeChannel || n instanceof SfmTrigger) return "loop";
        if (n instanceof NativeName || n instanceof SfmName) return "blocks";
        return "code";
    }

    private void header(int x, int y, int w, String title, VisualUiTheme.BlockTone tone) {
        chromeLabel(x + 18, y + 2, title, INK);
    }

    private void containerHeader(int x, int y, int w, String title, VisualUiTheme.BlockTone tone) {
        chromeLabel(x + 18, y + 2, title, INK);
    }

    private int conditionHeader(String nodeId, String path, int x, int y, int w, String label, VisualUiTheme.BlockTone tone) {
        chromeLabel(x + 18, y + 3, label, INK);
        int field = x + 22 + font.width(label);
        addConditionHit(nodeId, path, field, y + 1, x + w - field - 4, 13);
        return y + VisualGeometry.CONDITION_HEADER_H;
    }

    private Hit addConditionHit(String nodeId, String path, int x, int y, int w, int h) {
        var hit = new Hit("condition", x, y, w, h);
        hit.nodeId = nodeId; hit.path = path; hit.text = fieldValue(document.findNode(nodeId), path); hit.placeholder = ts("hint_condition");
        fieldHits.add(hit);
        try {
            ConditionExpr.Node expr = document.conditionExpression(nodeId, path);
            ConditionExpr.reindex(expr);
            registerConditionSlots(slotMetas, nodeId, path, expr, x, y, w, h);
        } catch (RuntimeException ignored) { }
        return hit;
    }

    private SlotMeta makeConditionSlot(String docNodeId, String condPath, ConditionExpr.Node node, int x, int y, int w, int h) {
        var meta = new SlotMeta();
        meta.expressionSlot = true; meta.condNodeId = docNodeId; meta.condPath = condPath; meta.exprPath = node.path;
        meta.nodeId = docNodeId; meta.path = condPath + "@" + node.path; meta.key = docNodeId + ":" + meta.path;
        if (node instanceof ConditionExpr.SelectorLeaf leaf) {
            meta.raw = leaf.rawText == null ? "" : leaf.rawText; meta.canonical = leaf.text == null ? "" : leaf.text;
            meta.accepts = ConditionExpr.acceptsItemDrop(leaf.text, leaf.rawText);
            meta.expressionLeaf = true; meta.expressionComposite = false;
            meta.display = meta.raw.isBlank() ? meta.canonical : meta.raw; meta.familyText = meta.display;
        } else {
            String rendered = ConditionExpr.renderSelector(node, false);
            String canonical; try { canonical = ConditionExpr.canonicalSelector(node); } catch (RuntimeException e) { canonical = rendered; }
            meta.raw = rendered; meta.canonical = canonical; meta.accepts = false;
            meta.expressionLeaf = false; meta.expressionComposite = true; meta.display = rendered; meta.familyText = rendered;
        }
        meta.x = x; meta.y = y; meta.w = w; meta.h = h; meta.family = index.resolve(meta.canonical);
        return meta;
    }

    private void registerConditionSlots(Map<String, SlotMeta> target, String docNodeId, String condPath, ConditionExpr.Node node, int x, int y, int w, int h) {
        if (node == null) return;
        if (node.kind() == ConditionExpr.Kind.SELECTOR) {
            SlotMeta meta = makeConditionSlot(docNodeId, condPath, node, x, y, w, h);
            target.put(meta.key, meta);
            if (node instanceof ConditionExpr.SelectorUnion n) { registerConditionSlots(target, docNodeId, condPath, n.left, x, y, w, h); registerConditionSlots(target, docNodeId, condPath, n.right, x, y, w, h); }
            else if (node instanceof ConditionExpr.SelectorDifference n) { registerConditionSlots(target, docNodeId, condPath, n.left, x, y, w, h); registerConditionSlots(target, docNodeId, condPath, n.right, x, y, w, h); }
            else if (node instanceof ConditionExpr.SelectorGroup n) registerConditionSlots(target, docNodeId, condPath, n.child, x, y, w, h);
            else if (node instanceof ConditionExpr.SelectorMany n) for (var c : n.children) registerConditionSlots(target, docNodeId, condPath, c, x, y, w, h);
            return;
        }
        if (node instanceof ConditionExpr.BoolOr n) { registerConditionSlots(target, docNodeId, condPath, n.left, x, y, w, h); registerConditionSlots(target, docNodeId, condPath, n.right, x, y, w, h); }
        else if (node instanceof ConditionExpr.BoolAnd n) { registerConditionSlots(target, docNodeId, condPath, n.left, x, y, w, h); registerConditionSlots(target, docNodeId, condPath, n.right, x, y, w, h); }
        else if (node instanceof ConditionExpr.BoolNot n) registerConditionSlots(target, docNodeId, condPath, n.child, x, y, w, h);
        else if (node instanceof ConditionExpr.BoolGroup n) registerConditionSlots(target, docNodeId, condPath, n.child, x, y, w, h);
        else if (node instanceof ConditionExpr.Compare n) { registerConditionSlots(target, docNodeId, condPath, n.left, x, y, w, h); registerConditionSlots(target, docNodeId, condPath, n.right, x, y, w, h); }
        else if (node instanceof ConditionExpr.Count n) registerConditionSlots(target, docNodeId, condPath, n.resource, x, y, w, h);
        else if (node instanceof ConditionExpr.SfmCompare n) registerConditionSlots(target, docNodeId, condPath, n.resource, x, y, w, h);
    }

    private Hit addBadge(int x, int y, int w, int h, String label, int color) {
        var hit = new Hit("badge", x, y, w, h); hit.label = label; hit.color = color; fieldHits.add(hit); return hit;
    }

    private Hit addTextHit(String nodeId, String path, int x, int y, int w, int h, String placeholder) {
        var hit = new Hit("text", x, y, w, h); hit.nodeId = nodeId; hit.path = path; hit.placeholder = placeholder; fieldHits.add(hit); return hit;
    }

    private void addToggle(String nodeId, String path, int x, int y, int w, int h, String label) {
        var hit = new Hit("toggle", x, y, w, h); hit.nodeId = nodeId; hit.path = path; hit.label = label; hit.color = colorOf(nodeId); fieldHits.add(hit);
    }

    private void addDropdown(String nodeId, String path, int x, int y, int w, String prefixKey, String placeholder) {
        var hit = new Hit("dropdown", x, y, w, 14); hit.nodeId = nodeId; hit.path = path; hit.label = ts(prefixKey); hit.placeholder = placeholder; fieldHits.add(hit);
    }

    private void addStepper(String nodeId, String path, int x, int y, int totalW, String placeholder) {
        int fieldW = Math.max(22, totalW - 22);
        var minus = new Hit("stepMinus", x, y, 11, 14); minus.nodeId = nodeId; minus.path = path; fieldHits.add(minus);
        var text = new Hit("text", x + 11, y, fieldW, 14); text.nodeId = nodeId; text.path = path; text.placeholder = placeholder; fieldHits.add(text);
        var plus = new Hit("stepPlus", x + 11 + fieldW, y, 11, 14); plus.nodeId = nodeId; plus.path = path; fieldHits.add(plus);
    }

    private int addSelectorRow(String nodeId, String path, String raw, String canonical, String display, int x, int y, int totalW) {
        String canonicalSafe = canonical == null ? "" : canonical;
        String rawSafe = raw == null ? "" : raw;
        var family = index.resolve(canonicalSafe);
        int h = 14;
        String searchLabel = ts("search");
        boolean compact = totalW < 130;
        int searchW = compact ? 15 : Math.min(40, Math.max(24, font.width(searchLabel) + 6));
        if (!compact) addBadge(x, y + 1, 24, 12, ts("badge_res"), RESOURCE);
        int fieldX = compact ? x : x + 26;
        int fieldW = totalW - (fieldX - x) - searchW - 2;
        var hit = new Hit("selector", fieldX, y, fieldW, h);
        hit.nodeId = nodeId; hit.path = path; hit.text = display == null ? "" : display; hit.placeholder = "";
        hit.arg = nodeId + ":" + path; hit.protectedSlot = !VisualResourceIndex.acceptsItemDrop(canonicalSafe, rawSafe);
        fieldHits.add(hit);
        var meta = new SlotMeta(); meta.key = hit.arg; meta.nodeId = nodeId; meta.path = path; meta.raw = rawSafe; meta.canonical = canonicalSafe;
        meta.display = display == null ? "" : display; meta.accepts = !hit.protectedSlot; meta.x = fieldX; meta.y = y; meta.w = fieldW; meta.h = h;
        meta.family = family; meta.familyText = rawSafe.isBlank() ? canonicalSafe : rawSafe;
        slotMetas.put(meta.key, meta);
        var search = new Hit("search", fieldX + fieldW + 2, y + (h - 14) / 2, searchW, 14); search.arg = meta.key; search.label = searchLabel;
        search.protectedSlot = hit.protectedSlot; search.enabled = true; fieldHits.add(search);
        return h;
    }

    private int colorOf(String nodeId) {
        Node n = document.findNode(nodeId); return n == null ? FLOW : categoryColor(n);
    }

    private static VisualUiTheme.BlockTone blockTone(Node node) {
        if (node instanceof NativeImport || node instanceof NativeName || node instanceof SfmName) return VisualUiTheme.TONE_SETUP;
        if (node instanceof NativeTransfer t) return t.get ? VisualUiTheme.TONE_SOURCE : VisualUiTheme.TONE_TARGET;
        if (node instanceof SfmRoute r) return r.input ? VisualUiTheme.TONE_SOURCE : VisualUiTheme.TONE_TARGET;
        if (node instanceof NativeInteract) return VisualUiTheme.TONE_INTERACT;
        if (node instanceof NativeTimed t) return t.redstone ? VisualUiTheme.TONE_INTERACT : VisualUiTheme.TONE_TIMING;
        if (node instanceof SfmTrigger) return VisualUiTheme.TONE_TIMING;
        if (node instanceof SfmForget) return VisualUiTheme.TONE_LOGIC;
        if (node instanceof NativeIf || node instanceof NativeWhile || node instanceof NativeFunc || node instanceof NativeChannel || node instanceof SfmIf) return VisualUiTheme.TONE_CONTROL;
        if (node instanceof NativeCall || node instanceof NativeSimple) return VisualUiTheme.TONE_CONTROL;
        return VisualUiTheme.TONE_NEUTRAL;
    }

    private static int categoryColor(Node node) {
        return blockTone(node).ink;
    }

    private static int darken(int color, float factor) {
        int r = (int) (((color >> 16) & 0xFF) * factor), g = (int) (((color >> 8) & 0xFF) * factor), b = (int) ((color & 0xFF) * factor);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private void layoutContext() {
        contextHits.clear();
        String id = context.nodeId; Node node = document.findNode(id); if (node == null) { context = null; return; }
        String[] labels = { ts("action_copy"), ts("action_delete"), ts("action_up"), ts("action_down") };
        String[] actions = { "duplicate", "delete", "up", "down" };
        boolean[] enabled = { document.canDuplicate(id), document.canDelete(id), document.canMove(id, -1), document.canMove(id, 1) };
        int w = 72, h = 4 * 17 + 6;
        int rightBound = compact ? panelWidth : VW;
        int x = Math.max(2, Math.min(rightBound - w - 2, context.vx)); int y = Math.max(2, Math.min(VH - h - 2, context.vy));
        context.x = x; context.y = y; context.w = w; context.h = h;
        for (int i = 0; i < 4; i++) addButton(contextHits, "context", actions[i], x + 4, y + 4 + i * 17, w - 8, 15, labels[i], enabled[i]);
    }

    private void layoutModal() {
        modalHits.clear();
        modalX = compact ? 8 : 56; modalY = 22; modalW = compact ? 310 : 315; modalH = 196;
        addButton(modalHits, "modalClose", "close", modalX + modalW - 54, modalY + modalH - 22, 48, 16, ts("close"), true);
        var closeHint = new Chrome(); closeHint.x = modalX + 8; closeHint.y = modalY + modalH - 18; closeHint.text = ts("picker_hint"); closeHint.textColor = 0xFF555A70;
        for (int i = 0; i < MODAL_ROWS; i++) {
            int index = modalScroll + i;
            if (index >= modalResults.size()) break;
            var hit = new Hit("modalRow", modalX + 8, modalY + 42 + i * 18, modalW - 16, 17); hit.arg = Integer.toString(index); modalHits.add(hit);
        }
    }

    private void updateModalResults() {
        modalResults = index.search(searchQuery);
        int max = Math.max(0, modalResults.size() - MODAL_ROWS);
        modalScroll = Math.max(0, Math.min(max, modalScroll));
        searchCursor = Math.max(0, Math.min(searchQuery.length(), searchCursor));
        if (modalOpen) layoutDirty = true;
    }

    /* =====================================================================
       Rendering
       ===================================================================== */

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        ensureLayout();
        long now = System.currentTimeMillis();
        float vx = (mouseX - originX) / scale, vy = (mouseY - originY) / scale;
        updateHover(vx, vy, now);
        dragPlan = drag != null && drag.dragging ? computeDragPlan(drag.type, drag.vx, drag.vy) : null;
        pendingTooltip = List.of();
        g.fill(0, 0, width, height, 0xCC0C0D14);
        var pose = g.pose();
        pose.pushMatrix();
        try {
            pose.translate(originX, originY);
            pose.scale(scale, scale);
            drawBase(g, vx, vy, now);
            if (condEditor != null) {
                drawExpressionEditor(g, vx, vy, now);
            } else {
                drawWorkspace(g, vx, vy, now);
                drawPalette(g, vx, vy);
                drawInspector(g, vx, vy);
                drawTopBar(g, vx, vy);
            }
            drawFooter(g);
            if (condEditor == null) {
                if (drag != null && drag.dragging) drawDragGhost(g);
                if (context != null) drawContext(g, vx, vy);
            }
            if (modalOpen) drawModal(g, vx, vy);
        } finally {
            pose.popMatrix();
        }
        if (!pendingTooltip.isEmpty() && !modalOpen && context == null) {
            g.setComponentTooltipForNextFrame(font, pendingTooltip, mouseX, mouseY);
        }
    }

    private void updateHover(float vx, float vy, long now) {
        String found = null;
        Map<String, SlotMeta> active = condEditor != null ? exprSlots : slotMetas;
        boolean inViewport = condEditor != null
                ? vx >= exprTreeX + 1 && vx < exprTreeX + exprTreeW - 1 && vy >= exprTreeY + 1 && vy < exprTreeY + exprTreeH - 1
                : vx >= WORK_X + 2 && vx < WORK_X + WORK_W - 2 && vy >= WORK_Y + 2 && vy < WORK_Y + WORK_H - 2;
        if (!modalOpen && context == null && inViewport && !(drag != null && drag.dragging)) {
            for (SlotMeta sm : active.values()) {
                if (sm.expressionSlot && condEditor == null) continue;
                if (vx >= sm.x && vx < sm.x + sm.w && vy >= sm.y && vy < sm.y + sm.h) { found = sm.key; break; }
            }
        }
        if (!java.util.Objects.equals(found, hoverSlotKey)) {
            hoverSlotKey = found;
            if (found != null) {
                var sm = active.get(found);
                int size = sm == null ? 0 : sm.family.members().size();
                hoverPausedIndex = size <= 1 ? 0 : (int) (Math.floorDiv(now, CAROUSEL_MS) % size);
            } else hoverPausedIndex = 0;
        }
    }

    private void drawPanel(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill) {
        VisualUiTheme.drawAePanel(g, x, y, w, h, fill);
    }

    private void drawRecess(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean focused, boolean light) {
        if (light) {
            VisualUiTheme.drawAeFieldWell(g, x, y, w, h, false, focused, false);
        } else {
            g.fill(x, y, x + w, y + h, focused ? SELECT : VisualUiTheme.AE_BORDER);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, VisualUiTheme.AE_TRAY);
        }
    }

    private void drawButton(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, boolean enabled, boolean hovered, int style) {
        boolean primary = style == 1;
        int accent = style == 2 ? VisualUiTheme.AE_SH : 0;
        VisualUiTheme.drawAeButton(g, x, y, w, h, accent, enabled, hovered, false, primary);
        int color = !enabled ? VisualUiTheme.INK_MUTED : primary ? VisualUiTheme.INK_LIGHT : INK;
        String text = clip(label, w - (accent != 0 ? 7 : 4));
        int tx = x + (accent != 0 ? 2 : 0) + (w - (accent != 0 ? 2 : 0) - font.width(text)) / 2;
        g.text(font, text, tx, y + (h - 8) / 2, color, false);
    }

    private void drawBase(GuiGraphicsExtractor g, float vx, float vy, long now) {
        VisualUiTheme.drawAePanel(g, 2, 2, panelWidth, 236, VisualUiTheme.AE_PANEL);
        // 顶栏浅银金属条与双色压痕分割线
        g.fill(3, 3, 2 + panelWidth - 1, 21, VisualUiTheme.AE_PANEL_ALT);
        g.fill(3, 21, 2 + panelWidth - 1, 22, VisualUiTheme.AE_SH);
        g.fill(3, 22, 2 + panelWidth - 1, 23, VisualUiTheme.AE_HI_SOFT);
        int titleRight = panelWidth - 2;
        for (Hit hit : topHits) titleRight = Math.min(titleRight, hit.x - 4);
        if (titleRight > 14) g.text(font, clip(ts("title"), titleRight - 6), 6, 8, INK, false);
        // 工作区内凹井 + 柔和点阵网格
        VisualUiTheme.drawAeWell(g, WORK_X, WORK_Y, WORK_W, WORK_H, WORK);
        VisualUiTheme.drawCanvasGrid(g, WORK_X + 2, WORK_Y + 2, WORK_W - 4, WORK_H - 4);
        // 左侧积木库面板与宽屏右侧检查器面板
        VisualUiTheme.drawAePanel(g, PALETTE_X, PALETTE_Y, PALETTE_W, PALETTE_H, VisualUiTheme.AE_PANEL);
        if (!compact) {
            VisualUiTheme.drawAePanel(g, INSP_X, INSP_Y, INSP_W, INSP_H, VisualUiTheme.AE_PANEL);
            g.fill(INSP_X + 4, INSP_Y + 15, INSP_X + INSP_W - 4, INSP_Y + 16, VisualUiTheme.AE_SH);
            g.fill(INSP_X + 4, INSP_Y + 16, INSP_X + INSP_W - 4, INSP_Y + 17, VisualUiTheme.AE_HI_SOFT);
        }
        // 底部状态栏压痕金属条
        g.fill(3, 225, 2 + panelWidth - 1, 226, VisualUiTheme.AE_SH);
        g.fill(3, 226, 2 + panelWidth - 1, 237, VisualUiTheme.AE_PANEL_ALT);
    }

    private void drawTopBar(GuiGraphicsExtractor g, float vx, float vy) {
        for (Hit hit : topHits) {
            boolean hovered = hit.contains(vx, vy);
            drawButton(g, hit.x, hit.y, hit.w, hit.h, hit.label, hit.enabled, hovered, hit.color);
            if (hovered && !hit.enabled) pendingTooltip = List.of(tr("tooltip_disabled"));
        }
    }

    private void drawFooter(GuiGraphicsExtractor g) {
        String error = localCompileError();
        String local = error == null ? ts("local_ok") : clip(ts("local_error") + ": " + FactoryMessages.status(error).getString(), 180);
        int localColor = error == null ? OK : ERR;
        int rightEdge = compact ? panelWidth - 3 : VW - 6;
        int leftX = 6;
        if (ModList.get().isLoaded("jei")) {
            leftX = Math.max(leftX, (int) Math.ceil((37f - originX) / scale));
        }
        String status = statusComponent.getString();
        int totalRoom = Math.max(20, rightEdge - leftX - 6);
        int statusWant = font.width(status);
        int localWant = font.width(local);
        int maxLocal = statusWant + localWant <= totalRoom ? localWant : Math.max(compact ? 118 : 160, totalRoom - Math.min(statusWant, compact ? 92 : 140));
        if (font.width(local) > maxLocal) local = clip(local, maxLocal);
        int localW = font.width(local);
        int maxLeft = rightEdge - localW - 6 - leftX;
        if (maxLeft > 10) {
            g.text(font, clip(status, maxLeft), leftX, 228, statusError ? ERR : INK, false);
        }
        g.text(font, local, rightEdge - localW, 228, localColor, false);
    }

    private String checkSource;
    private String checkContext;
    private String checkError;
    private boolean checkValid;

    private String localCompileError() {
        if (menu == null) return null;
        String contextKey = menu.recipeBound + ":" + menu.materialCount + ":" + menu.outputCount;
        if (!checkValid || !document.source().equals(checkSource) || !contextKey.equals(checkContext)) {
            checkSource = document.source(); checkContext = contextKey; checkValid = true;
            try { FactoryCompiler.compile(checkSource, menu.recipeBound, menu.materialCount, menu.outputCount); checkError = null; }
            catch (RuntimeException e) { checkError = e.getMessage() == null ? e.toString() : e.getMessage(); }
        }
        return checkError;
    }

    private void drawPalette(GuiGraphicsExtractor g, float vx, float vy) {
        for (Chrome header : paletteHeaders) {
            g.fill(header.x, header.y, header.x + header.w, header.y + header.h, VisualUiTheme.AE_TRAY);
            g.fill(header.x, header.y, header.x + 3, header.y + header.h, header.color);
            g.fill(header.x + 3, header.y + header.h - 1, header.x + header.w, header.y + header.h, VisualUiTheme.AE_HI_SOFT);
            g.text(font, clip(header.text, header.w - 7), header.x + 6, header.y + 1, INK, false);
        }
        for (Chrome note : paletteNotes) g.text(font, note.text, note.x, note.y, note.textColor, note.shadow);
        for (Hit hit : paletteHits) {
            boolean hovered = hit.contains(vx, vy);
            VisualUiTheme.drawAeButton(g, hit.x, hit.y, hit.w, hit.h, hit.color, true, hovered, false, false);
            g.text(font, clip(hit.label, hit.w - 8), hit.x + 6, hit.y + 3, INK, false);
            if (hovered && hit.tooltip != null) pendingTooltip = List.of(hit.tooltip);
        }
    }

    private void drawInspector(GuiGraphicsExtractor g, float vx, float vy) {
        if (compact) return;
        for (Chrome c : inspectorChrome) {
            if (c.bar) g.fill(c.x, c.y, c.x + c.w, c.y + c.h, c.color);
            else g.text(font, c.text, c.x, c.y, c.textColor, c.shadow);
        }
        for (Hit hit : inspectorHits) {
            boolean hovered = hit.contains(vx, vy);
            drawButton(g, hit.x, hit.y, hit.w, hit.h, hit.label, hit.enabled, hovered, 0);
        }
    }

    private void drawWorkspace(GuiGraphicsExtractor g, float vx, float vy, long now) {
        // Scissor coordinates are transformed by GuiGraphicsExtractor's current pose, so pass virtual canvas coordinates.
        g.enableScissor(WORK_X + 2, WORK_Y + 2, WORK_X + WORK_W - 2, WORK_Y + WORK_H - 2);
        try {
            // Parents paint first. Children share the inset shoulder axis.
            for (Card card : cards) drawMechanicalBody(g, card);
            for (Chrome c : workspaceChrome) {
                if (c.bar) g.fill(c.x, c.y, c.x + c.w, c.y + c.h, c.color);
                else if (c.centered) {
                    int tx = c.x + Math.max(0, (c.w - font.width(c.text)) / 2);
                    g.text(font, c.text, tx, c.y, c.textColor, c.shadow);
                } else g.text(font, c.text, c.x, c.y, c.textColor, c.shadow);
            }
            for (Card card : cards) {
                if (card.y >= WORK_Y + WORK_H || card.y + card.h < WORK_Y) continue;
                if (card.nodeId.equals(selectedId)) {
                    g.fill(card.x, card.y, card.x + 3, card.y + card.h, SELECT);
                    g.fill(card.x + 1, card.y + 2, card.x + 2, card.y + card.h - 2, 0xFFBBE5FF);
                    g.fill(card.x + 3, card.y, card.x + card.w, card.y + 1, SELECT);
                    int end = card.container ? Math.min(card.w, 103) : card.w;
                    g.fill(card.x + 3, card.y + card.h - 1, card.x + end, card.y + card.h, SELECT);
                }
                if (card.container) {
                    for (int[] rail : card.rails) {
                        int seam = rail[0] + rail[1];
                        if (seam >= card.y + card.h) continue;
                        int step = card.depth < 5 ? VisualGeometry.BEAM_W : 0;
                        VisualUiTheme.drawJoint(g, card.x + step, seam, card.tone.fill);
                    }
                }
                VisualUiTheme.drawJoint(g, card.x, card.y + card.h, card.tone.fill);
            }
            if (drag != null && drag.dragging && dragPlan != null) drawSnapHighlight(g, dragPlan.snap);
            Node hoveredNode = null; Hit hoveredHit = null;
            boolean inWork = vx >= WORK_X + 2 && vx < WORK_X + WORK_W - 2 && vy >= WORK_Y + 2 && vy < WORK_Y + WORK_H - 2;
            for (Hit hit : fieldHits) {
                if (inWork && hit.contains(vx, vy)) { hoveredHit = hit; if (hit.kind.equals("selector")) hoveredNode = document.findNode(hit.nodeId); }
            }
            for (Hit hit : fieldHits) drawFieldHit(g, hit, hit == hoveredHit, now);
            if (hoveredHit != null && hoveredHit.kind.equals("selector")) {
                SlotMeta sm = slotMetas.get(hoveredHit.arg);
                if (sm != null) pendingTooltip = slotTooltip(sm, now);
            } else if (hoveredHit != null && hoveredHit.kind.equals("condition")) {
                pendingTooltip = List.of(tr("condition.tooltip"));
            }
            drawReorder(g, vx, vy);
        } finally {
            g.disableScissor();
        }
        if (maxScroll > 0) {
            int trackX = WORK_X + WORK_W - 7, trackY = WORK_Y + 3, trackH = WORK_H - 6;
            VisualUiTheme.drawAeScrollbar(g, trackX, trackY, trackH, scroll, maxScroll, WORK_H - 6, (WORK_H - 6) + maxScroll);
        }
    }

    private static VisualGeometry.Rect cardRect(Card card) { return new VisualGeometry.Rect(card.x, card.y, card.w, card.h); }

    private int firstRailHeight(Card card) {
        if (card.rails.isEmpty()) return VisualGeometry.HEADER_H;
        int best = card.rails.get(0)[0];
        for (int[] rail : card.rails) if (rail[0] < best) best = rail[0];
        for (int[] rail : card.rails) if (rail[0] == best) return Math.max(8, rail[1]);
        return VisualGeometry.HEADER_H;
    }

    private void drawMechanicalBody(GuiGraphicsExtractor g, Card card) {
        if (card.y >= WORK_Y + WORK_H || card.y + card.h < WORK_Y) return;
        int x = card.x, y = card.y, right = x + card.w, bottom = y + card.h;
        VisualUiTheme.BlockTone tone = card.tone;
        if (!card.container) {
            g.fill(x + 3, y, right, bottom, tone.fill);
            g.fill(right - 1, y + 1, right, bottom - 1, tone.sh);
        } else {
            // The first and last rails meet the beam without a gap. Branch sockets stay open on the right.
            int inner = x + VisualGeometry.BEAM_W;
            g.fill(x + 3, y, inner, bottom, tone.fill);
            g.fill(inner - 1, y, inner, bottom, tone.sh);
            for (int i = 0; i < card.rails.size(); i++) {
                int[] rail = card.rails.get(i);
                int top = i == 0 ? y : rail[0];
                int end = rail[0] + rail[1];
                int edge = end == bottom ? x + Math.min(103, card.w) : right;
                g.fill(x + 3, top, edge, end, tone.fill);
                if (end < bottom) {
                    g.fill(x + 3, top, edge, top + 1, tone.hi);
                    g.fill(edge - 1, top + 1, edge, end - 1, tone.sh);
                    g.fill(x + 3, end - 1, edge, end, VisualUiTheme.darken(tone.fill, 0.27f));
                }
            }
            right = x + Math.min(103, card.w);
        }
        g.fill(x, y, x + 3, bottom, tone.ink);
        g.fill(x, y, x + 3, y + 1, VisualUiTheme.lighten(tone.ink, 0.26f));
        g.fill(x + 3, y, x + card.w, y + 1, tone.hi);
        g.fill(x + 3, bottom - 1, right, bottom, VisualUiTheme.darken(tone.fill, 0.27f));
        VisualUiTheme.drawGlyph(g, card.glyph, x + 5, y + 3, INK);
    }

    private void drawFieldHit(GuiGraphicsExtractor g, Hit hit, boolean hovered, long now) {
        Node node = hit.nodeId == null ? null : document.findNode(hit.nodeId);
        boolean focused = edit != null && hit.nodeId != null && hit.nodeId.equals(edit.nodeId) && hit.path != null && hit.path.equals(edit.path)
                && (hit.kind.equals("text") || hit.kind.equals("selector"));
        switch (hit.kind) {
            case "badge" -> {
                g.fill(hit.x, hit.y, hit.x + hit.w, hit.y + hit.h, hit.color);
                g.fill(hit.x, hit.y, hit.x + hit.w, hit.y + 1, VisualUiTheme.lighten(hit.color, 0.25f));
                String text = clip(hit.label, hit.w - 2);
                g.text(font, text, hit.x + Math.max(1, (hit.w - font.width(text)) / 2), hit.y + (hit.h - 8) / 2, VisualUiTheme.INK_LIGHT, false);
            }
            case "condition" -> {
                VisualUiTheme.drawHexBox(g, hit.x, hit.y, hit.w, hit.h, hovered ? 0xFFEAFCF5 : 0xFFDFF2EA, 0xFF437E70, 0xFFF4FFFB);
                String value = hit.text == null || hit.text.isEmpty() ? hit.placeholder : hit.text;
                String text = VisualUiTheme.conditionLabel(font, value, hit.w - 12);
                g.text(font, text, hit.x + 6, hit.y + (hit.h - 8) / 2, 0xFF204E47, false);
            }
            case "text" -> {
                String value = focused ? edit.buffer : fieldValue(node, hit.path);
                boolean number = "amount".equals(hit.path) || "value".equals(hit.path) && node instanceof NativeTimed
                        || "interval".equals(hit.path) || "offset".equals(hit.path) || hit.path.endsWith(".amount");
                if (number) {
                    int rim = focused ? VisualUiTheme.FOCUS_ACCENT : hovered ? 0xFF6291B9 : VisualUiTheme.AE_SLOT_SH;
                    VisualUiTheme.drawGaugePill(g, hit.x, hit.y, hit.w, hit.h, VisualUiTheme.AE_SLOT_BG, rim, false);
                } else VisualUiTheme.drawAeFieldWell(g, hit.x, hit.y, hit.w, hit.h, hovered, focused, false);
                if (!focused && number && value != null && !value.isEmpty() && font.width(value) < hit.w - 4) {
                    g.text(font, value, hit.x + (hit.w - font.width(value) + 1) / 2, hit.y + (hit.h - 8) / 2, INK, false);
                } else drawFieldText(g, hit.x, hit.y, hit.w, hit.h, value, hit.placeholder, focused ? edit.cursor : -1);
            }
            case "selector" -> drawSelector(g, hit, node, hovered, focused, now);
            case "stepMinus", "stepPlus" -> {
                VisualUiTheme.drawAeButton(g, hit.x, hit.y, hit.w, hit.h, 0, true, hovered, false, false);
                String glyph = hit.kind.equals("stepMinus") ? "-" : "+";
                g.text(font, glyph, hit.x + (hit.w - font.width(glyph)) / 2, hit.y + (hit.h - 8) / 2, INK, false);
            }
            case "toggle" -> {
                boolean on = node != null && "true".equals(fieldValue(node, hit.path));
                if (on) {
                    VisualUiTheme.drawAeButton(g, hit.x, hit.y, hit.w, hit.h, hit.color, true, hovered, true, false);
                    g.fill(hit.x + 1, hit.y + 1, hit.x + hit.w - 1, hit.y + hit.h - 1, hit.color);
                    VisualUiTheme.outline(g, hit.x, hit.y, hit.w, hit.h, VisualUiTheme.darken(hit.color, 0.35f));
                } else {
                    VisualUiTheme.drawAeButton(g, hit.x, hit.y, hit.w, hit.h, 0, true, hovered, false, false);
                }
                String text = clip(hit.label, hit.w - 4);
                g.text(font, text, hit.x + Math.max(2, (hit.w - font.width(text)) / 2), hit.y + (hit.h - 8) / 2, on ? VisualUiTheme.INK_LIGHT : INK, false);
            }
            case "dropdown" -> {
                VisualUiTheme.drawAeFieldWell(g, hit.x, hit.y, hit.w, hit.h, hovered, false, true);
                String value = node == null ? "" : fieldValue(node, hit.path);
                String shown = value == null || value.isEmpty() ? hit.placeholder : value;
                String label = hit.label == null || hit.label.isEmpty() ? shown : hit.label + ": " + shown;
                if (font.width(label) > hit.w - 12) label = shown;
                g.text(font, clip(label, hit.w - 12), hit.x + 3, hit.y + (hit.h - 8) / 2, value == null || value.isEmpty() ? VisualUiTheme.INK_MUTED : INK, false);
            }
            case "search" -> {
                VisualUiTheme.drawAeButton(g, hit.x, hit.y, hit.w, hit.h, 0, !hit.protectedSlot, hovered, false, false);
                int ink = hit.protectedSlot ? VisualUiTheme.INK_MUTED : INK;
                if (hit.w < 20) {
                    VisualUiTheme.drawGlyph(g, "search", hit.x + 3, hit.y + 2, ink);
                    if (hovered) pendingTooltip = List.of(tr("search"));
                } else {
                    String label = clip(hit.label, hit.w - 4);
                    g.text(font, label, hit.x + Math.max(1, (hit.w - font.width(label)) / 2), hit.y + (hit.h - 8) / 2, ink, false);
                }
            }
            default -> { }
        }
    }

    private String fieldValue(Node node, String path) {
        if (node == null) return "";
        try { return document.fieldText(node, path); } catch (RuntimeException e) { return ""; }
    }

    private void drawFieldText(GuiGraphicsExtractor g, int x, int y, int w, int h, String value, String placeholder, int cursor) {
        value = value == null ? "" : value;
        String shown = value.isEmpty() ? (placeholder == null ? "" : placeholder) : value;
        int color = value.isEmpty() ? VisualUiTheme.INK_MUTED : INK;
        int textY = y + (h - 8) / 2;
        if (cursor < 0) {
            g.text(font, clip(shown, w - 6), x + 3, textY, color, false);
            return;
        }
        TextEdit active = condEditor != null ? exprEdit : edit;
        if (active != null && active.selectAll && !value.isEmpty()) {
            String selection = clip(value, w - 6);
            g.fill(x + 2, y + 2, x + 4 + font.width(selection), y + h - 2, 0xFFBAD6FA);
            g.text(font, selection, x + 3, textY, INK, false);
            return;
        }
        int pos = Math.clamp(cursor, 0, value.length());
        String left = font.plainSubstrByWidth(value.substring(0, pos), Math.max(0, w - 7), true);
        int width = font.width(left);
        String right = font.plainSubstrByWidth(value.substring(pos), Math.max(0, w - 7 - width));
        g.text(font, left + right, x + 3, textY, INK, false);
        g.fill(x + 3 + width, y + 2, x + 4 + width, y + h - 2, 0xFF315D99);
    }

    private void drawSelector(GuiGraphicsExtractor g, Hit hit, Node node, boolean hovered, boolean focused, long now) {
        drawItemField(g, hit, slotMetas.get(hit.arg), hovered, focused ? edit : null, now);
    }

    private void drawItemField(GuiGraphicsExtractor g, Hit hit, SlotMeta slot, boolean hot, TextEdit typing, long now) {
        VisualUiTheme.drawAeFieldWell(g, hit.x, hit.y, hit.w, hit.h, hot, typing != null, false);
        if (typing != null) {
            drawFieldText(g, hit.x, hit.y, hit.w, hit.h, typing.buffer, hit.placeholder, typing.cursor);
            return;
        }
        String value = hit.text;
        if (value == null || value.isEmpty()) value = slot != null ? slot.familyText : hit.placeholder;
        if (value == null) value = "";
        int pad = 3;
        if (slot != null && slot.family.previewable() && !slot.family.members().isEmpty()) {
            String member = memberFor(slot, now);
            if (member != null) {
                var stack = index.stack(member);
                if (stack != null && !stack.isEmpty()) {
                    VisualUiTheme.drawMiniItemSlot(g, stack, hit.x + 2, hit.y + (hit.h - 10) / 2);
                    pad = 15;
                    if (value.equals(member) || value.equals("minecraft::item/" + member)) {
                        String name = stack.getHoverName().getString();
                        if (font.width(name) <= hit.w - pad - 2) value = name;
                    }
                }
            }
        }
        int width = hit.w - pad - 2;
        g.text(font, VisualUiTheme.resourceLabel(font, value, width), hit.x + pad, hit.y + (hit.h - 8) / 2, INK, false);
    }

    private List<Component> slotTooltip(SlotMeta sm, long now) {
        var lines = new ArrayList<Component>();
        lines.add(Component.translatable("gui.ae2lpt.factory.visual.slot.title", sm.familyText));
        lines.add(Component.translatable("gui.ae2lpt.factory.visual.slot.status", tr("family_status." + sm.family.status())));
        if (!sm.family.members().isEmpty()) {
            String member = memberFor(sm, now);
            lines.add(Component.translatable("gui.ae2lpt.factory.visual.slot.current", String.valueOf(member)));
            lines.add(Component.translatable("gui.ae2lpt.factory.visual.slot.count", sm.family.members().size()));
            if (sm.family.members().size() > 1) lines.add(tr("slot.pause"));
            var entry = index.entry(member);
            if (entry != null) lines.add(Component.literal(entry.name()));
        }
        lines.add(tr(sm.accepts ? "slot.drop_hint" : "slot.protected"));
        return lines;
    }

    private Hit exprHitAt(double vx, double vy) {
        Hit top = hitAt(exprTopHits, vx, vy);
        if (top != null) return top;
        Hit palette = hitAt(exprPaletteHits, vx, vy);
        if (palette != null) return palette;
        if (vx < exprTreeX || vx >= exprTreeX + exprTreeW || vy < exprTreeY || vy >= exprTreeY + exprTreeH) return null;
        for (Hit hit : exprTreeHits) if (!hit.kind.equals("expr_node") && hit.contains(vx, vy)) return hit;
        for (Hit hit : exprTreeHits) if (hit.kind.equals("expr_node") && hit.contains(vx, vy)) return hit;
        return null;
    }

    private boolean exprClickMatchesEdit(Hit hit) {
        if (exprEdit == null || hit == null || !exprEdit.expression()) return false;
        if (hit.kind.equals("expr_leaf_field")) return hit.path.equals(exprEdit.exprPath) && "text".equals(exprEdit.exprField);
        if (hit.kind.equals("expr_text")) return hit.path.equals(exprEdit.exprPath) && hit.arg.equals(exprEdit.exprField);
        return false;
    }

    private static boolean operandField(Hit hit) {
        return hit != null && (hit.kind.equals("expr_text") || hit.kind.equals("expr_leaf_field"));
    }

    private static boolean operand(Hit hit) {
        return operandField(hit) || hit != null && (hit.kind.equals("expr_node") || hit.kind.equals("expr_slot_preview"));
    }

    private void editOperand(Hit hit) {
        if (!condEditor.select(hit.path)) return;
        exprOverview = false;
        layoutDirty = true;
        if (!operandField(hit)) {
            for (Hit field : exprTreeHits) {
                if (operandField(field) && hit.path.equals(field.path)) { hit = field; break; }
            }
        }
        if (!operandField(hit)) return;
        exprEdit = new TextEdit();
        exprEdit.nodeId = condEditor.nodeId();
        exprEdit.path = condEditor.fieldPath();
        exprEdit.exprPath = hit.path;
        exprEdit.exprField = hit.kind.equals("expr_leaf_field") ? "text" : hit.arg;
        ConditionExpr.Node node = ConditionExpr.at(condEditor.root(), hit.path);
        exprEdit.buffer = hit.kind.equals("expr_leaf_field")
                ? (node instanceof ConditionExpr.SelectorLeaf leaf
                    ? (leaf.rawText == null || leaf.rawText.isBlank() ? leaf.text : leaf.rawText) : "")
                : exprFieldValue(node, hit.arg);
        exprEdit.cursor = exprEdit.buffer.length();
        exprEdit.selectAll = true;
    }

    private void releaseOperand(double vx, double vy) {
        ensureLayout();
        Hit hit = exprHitAt(vx, vy);
        String from = operandGesture.id(), to = operand(hit) ? hit.path : null;
        switch (operandGesture.release(vx, vy, to)) {
            case TOGGLE -> {
                exprOverview = !exprOverview && from.equals(condEditor.selectedPath());
                condEditor.select(exprOverview ? "root" : from);
                layoutDirty = true;
            }
            case EDIT -> editOperand(hit);
            case DROP -> {
                if (condEditor.swap(from, to)) {
                    exprOverview = false;
                    layoutDirty = true;
                    setStatus("block-moved", false, "Moved block");
                }
            }
            case NONE -> { }
        }
        ensureLayout();
    }

    private void drawOperandDrag(GuiGraphicsExtractor g, float vx, float vy) {
        if (!operandGesture.held()) return;
        String from = operandGesture.id();
        var a = exprBounds.get(from);
        if (a != null) VisualUiTheme.outline(g, a.x(), a.y(), a.w(), a.h(), 0xFFFFDC79);
        Hit hit = exprHitAt(vx, vy);
        boolean swap = operand(hit) && condEditor.canSwap(from, hit.path);
        if (operandGesture.dragging() && swap) {
            var b = exprBounds.get(hit.path);
            if (b != null) VisualUiTheme.drawReorderTarget(g, b.x(), b.y(), b.w(), b.h(), Drop.SWAP);
        }
        pendingTooltip = List.of(Component.translatable("gui.ae2lpt.factory.quick."
                + (!operandGesture.dragging() ? "move.operand" : swap ? "move.swap" : "move.cancel")));
    }

    private void handleExpressionClick(double vx, double vy, int button) {
        if (condEditor == null) return;
        Hit hit = exprHitAt(vx, vy);
        if (button != 0) return;
        if (exprEdit != null && exprClickMatchesEdit(hit)) {
            exprEdit.selectAll = false;
            exprEdit.cursor = exprEdit.buffer.length();
            return;
        }
        if (exprEdit != null && !commitExprEdit()) return;
        hit = exprHitAt(vx, vy);
        if (operand(hit)) {
            operandGesture.press(hit.path, vx, vy);
            return;
        }
        operandGesture.cancel();
        if (hit == null) {
            if (vx >= exprTreeX && vx < exprTreeX + exprTreeW && vy >= exprTreeY && vy < exprTreeY + exprTreeH) {
                exprOverview = true;
                condEditor.select("root");
                layoutDirty = true;
            }
            return;
        }
        exprOverview = false;
        switch (hit.kind) {
            case "expr_top" -> {
                switch (hit.arg) {
                    case "confirm" -> expressionConfirm();
                    case "cancel" -> expressionCancel();
                    case "undo" -> expressionUndo();
                    case "redo" -> expressionRedo();
                    default -> { }
                }
            }
            case "expr_palette" -> {
                exprDragType = hit.arg; exprDragStartX = (int) vx; exprDragStartY = (int) vy; exprDragVX = (int) vx; exprDragVY = (int) vy; exprDragging = false;
            }
            case "expr_action" -> {
                if (hit.path != null) condEditor.select(hit.path);
                switch (hit.arg) {
                    case "unwrap" -> expressionUnwrap();
                    case "delete" -> expressionDelete();
                    case "add_exclusion" -> expressionAddExclusion();
                    case "cycle_op" -> expressionCycleOperator();
                    case "toggle_overall" -> expressionToggleOverall();
                    case "toggle_bool" -> expressionToggleBool();
                    default -> { }
                }
            }
            case "expr_search" -> {
                if (hit.protectedSlot) { setStatus("drop-protected", true, "Drop rejected: protected selector field: %s", hit.arg); return; }
                openSearch(hit.arg);
            }
            default -> { }
        }
    }

    private boolean commitExprEdit() {
        if (exprEdit == null) return true;
        TextEdit current = exprEdit; exprEdit = null;
        if (condEditor == null || !current.expression()) { layoutDirty = true; ensureLayout(); return true; }
        try {
            boolean changed = condEditor.setField(current.exprPath, current.exprField, current.buffer);
            if (changed) setStatus("expression-updated", false, "Condition field updated");
            layoutDirty = true; ensureLayout();
            return true;
        } catch (RuntimeException e) {
            setStatus("expression-rejected", true, "Condition edit rejected: %s", e.getMessage());
            layoutDirty = true; ensureLayout();
            return false;
        }
    }

    private void insertExprEditText(String text) {
        if (exprEdit == null || text == null || text.isEmpty()) return;
        String clean = text.replace("\r", "").replace("\n", "").replace("\t", " ");
        if (clean.isEmpty()) return;
        if (exprEdit.selectAll) { exprEdit.buffer = ""; exprEdit.cursor = 0; exprEdit.selectAll = false; }
        int room = 4096 - exprEdit.buffer.length();
        if (room <= 0) return;
        if (clean.length() > room) clean = clean.substring(0, room);
        exprEdit.buffer = exprEdit.buffer.substring(0, exprEdit.cursor) + clean + exprEdit.buffer.substring(exprEdit.cursor);
        exprEdit.cursor += clean.length();
    }

    private Hit exprDropTarget(double vx, double vy, String type) {
        if (condEditor == null || type == null || vx < exprTreeX || vx >= exprTreeX + exprTreeW || vy < exprTreeY || vy >= exprTreeY + exprTreeH) return null;
        Hit candidate = null;
        for (Hit hit : exprTreeHits) {
            if ((hit.kind.equals("expr_leaf_field") || hit.kind.equals("expr_text") || hit.kind.equals("expr_slot_preview")) && hit.contains(vx, vy) && hit.path != null) { candidate = hit; break; }
        }
        if (candidate == null) for (Hit hit : exprTreeHits) if (hit.kind.equals("expr_node") && hit.contains(vx, vy)) { candidate = hit; break; }
        if (candidate == null) return null;
        // Resolve field hits to their owning expression node path, then check the same legality as applyPalette.
        ConditionExpr.Node node = ConditionExpr.at(condEditor.root(), candidate.path);
        if (node == null) return null;
        if (!condEditor.canApplyPaletteTo(node.path, type)) return null;
        var copy = new Hit(candidate.kind, candidate.x, candidate.y, candidate.w, candidate.h); copy.path = node.path; copy.arg = candidate.arg; copy.nodeId = candidate.nodeId; return copy;
    }

    private VisualGeometry.Rect exprSubtreeBounds(String path) {
        return exprBounds.get(path);
    }

    private void releaseExprPaletteDrag(double vx, double vy) {
        if (exprDragType == null || condEditor == null) { exprDragType = null; exprDragging = false; return; }
        String type = exprDragType; exprDragType = null; boolean dragged = exprDragging; exprDragging = false;
        if (dragged) {
            Hit target = exprDropTarget(vx, vy, type);
            if (target == null || target.path == null) { setStatus("illegal-placement", true, "Block placement is not legal here"); layoutDirty = true; ensureLayout(); return; }
            if (!condEditor.select(target.path)) { setStatus("illegal-placement", true, "Block placement is not legal here"); return; }
        }
        // A palette drag drop and a palette click use the same editor mutation path (insert/replace/wrap by slot type).
        expressionPaletteClick(type);
    }

    private void drawDragGhost(GuiGraphicsExtractor g) {
        String label = dragLabel(drag.type);
        int w = font.width(label) + 12;
        int x = Math.min(VW - w - 2, drag.vx + 6), y = Math.max(2, Math.min(VH - 18, drag.vy + 4));
        drawPanel(g, x, y, w, 15, LIGHT);
        g.text(font, label, x + 6, y + 4, INK, false);
    }

    private void drawContext(GuiGraphicsExtractor g, float vx, float vy) {
        if (context == null) return;
        drawPanel(g, context.x, context.y, context.w, context.h, PANEL);
        for (Hit hit : contextHits) {
            boolean hovered = hit.contains(vx, vy);
            drawButton(g, hit.x, hit.y, hit.w, hit.h, hit.label, hit.enabled, hovered, 0);
        }
    }

    private void drawModal(GuiGraphicsExtractor g, float vx, float vy) {
        g.fill(0, 0, VW, VH, 0x99000000);
        drawPanel(g, modalX, modalY, modalW, modalH, PANEL);
        g.text(font, ts("picker_title"), modalX + 8, modalY + 7, INK, false);
        // Search field.
        int sx = modalX + 8, sy = modalY + 22, sw = modalW - 16, sh = 16;
        boolean focused = true;
        drawRecess(g, sx, sy, sw, sh, focused, true);
        if (searchQuery.isEmpty()) g.text(font, ts("picker_search_hint"), sx + 3, sy + 4, 0xFF6C7086, false);
        else {
            String shown = clip(searchQuery, sw - 6);
            g.text(font, shown, sx + 3, sy + 4, INK, false);
            int cx = sx + 3 + Math.min(sw - 6, font.width(clip(searchQuery.substring(0, Math.max(0, Math.min(searchCursor, searchQuery.length()))), sw - 6)));
            g.fill(cx, sy + 3, cx + 1, sy + sh - 3, INK);
        }
        int listY = modalY + 42;
        if (modalResults.isEmpty()) {
            String empty = clip(ts("picker_empty"), modalW - 20);
            int lines = 0;
            for (String line : wrap(ts("picker_empty"), modalW - 30)) { g.text(font, line, modalX + 15, listY + 42 + lines * 11, 0xFF555A70, false); lines++; }
        } else {
            for (Hit hit : modalHits) {
                if (!hit.kind.equals("modalRow")) continue;
                int rowIndex = Integer.parseInt(hit.arg);
                if (rowIndex >= modalResults.size()) continue;
                var entry = modalResults.get(rowIndex);
                boolean hovered = hit.contains(vx, vy);
                g.fill(hit.x, hit.y, hit.x + hit.w, hit.y + hit.h, hovered ? 0xFFFFFFFF : LIGHT);
                g.fill(hit.x, hit.y, hit.x + hit.w, hit.y + 1, hovered ? SELECT : MID);
                var stack = index.stack(entry.id());
                if (!stack.isEmpty()) VisualUiTheme.drawMiniItemSlot(g, stack, hit.x + 3, hit.y + 3);
                g.text(font, clip(entry.id(), hit.w - 148), hit.x + 18, hit.y + 5, INK, false);
                g.text(font, clip(entry.name(), 122), hit.x + hit.w - 126, hit.y + 5, VisualUiTheme.INK_MUTED, false);
            }
        }
        g.text(font, ts("picker_hint"), modalX + 8, modalY + modalH - 16, 0xFF555A70, false);
        for (Hit hit : modalHits) {
            if (hit.kind.equals("modalClose")) drawButton(g, hit.x, hit.y, hit.w, hit.h, hit.label, true, hit.contains(vx, vy), 0);
        }
    }

    private static int lighten(int color, float amount) {
        int r = (int) (((color >> 16) & 0xFF) + (255 - ((color >> 16) & 0xFF)) * amount);
        int g = (int) (((color >> 8) & 0xFF) + (255 - ((color >> 8) & 0xFF)) * amount);
        int b = (int) ((color & 0xFF) + (255 - (color & 0xFF)) * amount);
        return 0xFF000000 | (Math.min(255, r) << 16) | (Math.min(255, g) << 8) | Math.min(255, b);
    }

    /* =====================================================================
       Condition block builder layout / rendering
       ===================================================================== */

    private static VisualUiTheme.BlockTone exprTone(ConditionExpr.Node node) {
        if (node instanceof ConditionExpr.SelectorLeaf || node instanceof ConditionExpr.SelectorUnion || node instanceof ConditionExpr.SelectorDifference
                || node instanceof ConditionExpr.SelectorMany || node instanceof ConditionExpr.SelectorGroup) return VisualUiTheme.TONE_TARGET;
        if (node instanceof ConditionExpr.Count || node instanceof ConditionExpr.SfmCompare) return VisualUiTheme.TONE_TARGET;
        if (node instanceof ConditionExpr.BoolOr || node instanceof ConditionExpr.BoolAnd || node instanceof ConditionExpr.BoolNot || node instanceof ConditionExpr.BoolGroup) return VisualUiTheme.TONE_SETUP;
        if (node instanceof ConditionExpr.Compare) return VisualUiTheme.TONE_LOGIC;
        if (node instanceof ConditionExpr.BoolLiteral) return VisualUiTheme.TONE_LOGIC;
        if (node instanceof ConditionExpr.NumberLiteral) return VisualUiTheme.TONE_TIMING;
        return VisualUiTheme.TONE_NEUTRAL;
    }

    private static int exprColor(ConditionExpr.Node node) {
        return exprTone(node).ink;
    }

    /** Bounds include both shoulders and the bottom lip. Paint parents first so child sockets stay inset. */
    private void drawExprStructuredFrames(GuiGraphicsExtractor g) {
        for (var entry : exprBounds.entrySet()) {
            var b = entry.getValue();
            if (b.bottom() < exprTreeY || b.y() >= exprTreeY + exprTreeH) continue;
            ConditionExpr.Node node = ConditionExpr.at(condEditor.root(), entry.getKey());
            if (node == null) continue;
            var tone = exprTone(node);
            boolean selected = !exprOverview && entry.getKey().equals(condEditor.selectedPath());
            int edge = selected ? SELECT : tone.ink;
            int face = selected ? VisualUiTheme.mix(tone.fill, VisualUiTheme.AE_SELECTION, 0.36f) : tone.fill;
            int x = b.x(), y = b.y(), w = b.w(), h = b.h();
            if (node instanceof ConditionExpr.Hole) {
                switch (VisualGeometry.slotShape(node)) {
                    case HEX_LOGIC -> VisualUiTheme.drawHexBox(g, x, y, w, h, WORK, selected ? SELECT : 0xFF8389A0, 0xFF3E4356);
                    case ROUND_GAUGE -> VisualUiTheme.drawGaugePill(g, x, y, w, h, WORK, selected ? SELECT : EVENT, false);
                    default -> VisualUiTheme.drawResourceGroove(g, x, y, w, h, WORK, RESOURCE, selected);
                }
            } else if (node instanceof ConditionExpr.BoolLiteral) {
                VisualUiTheme.drawHexBox(g, x, y, w, h, face, edge, tone.hi);
            } else if (node instanceof ConditionExpr.NumberLiteral) {
                VisualUiTheme.drawGaugePill(g, x, y, w, h, face, edge, false);
            } else if (node instanceof ConditionExpr.SelectorLeaf) {
                VisualUiTheme.drawResourceGroove(g, x, y, w, h, face, edge, selected);
            } else {
                g.fill(x + 1, y, x + w - 1, y + h, edge);
                g.fill(x, y + 1, x + w, y + h - 1, edge);
                g.fill(x + 3, y + 1, x + w - 1, y + h - 1, face);
                g.fill(x + 3, y + 1, x + w - 2, y + 2, tone.hi);
                g.fill(x + 3, y + h - 2, x + w - 1, y + h - 1, tone.sh);
                g.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, tone.sh);
            }
        }
    }

    private ExprRow addExprRow(int x, int y, int w, int h, int color, String path, String label, boolean selected, boolean nodeHit) {
        var row = new ExprRow(); row.x = x; row.y = y; row.w = w; row.h = h; row.color = color; row.path = path; row.label = label == null ? "" : label; row.selected = selected;
        exprRows.add(row);
        if (nodeHit) { var hit = new Hit("expr_node", x, y, w, h); hit.path = path; exprTreeHits.add(hit); }
        return row;
    }

    private Hit addExprHit(List<Hit> list, String kind, String path, String arg, int x, int y, int w, int h, String label) {
        var hit = new Hit(kind, x, y, w, h); hit.path = path; hit.arg = arg; hit.label = label; hit.nodeId = condEditor == null ? null : condEditor.nodeId(); list.add(hit); return hit;
    }

    private void layoutExpression() {
        if (condEditor == null) return;
        exprTopHits.clear(); exprPaletteHits.clear(); exprTreeHits.clear(); exprRows.clear(); exprBounds.clear(); exprChrome.clear(); exprSlots.clear();
        exprX = 4; exprY = 24; exprW = panelWidth - 8; exprH = 200;
        var helpLines = wrap(ts("expr.help"), exprW - 12);
        if (helpLines.size() > 2) helpLines = helpLines.subList(0, 2);
        int helpHeight = helpLines.size() * 10 + 2;
        exprTreeX = exprX + 106; exprTreeY = exprY + 38; exprTreeW = exprW - 110; exprTreeH = exprH - 42 - helpHeight;
        chromeText(exprChrome, exprX + 6, exprY + 5, ts("expr.title"), INK, false);
        for (int hi = 0; hi < helpLines.size(); hi++) chromeText(exprChrome, exprX + 6, exprY + exprH - (helpLines.size() - hi) * 10 - 2, helpLines.get(hi), VisualUiTheme.INK_MUTED, false);
        // Header buttons: confirm/cancel and local undo/redo.
        String[][] tops = { { "confirm", ts("expr.confirm") }, { "cancel", ts("expr.cancel") }, { "redo", ts("redo") }, { "undo", ts("undo") } };
        int tx = exprX + exprW - 4;
        for (String[] top : tops) {
            int w = Math.max(20, font.width(top[1]) + 8);
            tx -= w;
            boolean enabled = switch (top[0]) { case "undo" -> condEditor.canUndo(); case "redo" -> condEditor.canRedo(); default -> true; };
            var hit = addButton(exprTopHits, "expr_top", top[0], tx, exprY + 4, w, 15, top[1], enabled);
            if (top[0].equals("confirm")) hit.color = 1;
            else if (top[0].equals("cancel")) hit.color = 2;
            tx -= 2;
        }
        // Selected-block action strip.
        int ax = exprX + 5, ay = exprY + 22;
        ConditionExpr.Node selectedNode = condEditor.selected();
        if (condEditor.canUnwrap()) ax = exprActionButton(ax, ay, "unwrap", ts("expr.action.unwrap"));
        if (selectedNode != null && !condEditor.selectedPath().equals("root")) ax = exprActionButton(ax, ay, "delete", ts("expr.action.delete"));
        if (selectedNode instanceof ConditionExpr.SelectorMany || ConditionExpr.parentOf(condEditor.root(), condEditor.selectedPath()) instanceof ConditionExpr.SelectorMany
                || (selectedNode != null && selectedNode.isSelector() && !(selectedNode instanceof ConditionExpr.SelectorMany))) ax = exprActionButton(ax, ay, "add_exclusion", ts("expr.action.exclude"));
        if (selectedNode instanceof ConditionExpr.Compare || selectedNode instanceof ConditionExpr.SfmCompare) ax = exprActionButton(ax, ay, "cycle_op", ts("expr.action.cycle_op"));
        if (selectedNode instanceof ConditionExpr.SfmCompare) ax = exprActionButton(ax, ay, "toggle_overall", ts("expr.action.overall"));
        if (selectedNode instanceof ConditionExpr.BoolLiteral) ax = exprActionButton(ax, ay, "toggle_bool", ts("expr.action.toggle"));
        // Describe the selected operator without exposing internal paths such as root.left.
        if (selectedNode != null && !(selectedNode instanceof ConditionExpr.Hole)) {
            String kind = selectedNode instanceof ConditionExpr.BoolLiteral lit ? (lit.value ? "true" : "false") : selectedNode.type();
            String name = ts("expr.block." + kind);
            int right = exprX + exprW - 6;
            if (right - ax > font.width(name) + 8) chromeText(exprChrome, right - font.width(name), ay + 3, name, 0xFF555A70, false);
        }

        // Palette (left column).
        int py = exprTreeY;
        if (condEditor.dialect() == Dialect.SFM) {
            py = addExprPaletteCategory("expr.cat.logic", FLOW, new String[] { "or", "and", "not", "group", "true", "false" }, py);
            py = addExprPaletteCategory("expr.cat.compare", EVENT, new String[] { "sfm_compare" }, py);
            py = addExprPaletteCategory("expr.cat.selector", RESOURCE, new String[] { "union", "difference", "exclusions", "leaf" }, py);
        } else {
            py = addExprPaletteCategory("expr.cat.logic", FLOW, new String[] { "or", "and", "not", "group", "true", "false" }, py);
            py = addExprPaletteCategory("expr.cat.count", EVENT, new String[] { "compare", "number", "has", "tag_has", "has_in" }, py);
            py = addExprPaletteCategory("expr.cat.selector", RESOURCE, new String[] { "union", "difference", "exclusions", "leaf" }, py);
        }
        var treeBg = new Chrome(); treeBg.bar = true; treeBg.x = exprTreeX; treeBg.y = exprTreeY; treeBg.w = exprTreeW; treeBg.h = exprTreeH; treeBg.color = WORK_EDGE; exprChrome.add(treeBg);
        int contentEnd = layoutExprNode(condEditor.root(), 0, exprTreeY + 3 - exprScroll, exprTreeX + 3, exprTreeW - 12);
        int totalEnd = contentEnd + exprScroll;
        exprMaxScroll = Math.max(0, totalEnd - (exprTreeY + exprTreeH - 4));
        if (exprScroll > exprMaxScroll) { exprScroll = exprMaxScroll; layoutExpression(); }
    }

    private int exprActionButton(int x, int y, String action, String label) {
        int w = Math.max(20, font.width(label) + 8);
        addButton(exprTopHits, "expr_action", action, x, y, w, 14, label, true);
        return x + w + 2;
    }

    private int addExprPaletteCategory(String headerKey, int color, String[] types, int py) {
        var header = new Chrome(); header.bar = true; header.x = exprX + 4; header.y = py; header.w = 98; header.h = 10; header.color = VisualUiTheme.AE_TRAY; exprChrome.add(header);
        var headerEdge = new Chrome(); headerEdge.bar = true; headerEdge.x = exprX + 4; headerEdge.y = py; headerEdge.w = 3; headerEdge.h = 10; headerEdge.color = color; exprChrome.add(headerEdge);
        chromeText(exprChrome, exprX + 10, py + 1, ts(headerKey), INK, false);
        py += 11;
        for (int i = 0; i < types.length; i++) {
            int col = i % 2, row = i / 2;
            var hit = new Hit("expr_palette", exprX + 4 + col * 50, py + row * 13, 48, 13);
            hit.arg = types[i]; hit.label = ts("expr.block." + types[i]); hit.color = color;
            hit.tooltip = tr("expr.hint." + types[i]); exprPaletteHits.add(hit);
        }
        return py + ((types.length + 1) / 2) * 13 + 2;
    }

    private int layoutExprNode(ConditionExpr.Node node, int depth, int y, int xBase, int wBase) {
        if (node == null || condEditor == null) return y;
        String docNode = condEditor.nodeId(), condPath = condEditor.fieldPath();
        int level = Math.min(depth, 6);
        int x = xBase + level * 7, w = wBase - level * 11;
        exprBounds.put(node.path, null);
        int next = layoutExprContents(node, depth, y, xBase, wBase, x, w, docNode, condPath);
        if (!VisualGeometry.childPaths(node).isEmpty()) next += 4;
        exprBounds.put(node.path, new VisualGeometry.Rect(x, y, w, next - y - 2));
        return next;
    }

    private int layoutExprContents(ConditionExpr.Node node, int depth, int y, int xBase, int wBase, int x, int w,
            String docNode, String condPath) {
        boolean selected = !exprOverview && node.path.equals(condEditor.selectedPath());
        int color = exprColor(node);
        if (node instanceof ConditionExpr.SelectorLeaf leaf) {
            SlotMeta meta = makeConditionSlot(docNode, condPath, node, x + 2, y, w - 4, 14);
            int h = 14; meta.h = h;
            exprSlots.put(meta.key, meta);
            addExprRow(x, y, w, h, color, node.path, "", selected, true);
            String searchLabel = ts("search");
            int searchW = w < 135 ? 15 : Math.min(40, Math.max(24, font.width(searchLabel) + 6));
            int fieldX = x + 2, fieldW = w - 4 - searchW - 2;
            meta.x = fieldX; meta.w = fieldW;
            var field = addExprHit(exprTreeHits, "expr_leaf_field", node.path, meta.key, fieldX, y, fieldW, h, "");
            field.text = meta.display; field.placeholder = meta.canonical; field.protectedSlot = !meta.accepts; field.nodeId = docNode;
            var search = addExprHit(exprTreeHits, "expr_search", node.path, meta.key, fieldX + fieldW + 2, y + (h - 14) / 2, searchW, 14, searchLabel);
            search.protectedSlot = !meta.accepts;
            return y + h + 2;
        }
        if (node.isSelector()) {
            String rendered = ConditionExpr.renderSelector(node, false);
            String canonical; try { canonical = ConditionExpr.canonicalSelector(node); } catch (RuntimeException e) { canonical = rendered; }
            int h = index.resolve(canonical).members().isEmpty() ? 14 : 28;
            SlotMeta meta = makeConditionSlot(docNode, condPath, node, x + 2, y, w - 4, h);
            exprSlots.put(meta.key, meta);
            addExprRow(x, y, w, h, color, node.path, ts("expr.block." + node.type()), selected, true);
            addExprHit(exprTreeHits, "expr_slot_preview", node.path, meta.key, x + 2, y, w - 4, h, "");
            y += h + 2;
            if (node instanceof ConditionExpr.SelectorUnion n) { y = layoutExprNode(n.left, depth + 1, y, xBase, wBase); y = layoutExprNode(n.right, depth + 1, y, xBase, wBase); }
            else if (node instanceof ConditionExpr.SelectorDifference n) { y = layoutExprNode(n.left, depth + 1, y, xBase, wBase); y = layoutExprNode(n.right, depth + 1, y, xBase, wBase); }
            else if (node instanceof ConditionExpr.SelectorGroup n) y = layoutExprNode(n.child, depth + 1, y, xBase, wBase);
            else if (node instanceof ConditionExpr.SelectorMany n) for (var c : n.children) y = layoutExprNode(c, depth + 1, y, xBase, wBase);
            return y;
        }
        if (node instanceof ConditionExpr.Hole hole) {
            addExprRow(x, y, w, 15, MID, node.path, "? " + ts("expr.hole." + hole.holeKind.name().toLowerCase(Locale.ROOT)), selected, true);
            return y + 17;
        }
        if (node instanceof ConditionExpr.BoolLiteral bool) {
            addExprRow(x, y, w, 15, color, node.path, ts(bool.value ? "expr.block.true" : "expr.block.false"), selected, true);
            return y + 17;
        }
        if (node instanceof ConditionExpr.NumberLiteral number) {
            String label = ts("expr.block.number");
            addExprRow(x, y, w, 16, color, node.path, "", selected, false);
            int lw = Math.max(26, font.width(label) + 10);
            var head = addExprHit(exprTreeHits, "expr_node", node.path, "", x, y, lw, 16, ""); head.label = label;
            addExprHit(exprTreeHits, "expr_text", node.path, "value", x + lw + 2, y + 1, Math.max(24, w - lw - 5), 14, ts("expr.field.number"));
            return y + 18;
        }
        if (node instanceof ConditionExpr.BoolOr || node instanceof ConditionExpr.BoolAnd || node instanceof ConditionExpr.BoolNot || node instanceof ConditionExpr.BoolGroup
                || node instanceof ConditionExpr.Compare || node instanceof ConditionExpr.Count || node instanceof ConditionExpr.SfmCompare) {
            String label = ts("expr.block." + node.type());
            if (node instanceof ConditionExpr.Compare cmp && cmp.left instanceof ConditionExpr.Count
                    && cmp.right instanceof ConditionExpr.NumberLiteral && w >= 168) {
                int opW = Math.max(24, font.width(cmp.op.symbol) + 13);
                int numW = Math.clamp(font.width(exprFieldValue(cmp.right, "value")) + 10, 32, 54);
                int countW = w - numW - opW - 15;
                int end = layoutExprNode(cmp.left, 0, y + 4, x + 6, countW);
                int center = y + (end - y) / 2;
                int opX = x + 8 + countW;
                addExprHit(exprTreeHits, "expr_action", node.path, "cycle_op", opX, center - 7, opW, 14, cmp.op.symbol);
                int nx = opX + opW + 2;
                exprBounds.put(cmp.right.path, new VisualGeometry.Rect(nx, center - 8, numW, 16));
                addExprRow(nx, center - 8, numW, 16, EVENT, cmp.right.path, "", false, true);
                addExprHit(exprTreeHits, "expr_text", cmp.right.path, "value", nx + 2, center - 6, numW - 4, 12, ts("expr.field.number"));
                addExprRow(x, y, w, end - y, color, node.path, "", selected, true);
                return end;
            }
            int headerH = 15;
            addExprRow(x, y, w, headerH, color, node.path, label, selected, true);
            int cy = y + headerH + 2;
            if (node instanceof ConditionExpr.Compare cmp) {
                String op = cmp.op.symbol; int bw = Math.max(24, font.width(op) + 13);
                var opHit = addExprHit(exprTreeHits, "expr_action", node.path, "cycle_op", x + w - bw - 4, y + 2, bw, 13, op);
                opHit.label = op;
                y = layoutExprNode(cmp.left, depth + 1, cy, xBase, wBase);
                return layoutExprNode(cmp.right, depth + 1, y, xBase, wBase);
            } else if (node instanceof ConditionExpr.Count count) {
                if (count.countKind != ConditionExpr.CountKind.HAS_ANY) {
                    int field = x + 12 + font.width(label);
                    if (w - (field - x) >= 50) {
                        addExprHit(exprTreeHits, "expr_text", node.path, "tag", field, y + 2, x + w - field - 4, 13, ts("hint_dest"));
                        y = cy;
                    } else {
                        addExprHit(exprTreeHits, "expr_text", node.path, "tag", x + 6, cy, w - 10, 14, ts("hint_dest"));
                        y = cy + 16;
                    }
                } else y = cy;
                return layoutExprNode(count.resource, depth + 1, y, xBase, wBase);
            } else if (node instanceof ConditionExpr.SfmCompare cmp) {
                String opToken = cmp.keywordStyle ? cmp.op.keyword : cmp.op.symbol;
                String overallLabel = ts("expr.action.overall");
                int overallW = Math.max(28, font.width(overallLabel) + 8), opW = Math.max(22, font.width(opToken) + 8), qtyW = 28;
                int innerW = w - 6; int labelW = Math.max(24, innerW - overallW - opW - qtyW - 8);
                addExprRow(x + 3, cy, w - 6, 16, color, node.path, "", false, false);
                int fx = x + 5;
                addExprHit(exprTreeHits, "expr_text", node.path, "label", fx, cy + 1, labelW, 14, ts("expr.field.label"));
                fx += labelW + 2;
                addExprHit(exprTreeHits, "expr_text", node.path, "quantity", fx, cy + 1, qtyW, 14, ts("expr.field.quantity"));
                fx += qtyW + 2;
                var opHit = addExprHit(exprTreeHits, "expr_action", node.path, "cycle_op", fx, cy + 1, opW, 14, opToken); opHit.label = opToken;
                fx += opW + 2;
                var ov = addExprHit(exprTreeHits, "expr_action", node.path, "toggle_overall", fx, cy + 1, Math.max(22, x + w - fx - 2), 14, overallLabel); ov.active = cmp.overall;
                return layoutExprNode(cmp.resource, depth + 1, cy + 18, xBase, wBase);
            } else if (node instanceof ConditionExpr.BoolOr n) {
                y = layoutExprNode(n.left, depth + 1, cy, xBase, wBase); return layoutExprNode(n.right, depth + 1, y, xBase, wBase);
            } else if (node instanceof ConditionExpr.BoolAnd n) {
                y = layoutExprNode(n.left, depth + 1, cy, xBase, wBase); return layoutExprNode(n.right, depth + 1, y, xBase, wBase);
            } else if (node instanceof ConditionExpr.BoolNot n) return layoutExprNode(n.child, depth + 1, cy, xBase, wBase);
            else if (node instanceof ConditionExpr.BoolGroup n) return layoutExprNode(n.child, depth + 1, cy, xBase, wBase);
        }
        addExprRow(x, y, w, 15, color, node.path, node.type(), selected, true);
        return y + 17;
    }

    private String exprFieldValue(ConditionExpr.Node node, String field) {
        if (node instanceof ConditionExpr.NumberLiteral n) return n.raw;
        if (node instanceof ConditionExpr.Count n) return n.deviceTag == null ? "" : n.deviceTag;
        if (node instanceof ConditionExpr.SfmCompare n) return switch (field) {
            case "label" -> n.labelQuoted ? "\"" + n.label + "\"" : n.label;
            case "quantity" -> n.quantity;
            default -> "";
        };
        if (node instanceof ConditionExpr.SelectorLeaf n) return n.rawText == null || n.rawText.isBlank() ? n.text : n.rawText;
        return "";
    }

    private boolean exprEditMatches(Hit hit) {
        if (exprEdit == null || !exprEdit.expression() || exprEdit.exprPath == null || !exprEdit.exprPath.equals(hit.path)) return false;
        if (hit.kind.equals("expr_leaf_field")) return "text".equals(exprEdit.exprField);
        return hit.kind.equals("expr_text") && exprEdit.exprField != null && exprEdit.exprField.equals(hit.arg);
    }

    private void drawExpressionEditor(GuiGraphicsExtractor g, float vx, float vy, long now) {
        if (condEditor == null) return;
        VisualUiTheme.drawAePanel(g, exprX, exprY, exprW, exprH, VisualUiTheme.AE_PANEL);
        for (Chrome c : exprChrome) {
            if (c.bar) {
                if (c.x == exprTreeX && c.y == exprTreeY && c.w == exprTreeW && c.h == exprTreeH) {
                    VisualUiTheme.drawAeWell(g, c.x, c.y, c.w, c.h, WORK);
                    VisualUiTheme.drawCanvasGrid(g, c.x + 1, c.y + 1, c.w - 2, c.h - 2);
                } else {
                    g.fill(c.x, c.y, c.x + c.w, c.y + c.h, c.color);
                }
            } else g.text(font, c.text, c.x, c.y, c.textColor, c.shadow);
        }
        for (Hit hit : exprTopHits) drawButton(g, hit.x, hit.y, hit.w, hit.h, hit.label, hit.enabled, hit.contains(vx, vy), hit.color);
        for (Hit hit : exprPaletteHits) {
            boolean hovered = hit.contains(vx, vy);
            VisualUiTheme.drawAeButton(g, hit.x, hit.y, hit.w, hit.h, hit.color, true, hovered, false, false);
            g.text(font, clip(hit.label, hit.w - 6), hit.x + 4, hit.y + 2, INK, false);
            if (hovered && hit.tooltip != null) pendingTooltip = List.of(hit.tooltip);
        }
        g.enableScissor(exprTreeX + 1, exprTreeY + 1, exprTreeX + exprTreeW - 1, exprTreeY + exprTreeH - 1);
        try {
            drawExprStructuredFrames(g);
            for (ExprRow row : exprRows) {
                if (row.label == null || row.label.isEmpty()) continue;
                var node = ConditionExpr.at(condEditor.root(), row.path);
                boolean logic = node instanceof ConditionExpr.BoolAnd || node instanceof ConditionExpr.BoolOr
                        || node instanceof ConditionExpr.BoolNot || node instanceof ConditionExpr.BoolGroup;
                int tx = row.x + 7;
                if (logic) {
                    int capsule = Math.min(row.w - 12, font.width(row.label) + 13);
                    VisualUiTheme.drawHexBox(g, row.x + 5, row.y + 2, capsule, 12, 0xFFECE9FA, 0xFF7769A3, 0xFFF8F7FF);
                    tx = row.x + 11;
                }
                int ink = node instanceof ConditionExpr.Hole ? 0xFFC8CFE4 : INK;
                int textH = node.isSelector() && row.h > 16 ? 14 : row.h;
                g.text(font, clip(row.label, row.w - 14), tx, row.y + (textH - 7) / 2, ink, false);
            }
            boolean inTree = vx >= exprTreeX && vx < exprTreeX + exprTreeW && vy >= exprTreeY && vy < exprTreeY + exprTreeH;
            Hit hovered = null;
            if (inTree && !modalOpen) {
                for (Hit hit : exprTreeHits) if (!hit.kind.equals("expr_node") && hit.contains(vx, vy)) { hovered = hit; break; }
                if (hovered == null) for (Hit hit : exprTreeHits) if (hit.kind.equals("expr_node") && hit.contains(vx, vy)) { hovered = hit; break; }
            }
            for (Hit hit : exprTreeHits) {
                if (hit.kind.equals("expr_node")) {
                    if (hit.label != null && !hit.label.isEmpty()) {
                        g.text(font, clip(hit.label, hit.w - 6), hit.x + 5, hit.y + (hit.h - 8) / 2, INK, false);
                    }
                    continue;
                }
                drawExprHit(g, hit, hit == hovered, now);
            }
            if (hovered != null && (hovered.kind.equals("expr_leaf_field") || hovered.kind.equals("expr_search"))) {
                SlotMeta sm = exprSlots.get(hovered.arg);
                if (sm != null) pendingTooltip = slotTooltip(sm, now);
            }
            drawOperandDrag(g, vx, vy);
            if (exprDragging && exprDragType != null) {
                Hit target = exprDropTarget(vx, vy, exprDragType);
                if (target != null) {
                    VisualGeometry.Rect bounds = exprSubtreeBounds(target.path);
                    if (bounds == null) bounds = new VisualGeometry.Rect(target.x, target.y, target.w, target.h);
                    int x0 = bounds.x() - 2, y0 = bounds.y() - 2, x1 = bounds.right() + 2, y1 = bounds.bottom() + 2;
                    g.fill(x0, y0, x1, y1, 0x224B84D4);
                    VisualUiTheme.outline(g, x0, y0, x1 - x0, y1 - y0, SELECT);
                }
            }
        } finally {
            g.disableScissor();
        }
        if (exprMaxScroll > 0) {
            int trackX = exprTreeX + exprTreeW - 6, trackY = exprTreeY + 2, trackH = exprTreeH - 4;
            VisualUiTheme.drawAeScrollbar(g, trackX, trackY, trackH, exprScroll, exprMaxScroll, exprTreeH - 4, (exprTreeH - 4) + exprMaxScroll);
        }
        if (exprDragging && exprDragType != null) {
            String label = ts("expr.block." + exprDragType);
            int gw = font.width(label) + 12;
            int gx = Math.max(exprX + 2, Math.min(exprX + exprW - gw - 2, exprDragVX + 8));
            int gy = Math.max(exprY + 2, Math.min(exprY + exprH - 17, exprDragVY + 6));
            VisualUiTheme.drawAePanel(g, gx, gy, gw, 15, VisualUiTheme.AE_SLOT_BG);
            g.text(font, label, gx + 6, gy + 4, INK, false);
        }
    }

    private void drawExprHit(GuiGraphicsExtractor g, Hit hit, boolean hovered, long now) {
        ConditionExpr.Node node = condEditor == null ? null : ConditionExpr.at(condEditor.root(), hit.path);
        boolean inTree = hit.y + hit.h > exprTreeY && hit.y < exprTreeY + exprTreeH;
        boolean hover = hovered && inTree;
        switch (hit.kind) {
            case "expr_leaf_field" -> drawItemField(g, hit, exprSlots.get(hit.arg), hover,
                    exprEditMatches(hit) ? exprEdit : null, now);
            case "expr_slot_preview" -> {
                SlotMeta sm = exprSlots.get(hit.arg);
                if (sm != null && !sm.family.members().isEmpty()) {
                    int iconY = hit.y + hit.h - 11;
                    VisualUiTheme.drawAeFieldWell(g, hit.x + 2, iconY - 1, hit.w - 4, 12, false, false, false);
                    String member = memberFor(sm, now);
                    if (member != null) {
                        var stack = index.stack(member);
                        VisualUiTheme.drawMiniItemSlot(g, stack, hit.x + 3, iconY);
                        g.text(font, clip(member, hit.w - 20), hit.x + 16, iconY + 1, VisualUiTheme.INK_OK, false);
                    }
                }
            }
            case "expr_text" -> {
                boolean focused = exprEditMatches(hit);
                var fieldShape = VisualGeometry.fieldShape(node, hit.arg);
                String value = focused ? exprEdit.buffer : (node == null ? "" : exprFieldValue(node, hit.arg));
                int edge = focused ? SELECT : hover ? 0xFF6291B9 : VisualUiTheme.AE_SLOT_SH;
                if (fieldShape == VisualGeometry.SocketShape.ROUND_GAUGE) {
                    VisualUiTheme.drawGaugePill(g, hit.x, hit.y, hit.w, hit.h, VisualUiTheme.AE_SLOT_BG, edge, false);
                } else {
                    VisualUiTheme.drawAeFieldWell(g, hit.x, hit.y, hit.w, hit.h, hover, focused, false);
                    if (fieldShape == VisualGeometry.SocketShape.LABEL_TENON) {
                        g.fill(hit.x - 2, hit.y + 4, hit.x + 1, hit.y + hit.h - 4, DEVICE);
                    }
                }
                if (!focused && fieldShape == VisualGeometry.SocketShape.ROUND_GAUGE && value != null
                        && !value.isEmpty() && font.width(value) <= hit.w - 5) {
                    g.text(font, value, hit.x + (hit.w - font.width(value) + 1) / 2, hit.y + (hit.h - 8) / 2, INK, false);
                } else drawFieldText(g, hit.x, hit.y, hit.w, hit.h, value, hit.placeholder, focused ? exprEdit.cursor : -1);
            }
            case "expr_search" -> {
                VisualUiTheme.drawAeButton(g, hit.x, hit.y, hit.w, hit.h, 0, !hit.protectedSlot, hover, false, false);
                int ink = hit.protectedSlot ? VisualUiTheme.INK_MUTED : INK;
                if (hit.w < 20) VisualUiTheme.drawGlyph(g, "search", hit.x + 3, hit.y + 2, ink);
                else {
                    String label = clip(hit.label == null ? ts("search") : hit.label, hit.w - 4);
                    g.text(font, label, hit.x + Math.max(1, (hit.w - font.width(label)) / 2), hit.y + (hit.h - 8) / 2, ink, false);
                }
            }
            case "expr_action" -> {
                if ("cycle_op".equals(hit.arg)) {
                    VisualUiTheme.drawDiamondOp(g, hit.x, hit.y, hit.w, hit.h, hover ? 0xFFFFE6A4 : 0xFFE6C87E, 0xFF7D5D22);
                    g.text(font, hit.label, hit.x + (hit.w - font.width(hit.label) + 1) / 2, hit.y + (hit.h - 8) / 2, INK, false);
                    if (hover) pendingTooltip = List.of(tr("expr.action.cycle_op"));
                } else {
                    drawButton(g, hit.x, hit.y, hit.w, hit.h, hit.label == null ? hit.arg : hit.label, hit.enabled, hover, hit.active ? 1 : 0);
                }
            }
            default -> { }
        }
    }

    /* =====================================================================
       Input
       ===================================================================== */

    private Hit hitAt(List<Hit> list, double vx, double vy) {
        for (Hit hit : list) if (hit.contains(vx, vy)) return hit;
        return null;
    }

    private boolean onBoard(double vx, double vy) {
        return vx >= WORK_X + 2 && vx < WORK_X + WORK_W - 2 && vy >= WORK_Y + 2 && vy < WORK_Y + WORK_H - 2;
    }

    private Card cardAt(double vx, double vy) {
        if (!onBoard(vx, vy)) return null;
        Card best = null;
        for (Card card : cards) {
            if (vx >= card.x && vx < card.x + card.w && vy >= card.y && vy < card.y + card.h) {
                if (best == null || (long) card.w * card.h <= (long) best.w * best.h) best = card;
            }
        }
        return best;
    }

    private Drop workspaceDrop(String id, Card target, double vy) {
        if (target == null) return null;
        Drop drop = Drop.at(vy, target.y, target.h);
        return document.canReorder(id, target.nodeId, drop) ? drop : null;
    }

    private void drawReorder(GuiGraphicsExtractor g, float vx, float vy) {
        if (!blockGesture.held()) return;
        String id = blockGesture.id();
        for (Card card : cards) {
            if (id.equals(card.nodeId)) {
                VisualUiTheme.outline(g, card.x, card.y, card.w, firstRailHeight(card), 0xFFFFDC79);
                break;
            }
        }
        Card target = cardAt(vx, vy);
        Drop drop = workspaceDrop(id, target, vy);
        if (blockGesture.dragging() && drop != null) {
            int h = target.container && drop == Drop.SWAP ? firstRailHeight(target) : target.h;
            VisualUiTheme.drawReorderTarget(g, target.x, target.y, target.w, h, drop);
        }
        String key = !blockGesture.dragging() ? "move.held" : drop == null ? "move.cancel"
                : drop == Drop.SWAP ? "move.swap" : "move.insert";
        pendingTooltip = List.of(Component.translatable("gui.ae2lpt.factory.quick." + key));
    }

    private static boolean editable(Hit field) {
        return field != null && (field.kind.equals("condition") || field.kind.equals("text") || field.kind.equals("selector"));
    }

    private void editBlock(String id, double vx, double vy) {
        selectedId = id;
        layoutDirty = true;
        Hit exact = hitAt(fieldHits, vx, vy);
        if (editable(exact) && id.equals(exact.nodeId)) {
            handleFieldClick(exact);
            return;
        }
        Hit primary = null;
        for (Hit field : fieldHits) {
            if (!id.equals(field.nodeId) || !editable(field)) continue;
            if (primary == null) primary = field;
            if (field.kind.equals("condition") || field.kind.equals("selector")) { primary = field; break; }
        }
        if (primary != null) handleFieldClick(primary);
        else selectCardAt(vx, vy, true);
    }

    private void releaseBlock(double vx, double vy) {
        ensureLayout();
        String id = blockGesture.id();
        Card target = cardAt(vx, vy);
        switch (blockGesture.release(vx, vy, target == null ? null : target.nodeId)) {
            case TOGGLE -> {
                selectedId = id.equals(selectedId) ? null : id;
                layoutDirty = true;
            }
            case EDIT -> editBlock(id, vx, vy);
            case DROP -> {
                Drop drop = workspaceDrop(id, target, vy);
                if (drop == null) return;
                if (!document.reorder(id, target.nodeId, drop)) {
                    setStatus("illegal-placement", true, "Block placement is not legal here");
                    return;
                }
                selectedId = id;
                layoutDirty = true;
                scrollToSelected();
                setStatus("block-moved", false, "Moved block");
            }
            case NONE -> { }
        }
        ensureLayout();
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        ensureLayout();
        double vx = (event.x() - originX) / scale, vy = (event.y() - originY) / scale;
        if (event.button() != 0 || modalOpen || condEditor != null || context != null || !onBoard(vx, vy)) {
            blockGesture.cancel();
        }
        if (modalOpen) {
            if (event.button() == 0) handleModalClick(vx, vy);
            return true;
        }
        if (condEditor != null) {
            if (event.button() == 0) handleExpressionClick(vx, vy, event.button());
            return true;
        }
        if (context != null) {
            if (event.button() == 0) {
                Hit hit = hitAt(contextHits, vx, vy);
                context = null; layoutDirty = true;
                if (hit != null) { if (hit.enabled) runInspectorAction(hit.arg); return true; }
            } else { context = null; layoutDirty = true; }
            return true;
        }
        if (event.button() == 1) {
            if (edit != null) commitEdit();
            selectCardAt(vx, vy, true);
            return true;
        }
        if (event.button() != 0) return super.mouseClicked(event, doubleClick);
        Hit top = hitAt(topHits, vx, vy);
        Hit palette = hitAt(paletteHits, vx, vy);
        Hit field = onBoard(vx, vy) ? hitAt(fieldHits, vx, vy) : null;
        Hit inspector = hitAt(inspectorHits, vx, vy);
        // Clicking another valid control commits the active text edit. A rejected click keeps its buffer untouched.
        if (edit != null) {
            boolean sameEdit = field != null && field.nodeId != null && field.nodeId.equals(edit.nodeId) && field.path != null && field.path.equals(edit.path)
                    && (field.kind.equals("text") || field.kind.equals("selector"));
            if (sameEdit) {
                edit.selectAll = false;
                edit.cursor = edit.buffer.length();
                return true;
            } else {
                if (field != null && field.kind.equals("search") && field.protectedSlot) {
                    setStatus("drop-protected", true, "Drop rejected: protected selector field: %s", field.arg);
                    return true;
                }
                if (field == null && palette == null && ((top != null && !top.enabled) || (top == null && inspector != null && !inspector.enabled))) {
                    setStatus("nothing-to-do", false, "Nothing to do");
                    return true;
                }
                if (!commitEdit()) return true;
                ensureLayout();
                top = hitAt(topHits, vx, vy); palette = hitAt(paletteHits, vx, vy); field = onBoard(vx, vy) ? hitAt(fieldHits, vx, vy) : null; inspector = hitAt(inspectorHits, vx, vy);
            }
        }
        if (top != null) {
            if (!top.enabled) { setStatus("nothing-to-do", false, "Nothing to do"); return true; }
            switch (top.arg) {
                case "back" -> switchToCode();
                case "save" -> saveVisual();
                case "undo" -> undoVisual();
                case "redo" -> redoVisual();
                case "refresh" -> refreshVisualIndex();
                default -> { }
            }
            return true;
        }
        if (palette != null) {
            drag = new DragState(); drag.type = palette.arg; drag.startX = (int) vx; drag.startY = (int) vy; drag.vx = (int) vx; drag.vy = (int) vy;
            return true;
        }
        if (field != null && !field.kind.equals("badge") && !editable(field)) {
            blockGesture.cancel();
            handleFieldClick(field);
            return true;
        }
        if (inspector != null) {
            if (inspector.enabled) runInspectorAction(inspector.arg);
            else setStatus("nothing-to-do", false, "Nothing to do");
            return true;
        }
        if (onBoard(vx, vy)) {
            Card card = cardAt(vx, vy);
            if (card != null) blockGesture.press(card.nodeId, vx, vy);
            else { blockGesture.cancel(); selectedId = null; layoutDirty = true; }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean selectCardAt(double vx, double vy, boolean rightClick) {
        Card best = cardAt(vx, vy);
        if (best == null) return false;
        selectedId = best.nodeId; layoutDirty = true; ensureLayout();
        if (rightClick) {
            context = new ContextState(); context.nodeId = selectedId; context.vx = (int) vx; context.vy = (int) vy; layoutDirty = true; ensureLayout();
        }
        return true;
    }

    private void handleFieldClick(Hit hit) {
        switch (hit.kind) {
            case "condition" -> openExpressionEditor(hit.nodeId, hit.path);
            case "text", "selector" -> {
                edit = new TextEdit(); edit.nodeId = hit.nodeId; edit.path = hit.path; edit.buffer = fieldValue(document.findNode(hit.nodeId), hit.path); edit.cursor = edit.buffer.length(); edit.selectAll = true;
                selectedId = hit.nodeId; layoutDirty = true;
            }
            case "stepMinus" -> stepField(hit.nodeId, hit.path, -1);
            case "stepPlus" -> stepField(hit.nodeId, hit.path, 1);
            case "toggle" -> {
                Node node = document.findNode(hit.nodeId);
                boolean current = node != null && "true".equals(fieldValue(node, hit.path));
                try {
                    if (document.setField(hit.nodeId, hit.path, Boolean.toString(!current))) {
                        selectedId = hit.nodeId; setStatus("field-updated", false, "Updated %s", hit.nodeId + ":" + hit.path); layoutDirty = true; ensureLayout();
                    }
                } catch (RuntimeException e) { setStatus("field-rejected", true, "Edit rejected: %s", e.getMessage()); }
            }
            case "dropdown" -> cycleField(hit.nodeId, hit.path);
            case "search" -> {
                if (hit.protectedSlot) { setStatus("drop-protected", true, "Drop rejected: protected selector field: %s", hit.arg); return; }
                openSearch(hit.arg);
            }
            default -> { }
        }
    }

    private void openSearch(String slotKey) {
        modalOpen = true; modalSlotKey = slotKey; searchQuery = ""; searchCursor = 0; modalScroll = 0;
        updateModalResults(); layoutDirty = true; ensureLayout();
    }

    private void handleModalClick(double vx, double vy) {
        if (vx >= modalX + 8 && vx < modalX + modalW - 8 && vy >= modalY + 22 && vy < modalY + 38) { searchCursor = searchQuery.length(); return; }
        Hit hit = hitAt(modalHits, vx, vy);
        if (hit == null) {
            if (vy < modalY || vy >= modalY + modalH || vx < modalX || vx >= modalX + modalW) { modalOpen = false; layoutDirty = true; ensureLayout(); }
            return;
        }
        if (hit.kind.equals("modalClose")) { modalOpen = false; layoutDirty = true; ensureLayout(); return; }
        if (hit.kind.equals("modalRow")) {
            int index = Integer.parseInt(hit.arg);
            if (index < 0 || index >= modalResults.size()) return;
            String id = modalResults.get(index).id();
            if (applyExternalItemDrop(modalSlotKey, id)) { modalOpen = false; layoutDirty = true; ensureLayout(); }
        }
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && condEditor != null && operandGesture.active()) {
            releaseOperand((event.x() - originX) / scale, (event.y() - originY) / scale);
            return true;
        }
        if (event.button() == 0 && blockGesture.active()) {
            releaseBlock((event.x() - originX) / scale, (event.y() - originY) / scale);
            return true;
        }
        if (condEditor != null && event.button() == 0) {
            double vx = (event.x() - originX) / scale, vy = (event.y() - originY) / scale;
            releaseExprPaletteDrag(vx, vy);
            return true;
        }
        if (drag != null && event.button() == 0) {
            var state = drag;
            double vx = (event.x() - originX) / scale, vy = (event.y() - originY) / scale;
            drag = null;
            if (state.dragging) performPaletteDrop(state.type, vx, vy);
            else performPaletteClick(state.type);
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (event.button() == 0 && condEditor != null && operandGesture.active()) {
            operandGesture.move((event.x() - originX) / scale, (event.y() - originY) / scale);
            return true;
        }
        if (event.button() == 0 && blockGesture.active()) {
            blockGesture.move((event.x() - originX) / scale, (event.y() - originY) / scale);
            return true;
        }
        if (condEditor != null && exprDragType != null && event.button() == 0) {
            double vx = (event.x() - originX) / scale, vy = (event.y() - originY) / scale;
            exprDragVX = (int) vx; exprDragVY = (int) vy;
            exprDragging = Math.abs(vx - exprDragStartX) + Math.abs(vy - exprDragStartY) > 4;
            return true;
        }
        if (drag != null && event.button() == 0) {
            double vx = (event.x() - originX) / scale, vy = (event.y() - originY) / scale;
            drag.vx = (int) vx; drag.vy = (int) vy;
            drag.dragging = Math.abs(vx - drag.startX) + Math.abs(vy - drag.startY) > 4;
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!operandGesture.dragging()) operandGesture.cancel();
        if (!blockGesture.dragging()) blockGesture.cancel();
        double vx = (mouseX - originX) / scale, vy = (mouseY - originY) / scale;
        if (modalOpen) {
            int delta = (int) -Math.signum(scrollY) * 2;
            int max = Math.max(0, modalResults.size() - MODAL_ROWS);
            int next = Math.max(0, Math.min(max, modalScroll + delta));
            if (next != modalScroll) { modalScroll = next; layoutDirty = true; }
            return true;
        }
        if (condEditor != null) {
            if (vx >= exprTreeX && vx < exprTreeX + exprTreeW && vy >= exprTreeY && vy < exprTreeY + exprTreeH) {
                int delta = (int) Math.round(-scrollY * 14);
                int next = Math.max(0, Math.min(exprMaxScroll, exprScroll + delta));
                if (next != exprScroll) { exprScroll = next; layoutDirty = true; ensureLayout(); }
                return true;
            }
            return true;
        }
        if (vx >= WORK_X && vx < WORK_X + WORK_W && vy >= WORK_Y && vy < WORK_Y + WORK_H) {
            int delta = (int) Math.round(-scrollY * 16);
            int next = Math.max(0, Math.min(maxScroll, scroll + delta));
            if (next != scroll) { scroll = next; layoutDirty = true; }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void performPaletteClick(String type) {
        String created = addVisualBlock(type, selectedId, true);
        if (created != null) scrollToSelected();
    }

    /** Legal snap plan shared by live drag highlight and release; illegal targets return null. */
    private DragPlan computeDragPlan(String type, double vx, double vy) {
        if (type == null || vx < WORK_X + 2 || vx >= WORK_X + WORK_W - 2 || vy < WORK_Y + 2 || vy >= WORK_Y + WORK_H - 2) return null;
        Card target = null;
        for (Card card : cards) {
            if (vx >= card.x && vx < card.x + card.w && vy >= card.y && vy < card.y + card.h) {
                if (target == null || (long) card.w * card.h <= (long) target.w * target.h) target = card;
            }
        }
        if (target != null) {
            VisualGeometry.Rect r = cardRect(target);
            if (target.container && document.canInsertInside(target.nodeId, type)) {
                int headerH = firstRailHeight(target);
                int top = r.y() + VisualGeometry.SEAM + headerH, bottom = r.bottom() - VisualGeometry.FOOT_H;
                if (bottom - top < 8) bottom = r.bottom() - 8;
                var socket = new VisualGeometry.Rect(r.x() + VisualGeometry.BEAM_W, top, Math.max(12, r.w() - VisualGeometry.BEAM_W - 2), Math.max(8, bottom - top));
                return new DragPlan(target.nodeId, true, false, socket);
            }
            if (document.canInsertAfter(target.nodeId, type)) {
                var seam = new VisualGeometry.Rect(r.x() + VisualGeometry.TONGUE_X_OFFSET - 4, r.bottom() - 2, VisualGeometry.TONGUE_W + 8, VisualGeometry.SEAM + 5);
                return new DragPlan(target.nodeId, false, false, seam);
            }
            return null;
        }
        if (!document.canAppendRoot(type)) return null;
        // Blank workspace: snap after the last top-level statement, or at the workspace foot when empty.
        VisualGeometry.Rect snap = new VisualGeometry.Rect(WORK_X + 8, WORK_Y + WORK_H - 12, WORK_W - 22, 7);
        var roots = document.rootNodes();
        if (!roots.isEmpty()) {
            String lastRoot = roots.get(roots.size() - 1).id;
            for (Card card : cards) if (card.nodeId.equals(lastRoot)) {
                snap = new VisualGeometry.Rect(card.x + VisualGeometry.TONGUE_X_OFFSET - 4, card.y + card.h - 2, VisualGeometry.TONGUE_W + 8, VisualGeometry.SEAM + 5);
                break;
            }
        }
        return new DragPlan(null, false, true, snap);
    }

    private void drawSnapHighlight(GuiGraphicsExtractor g, VisualGeometry.Rect r) {
        int x0 = r.x(), y0 = r.y(), x1 = r.right(), y1 = r.bottom();
        g.fill(x0, y0, x1, y1, 0x332FD7E8);
        g.fill(x0, y0, x1, y0 + 2, SELECT); g.fill(x0, y1 - 2, x1, y1, SELECT);
        g.fill(x0, y0, x0 + 2, y1, SELECT); g.fill(x1 - 2, y0, x1, y1, SELECT);
        // Corner snap brackets accent the mortise/tongue docking seam.
        g.fill(x0 - 2, y0 - 2, x0 + 4, y0 - 1, LIGHT); g.fill(x1 - 4, y0 - 2, x1 + 2, y0 - 1, LIGHT);
        g.fill(x0 - 2, y1 + 1, x0 + 4, y1 + 2, LIGHT); g.fill(x1 - 4, y1 + 1, x1 + 2, y1 + 2, LIGHT);
    }

    private void performPaletteDrop(String type, double vx, double vy) {
        DragPlan plan = computeDragPlan(type, vx, vy);
        dragPlan = null;
        if (plan == null) {
            setStatus("illegal-placement", true, "Block placement is not legal here"); return;
        }
        String created = addVisualBlock(type, plan.anchorId, plan.inside);
        if (created != null) scrollToSelected();
    }

    private void scrollToSelected() {
        ensureLayout();
        for (Card card : cards) {
            if (!card.nodeId.equals(selectedId)) continue;
            int top = WORK_Y + 4, bottom = WORK_Y + WORK_H - 6;
            if (card.y < top) scroll = Math.max(0, scroll - (top - card.y));
            else if (card.y + 20 > bottom) scroll = Math.min(maxScroll, scroll + (card.y + 20 - bottom));
            layoutDirty = true; ensureLayout(); return;
        }
    }

    private void runInspectorAction(String action) {
        switch (action) {
            case "duplicate" -> duplicateSelected();
            case "delete" -> deleteSelected();
            case "up" -> moveSelected(-1);
            case "down" -> moveSelected(1);
            case "add_else" -> {
                if (selectedId == null) { setStatus("no-selection", false, "Select a block first"); return; }
                try {
                    if (document.addElseBranch(selectedId)) { setStatus("else-added", false, "Added ELSE branch"); layoutDirty = true; ensureLayout(); }
                    else setStatus("action-unavailable", true, "Action not available for this block");
                } catch (RuntimeException e) { setStatus("edit-rejected", true, "Action rejected: %s", e.getMessage()); }
            }
            case "add_elseif" -> {
                if (selectedId == null) { setStatus("no-selection", false, "Select a block first"); return; }
                try {
                    if (document.addElseIfBranch(selectedId)) { setStatus("elseif-added", false, "Added ELSE IF branch"); layoutDirty = true; ensureLayout(); }
                    else setStatus("action-unavailable", true, "Action not available for this block");
                } catch (RuntimeException e) { setStatus("edit-rejected", true, "Action rejected: %s", e.getMessage()); }
            }
            default -> { }
        }
    }

    private void stepField(String nodeId, String path, int delta) {
        Node node = document.findNode(nodeId); if (node == null) return;
        String current = fieldValue(node, path).strip();
        boolean isOffset = path.equals("offset");
        long min = isOffset ? 0L : 1L;
        long value;
        if (current.isEmpty()) {
            value = isOffset ? (delta > 0 ? 1L : 0L) : 1L;
        } else {
            try { value = Long.parseLong(current); } catch (NumberFormatException e) { value = min; }
            if (delta > 0 && value == Long.MAX_VALUE) { setStatus("field-rejected", true, "Edit rejected: quantity overflow"); return; }
            value = Math.max(min, value + delta);
        }
        try {
            boolean changed = document.setField(nodeId, path, Long.toString(value));
            selectedId = nodeId;
            if (changed) setStatus("field-updated", false, "Updated %s", nodeId + ":" + path);
            layoutDirty = true; ensureLayout();
        } catch (RuntimeException e) { setStatus("field-rejected", true, "Edit rejected: %s", e.getMessage()); }
    }

    private void cycleField(String nodeId, String path) {
        Node node = document.findNode(nodeId); if (node == null) return;
        List<String> options;
        if (node instanceof NativeTransfer && path.equals("face")) options = List.of("", "up", "down", "north", "south", "east", "west");
        else if (node instanceof NativeInteract && path.equals("face")) options = List.of("up", "down", "north", "south", "east", "west");
        else if (node instanceof NativeTimed && path.equals("unit")) options = List.of("tick", "s", "min");
        else if (node instanceof SfmTrigger && path.equals("unit")) options = List.of("ticks", "seconds");
        else if (node instanceof SfmRoute && path.equals("side")) options = List.of("", "top", "bottom", "north", "south", "east", "west");
        else return;
        String current = fieldValue(node, path);
        int index = options.indexOf(current);
        String next = options.get((index + 1) % options.size());
        try {
            boolean changed = document.setField(nodeId, path, next);
            selectedId = nodeId;
            if (changed) setStatus("field-updated", false, "Updated %s", nodeId + ":" + path);
            layoutDirty = true; ensureLayout();
        } catch (RuntimeException e) { setStatus("field-rejected", true, "Edit rejected: %s", e.getMessage()); }
    }

    private boolean commitEdit() {
        if (edit == null) return true;
        TextEdit current = edit; edit = null;
        Node editedNode = document.findNode(current.nodeId);
        // An untouched implicit SFM selector ("INPUT FROM x") is already valid; empty commit is a no-op.
        if (editedNode instanceof SfmRoute && current.path.endsWith(".selector") && current.buffer.isEmpty()
                && document.fieldText(editedNode, current.path).isEmpty()) {
            layoutDirty = true; ensureLayout(); return true;
        }
        try {
            boolean changed = document.setField(current.nodeId, current.path, current.buffer);
            if (changed) { selectedId = current.nodeId; setStatus("field-updated", false, "Updated %s", current.nodeId + ":" + current.path); }
            layoutDirty = true; ensureLayout();
            return true;
        } catch (RuntimeException e) {
            setStatus("field-rejected", true, "Edit rejected: %s", e.getMessage());
            layoutDirty = true; ensureLayout();
            return false;
        }
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (operandGesture.active()) { operandGesture.cancel(); return true; }
        operandGesture.cancel();
        if (blockGesture.active()) { blockGesture.cancel(); return true; }
        blockGesture.cancel();
        int key = event.key();
        boolean ctrl = (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (event.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
        if (modalOpen) { handleModalKey(event, key, ctrl); return true; }
        if (condEditor != null) { handleExpressionKey(event, key, ctrl, shift); return true; }
        if (edit != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) { edit = null; layoutDirty = true; return true; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { commitEdit(); return true; }
            if (edit.selectAll && (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE)) {
                edit.buffer = ""; edit.cursor = 0; edit.selectAll = false; return true;
            }
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME
                    || key == GLFW.GLFW_KEY_END) edit.selectAll = false;
            if (key == GLFW.GLFW_KEY_BACKSPACE) { if (edit.cursor > 0) { edit.buffer = edit.buffer.substring(0, edit.cursor - 1) + edit.buffer.substring(edit.cursor); edit.cursor--; } return true; }
            if (key == GLFW.GLFW_KEY_DELETE) { if (edit.cursor < edit.buffer.length()) edit.buffer = edit.buffer.substring(0, edit.cursor) + edit.buffer.substring(edit.cursor + 1); return true; }
            if (key == GLFW.GLFW_KEY_LEFT) { edit.cursor = Math.max(0, edit.cursor - 1); return true; }
            if (key == GLFW.GLFW_KEY_RIGHT) { edit.cursor = Math.min(edit.buffer.length(), edit.cursor + 1); return true; }
            if (key == GLFW.GLFW_KEY_HOME) { edit.cursor = 0; return true; }
            if (key == GLFW.GLFW_KEY_END) { edit.cursor = edit.buffer.length(); return true; }
            if (ctrl && key == GLFW.GLFW_KEY_A) { edit.selectAll = true; edit.cursor = edit.buffer.length(); return true; }
            if (ctrl && key == GLFW.GLFW_KEY_V && minecraft != null && minecraft.keyboardHandler != null) {
                String paste = minecraft.keyboardHandler.getClipboard();
                if (paste != null) { paste = paste.replace("\r", "").replace("\n", " "); insertEditText(paste); }
                return true;
            }
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_Z) { if (shift) redoVisual(); else undoVisual(); return true; }
        if (ctrl && key == GLFW.GLFW_KEY_Y) { redoVisual(); return true; }
        if (ctrl && key == GLFW.GLFW_KEY_S) { saveVisual(); return true; }
        return super.keyPressed(event);
    }

    @Override public boolean charTyped(CharacterEvent event) {
        if (modalOpen) {
            int cp = event.codepoint();
            if (cp >= 32 && cp != 127) { insertSearchText(event.codepointAsString()); }
            return true;
        }
        if (condEditor != null) {
            if (exprEdit != null) {
                int cp = event.codepoint();
                if (cp >= 32 && cp != 127) insertExprEditText(event.codepointAsString());
            }
            return true;
        }
        if (edit != null) {
            int cp = event.codepoint();
            if (cp >= 32 && cp != 127) insertEditText(event.codepointAsString());
            return true;
        }
        return super.charTyped(event);
    }

    private void handleExpressionKey(KeyEvent event, int key, boolean ctrl, boolean shift) {
        if (exprEdit != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) { exprEdit = null; layoutDirty = true; ensureLayout(); return; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { commitExprEdit(); return; }
            if (exprEdit.selectAll && (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE)) {
                exprEdit.buffer = ""; exprEdit.cursor = 0; exprEdit.selectAll = false; return;
            }
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME
                    || key == GLFW.GLFW_KEY_END) exprEdit.selectAll = false;
            if (key == GLFW.GLFW_KEY_BACKSPACE) { if (exprEdit.cursor > 0) { exprEdit.buffer = exprEdit.buffer.substring(0, exprEdit.cursor - 1) + exprEdit.buffer.substring(exprEdit.cursor); exprEdit.cursor--; } return; }
            if (key == GLFW.GLFW_KEY_DELETE) { if (exprEdit.cursor < exprEdit.buffer.length()) exprEdit.buffer = exprEdit.buffer.substring(0, exprEdit.cursor) + exprEdit.buffer.substring(exprEdit.cursor + 1); return; }
            if (key == GLFW.GLFW_KEY_LEFT) { exprEdit.cursor = Math.max(0, exprEdit.cursor - 1); return; }
            if (key == GLFW.GLFW_KEY_RIGHT) { exprEdit.cursor = Math.min(exprEdit.buffer.length(), exprEdit.cursor + 1); return; }
            if (key == GLFW.GLFW_KEY_HOME) { exprEdit.cursor = 0; return; }
            if (key == GLFW.GLFW_KEY_END) { exprEdit.cursor = exprEdit.buffer.length(); return; }
            if (ctrl && key == GLFW.GLFW_KEY_A) { exprEdit.selectAll = true; exprEdit.cursor = exprEdit.buffer.length(); return; }
            if (ctrl && key == GLFW.GLFW_KEY_V && minecraft != null && minecraft.keyboardHandler != null) {
                String paste = minecraft.keyboardHandler.getClipboard();
                if (paste != null) insertExprEditText(paste.replace("\r", "").replace("\n", " "));
                return;
            }
            return;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) { expressionCancel(); return; }
        if (ctrl && key == GLFW.GLFW_KEY_Z) { if (shift) expressionRedo(); else expressionUndo(); return; }
        if (ctrl && key == GLFW.GLFW_KEY_Y) { expressionRedo(); return; }
        if (ctrl && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) { expressionConfirm(); return; }
    }

    private void insertEditText(String text) {
        if (edit == null || text == null || text.isEmpty()) return;
        String clean = text.replace("\r", "").replace("\n", "").replace("\t", " ");
        if (clean.isEmpty()) return;
        if (edit.selectAll) { edit.buffer = ""; edit.cursor = 0; edit.selectAll = false; }
        int room = FactoryCompiler.MAX_SOURCE_LENGTH - edit.buffer.length();
        if (room <= 0) return;
        if (clean.length() > room) clean = clean.substring(0, room);
        edit.buffer = edit.buffer.substring(0, edit.cursor) + clean + edit.buffer.substring(edit.cursor);
        edit.cursor += clean.length();
    }

    private void insertSearchText(String text) {
        if (text == null || text.isEmpty()) return;
        String clean = text.replace("\r", "").replace("\n", "");
        if (searchQuery.length() + clean.length() > 128) clean = clean.substring(0, Math.max(0, 128 - searchQuery.length()));
        searchQuery = searchQuery.substring(0, searchCursor) + clean + searchQuery.substring(searchCursor);
        searchCursor += clean.length(); modalScroll = 0; updateModalResults();
    }

    private void handleModalKey(KeyEvent event, int key, boolean ctrl) {
        if (key == GLFW.GLFW_KEY_ESCAPE) { modalOpen = false; layoutDirty = true; return; }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (!modalResults.isEmpty()) {
                int index = Math.min(modalScroll, modalResults.size() - 1);
                if (applyExternalItemDrop(modalSlotKey, modalResults.get(index).id())) { modalOpen = false; layoutDirty = true; ensureLayout(); }
            }
            return;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE) { if (searchCursor > 0) { searchQuery = searchQuery.substring(0, searchCursor - 1) + searchQuery.substring(searchCursor); searchCursor--; modalScroll = 0; updateModalResults(); } return; }
        if (key == GLFW.GLFW_KEY_DELETE) { if (searchCursor < searchQuery.length()) { searchQuery = searchQuery.substring(0, searchCursor) + searchQuery.substring(searchCursor + 1); modalScroll = 0; updateModalResults(); } return; }
        if (key == GLFW.GLFW_KEY_LEFT) { searchCursor = Math.max(0, searchCursor - 1); return; }
        if (key == GLFW.GLFW_KEY_RIGHT) { searchCursor = Math.min(searchQuery.length(), searchCursor + 1); return; }
        if (key == GLFW.GLFW_KEY_HOME) { searchCursor = 0; return; }
        if (key == GLFW.GLFW_KEY_END) { searchCursor = searchQuery.length(); return; }
        if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN) {
            int max = Math.max(0, modalResults.size() - MODAL_ROWS);
            int step = key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN ? MODAL_ROWS : 1;
            int delta = (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_PAGE_DOWN) ? step : -step;
            int next = Math.max(0, Math.min(max, modalScroll + delta));
            if (next != modalScroll) { modalScroll = next; layoutDirty = true; }
            return;
        }
        if (ctrl && key == GLFW.GLFW_KEY_A) { searchCursor = searchQuery.length(); return; }
        if (ctrl && key == GLFW.GLFW_KEY_V && minecraft != null && minecraft.keyboardHandler != null) {
            String paste = minecraft.keyboardHandler.getClipboard();
            if (paste != null) insertSearchText(paste.replace("\r", "").replace("\n", " "));
        }
    }

    @Override public void onClose() { switchToCode(); }

    /* =====================================================================
       Small text helpers
       ===================================================================== */

    private String clip(String text, int maxWidth) {
        if (text == null) return "";
        if (maxWidth <= 0) return "";
        if (font.width(text) <= maxWidth) return text;
        String suffix = "…";
        if (font.width(suffix) > maxWidth) return "";
        int room = Math.max(0, maxWidth - font.width(suffix));
        return font.plainSubstrByWidth(text, room) + suffix;
    }

    private List<String> wrap(String text, int maxWidth) {
        var lines = new ArrayList<String>();
        if (text == null) return lines;
        for (String paragraph : text.split("\n", -1)) {
            if (paragraph.isEmpty()) { lines.add(""); continue; }
            var line = new StringBuilder();
            int width = 0;
            for (int i = 0; i < paragraph.length();) {
                int cp = paragraph.codePointAt(i); String ch = new String(Character.toChars(cp)); int cw = font.width(ch);
                if (width + cw > maxWidth && line.length() > 0) { lines.add(line.toString()); line.setLength(0); width = 0; }
                line.append(ch); width += cw; i += Character.charCount(cp);
            }
            if (line.length() > 0) lines.add(line.toString());
        }
        return lines;
    }

    private String blockTitle(Node node) {
        if (node instanceof NativeSimple n) return ts("block." + n.kind);
        if (node instanceof NativeTimed n) return ts("block." + n.type());
        if (node instanceof NativeTransfer n) return ts("block." + n.type());
        if (node instanceof NativeInteract n) return ts("block." + n.type());
        if (node instanceof SfmIf n) return ts("block." + (n.otherwise == null && n.branches.size() == 1 ? "if" : "ifelse"));
        if (node instanceof SfmTrigger n) return n.pulse ? "EVERY PULSE" : "EVERY";
        if (node instanceof SfmRoute n) return n.input ? "INPUT" : "OUTPUT";
        if (node instanceof SfmForget) return "FORGET";
        if (node instanceof SfmName) return "NAME";
        if (node instanceof NativeImport) return ts("block.import");
        if (node instanceof NativeName) return ts("block.name");
        if (node instanceof NativeFunc) return ts("block.func");
        if (node instanceof NativeIf) return ts("block.if");
        if (node instanceof NativeWhile) return ts("block.while");
        if (node instanceof NativeChannel) return ts("block.channel");
        if (node instanceof NativeCall) return ts("block.call");
        return node.type();
    }

    private String dragLabel(String type) { return ts("block." + type); }
}
