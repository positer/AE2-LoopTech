package com.example.ae2lightoptimizer.client.visual;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Font;
import net.minecraft.world.item.ItemStack;

/** Flat pixel faces with light from the upper left. All sizes are scaled GUI pixels. */
public final class VisualUiTheme {
    private VisualUiTheme() {}

    /* ---------------- 1. AE2 原生工业外壳与控件色板 ---------------- */
    public static final int AE_PANEL = 0xFFCBCCD4;
    public static final int AE_PANEL_ALT = 0xFFC2C5D0;
    public static final int AE_TRAY = 0xFFB7BAC9;
    public static final int AE_HI = 0xFFF2F3F8;
    public static final int AE_HI_SOFT = 0xFFE3E5EE;
    public static final int AE_SH = 0xFF81859A;
    public static final int AE_BORDER = 0xFF3E4052;

    public static final int AE_BTN = 0xFFCACDDC;
    public static final int AE_BTN_HOVER = 0xFFE2E8FA;
    public static final int AE_BTN_DOWN = 0xFFAEB3C6;
    public static final int AE_BTN_DIS = 0xFFBCBFCE;
    public static final int AE_BTN_PRIMARY = 0xFF435F8A;
    public static final int AE_BTN_PRIMARY_HOVER = 0xFF5375A5;

    public static final int AE_SLOT_BG = 0xFFF2F3F8;
    public static final int AE_SLOT_HOVER = 0xFFFAFDFE;
    public static final int AE_SLOT_FOCUS_BORDER = 0xFF4B84D4;
    public static final int AE_SELECTION = 0xFFB6D4FA;
    public static final int AE_SLOT_SH = 0xFF9497A8;
    public static final int AE_SLOT_SH_IN = 0xFFD9DBE5;
    public static final int AE_SLOT_HI = 0xFFFFFFFF;
    public static final int AE_ITEM_WELL = 0xFFC9CDD9;

    public static final int CANVAS_BG = 0xFF232432;
    public static final int CANVAS_DOT = 0xFF3A3E50;
    public static final int CANVAS_EDGE_DARK = 0xFF151621;

    public static final int INK_TEXT = 0xFF202333;
    public static final int INK_MUTED = 0xFF52566B;
    public static final int INK_LIGHT = 0xFFF2F4FA;
    public static final int INK_OK = 0xFF286E56;
    public static final int INK_ERR = 0xFFB53232;
    public static final int FOCUS_ACCENT = 0xFF4B84D4;

    private static final String[][] ICON = {
        {"blocks", "..........", ".####..##.", ".########.", ".########.", ".....##...", ".###....#.", ".########.", ".########.", ".....##...", ".........."},
        {"code", "..........", "..........", "...#..#...", "..##..##..", ".##....##.", "##......##", ".##....##.", "..##..##..", "...#..#...", ".........."},
        {"imp", "..........", "######....", "#######...", "########..", "##..#####.", "##..#####.", "########..", "#######...", "######....", ".........."},
        {"loop", "......#...", "......##..", ".########.", "##....##..", "##....#...", "...#....##", "..##....##", ".########.", "..##......", "...#......"},
        {"get", "....##....", "....##....", "....##....", ".########.", "..######..", "...####...", "....##....", "##......##", "##########", "##########"},
        {"put", "....##....", "...####...", "..######..", ".########.", "....##....", "....##....", "....##....", "##......##", "##########", "##########"},
        {"wait", ".########.", ".########.", "..##..##..", "..##..##..", "...####...", "...####...", "..##..##..", "..##..##..", ".########.", ".########."},
        {"undo", "...#......", "..##......", ".###......", "########..", "#########.", ".###....##", "..##....##", "...#.#####", ".....####.", ".........."},
        {"search", "..####....", ".##..##...", "##....##..", "##....##..", "##....##..", ".##..##...", "..#####...", "......##..", ".......##.", "........#."},
        {"del", "..........", "....##....", ".########.", "..........", "..######..", "..#.##.#..", "..#.##.#..", "..#.##.#..", "..#.##.#..", "..######.."}
    };

