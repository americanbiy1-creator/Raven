package keystrokesmod.client.clickgui.apple;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.lwjgl.input.Mouse;

import keystrokesmod.client.main.Raven;
import keystrokesmod.client.module.Module;
import keystrokesmod.client.module.Module.ModuleCategory;
import keystrokesmod.client.module.setting.Setting;
import keystrokesmod.client.module.setting.impl.ButtonSetting;
import keystrokesmod.client.module.setting.impl.ComboSetting;
import keystrokesmod.client.module.setting.impl.DescriptionSetting;
import keystrokesmod.client.module.setting.impl.DoubleSliderSetting;
import keystrokesmod.client.module.setting.impl.RGBSetting;
import keystrokesmod.client.module.setting.impl.SliderSetting;
import keystrokesmod.client.module.setting.impl.TickSetting;
import keystrokesmod.client.utils.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;

/**
 * AppleClickGui - a single, modern, macOS-inspired click GUI window.
 *
 * The whole interface lives inside one rounded "card" centered on the
 * screen. The card has a translucent dark titlebar with traffic-light
 * dots, a sidebar on the left listing categories, and a scrollable
 * main area listing modules in the selected category. Selecting a
 * module reveals its settings inline.
 */
public class AppleClickGui extends GuiScreen {

    // Layout constants - all coordinates are screen relative; the window
    // itself is centered on the screen each frame.
    private static final int WINDOW_W = 600;
    private static final int WINDOW_H = 400;
    private static final int TITLE_H = 32;
    private static final int SIDEBAR_W = 140;
    private static final int CAT_ROW_H = 26;
    private static final int MOD_ROW_H = 30;
    private static final int SETTING_ROW_H = 22;
    private static final int CORNER_RADIUS = 12;

    // Apple style palette (ARGB).
    private static final int COLOR_DIM_BG       = 0xA0000000;
    private static final int COLOR_WINDOW_BG    = 0xFF1E1E22;
    private static final int COLOR_TITLEBAR     = 0xFF2A2A2E;
    private static final int COLOR_SIDEBAR_BG   = 0xFF1A1A1D;
    private static final int COLOR_SIDEBAR_SEL  = 0xFF3A3A40;
    private static final int COLOR_SIDEBAR_HOV  = 0x33FFFFFF;
    private static final int COLOR_DIVIDER      = 0x33FFFFFF;
    private static final int COLOR_CARD         = 0xFF26262A;
    private static final int COLOR_CARD_HOVER   = 0xFF303035;
    private static final int COLOR_TEXT         = 0xFFEFEFEF;
    private static final int COLOR_TEXT_DIM     = 0xFF9A9A9F;
    private static final int COLOR_ACCENT       = 0xFF0A84FF; // macOS accent blue
    private static final int COLOR_ACCENT_DIM   = 0xFF0768CC;
    private static final int COLOR_TOGGLE_OFF   = 0xFF55555B;
    private static final int COLOR_TRAFFIC_R    = 0xFFFF5F57;
    private static final int COLOR_TRAFFIC_Y    = 0xFFFEBC2E;
    private static final int COLOR_TRAFFIC_G    = 0xFF28C840;
    private static final int COLOR_TRACK        = 0xFF3A3A40;

    private final List<ModuleCategory> categories = new ArrayList<>();
    private ModuleCategory selectedCategory;

    // Per-module expanded state and per-setting drag state.
    private final Map<Module, Boolean> expanded = new HashMap<>();
    private SliderSetting draggingSlider;
    private DoubleSliderSetting draggingDoubleSlider;
    private boolean draggingDoubleMin; // true=min knob, false=max knob

    // Scroll state (kept between frames).
    private int sidebarScroll;
    private int contentScroll;

    // Last computed window origin; used for hit testing.
    private int winX, winY;

