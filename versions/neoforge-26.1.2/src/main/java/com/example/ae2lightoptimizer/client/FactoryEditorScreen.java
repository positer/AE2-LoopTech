package com.example.ae2lightoptimizer.client;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.AE2Button;
import com.example.ae2lightoptimizer.client.visual.VisualUiTheme;
import com.example.ae2lightoptimizer.factory.FactoryCompletion;
import com.example.ae2lightoptimizer.factory.FactoryCompiler;
import com.example.ae2lightoptimizer.factory.FactoryEditorMenu;
import com.example.ae2lightoptimizer.mixin.MultiLineEditBoxAccess;
import com.example.ae2lightoptimizer.mixin.MultilineSelectionAccess;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.MultilineTextField;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;

public final class FactoryEditorScreen extends AEBaseScreen<FactoryEditorMenu> {
    private MultiLineEditBox editor;
    private net.minecraft.client.gui.components.AbstractWidget statusHover;
    private FactoryIconButton saveButton, uploadButton;
    private String synced = "";
    private int resourceClickButton = -1;
    private PrototypeBlocks blocks;
    private boolean blocksMode = true;

    public FactoryEditorScreen(FactoryEditorMenu menu, Inventory inventory, Component title, ScreenStyle style) {
        super(menu, inventory, title, style);
        if(menu.isPanel()) {
            var recipeTab = new appeng.client.gui.widgets.TabButton(appeng.util.Icon.TAB_PROCESSING,
                    Component.translatable("gui.ae2lpt.factory.recipe_page"), button -> menu.recipePage());
            recipeTab.setStyle(appeng.client.gui.widgets.TabButton.Style.HORIZONTAL);
            widgets.add("recipePage", recipeTab);
            widgets.add("upload", uploadButton = new FactoryIconButton(appeng.util.Icon.ARROW_UP, "gui.ae2lpt.factory.upload", () -> {
                if (!finishPrototypeEdit()) return;
                saveCurrentCode();
                minecraft.setScreen(new FactoryUploadScreen(this,menu));
            }));
        }
        widgets.add("save", saveButton = new FactoryIconButton(appeng.util.Icon.ENTER, "gui.ae2lpt.factory.save", this::saveCurrentCode));
        // Configuration-bar settings button toggles native code and the pixel-matched preferred light block page.
        widgets.add("visualPage", new FactoryIconButton(appeng.util.Icon.COG, "gui.ae2lpt.factory.visual.open", this::toggleBlocksMode));
    }

    /** Current code-page text; the visual editor starts from this exact value without trimming or newline conversion. */
    public String currentEditorSource() {
        return editor == null ? menu.code() : editor.getValue();
    }

    /** Write visual edits back into the native code editor so returning or saving keeps them. */
    public boolean setEditorSource(String source) {
        if (editor == null || source == null || source.length() > FactoryCompiler.MAX_SOURCE_LENGTH) return false;
        editor.setValue(source);
        if (blocks != null) { blocks.loadFromSource(source); blocks.clearDirty(); }
        // Treat the visual write-back as local typing: never let a stale server snapshot overwrite it.
        synced = menu.code();
        return true;
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (blocksMode && blocks != null && mouseX >= leftPos + 8 && mouseX < leftPos + 354
                && mouseY >= topPos + 30 && mouseY < topPos + 126) return blocks.scroll(scrollY);
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Trigger the existing chunked save path with the code-page text (which the visual page updated first). */
    public void requestSave() {
        syncPrototypeToEditor();
        if (editor != null) menu.saveCode(editor.getValue());
    }

    @Override protected void init() {
        String previous = editor == null ? menu.code() : editor.getValue();
        super.init();
        editor = MultiLineEditBox.builder().setX(leftPos + 8).setY(topPos + 30)
                .setPlaceholder(Component.literal("import A")).setShowBackground(true)
                .build(font, 344, 96, Component.translatable("gui.ae2lpt.factory.code_page"));
        editor.setCharacterLimit(FactoryCompiler.MAX_SOURCE_LENGTH);
        editor.setValue(previous);
        addRenderableWidget(editor);
        addModeTabs();
        if (blocks == null) {
            blocks = new PrototypeBlocks((key, args) -> Component.translatable("gui.ae2lpt.factory.quick." + key, args).getString());
            blocks.loadFromSource(previous);
        }
        else if (!blocks.isDirty() && !blocks.source().equals(previous)) blocks.loadFromSource(previous);
        applyEditorMode();
        statusHover=new net.minecraft.client.gui.components.AbstractWidget(leftPos+8,topPos+128,344,14,Component.empty()) {
            @Override protected void extractWidgetRenderState(net.minecraft.client.gui.GuiGraphicsExtractor graphics,int mouseX,int mouseY,float delta) {}
            @Override protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput output){defaultButtonNarrationText(output);}
        };
        addRenderableWidget(statusHover);
    }