    public static void drawGlyph(GuiGraphicsExtractor g, String name, int x, int y, int color) {
        for (String[] symbol : ICON) {
            if (!symbol[0].equals(name)) continue;
            for (int row = 1; row < symbol.length; row++) {
                String bits = symbol[row];
                for (int left = bits.indexOf('#'); left >= 0;) {
                    int end = bits.indexOf('.', left);
                    if (end < 0) end = bits.length();
                    g.fill(x + left, y + row - 1, x + end, y + row, color);
                    left = bits.indexOf('#', end);
                }
            }
            return;
        }
    }

    /* ---------------- 2. Scratch × AE2 莫兰迪瓷釉 4 阶色板 ---------------- */
    public static final class BlockTone {
        public final int fill, ink, hi, sh;
        BlockTone(int fill, int ink, int hi, int sh) {
            this.fill = fill;
            this.ink = ink;
            this.hi = hi;
            this.sh = sh;
        }
    }

    public static final BlockTone TONE_SETUP = new BlockTone(0xFFCCCAE3, 0xFF7663A6, 0xFFE6E5F5, 0xFF9E9BBF);
    public static final BlockTone TONE_CONTROL = new BlockTone(0xFFD8C7A9, 0xFFB9893C, 0xFFEDE2CC, 0xFFA7926D);
    public static final BlockTone TONE_SOURCE = new BlockTone(0xFFB5CEE9, 0xFF4477A3, 0xFFD7E8F7, 0xFF84A4C4);
    public static final BlockTone TONE_TARGET = new BlockTone(0xFFB1D6D2, 0xFF35806F, 0xFFD3ECE6, 0xFF7EA9A0);
    public static final BlockTone TONE_TIMING = new BlockTone(0xFFD8C7A9, 0xFFA67B35, 0xFFEDE2CC, 0xFFA7926D);
    public static final BlockTone TONE_INTERACT = new BlockTone(0xFFD8BDC5, 0xFF984F62, 0xFFEDE0E4, 0xFFA98892);
    public static final BlockTone TONE_LOGIC = new BlockTone(0xFFBBC9E6, 0xFF4769A6, 0xFFDCE5F7, 0xFF8B9DC2);
    public static final BlockTone TONE_NEUTRAL = new BlockTone(0xFFCACDD9, 0xFF666A80, 0xFFE5E7F0, 0xFF9A9EB2);

    /* ---------------- 3. 颜色辅助（保持 0xFF 不透明 alpha） ---------------- */
    public static String clipEllipsis(Font f, String text, int maxW) {
        if (text == null || text.isEmpty() || maxW <= 4) return "";
        if (f.width(text) <= maxW) return text;
        String ell = "…";
        int ew = f.width(ell);
        if (maxW <= ew) return "";
        return f.plainSubstrByWidth(text, maxW - ew) + ell;
    }

    public static String resourceLabel(Font f, String value, int available) {
        // Only the display is compact. The original is shown on hover, for editing, and in source.
        String shortName = value;
        if (shortName.startsWith("minecraft::fluid/")) {
            shortName = "fluid/" + shortName.substring("minecraft::fluid/".length()).replaceFirst("^minecraft:", "");
        } else if (shortName.startsWith("minecraft::item/")) {
            shortName = shortName.substring("minecraft::item/".length()).replaceFirst("^minecraft:", "");
        } else if (shortName.startsWith("minecraft:") && !shortName.startsWith("minecraft::")) {
            shortName = shortName.substring("minecraft:".length());
        } else if (shortName.startsWith("#minecraft:") && f.width(shortName) > available) {
            shortName = "#" + shortName.substring("#minecraft:".length());
        }
        if (f.width(shortName) <= available) return shortName;
        int split = shortName.lastIndexOf(':');
        if (split >= 0 && split + 1 < shortName.length()) {
            String tail = shortName.substring(split + 1);
            String prefix = shortName.startsWith("#") ? "#…:" : "…:";
            if (f.width(prefix + tail) <= available) return prefix + tail;
        }
        return clipEllipsis(f, shortName, available);
    }