    public AppleClickGui() {
        for (ModuleCategory c : ModuleCategory.values()) {
            // Show only top-level categories that sit directly under the
            // root "Raven B++" category. This intentionally hides the
            // synthetic root and any nested children (Config, Sumo).
            if (c.getParentCategory() != null
                    && c.getParentCategory().getName().equalsIgnoreCase("Raven B++")) {
                categories.add(c);
            }
        }
        if (!categories.isEmpty())
            selectedCategory = categories.get(0);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void initGui() {
        super.initGui();
    }

    private FontRenderer fr() {
        return Minecraft.getMinecraft().fontRendererObj;
    }

    private void recomputeOrigin() {
        ScaledResolution sr = new ScaledResolution(this.mc);
        winX = (sr.getScaledWidth() - WINDOW_W) / 2;
        winY = (sr.getScaledHeight() - WINDOW_H) / 2;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        recomputeOrigin();

        // Dim the rest of the screen behind the window.
        drawRect(0, 0, this.width, this.height, COLOR_DIM_BG);

        // Update active drag for sliders before drawing so the knob
        // follows the cursor smoothly.
        updateActiveDrag(mouseX);

        // Window background card.
        RenderUtils.drawRoundedRect(winX, winY, winX + WINDOW_W, winY + WINDOW_H,
                CORNER_RADIUS, COLOR_WINDOW_BG);
        RenderUtils.drawRoundedOutline(winX, winY, winX + WINDOW_W, winY + WINDOW_H,
                CORNER_RADIUS, 1.0f, 0x40000000);

        drawTitleBar(mouseX, mouseY);
        drawSidebar(mouseX, mouseY);
        drawContent(mouseX, mouseY);
    }

    private void drawTitleBar(int mouseX, int mouseY) {
        // Titlebar background - subtle gradient using two stacked rects.
        boolean[] topOnly = new boolean[] { true, false, false, true };
        RenderUtils.drawRoundedRect(winX, winY, winX + WINDOW_W, winY + TITLE_H,
                CORNER_RADIUS, COLOR_TITLEBAR, topOnly);
        // Bottom hairline divider.
        drawRect(winX + 1, winY + TITLE_H - 1, winX + WINDOW_W - 1, winY + TITLE_H,
                COLOR_DIVIDER);

        // Three traffic light dots.
        int dotY = winY + TITLE_H / 2;
        drawDot(winX + 14, dotY, 5, COLOR_TRAFFIC_R);
        drawDot(winX + 30, dotY, 5, COLOR_TRAFFIC_Y);
        drawDot(winX + 46, dotY, 5, COLOR_TRAFFIC_G);

        // Title.
        String title = "Raven";
        FontRenderer fr = fr();
        fr.drawString(title,
                winX + (WINDOW_W - fr.getStringWidth(title)) / 2,
                winY + (TITLE_H - fr.FONT_HEIGHT) / 2 + 1,
                COLOR_TEXT, false);

        // Subtitle: selected category.
        if (selectedCategory != null) {
            String sub = selectedCategory.getName();
            fr.drawString(sub,
                    winX + WINDOW_W - fr.getStringWidth(sub) - 12,
                    winY + (TITLE_H - fr.FONT_HEIGHT) / 2 + 1,
                    COLOR_TEXT_DIM, false);
        }
    }

    private void drawDot(int cx, int cy, int radius, int color) {
        RenderUtils.drawRoundedRect(cx - radius, cy - radius, cx + radius, cy + radius,
                radius, color);
    }

    private void drawSidebar(int mouseX, int mouseY) {
        int sx = winX;
        int sy = winY + TITLE_H;
        int sw = SIDEBAR_W;
        int sh = WINDOW_H - TITLE_H;

        boolean[] bottomLeftOnly = new boolean[] { false, true, false, false };
        RenderUtils.drawRoundedRect(sx, sy, sx + sw, sy + sh,
                CORNER_RADIUS, COLOR_SIDEBAR_BG, bottomLeftOnly);
        // Right divider.
        drawRect(sx + sw - 1, sy, sx + sw, sy + sh, COLOR_DIVIDER);

        FontRenderer fr = fr();
        int rowY = sy + 8 - sidebarScroll;
        for (ModuleCategory cat : categories) {
            int rx0 = sx + 6;
            int rx1 = sx + sw - 8;
            int ry0 = rowY;
            int ry1 = rowY + CAT_ROW_H - 4;
            boolean hover = mouseX >= rx0 && mouseX <= rx1 && mouseY >= ry0 && mouseY <= ry1;
            boolean selected = cat == selectedCategory;
            if (selected) {
                RenderUtils.drawRoundedRect(rx0, ry0, rx1, ry1, 6, COLOR_SIDEBAR_SEL);
            } else if (hover) {
                RenderUtils.drawRoundedRect(rx0, ry0, rx1, ry1, 6, COLOR_SIDEBAR_HOV);
            }

            // Accent dot to give each row a hint of color, like Apple Mail.
            int dotColor = selected ? COLOR_ACCENT : COLOR_TEXT_DIM;
            drawDot(rx0 + 8, ry0 + (ry1 - ry0) / 2, 3, dotColor);

            String label = cat.getName();
            fr.drawString(label,
                    rx0 + 18,
                    ry0 + (ry1 - ry0 - fr.FONT_HEIGHT) / 2 + 1,
                    selected ? COLOR_TEXT : COLOR_TEXT_DIM,
                    false);

            rowY += CAT_ROW_H;
        }

        // Footer: version label.
        String version = "Raven B++";
        try {
            version = "Raven B++ v" + Raven.versionManager.getClientVersion();
        } catch (Throwable ignored) { }
        fr.drawString(version,
                sx + 12,
                sy + sh - fr.FONT_HEIGHT - 8,
                COLOR_TEXT_DIM,
                false);
    }

    private List<Module> getModulesForSelected() {
        if (selectedCategory == null)
            return new ArrayList<>();
        List<Module> mods = new ArrayList<>(Raven.moduleManager.getModulesInCategory(selectedCategory));
        mods.sort(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER));
        return mods;
    }

