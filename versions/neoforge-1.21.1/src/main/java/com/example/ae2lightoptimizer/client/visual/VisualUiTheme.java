package com.example.ae2lightoptimizer.client.visual;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * AE2 工业瓷灰控件 × Scratch 莫兰迪瓷釉积木 统一设计令牌与直边像素原语（NeoForge 1.21.1 本地版）。
 * 所有控件保持 1px 精确高光/暗棱，不使用模糊阴影或发光；左色条与导轨亮度保证满足像素接缝检测。
 */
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

    public static final int AE_BTN = 0xFFD4D7E3;
    public static final int AE_BTN_HOVER = 0xFFE5E8F4;
    public static final int AE_BTN_DOWN = 0xFFAEB3C6;
    public static final int AE_BTN_DIS = 0xFFBCBFCE;
    public static final int AE_BTN_PRIMARY = 0xFF4B73A8;
    public static final int AE_BTN_PRIMARY_HOVER = 0xFF5D87BE;

    public static final int AE_SLOT_BG = 0xFFF3F5F9;
    public static final int AE_SLOT_HOVER = 0xFFFAFDFE;
    public static final int AE_SLOT_FOCUS_BORDER = 0xFF4B84D4;
    public static final int AE_SELECTION = 0xFFB6D4FA;
    public static final int AE_SLOT_SH = 0xFF6A6E82;
    public static final int AE_SLOT_SH_IN = 0xFFC6CAD8;
    public static final int AE_SLOT_HI = 0xFFFFFFFF;
    public static final int AE_ITEM_WELL = 0xFFC9CDD9;

    public static final int CANVAS_BG = 0xFF232432;
    public static final int CANVAS_DOT = 0xFF35384A;
    public static final int CANVAS_EDGE_DARK = 0xFF151621;

    public static final int INK_TEXT = 0xFF202333;
    public static final int INK_MUTED = 0xFF52566B;
    public static final int INK_LIGHT = 0xFFF2F4FA;
    public static final int INK_OK = 0xFF286E56;
    public static final int INK_ERR = 0xFFB53232;
    public static final int FOCUS_ACCENT = 0xFF4B84D4;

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

    public static final BlockTone TONE_SETUP = new BlockTone(0xFFCCCBE3, 0xFF705EA3, 0xFFE6E5F5, 0xFF9E9BBF);
    public static final BlockTone TONE_CONTROL = new BlockTone(0xFFD8C7A9, 0xFFB4853B, 0xFFEDE2CC, 0xFFA7926D);
    public static final BlockTone TONE_SOURCE = new BlockTone(0xFFB5CEE8, 0xFF3E71A0, 0xFFD7E8F7, 0xFF84A4C4);
    public static final BlockTone TONE_TARGET = new BlockTone(0xFFB1D6CE, 0xFF2F7E6D, 0xFFD3ECE6, 0xFF7EA9A0);
    public static final BlockTone TONE_TIMING = new BlockTone(0xFFD8C7A9, 0xFFA67B35, 0xFFEDE2CC, 0xFFA7926D);
    public static final BlockTone TONE_INTERACT = new BlockTone(0xFFD8BDC5, 0xFF984F62, 0xFFEDE0E4, 0xFFA98892);
    public static final BlockTone TONE_LOGIC = new BlockTone(0xFFBBC9E6, 0xFF4769A6, 0xFFDCE5F7, 0xFF8B9DC2);
    public static final BlockTone TONE_NEUTRAL = new BlockTone(0xFFCACDD9, 0xFF666A80, 0xFFE5E7F0, 0xFF9A9EB2);

    /* ---------------- 3. 颜色辅助（保持 0xFF 不透明 alpha） ---------------- */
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

    public static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        g.fill(x, y, x + w, y + 1, color);
        if (h > 1) g.fill(x, y + h - 1, x + w, y + h, color);
        if (h > 2) {
            g.fill(x, y + 1, x + 1, y + h - 1, color);
            if (w > 1) g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
        }
    }

    /* ---------------- 4. AE2 工业控件像素原语 ---------------- */
    public static void drawAePanel(GuiGraphics g, int x, int y, int w, int h, int fill) {
        if (w <= 2 || h <= 2) {
            if (w > 0 && h > 0) g.fill(x, y, x + w, y + h, fill);
            return;
        }
        // 外钢墨边框 + 四角柔和融合像素
        g.fill(x + 1, y, x + w - 1, y + h, AE_BORDER);
        g.fill(x, y + 1, x + w, y + h - 1, AE_BORDER);
        g.fill(x, y, x + 1, y + 1, mix(AE_BORDER, fill, 0.35f));
        g.fill(x + w - 1, y, x + w, y + 1, mix(AE_BORDER, fill, 0.35f));
        g.fill(x, y + h - 1, x + 1, y + h, mix(AE_BORDER, fill, 0.35f));
        g.fill(x + w - 1, y + h - 1, x + w, y + h, mix(AE_BORDER, fill, 0.35f));
        // 主体与顶左 1px 高光 / 底右 1px 暗棱
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        g.fill(x + 1, y + 1, x + w - 2, y + 2, lighten(fill, 0.42f));
        g.fill(x + 1, y + 1, x + 2, y + h - 2, lighten(fill, 0.42f));
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, darken(fill, 0.24f));
        g.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, darken(fill, 0.24f));
    }

    public static void drawAeWell(GuiGraphics g, int x, int y, int w, int h, int bg) {
        if (w <= 2 || h <= 2) return;
        // 外圈顶左深影 / 底右浅亮唇（AE2 标准屏幕凹槽）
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

    public static void drawCanvasGrid(GuiGraphics g, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        g.fill(x, y, x + w, y + h, CANVAS_BG);
        for (int yy = y + 3; yy < y + h - 1; yy += 9) {
            for (int xx = x + 3; xx < x + w - 1; xx += 9) {
                g.fill(xx, yy, xx + 1, yy + 1, CANVAS_DOT);
            }
        }
    }

    public static void drawAeButton(GuiGraphics g, int x, int y, int w, int h, int accentBarColorOrZero,
            boolean enabled, boolean hovered, boolean pressed, boolean primary) {
        if (w <= 2 || h <= 2) return;
        int fill;
        if (!enabled) fill = AE_BTN_DIS;
        else if (primary) fill = pressed ? darken(AE_BTN_PRIMARY, 0.16f) : (hovered ? AE_BTN_PRIMARY_HOVER : AE_BTN_PRIMARY);
        else fill = pressed ? AE_BTN_DOWN : (hovered ? AE_BTN_HOVER : AE_BTN);

        int border = !enabled ? 0xFF83879B
                : (hovered ? AE_SLOT_FOCUS_BORDER : (primary ? 0xFF284266 : AE_BORDER));
        int hi = pressed ? darken(fill, 0.20f) : (enabled ? lighten(fill, primary ? 0.28f : 0.45f) : lighten(fill, 0.14f));
        int sh = pressed ? lighten(fill, 0.22f) : (enabled ? darken(fill, primary ? 0.28f : 0.22f) : darken(fill, 0.10f));

        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        g.fill(x + 1, y + 1, x + w - 2, y + 2, hi);
        g.fill(x + 1, y + 1, x + 2, y + h - 2, hi);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, sh);
        g.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, sh);

        if (accentBarColorOrZero != 0) {
            int barW = w >= 28 ? 3 : 2;
            int barColor = enabled ? accentBarColorOrZero : mix(accentBarColorOrZero, AE_BTN_DIS, 0.55f);
            g.fill(x + 1, y + 1, x + 1 + barW, y + h - 1, barColor);
            if (enabled && !pressed) {
                g.fill(x + 1, y + 1, x + 1 + barW, y + 2, lighten(barColor, 0.25f));
            }
        }
    }

    public static void drawAeFieldWell(GuiGraphics g, int x, int y, int w, int h,
            boolean hovered, boolean focused, boolean hasArrow) {
        if (w <= 2 || h <= 2) return;
        int bg = focused ? AE_SLOT_HOVER : (hovered ? 0xFFF7F9FD : AE_SLOT_BG);
        g.fill(x, y, x + w, y + h, bg);
        if (focused) {
            outline(g, x, y, w, h, AE_SLOT_FOCUS_BORDER);
        } else {
            // AE2 标准凹槽：顶左深灰，底右纯白，内次影淡灰蓝
            g.fill(x, y, x + w - 1, y + 1, hovered ? 0xFF566784 : AE_SLOT_SH);
            g.fill(x, y, x + 1, y + h - 1, hovered ? 0xFF566784 : AE_SLOT_SH);
            g.fill(x, y + h - 1, x + w, y + h, AE_SLOT_HI);
            g.fill(x + w - 1, y, x + w, y + h, AE_SLOT_HI);
            if (w > 4 && h > 4) {
                g.fill(x + 1, y + 1, x + w - 2, y + 2, AE_SLOT_SH_IN);
                g.fill(x + 1, y + 1, x + 2, y + h - 2, AE_SLOT_SH_IN);
            }
        }
        if (hasArrow && w >= 14) {
            int sepX = x + w - 9;
            g.fill(sepX, y + 2, sepX + 1, y + h - 2, 0xFFCFD3E0);
            int ax = sepX + 2;
            int ay = y + h / 2 - 1;
            int ac = focused ? AE_SLOT_FOCUS_BORDER : 0xFF34384E;
            g.fill(ax, ay, ax + 5, ay + 1, ac);
            g.fill(ax + 1, ay + 1, ax + 4, ay + 2, ac);
            g.fill(ax + 2, ay + 2, ax + 3, ay + 3, ac);
        }
    }

    public static void drawAeScrollbar(GuiGraphics g, int x, int y, int h,
            int scroll, int maxScroll, int viewportH, int contentH) {
        if (h < 10 || maxScroll <= 0 || contentH <= 0) return;
        int trackW = 5;
        // 暗金属槽轨
        g.fill(x, y, x + trackW, y + h, 0xFF171824);
        g.fill(x, y, x + 1, y + h, 0xFF0E1019);
        g.fill(x + trackW - 1, y, x + trackW, y + h, 0xFF3E4257);

        int innerH = h - 2;
        int thumbH = Math.max(10, Math.min(innerH, (int) ((long) innerH * Math.max(1, viewportH) / Math.max(1, contentH))));
        int travel = Math.max(0, innerH - thumbH);
        int clamped = Math.max(0, Math.min(maxScroll, scroll));
        int thumbY = y + 1 + (travel == 0 ? 0 : (int) ((long) travel * clamped / maxScroll));

        // 3D 金属滑块 + 居中 3 道抓手横纹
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
    public static void drawMiniItemSlot(GuiGraphics g, ItemStack stack, int x, int y) {
        g.fill(x, y, x + 11, y + 10, AE_ITEM_WELL);
        g.fill(x, y, x + 10, y + 1, 0xFF8C90A4);
        g.fill(x, y, x + 1, y + 9, 0xFF8C90A4);
        g.fill(x, y + 9, x + 11, y + 10, AE_HI);
        g.fill(x + 10, y, x + 11, y + 10, AE_HI);
        if (stack != null && !stack.isEmpty()) {
            var pose = g.pose();
            pose.pushPose();
            try {
                pose.translate(x + 0.5f, y, 0f);
                pose.scale(0.625f, 0.625f, 1f);
                g.renderItem(stack, 0, 0);
            } finally {
                pose.popPose();
            }
        }
    }

    /* ---------------- 5. Scratch 逻辑表达式专用像素原语 ---------------- */
    public static void drawHexBox(GuiGraphics g, int x, int y, int w, int h, int fill, int border, int hi) {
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

    public static void drawDiamondOp(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
        if (w <= 4 || h <= 2) return;
        int mid = (h - 1) / 2;
        for (int dy = 0; dy < h; dy++) {
            int dist = Math.abs(dy - mid);
            int inset = Math.min(w / 2 - 2, dist * 2);
            int x0 = x + inset, x1 = x + w - inset;
            if (x1 <= x0) continue;
            g.fill(x0, y + dy, x1, y + dy + 1, border);
            if (dy > 0 && dy < h - 1 && x1 - x0 > 2) {
                int inner = dy == 1 || dy == 2 ? lighten(fill, 0.30f) : (dy == h - 2 ? darken(fill, 0.16f) : fill);
                g.fill(x0 + 1, y + dy, x1 - 1, y + dy + 1, inner);
            }
        }
    }

    public static void drawGaugePill(GuiGraphics g, int x, int y, int w, int h, int fill, int border, boolean drawTicks) {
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

    public static void drawTagTenon(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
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
        // 左侧紧凑小凸榫（仅向外伸出 2px，不压内部文字）
        if (h >= 8) {
            int py0 = y + h / 2 - 2, py1 = y + h / 2 + 2;
            g.fill(x - 2, py0, x + 1, py1, border);
            g.fill(x - 1, py0 + 1, x + 1, py1 - 1, fill);
        }
    }

    public static void drawResourceGroove(GuiGraphics g, int x, int y, int w, int h, int fill, int border, boolean selected) {
        if (w <= 4 || h <= 2) return;
        int rim = selected ? AE_SLOT_FOCUS_BORDER : border;
        g.fill(x + 1, y, x + w - 1, y + h, rim);
        g.fill(x, y + 1, x + w, y + h - 1, rim);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        g.fill(x + 2, y + 1, x + w - 2, y + 2, lighten(fill, 0.32f));
        g.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, darken(fill, 0.18f));
        // 两端对称浅槽刻口，区分于布尔六角与数量胶囊
        if (h >= 10) {
            int cy = y + h / 2;
            g.fill(x, cy - 1, x + 2, cy + 1, rim);
            g.fill(x + w - 2, cy - 1, x + w, cy + 1, rim);
        }
    }

    public static void drawTooltipCard(GuiGraphics g, int x, int y, int w, int h, int accentColor) {
        if (w <= 2 || h <= 2) return;
        g.fill(x, y, x + w, y + h, 0xF01B1D29);
        outline(g, x, y, w, h, 0xFF6B718A);
        if (accentColor != 0) {
            g.fill(x + 1, y + 1, x + w - 1, y + 3, accentColor);
        }
    }
}