    public static String conditionLabel(Font f, String value, int available) {
        if (value == null || available <= 0) return "";
        if (f.width(value) <= available) return value;
        String shorter = value.replace(" minecraft::item/minecraft:", " ")
                .replace(" minecraft:", " ").replace(" #minecraft:", " #");
        if (f.width(shorter) <= available) return shorter;
        // Keep an entire comparison on screen whenever possible. Never join the head of one clause
        // to the end of another (e.g. "Output has iron … or false)").
        String first = shorter;
        for (String join : new String[]{" and ", " or ", " && ", " || ", " AND ", " OR "}) {
            int at = first.indexOf(join);
            if (at > 0) first = first.substring(0, at);
        }
        String more = first.length() < shorter.length() ? " …" : "";
        int room = available - f.width(more);
        if (room < 10) return clipEllipsis(f, shorter, available);
        if (f.width(first) <= room) return first + more;
        int stop = first.lastIndexOf(' ');
        int start = stop < 0 ? -1 : first.lastIndexOf(' ', stop - 1);
        if (start >= 0) {
            String op = first.substring(start + 1, stop);
            if (op.equals("=") || op.equals("==") || op.equals("!=") || op.equals("<") || op.equals(">")
                    || op.equals("<=") || op.equals(">=")) {
                String suffix = op + first.substring(stop + 1);
                int head = room - f.width(suffix);
                if (head >= 10) return clipEllipsis(f, first.substring(0, start), head) + suffix + more;
            }
        }
        return clipEllipsis(f, first, room) + more;
    }

    public static int commandInk(String type, int fallback) {
        return switch (type) {
            case "get", "input" -> TONE_SOURCE.ink;
            case "put", "output" -> TONE_TARGET.ink;
            case "wait", "redstone", "every", "every_pulse" -> TONE_TIMING.ink;
            case "if", "ifelse", "while", "func", "channel", "call", "break", "done" -> TONE_CONTROL.ink;
            case "import", "name" -> TONE_SETUP.ink;
            case "hit", "touch" -> TONE_INTERACT.ink;
            default -> fallback;
        };
    }

    public static int mix(int a, int b, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return 0xFF000000
                | (Math.round(ar + (br - ar) * k) << 16)
                | (Math.round(ag + (bg - ag) * k) << 8)
                | Math.round(ab + (bb - ab) * k);
    }

    public static int lighten(int c, float amount) {
        return mix(c, 0xFFFFFFFF, amount);
    }

    public static int darken(int c, float amount) {
        return mix(c, 0xFF000000, amount);
    }

    /** Amber outlines exchange blocks. A lit joint marks the insertion boundary. */
    public static void drawReorderTarget(GuiGraphicsExtractor g, int x, int y, int w, int h, VisualDocument.Drop drop) {
        if (drop == VisualDocument.Drop.SWAP) {
            outline(g, x, y, w, h, 0xFF865315);
            outline(g, x + 1, y + 1, w - 2, h - 2, 0xFFFFDC79);
        } else {
            int seam = drop == VisualDocument.Drop.BEFORE ? y : y + h;
            g.fill(x, seam - 1, x + w, seam + 2, 0xFF845B24);
            g.fill(x, seam, x + w, seam + 1, 0xFFFFDB75);
            g.fill(x + 5, seam, x + 12, seam + 2, 0xFFFFDB75);
            g.fill(x + 6, seam + 2, x + 11, seam + 3, 0xFFFFDB75);
            g.fill(x - 1, seam - 2, x + 1, seam + 3, 0xFFFFDB75);
        }
    }

    public static void outline(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        g.fill(x, y, x + w, y + 1, color);
        if (h > 1) g.fill(x, y + h - 1, x + w, y + h, color);
        if (h > 2) {
            g.fill(x, y + 1, x + 1, y + h - 1, color);
            if (w > 1) g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
        }
    }