    private void drawContent(int mouseX, int mouseY) {
        int cx = winX + SIDEBAR_W;
        int cy = winY + TITLE_H;
        int cw = WINDOW_W - SIDEBAR_W;
        int ch = WINDOW_H - TITLE_H;

        // Scissor-style clipping is overkill for this static layout; we
        // simply offset rendering and skip rows entirely outside.
        int rowX0 = cx + 12;
        int rowX1 = cx + cw - 12;
        int y = cy + 12 - contentScroll;

        for (Module mod : getModulesForSelected()) {
            boolean isExpanded = Boolean.TRUE.equals(expanded.get(mod));
            int totalH = MOD_ROW_H;
            if (isExpanded)
                totalH += visibleSettingsHeight(mod) + 8;

            // Skip rows that are entirely above or below the viewport.
            if (y + totalH < cy || y > cy + ch) {
                y += totalH + 6;
                continue;
            }

            // Card background.
            boolean cardHover = mouseX >= rowX0 && mouseX <= rowX1
                    && mouseY >= y && mouseY <= y + MOD_ROW_H;
            int cardBg = cardHover ? COLOR_CARD_HOVER : COLOR_CARD;
            RenderUtils.drawRoundedRect(rowX0, y, rowX1, y + totalH, 8, cardBg);

            // Module name + key.
            FontRenderer fr = fr();
            fr.drawString(mod.getName(),
                    rowX0 + 14,
                    y + (MOD_ROW_H - fr.FONT_HEIGHT) / 2 + 1,
                    mod.isEnabled() ? COLOR_TEXT : COLOR_TEXT_DIM,
                    false);

            String bind = mod.isBindable() ? "[" + mod.getBindAsString() + "]" : "";
            if (!bind.isEmpty()) {
                fr.drawString(bind,
                        rowX0 + 14 + fr.getStringWidth(mod.getName()) + 6,
                        y + (MOD_ROW_H - fr.FONT_HEIGHT) / 2 + 1,
                        COLOR_TEXT_DIM,
                        false);
            }

            // Toggle switch on the right.
            int switchW = 30;
            int switchH = 14;
            int sX0 = rowX1 - switchW - 12;
            int sY0 = y + (MOD_ROW_H - switchH) / 2;
            drawToggle(sX0, sY0, switchW, switchH, mod.isEnabled());

            // Chevron indicator showing expansion state.
            int chevronX = sX0 - 16;
            int chevronY = y + MOD_ROW_H / 2;
            fr.drawString(isExpanded ? "v" : ">",
                    chevronX,
                    chevronY - fr.FONT_HEIGHT / 2 + 1,
                    COLOR_TEXT_DIM,
                    false);

            // Settings.
            if (isExpanded) {
                drawSettings(mod, rowX0 + 18, y + MOD_ROW_H + 2,
                        rowX1 - rowX0 - 36, mouseX, mouseY);
            }

            y += totalH + 6;
        }

        // Empty-state hint.
        if (getModulesForSelected().isEmpty()) {
            FontRenderer fr = fr();
            String msg = "No modules in this category.";
            fr.drawString(msg,
                    cx + (cw - fr.getStringWidth(msg)) / 2,
                    cy + (ch - fr.FONT_HEIGHT) / 2,
                    COLOR_TEXT_DIM,
                    false);
        }
    }