    @Override protected void updateBeforeRender() {
        super.updateBeforeRender();
        if (blocks != null) blocks.updateLanguage(net.minecraft.locale.Language.getInstance());
        if (editor != null && !synced.equals(menu.code())) {
            // Server synchronisation may seed an untouched editor but must never overwrite local typing.
            if (editor.getValue().equals(synced)) editor.setValue(menu.code());
            if (blocks != null && !blocks.isDirty()) blocks.loadFromSource(editor.getValue());
            synced = menu.code();
        }
        saveButton.active = menu.hasFactoryPattern();
        if(uploadButton!=null) uploadButton.active = menu.hasRecipePattern();
        setTextContent("dialog_title", Component.translatable("item.ae2lpt.loop_factory_pattern_encoding_panel"));
        var fullStatus=FactoryMessages.status(menu.displayStatus());
        int statusWidth = 344 - font.width(FactoryCompiler.MAX_SOURCE_LENGTH + "/" + FactoryCompiler.MAX_SOURCE_LENGTH) - 12;
        String text=fullStatus.getString();String shown=font.plainSubstrByWidth(text,statusWidth);
        if(!shown.equals(text))shown=font.plainSubstrByWidth(text,statusWidth-font.width("..."))+"...";
        setTextContent("status",Component.literal(shown).withStyle(FactoryMessages.isError(menu.displayStatus())?net.minecraft.ChatFormatting.RED:net.minecraft.ChatFormatting.DARK_GRAY));
        if (statusHover != null) {
            statusHover.visible = !blocksMode;
            statusHover.setWidth(statusWidth);
            statusHover.setMessage(fullStatus);
            statusHover.setTooltip(blocksMode || text.isEmpty() ? null : net.minecraft.client.gui.components.Tooltip.create(fullStatus));
        }
    }

    /** Reachable full visual editor (JEI resource drops, logic/condition builder, complete DSL editing) via right-click on the settings gear. */
    public boolean openVisualEditor() {
        if (minecraft == null || !finishPrototypeEdit()) return false;
        syncPrototypeToEditor();
        minecraft.setScreen(new FactoryVisualScreen(this, menu, currentEditorSource()));
        return true;
    }
    // Keep the settings gear and the native menu intact. Narrow translations use text-only tabs.
    private void addModeTabs() {
        Component blocksLabel = Component.translatable("gui.ae2lpt.factory.tab.blocks");
        Component codeLabel = Component.translatable("gui.ae2lpt.factory.tab.code");
        int end = leftPos + 251;
        int titleWidth = font.width(Component.translatable("item.ae2lpt.loop_factory_pattern_encoding_panel"));
        int room = 251 - 8 - titleWidth - 5;
        int bw = Math.max(39, font.width(blocksLabel) + 21);
        int cw = Math.max(39, font.width(codeLabel) + 21);
        boolean icons = bw + cw + 1 <= room;
        if (!icons) {
            bw = font.width(blocksLabel) + 7;
            cw = font.width(codeLabel) + 7;
        }
        boolean compact = bw + cw + 1 > room;
        if (compact) { bw = 20; cw = 20; }
        addModeTab(end - cw - bw - 1, bw, blocksLabel, true, icons, compact);
        addModeTab(end - cw, cw, codeLabel, false, icons, compact);
    }