    /* ---------------- 4. AE2 工业控件像素原语 ---------------- */
    public static void drawAePanel(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill) {
        if (w <= 2 || h <= 2) {
            if (w > 0 && h > 0) g.fill(x, y, x + w, y + h, fill);
            return;
        }
        g.fill(x + 1, y, x + w - 1, y + h, AE_BORDER);
        g.fill(x, y + 1, x + w, y + h - 1, AE_BORDER);
        g.fill(x, y, x + 1, y + 1, mix(AE_BORDER, fill, 0.35f));
        g.fill(x + w - 1, y, x + w, y + 1, mix(AE_BORDER, fill, 0.35f));
        g.fill(x, y + h - 1, x + 1, y + h, mix(AE_BORDER, fill, 0.35f));
        g.fill(x + w - 1, y + h - 1, x + w, y + h, mix(AE_BORDER, fill, 0.35f));
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        g.fill(x + 1, y + 1, x + w - 2, y + 2, lighten(fill, 0.42f));
        g.fill(x + 1, y + 1, x + 2, y + h - 2, lighten(fill, 0.42f));
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, darken(fill, 0.24f));
        g.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, darken(fill, 0.24f));
    }

    public static void drawAeWell(GuiGraphicsExtractor g, int x, int y, int w, int h, int bg) {
        if (w <= 2 || h <= 2) return;
        g.fill(x, y, x + w, y + h, bg);
        g.fill(x, y, x + w - 1, y + 1, 0xFF535668);
        g.fill(x, y, x + 1, y + h - 1, 0xFF535668);
        g.fill(x, y + h - 1, x + w, y + h, 0xFFECEEF6);
        g.fill(x + w - 1, y, x + w, y + h, 0xFFECEEF6);
        if (w > 4 && h > 4) {
            g.fill(x + 1, y + 1, x + w - 1, y + 2, CANVAS_EDGE_DARK);
            g.fill(x + 1, y + 1, x + 2, y + h - 1, CANVAS_EDGE_DARK);
        }
    }

    public static void drawCanvasGrid(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        g.fill(x, y, x + w, y + h, CANVAS_BG);
        for (int yy = y + 3; yy < y + h - 1; yy += 9) {
            for (int xx = x + 3; xx < x + w - 1; xx += 9) {
                g.fill(xx, yy, xx + 1, yy + 1, CANVAS_DOT);
            }
        }
    }

    // Adjacent keys share a tray. Avoid a heavy double frame between neighboring controls.
    /** A pressed key sits flush with the native settings button, with a single pixel of reflected light. */
    public static void drawModeKey(GuiGraphicsExtractor g, int x, int y, int w, boolean selected, boolean hovered) {
        int edge = hovered ? 0xFF31598B : AE_BORDER;
        int face = selected ? (hovered ? 0xFF52698F : 0xFF5C607B) : (hovered ? 0xFFB7D5F7 : 0xFFA5A9BE);
        int hi = selected ? 0xFF424660 : hovered ? 0xFFF1FAFF : 0xFFE3E4EF;
        int lo = selected ? 0xFF9094AD : hovered ? 0xFF6F93BE : 0xFF787D96;
        g.fill(x, y, x + w, y + 20, edge);
        g.fill(x + 1, y + 1, x + w - 1, y + 19, face);
        g.fill(x + 1, y + 1, x + w - 2, y + 2, hi);
        g.fill(x + 1, y + 2, x + 2, y + 18, hi);
        g.fill(x + 2, y + 18, x + w - 1, y + 19, lo);
        g.fill(x + w - 2, y + 1, x + w - 1, y + 18, lo);
    }

    public static void drawTrayKey(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean enabled, boolean hover, boolean down) {
        int fill = !enabled ? AE_BTN_DIS : down ? AE_BTN_DOWN : hover ? AE_BTN_HOVER : AE_BTN;
        int light = !enabled ? 0xFFCFD1DC : hover ? 0xFFFFFFFF : 0xFFF4F4FF;
        int shade = !enabled ? 0xFF9FA3B6 : hover ? 0xFF6785B4 : 0xFF85899F;
        int top = down ? shade : light, bottom = down ? light : shade;
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y, x + w - 1, y + 1, top);
        g.fill(x, y + 1, x + 1, y + h - 1, top);
        g.fill(x + 1, y + h - 1, x + w, y + h, bottom);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, bottom);
        if (enabled && !down) {
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, hover ? 0xFFB0C6E7 : 0xFFB0B5C8);
        }
    }

    public static void drawAeButton(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent,
            boolean enabled, boolean hovered, boolean pressed, boolean primary) {
        if (w < 4 || h < 4) return;
        boolean hot = enabled && hovered;
        boolean down = enabled && pressed;
        int fill = !enabled ? AE_BTN_DIS : primary ? (hot ? AE_BTN_PRIMARY_HOVER : AE_BTN_PRIMARY)
                : down ? AE_BTN_DOWN : hot ? AE_BTN_HOVER : AE_BTN;
        int rim = !enabled ? 0xFF8F93A7 : hot ? 0xFF3D6497 : primary ? 0xFF2D456A : 0xFF666A82;
        int hi = !enabled ? 0xFFCED1DE : primary ? 0xFF8EAFD8 : hot ? AE_SLOT_HI : 0xFFF4F4FF;
        int lo = !enabled ? 0xFFA9ADBF : primary ? 0xFF354E76 : hot ? 0xFF8EA4C8 : 0xFF8D91A7;
        g.fill(x, y, x + w, y + h, rim);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        g.fill(x + 1, y + 1, x + w - 2, y + 2, down ? lo : hi);
        g.fill(x + 1, y + 2, x + 2, y + h - 2, down ? lo : hi);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, down ? hi : lo);
        g.fill(x + w - 2, y + 1, x + w - 1, y + h - 2, down ? hi : lo);
        if (accent != 0) {
            int color = enabled ? accent : mix(accent, AE_BTN_DIS, 0.55f);
            int right = x + (w >= 28 ? 4 : 3);
            g.fill(x + 1, y + 1, right, y + h - 1, color);
            g.fill(x + 1, y + 1, right, y + 2, lighten(color, 0.36f));
            g.fill(x + 1, y + h - 2, right, y + h - 1, darken(color, 0.2f));
        }
    }

    public static void drawAeFieldWell(GuiGraphicsExtractor g, int x, int y, int w, int h,
            boolean hovered, boolean focused, boolean hasArrow) {
        if (w < 3 || h < 3) return;
        int shade = focused ? 0xFF355F99 : hovered ? 0xFF6384AE : AE_SLOT_SH;
        int light = focused ? AE_SLOT_FOCUS_BORDER : AE_SLOT_HI;
        g.fill(x, y, x + w, y + h, focused || hovered ? AE_SLOT_HOVER : AE_SLOT_BG);
        g.fill(x, y, x + w - 1, y + 1, shade);
        g.fill(x, y + 1, x + 1, y + h - 1, shade);
        g.fill(x, y + h - 1, x + w, y + h, light);
        g.fill(x + w - 1, y, x + w, y + h - 1, light);
        if (h >= 14 && w >= 5) {
            g.fill(x + 1, y + 1, x + w - 1, y + 2, focused ? AE_SELECTION : AE_SLOT_SH_IN);
        }
        if (hasArrow && w >= 14) {
            int ax = x + w - 7, ay = y + h / 2 - 1;
            int ac = focused || hovered ? 0xFF315F94 : 0xFF34384E;
            if (hovered) g.fill(ax - 2, y + 1, x + w - 1, y + h - 1, 0xFFDBE7F8);
            g.fill(ax, ay, ax + 1, ay + 1, ac);
            g.fill(ax + 4, ay, ax + 5, ay + 1, ac);
            g.fill(ax + 1, ay + 1, ax + 2, ay + 2, ac);
            g.fill(ax + 3, ay + 1, ax + 4, ay + 2, ac);
            g.fill(ax + 2, ay + 2, ax + 3, ay + 3, ac);
        }
    }

    // One continuous compact stack profile for command rows, C-frame shoulders and feet.
    public static void drawJoint(GuiGraphicsExtractor g, int x, int y, int fill) {
        int shade = darken(fill, 0.27f);
        g.fill(x + 4, y, x + 13, y + 1, shade);
        g.fill(x + 5, y - 1, x + 12, y + 1, fill);
        g.fill(x + 6, y + 1, x + 11, y + 2, shade);
    }

    public static void drawAeScrollbar(GuiGraphicsExtractor g, int x, int y, int h,
            int scroll, int maxScroll, int viewportH, int contentH) {
        if (h < 10 || maxScroll <= 0 || contentH <= 0) return;
        int trackW = 5;
        g.fill(x, y, x + trackW, y + h, 0xFF171824);
        g.fill(x, y, x + 1, y + h, 0xFF0E1019);
        g.fill(x + trackW - 1, y, x + trackW, y + h, 0xFF3E4257);

        int innerH = h - 2;
        int thumbH = Math.max(10, Math.min(innerH, (int) ((long) innerH * Math.max(1, viewportH) / Math.max(1, contentH))));
        int travel = Math.max(0, innerH - thumbH);
        int clamped = Math.max(0, Math.min(maxScroll, scroll));
        int thumbY = y + 1 + (travel == 0 ? 0 : (int) ((long) travel * clamped / maxScroll));

        g.fill(x, thumbY, x + trackW, thumbY + thumbH, AE_PANEL);
        g.fill(x, thumbY, x + trackW - 1, thumbY + 1, AE_HI);
        g.fill(x, thumbY, x + 1, thumbY + thumbH - 1, AE_HI);
        g.fill(x, thumbY + thumbH - 1, x + trackW, thumbY + thumbH, AE_BORDER);
        g.fill(x + trackW - 1, thumbY, x + trackW, thumbY + thumbH, AE_SH);
        if (thumbH >= 12) {
            int mid = thumbY + thumbH / 2;
            g.fill(x + 1, mid - 2, x + trackW - 1, mid - 1, AE_SH);
            g.fill(x + 1, mid, x + trackW - 1, mid + 1, AE_SH);
            g.fill(x + 1, mid + 2, x + trackW - 1, mid + 3, AE_SH);
        }
    }

    /** 11×10 AE2 内凹小格 + 0.625f 缩放原生物品，精确内嵌 12px 槽高。 */
    public static void drawMiniItemSlot(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        g.fill(x, y, x + 11, y + 10, AE_ITEM_WELL);
        g.fill(x, y, x + 10, y + 1, 0xFF8C90A4);
        g.fill(x, y, x + 1, y + 9, 0xFF8C90A4);
        g.fill(x, y + 9, x + 11, y + 10, AE_HI);
        g.fill(x + 10, y, x + 11, y + 10, AE_HI);
        if (stack != null && !stack.isEmpty()) {
            var pose = g.pose();
            pose.pushMatrix();
            try {
                pose.translate(x + 0.5f, y);
                pose.scale(0.625f, 0.625f);
                g.item(stack, 0, 0);
            } finally {
                pose.popMatrix();
            }
        }
    }

    /* ---------------- 5. Scratch 逻辑表达式专用像素原语 ---------------- */
    public static void drawHexBox(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border, int hi) {
        if (w <= 4 || h <= 2) return;
        int m = Math.min(5, Math.min(w / 4, h / 2));
        for (int dy = 0; dy < h; dy++) {
            int inset = Math.max(Math.max(0, m - dy), Math.max(0, m - (h - 1 - dy)));
            int x0 = x + inset, x1 = x + w - inset;
            if (x1 <= x0) continue;
            if (dy == 0 || dy == h - 1) {
                g.fill(x0, y + dy, x1, y + dy + 1, border);
            } else {
                g.fill(x0, y + dy, x0 + 1, y + dy + 1, border);
                g.fill(x1 - 1, y + dy, x1, y + dy + 1, border);
                if (x1 - x0 > 2) {
                    int rowColor = dy == 1 ? hi : (dy == h - 2 ? darken(fill, 0.16f) : fill);
                    g.fill(x0 + 1, y + dy, x1 - 1, y + dy + 1, rowColor);
                }
            }
        }
    }

    public static void drawDiamondOp(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
        if (w <= 4 || h <= 2) return;
        for (int dy = 0; dy < h; dy++) {
            int dist = Math.abs(2 * dy - h + 1) / 2;
            int inset = Math.min(w / 2 - 3, dist + Math.max(0, dist - h / 4));
            int x0 = x + inset, x1 = x + w - inset;
            if (x1 <= x0) continue;
            g.fill(x0, y + dy, x1, y + dy + 1, border);
            if (dy > 0 && dy < h - 1 && x1 - x0 > 2) {
                int inner = dy == 1 || dy == 2 ? lighten(fill, 0.30f) : (dy == h - 2 ? darken(fill, 0.16f) : fill);
                int rim = dist >= h / 4 ? 2 : 1;
                g.fill(x0 + rim, y + dy, x1 - rim, y + dy + 1, inner);
            }
        }
    }

    public static void drawGaugePill(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border, boolean drawTicks) {
        if (w <= 4 || h <= 2) return;
        for (int dy = 0; dy < h; dy++) {
            int inset = (dy == 0 || dy == h - 1) ? 2 : (dy == 1 || dy == h - 2) ? 1 : 0;
            int x0 = x + inset, x1 = x + w - inset;
            if (x1 <= x0) continue;
            if (dy == 0 || dy == h - 1) {
                g.fill(x0, y + dy, x1, y + dy + 1, border);
            } else {
                g.fill(x0, y + dy, x0 + 1, y + dy + 1, border);
                g.fill(x1 - 1, y + dy, x1, y + dy + 1, border);
                if (x1 - x0 > 2) {
                    int rowColor = dy == 1 ? AE_SLOT_HI : (dy == h - 2 ? darken(fill, 0.12f) : fill);
                    g.fill(x0 + 1, y + dy, x1 - 1, y + dy + 1, rowColor);
                }
            }
        }
        if (drawTicks && w >= 24 && h >= 10) {
            g.fill(x + w - 7, y + 3, x + w - 6, y + h - 3, 0xFF9EA5B8);
            g.fill(x + w - 4, y + 3, x + w - 3, y + h - 3, 0xFF7B8296);
        }
    }

    public static void drawTagTenon(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
        if (w <= 4 || h <= 2) return;
        for (int dy = 0; dy < h; dy++) {
            int inset = (dy == 0 || dy == h - 1) ? 2 : (dy == 1 || dy == h - 2) ? 1 : 0;
            int x0 = x + inset, x1 = x + w - inset;
            if (x1 <= x0) continue;
            if (dy == 0 || dy == h - 1) {
                g.fill(x0, y + dy, x1, y + dy + 1, border);
            } else {
                g.fill(x0, y + dy, x0 + 1, y + dy + 1, border);
                g.fill(x1 - 1, y + dy, x1, y + dy + 1, border);
                if (x1 - x0 > 2) {
                    int c = dy == 1 ? lighten(fill, 0.35f) : (dy == h - 2 ? darken(fill, 0.18f) : fill);
                    g.fill(x0 + 1, y + dy, x1 - 1, y + dy + 1, c);
                }
            }
        }
        if (h >= 8) {
            int py0 = y + h / 2 - 2, py1 = y + h / 2 + 2;
            g.fill(x - 2, py0, x + 1, py1, border);
            g.fill(x - 1, py0 + 1, x + 1, py1 - 1, fill);
        }
    }

    public static void drawResourceGroove(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border, boolean selected) {
        if (w <= 4 || h <= 2) return;
        int rim = selected ? AE_SLOT_FOCUS_BORDER : border;
        g.fill(x + 1, y, x + w - 1, y + h, rim);
        g.fill(x, y + 1, x + w, y + h - 1, rim);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        g.fill(x + 2, y + 1, x + w - 2, y + 2, lighten(fill, 0.32f));
        g.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, darken(fill, 0.18f));
        if (h >= 10) {
            int cy = y + h / 2;
            g.fill(x, cy - 1, x + 2, cy + 1, rim);
            g.fill(x + w - 2, cy - 1, x + w, cy + 1, rim);
        }
    }

    public static void drawTooltipCard(GuiGraphicsExtractor g, int x, int y, int w, int h, int accentColor) {
        if (w <= 2 || h <= 2) return;
        g.fill(x, y, x + w, y + h, 0xF01B1D29);
        outline(g, x, y, w, h, 0xFF6B718A);
        if (accentColor != 0) {
            g.fill(x + 1, y + 1, x + w - 1, y + 3, accentColor);
        }
    }
}