    private void drawToggle(int x0, int y0, int w, int h, boolean on) {
        int bg = on ? COLOR_ACCENT : COLOR_TOGGLE_OFF;
        RenderUtils.drawRoundedRect(x0, y0, x0 + w, y0 + h, h / 2f, bg);
        int knobR = (h / 2) - 2;
        int knobX = on ? x0 + w - knobR - 2 : x0 + knobR + 2;
        int knobY = y0 + h / 2;
        drawDot(knobX, knobY, knobR, 0xFFFFFFFF);
    }

    /**
     * Layout map cache for setting hit testing. This is recomputed every
     * frame because the underlying geometry depends on the current scroll
     * position. Callers iterate by index to recover (settingIndex, x, y).
     */
    private final LinkedHashMap<Setting, int[]> settingHitBoxes = new LinkedHashMap<>();

    private int visibleSettingsHeight(Module mod) {
        int h = 6;
        for (Setting s : mod.getSettings()) {
            if (s instanceof DescriptionSetting)
                h += SETTING_ROW_H;
            else if (s instanceof TickSetting)
                h += SETTING_ROW_H;
            else if (s instanceof SliderSetting)
                h += SETTING_ROW_H + 4;
            else if (s instanceof DoubleSliderSetting)
                h += SETTING_ROW_H + 4;
            else if (s instanceof ComboSetting)
                h += SETTING_ROW_H;
            else if (s instanceof ButtonSetting)
                h += SETTING_ROW_H;
            else if (s instanceof RGBSetting)
                h += SETTING_ROW_H + 4;
            else
                h += SETTING_ROW_H;
        }
        return h;
    }