    private void addModeTab(int x, int width, Component label, boolean page, boolean icons, boolean compact) {
        AE2Button button = new AE2Button(x, topPos + 5, width, 20, label, ignored -> setBlocksMode(page)) {
            @Override public void extractContents(net.minecraft.client.gui.GuiGraphicsExtractor g, int mx, int my, float tick) {
                boolean activePage = blocksMode == page;
                boolean hover = isHovered() || (isFocused() && minecraft.getLastInputType().isKeyboard());
                int text = activePage ? 0xFFFFFFFF : VisualUiTheme.AE_BORDER;
                VisualUiTheme.drawModeKey(g, getX(), getY(), getWidth(), activePage, hover);
                int content = (compact ? 0 : font.width(label)) + (icons ? 12 : compact ? 10 : 0);
                int tx = getX() + (getWidth() - content + 1) / 2;
                if (icons || compact) {
                    VisualUiTheme.drawGlyph(g, page ? "blocks" : "code", tx, getY() + 5, text);
                    tx += 12;
                }
                if (!compact) g.text(font, label, tx, getY() + 6, text, false);
            }
        };
        if (compact) button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(label));
        addRenderableWidget(button);
    }

    private boolean finishPrototypeEdit() {
        return !blocksMode || blocks == null || blocks.finishEdit();
    }

    public void toggleBlocksMode() { setBlocksMode(!blocksMode); }
    public void setBlocksMode(boolean on) {
        if (blocksMode == on) return;
        if (!on && !finishPrototypeEdit()) return;
        if (!on) syncPrototypeToEditor();
        blocksMode = on;
        if (on && blocks != null) {
            blocks.loadFromSource(editor != null ? editor.getValue() : menu.code());
            blocks.clearDirty();
        }
        applyEditorMode();
    }
    public boolean blocksMode() { return blocksMode; }
    public java.util.List<PrototypeBlocks.SlotBox> prototypeSlots() { return blocksMode && blocks != null ? blocks.slotBoxes(leftPos, topPos) : java.util.List.of(); }
    public boolean dropPrototypeItem(String key, String itemId) {
        if (!blocksMode || blocks == null) return false;
        boolean ok = blocks.dropItemToSlot(key, itemId);
        if (ok) syncPrototypeToEditor();
        return ok;
    }
    private void applyEditorMode() {
        if (editor != null) {
            editor.visible = !blocksMode;
            if (blocksMode) editor.setFocused(false);
        }
    }
    private void syncPrototypeToEditor() {
        if (blocks != null && blocks.isDirty() && editor != null) {
            editor.setValue(blocks.source());
            synced = menu.code();
            blocks.clearDirty();
        }
    }
    private void saveCurrentCode() {
        if (!finishPrototypeEdit()) return;
        syncPrototypeToEditor();
        if (editor != null) menu.saveCode(editor.getValue());
    }

    @Override public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        if (blocksMode && blocks != null) {
            blocks.render(graphics, leftPos, topPos, font, mouseX, mouseY);
        }
    }

    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if ((event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0 && event.key() == GLFW.GLFW_KEY_S) {
            if (menu.hasFactoryPattern()) saveCurrentCode();
            return true;
        }
        if (blocksMode && blocks != null) {
            if (blocks.isTextEditing() && (event.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0 && event.key() == GLFW.GLFW_KEY_V) { if (blocks.pasteText(minecraft.keyboardHandler.getClipboard())) return true; }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE && blocks.escape()) return true;
            if (blocks.keyPressed(event.key(), event.modifiers())) return true;
        }
        if (editor != null && editor.isFocused()) {
            int keyCode = event.key();
            boolean shift = (event.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
            if (keyCode == GLFW.GLFW_KEY_TAB) {
                applyIndent(shift);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                insertIndentedNewline();
                return true;
            }
        }
        // The code editor owns the inventory key as text. Escape remains the only close key.
        if (minecraft != null && minecraft.options.keyInventory.matches(event)) return true;
        return super.keyPressed(event);
    }

    @Override public void drawBG(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int x, int y, int mx, int my, float delta) {
        super.drawBG(graphics, x, y, mx, my, delta);
        for (var slot : menu.slots) if (slot.isActive())
            appeng.client.gui.style.Blitter.icon(appeng.util.Icon.SLOT_BACKGROUND)
                    .dest(x + slot.x - 1, y + slot.y - 1).blit(graphics);
    }

    /** The single code editor shared by terminal and encoder-panel code pages. */
    public net.minecraft.client.renderer.Rect2i getCodeDropArea() {
        return editor == null ? new net.minecraft.client.renderer.Rect2i(0, 0, 0, 0)
                : new net.minecraft.client.renderer.Rect2i(editor.getX(), editor.getY(), editor.getWidth(), editor.getHeight());
    }

    public boolean canInsertCode(String text) {
        if (editor == null || !editor.visible || !editor.active || text.isEmpty() || text.length() > 4096) return false;
        var field = textField();
        return (long) field.value().length() - field.getSelectedText().length() + text.length() <= field.characterLimit();
    }

    /** Insert the complete identifier at the existing caret, replacing only the native selection. */
    public boolean insertCodeAtCursor(String text) {
        if (!canInsertCode(text)) return false;
        var field = textField();
        int limit = field.characterLimit();
        int selected = field.getSelectedText().length();
        // Native insertion truncation does not credit the selected characters before replacing them.
        // Preflight the final size, then allow that replacement without truncating an identifier.
        field.setCharacterLimit((int) Math.min(Integer.MAX_VALUE, (long) limit + selected));
        try {
            field.insertText(text);
        } finally {
            field.setCharacterLimit(limit);
        }
        setFocused(editor);
        editor.setFocused(true);
        return true;
    }

    private boolean insertCarriedResource(double mouseX, double mouseY, int button) {
        if (editor == null || !editor.visible || !editor.active || !editor.isMouseOver(mouseX, mouseY)
                || (button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT)) return false;
        // Only the cursor-held stack participates; an encoder in the player's hand must not hijack caret clicks.
        var carried = menu.getCarried();
        if (carried.isEmpty()) return false;
        String text;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            text = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(carried.getItem()).toString();
        } else {
            var view = ContainerResourceIds.inspect(carried);
            text = view.container() ? String.join(" & ", new java.util.LinkedHashSet<>(view.contents()))
                    : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(carried.getItem()).toString();
        }
        // Empty containers and insufficient text capacity consume the UI click without altering text or items.
        insertCodeAtCursor(text);
        resourceClickButton = button;
        return true;
    }

    @Override public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (blocksMode && blocks != null && blocks.charTypedChar((char) event.codepoint())) return true;
        return super.charTyped(event);
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && event.x() >= leftPos + 256 && event.x() < leftPos + 276 && event.y() >= topPos + 5 && event.y() < topPos + 25) return openVisualEditor();
        if (blocksMode && blocks != null) {
            int lx = (int) Math.floor(event.x() - leftPos), ly = (int) Math.floor(event.y() - topPos);
            if (lx < 8 || lx > 354 || ly < 30 || ly > 125) blocks.cancelGesture();
            else {
                if (event.button() == 0) blocks.press(lx, ly);
                else blocks.cancelGesture();
                return true;
            }
        }
        if (insertCarriedResource(event.x(), event.y(), event.button())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if (blocksMode && blocks != null && event.button() == 0 && blocks.release(
                (int) Math.floor(event.x() - leftPos), (int) Math.floor(event.y() - topPos))) return true;
        if (event.button() == resourceClickButton) { resourceClickButton = -1; return true; }
        return super.mouseReleased(event);
    }

    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        if (blocksMode && blocks != null && event.button() == 0 && blocks.drag(
                (int) Math.floor(event.x() - leftPos), (int) Math.floor(event.y() - topPos))) return true;
        if (event.button() == resourceClickButton) return true;
        return super.mouseDragged(event, dx, dy);
    }

    private MultilineTextField textField() {
        return ((MultiLineEditBoxAccess) editor).ae2lf$textField();
    }

    private void applyIndent(boolean outdent) {
        var field = textField();
        applyEdit(FactoryCompletion.indent(field.value(), anchor(field), field.cursor(), outdent));
    }

    private void insertIndentedNewline() {
        var field = textField();
        applyEdit(FactoryCompletion.newline(field.value(), anchor(field), field.cursor()));
    }

    private int anchor(MultilineTextField field) {
        return ((MultilineSelectionAccess) field).ae2lf$selectionAnchor();
    }

    private void applyEdit(FactoryCompletion.Edit edit) {
        var field = textField();
        // Never let the native field truncate the end of a full program.
        if (edit.text().length() > field.characterLimit()) return;
        field.setSelecting(false);
        field.setValue(edit.text());
        field.seekCursor(Whence.ABSOLUTE, edit.anchor());
        if (edit.anchor() != edit.cursor()) {
            field.setSelecting(true);
            field.seekCursor(Whence.ABSOLUTE, edit.cursor());
            field.setSelecting(false);
        }
    }
}