    private void drawSettings(Module mod, int x, int y, int w, int mouseX, int mouseY) {
        FontRenderer fr = fr();
        for (Setting s : mod.getSettings()) {
            int rowH = SETTING_ROW_H;
            if (s instanceof SliderSetting || s instanceof DoubleSliderSetting
                    || s instanceof RGBSetting)
                rowH = SETTING_ROW_H + 4;

            // Track hit box for click handling.
            settingHitBoxes.put(s, new int[] { x, y, x + w, y + rowH });

            if (s instanceof DescriptionSetting) {
                fr.drawString(((DescriptionSetting) s).getDesc(),
                        x, y + (rowH - fr.FONT_HEIGHT) / 2 + 1, COLOR_TEXT_DIM, false);
            } else if (s instanceof TickSetting) {
                TickSetting ts = (TickSetting) s;
                fr.drawString(ts.getName(), x, y + (rowH - fr.FONT_HEIGHT) / 2 + 1,
                        COLOR_TEXT, false);
                int sw = 24, sh = 12;
                drawToggle(x + w - sw, y + (rowH - sh) / 2, sw, sh, ts.isToggled());
            } else if (s instanceof SliderSetting) {
                SliderSetting ss = (SliderSetting) s;
                String label = ss.getName() + ": "
                        + formatSlider(ss.getInput(), ss.getName());
                fr.drawString(label, x, y + 1, COLOR_TEXT, false);
                int trackY = y + 13;
                int trackH = 4;
                int trackX0 = x;
                int trackX1 = x + w;
                RenderUtils.drawRoundedRect(trackX0, trackY, trackX1, trackY + trackH,
                        trackH / 2f, COLOR_TRACK);
                double pct = (ss.getInput() - ss.getMin()) / (ss.getMax() - ss.getMin());
                pct = clamp01(pct);
                int fillX1 = trackX0 + (int) ((trackX1 - trackX0) * pct);
                RenderUtils.drawRoundedRect(trackX0, trackY, fillX1, trackY + trackH,
                        trackH / 2f, COLOR_ACCENT);
                int knobR = 5;
                drawDot(fillX1, trackY + trackH / 2, knobR, 0xFFFFFFFF);
            } else if (s instanceof DoubleSliderSetting) {
                DoubleSliderSetting ds = (DoubleSliderSetting) s;
                String label = ds.getName() + ": "
                        + formatNumber(ds.getInputMin()) + " - " + formatNumber(ds.getInputMax());
                fr.drawString(label, x, y + 1, COLOR_TEXT, false);
                int trackY = y + 13;
                int trackH = 4;
                int trackX0 = x;
                int trackX1 = x + w;
                RenderUtils.drawRoundedRect(trackX0, trackY, trackX1, trackY + trackH,
                        trackH / 2f, COLOR_TRACK);
                double minPct = clamp01((ds.getInputMin() - ds.getMin()) / (ds.getMax() - ds.getMin()));
                double maxPct = clamp01((ds.getInputMax() - ds.getMin()) / (ds.getMax() - ds.getMin()));
                int xMin = trackX0 + (int) ((trackX1 - trackX0) * minPct);
                int xMax = trackX0 + (int) ((trackX1 - trackX0) * maxPct);
                RenderUtils.drawRoundedRect(xMin, trackY, xMax, trackY + trackH,
                        trackH / 2f, COLOR_ACCENT);
                drawDot(xMin, trackY + trackH / 2, 5, 0xFFFFFFFF);
                drawDot(xMax, trackY + trackH / 2, 5, 0xFFFFFFFF);
            } else if (s instanceof ComboSetting) {
                ComboSetting<?> cs = (ComboSetting<?>) s;
                fr.drawString(cs.getName(), x, y + (rowH - fr.FONT_HEIGHT) / 2 + 1,
                        COLOR_TEXT, false);
                String val = cs.getMode().toString();
                int valW = fr.getStringWidth(val);
                int padX = 8;
                int boxX1 = x + w;
                int boxX0 = boxX1 - valW - padX * 2;
                int boxY0 = y + (rowH - 14) / 2;
                int boxY1 = boxY0 + 14;
                RenderUtils.drawRoundedRect(boxX0, boxY0, boxX1, boxY1, 4, COLOR_TRACK);
                fr.drawString(val, boxX0 + padX,
                        boxY0 + (14 - fr.FONT_HEIGHT) / 2 + 1, COLOR_TEXT, false);
            } else if (s instanceof ButtonSetting) {
                ButtonSetting bs = (ButtonSetting) s;
                int bx0 = x;
                int bx1 = x + w;
                int by0 = y + 2;
                int by1 = y + rowH - 2;
                boolean hover = mouseX >= bx0 && mouseX <= bx1
                        && mouseY >= by0 && mouseY <= by1;
                RenderUtils.drawRoundedRect(bx0, by0, bx1, by1, 6,
                        hover ? COLOR_ACCENT : COLOR_ACCENT_DIM);
                String name = bs.getName();
                fr.drawString(name,
                        bx0 + (w - fr.getStringWidth(name)) / 2,
                        by0 + ((by1 - by0) - fr.FONT_HEIGHT) / 2 + 1,
                        COLOR_TEXT, false);
            } else if (s instanceof RGBSetting) {
                RGBSetting rgb = (RGBSetting) s;
                fr.drawString(rgb.getName(), x, y + 1, COLOR_TEXT, false);
                int sw = 30, sh = 14;
                int sx0 = x + w - sw;
                int sy0 = y + 4;
                RenderUtils.drawRoundedRect(sx0, sy0, sx0 + sw, sy0 + sh, 4,
                        rgb.getRGB() | 0xFF000000);
                String hex = String.format("#%02X%02X%02X",
                        rgb.getRed(), rgb.getGreen(), rgb.getBlue());
                fr.drawString(hex, x, y + 13, COLOR_TEXT_DIM, false);
            } else {
                fr.drawString(s.getName(), x, y + (rowH - fr.FONT_HEIGHT) / 2 + 1,
                        COLOR_TEXT_DIM, false);
            }

            y += rowH;
        }
    }

    private void updateActiveDrag(int mouseX) {
        if (draggingSlider != null) {
            int[] hit = settingHitBoxes.get(draggingSlider);
            if (hit != null) {
                int trackX0 = hit[0];
                int trackX1 = hit[2];
                double t = clamp01((mouseX - trackX0) / (double) (trackX1 - trackX0));
                double v = draggingSlider.getMin()
                        + t * (draggingSlider.getMax() - draggingSlider.getMin());
                draggingSlider.setValue(v);
            }
        }
        if (draggingDoubleSlider != null) {
            int[] hit = settingHitBoxes.get(draggingDoubleSlider);
            if (hit != null) {
                int trackX0 = hit[0];
                int trackX1 = hit[2];
                double t = clamp01((mouseX - trackX0) / (double) (trackX1 - trackX0));
                double v = draggingDoubleSlider.getMin()
                        + t * (draggingDoubleSlider.getMax() - draggingDoubleSlider.getMin());
                if (draggingDoubleMin)
                    draggingDoubleSlider.setValueMin(v);
                else
                    draggingDoubleSlider.setValueMax(v);
            }
        }
    }

    private static double clamp01(double v) {
        if (v < 0)
            return 0;
        if (v > 1)
            return 1;
        return v;
    }

    private static String formatNumber(double v) {
        if (v == (long) v)
            return Long.toString((long) v);
        return Double.toString(Math.round(v * 100.0) / 100.0);
    }

    private static String formatSlider(double v, String name) {
        String n = name == null ? "" : name.toLowerCase();
        if (n.contains("percent") || n.contains("%"))
            return formatNumber(v) + "%";
        return formatNumber(v);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);

        // Sidebar.
        int sx = winX;
        int sy = winY + TITLE_H;
        int sw = SIDEBAR_W;
        int rowY = sy + 8 - sidebarScroll;
        for (ModuleCategory cat : categories) {
            int rx0 = sx + 6;
            int rx1 = sx + sw - 8;
            int ry0 = rowY;
            int ry1 = rowY + CAT_ROW_H - 4;
            if (mouseX >= rx0 && mouseX <= rx1 && mouseY >= ry0 && mouseY <= ry1) {
                selectedCategory = cat;
                contentScroll = 0;
                return;
            }
            rowY += CAT_ROW_H;
        }

        // Content area.
        int cx = winX + SIDEBAR_W;
        int cy = winY + TITLE_H;
        int cw = WINDOW_W - SIDEBAR_W;
        int rowX0 = cx + 12;
        int rowX1 = cx + cw - 12;
        int y = cy + 12 - contentScroll;

        for (Module mod : getModulesForSelected()) {
            boolean isExpanded = Boolean.TRUE.equals(expanded.get(mod));
            int totalH = MOD_ROW_H + (isExpanded ? visibleSettingsHeight(mod) + 8 : 0);

            if (mouseX >= rowX0 && mouseX <= rowX1
                    && mouseY >= y && mouseY <= y + MOD_ROW_H) {
                int switchW = 30;
                int sX0 = rowX1 - switchW - 12;
                int sX1 = rowX1 - 12;
                if (mouseX >= sX0 && mouseX <= sX1) {
                    if (mouseButton == 0)
                        mod.toggle();
                    else if (mouseButton == 1)
                        toggleExpanded(mod);
                } else {
                    toggleExpanded(mod);
                }
                return;
            }

            if (isExpanded) {
                handleSettingClick(mod, mouseX, mouseY, mouseButton,
                        rowX0 + 18, y + MOD_ROW_H + 2,
                        rowX1 - rowX0 - 36);
            }

            y += totalH + 6;
        }
    }

    private void toggleExpanded(Module mod) {
        expanded.put(mod, !Boolean.TRUE.equals(expanded.get(mod)));
    }

    private void handleSettingClick(Module mod, int mouseX, int mouseY, int button,
                                    int x, int yStart, int w) {
        int y = yStart;
        for (Setting s : mod.getSettings()) {
            int rowH = SETTING_ROW_H;
            if (s instanceof SliderSetting || s instanceof DoubleSliderSetting
                    || s instanceof RGBSetting)
                rowH = SETTING_ROW_H + 4;

            boolean inside = mouseX >= x && mouseX <= x + w
                    && mouseY >= y && mouseY <= y + rowH;

            if (inside) {
                if (s instanceof TickSetting) {
                    ((TickSetting) s).toggle();
                    mod.guiButtonToggled(s);
                } else if (s instanceof SliderSetting) {
                    draggingSlider = (SliderSetting) s;
                    updateActiveDrag(mouseX);
                } else if (s instanceof DoubleSliderSetting) {
                    DoubleSliderSetting ds = (DoubleSliderSetting) s;
                    int trackX0 = x;
                    int trackX1 = x + w;
                    double minPct = clamp01((ds.getInputMin() - ds.getMin())
                            / (ds.getMax() - ds.getMin()));
                    double maxPct = clamp01((ds.getInputMax() - ds.getMin())
                            / (ds.getMax() - ds.getMin()));
                    int xMin = trackX0 + (int) ((trackX1 - trackX0) * minPct);
                    int xMax = trackX0 + (int) ((trackX1 - trackX0) * maxPct);
                    draggingDoubleSlider = ds;
                    draggingDoubleMin = Math.abs(mouseX - xMin) <= Math.abs(mouseX - xMax);
                    updateActiveDrag(mouseX);
                } else if (s instanceof ComboSetting) {
                    ComboSetting<?> cs = (ComboSetting<?>) s;
                    if (button == 1)
                        cs.prevMode();
                    else
                        cs.nextMode();
                } else if (s instanceof ButtonSetting) {
                    mod.guiButtonToggled(s);
                } else if (s instanceof RGBSetting) {
                    RGBSetting rgb = (RGBSetting) s;
                    // Cycle the red channel as a lightweight interaction;
                    // power users can fall back to the legacy GUIs for
                    // fine-grained color editing.
                    int newR = (rgb.getRed() + (button == 1 ? -32 : 32)) & 0xFF;
                    rgb.setRed(newR);
                }
                return;
            }

            y += rowH;
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        super.mouseReleased(mouseX, mouseY, state);
        draggingSlider = null;
        draggingDoubleSlider = null;
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
        // Active dragging is updated on every draw via updateActiveDrag.
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int dwheel = Mouse.getEventDWheel();
        if (dwheel == 0)
            return;
        int delta = -dwheel / 5;
        ScaledResolution sr = new ScaledResolution(this.mc);
        int mx = Mouse.getX() * sr.getScaledWidth() / this.mc.displayWidth;
        int my = sr.getScaledHeight() - Mouse.getY() * sr.getScaledHeight() / this.mc.displayHeight - 1;

        boolean inSidebar = mx >= winX && mx <= winX + SIDEBAR_W
                && my >= winY + TITLE_H && my <= winY + WINDOW_H;
        if (inSidebar) {
            sidebarScroll = Math.max(0, sidebarScroll + delta);
            return;
        }
        boolean inContent = mx >= winX + SIDEBAR_W && mx <= winX + WINDOW_W
                && my >= winY + TITLE_H && my <= winY + WINDOW_H;
        if (inContent) {
            contentScroll = Math.max(0, contentScroll + delta);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) { // Escape
            Raven.mc.displayGuiScreen(null);
            try {
                if (Raven.configManager != null) Raven.configManager.save();
                if (Raven.clientConfig != null) Raven.clientConfig.saveConfig();
            } catch (Throwable ignored) { }
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void onGuiClosed() {
        super.onGuiClosed();
        try {
            if (Raven.configManager != null) Raven.configManager.save();
            if (Raven.clientConfig != null) Raven.clientConfig.saveConfig();
        } catch (Throwable ignored) { }
    }

}
