package io.github.qan4ur.vetmos.gui;

import io.github.qan4ur.vetmos.hud.HudManager;
import io.github.qan4ur.vetmos.hud.HudModule;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.setting.*;
import io.github.qan4ur.vetmos.util.Lang;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.*;

/** The selected module's controls, groups and live preview inside ClickGUI. */
public class SettingsWindow {
    private static final int HEADER_H = 37;
    private static final int TAB_H = 19;
    private int tabWidth, previewH;
    void filter(String query) {
        if (!this.query.equals(query)) {
            this.query = query;
            scroll = scrollTarget = 0;
        }
    }

    private static final Map<String, Integer> LAST_TAB = new HashMap<>();

    public final Module module;
    private final Anim.Toggle open = new Anim.Toggle(0.2f, false);
    private final List<String> groups = new ArrayList<>();
    private final Map<String, List<Widget>> byGroup = new LinkedHashMap<>();
    private final Map<String, GroupHeader> headers = new HashMap<>();
    private final List<HeaderButton> buttons = new ArrayList<>();
    private final KeybindWidget keybind;
    /** Custom editor of the Macros module (its own first tab), or null. */
    private final MacroEditor macroEditor;
    private static final String MACRO_TAB = "#macros";
    private final ButtonWidget resetPosition;
    /** "Переместить" (HUD modules only): positions the element without the HUD editor. */
    private final ButtonWidget moveButton;
    /** Set by the screen: starts the single-element positioning mode. */
    public Runnable moveAction;
    Runnable onGroup;
    private String query = "";
    private int tab;
    private float scroll, scrollTarget;
    private float switchT, switchHover, tabAnimX = -1, tabFade = 1;

    // layout of the last frame (virtual coordinates)
    private int x, y, w, h;
    private int listX, listY, listW, listH, contentH;
    private int prevX, prevW, tabsX, tabsY, tabsH;
    private List<Widget> visible = new ArrayList<>();
    private float time;
    private boolean alternatePreview;
    private boolean expanded;
    boolean collapsePreview() {
        if (!expanded) return false;
        expanded = false;
        return true;
    }

    private int previewButtonY;
    private int shadesY;
    private ColorSetting shadeTarget() {
        return (ColorSetting) module.getSetting(alternatePreview ? "crit-color" : "color");
    }
    private int shadeX(int index) { return prevX + prevW - 8 - (4 - index) * 16; }

    private float previewStart;
    private static boolean compactRows = true;

    public SettingsWindow(Module module, boolean instant) {
        this.module = module;
        if (instant) open.snap(true);
        else open.set(true);
        switchT = module.isEnabled() ? 1 : 0;

        for (Setting<?> s : module.getSettings()) {
            String g = s.group == null ? "Основное" : s.group;
            if (!byGroup.containsKey(g)) {
                groups.add(g);
                byGroup.put(g, new ArrayList<>());
                headers.put(g, new GroupHeader(s::displayGroup, () -> true));
            }
            SettingWidget<?> sw = create(s);
            if (sw != null) byGroup.get(g).add(new DescribedWidget(sw));
        }
        if (module instanceof io.github.qan4ur.vetmos.modules.client.MacrosModule mm) {
            macroEditor = new MacroEditor(mm);
            groups.add(0, MACRO_TAB);
            byGroup.put(MACRO_TAB, new ArrayList<>(List.of(macroEditor)));
        } else {
            macroEditor = null;
        }
        tab = Math.min(LAST_TAB.getOrDefault(module.name, 0), Math.max(0, groups.size() - 1));

        keybind = new KeybindWidget(module);
        keybind.compact = true;
        resetPosition = module instanceof HudModule
            ? new ButtonWidget(() -> Lang.isEnglish() ? "Recenter" : "На место", () -> Lang.ui("reset-position-desc", "Вернуть элемент HUD на место по умолчанию."), () -> HudManager.resetPosition(module))
            : null;
        moveButton = module instanceof HudModule
            ? new ButtonWidget(() -> "✥ " + Lang.ui("move", "Переместить"), () -> Lang.ui("move-desc", "Перетащить этот элемент прямо на экране, без редактора HUD."), () -> {
                if (moveAction != null) moveAction.run();
            })
            : null;

        buttons.add(new HeaderButton(() -> "↺ " + Lang.ui("reset-defaults-short", "Сбросить"),
            () -> Lang.ui("reset-defaults", "Сбросить по умолчанию") + ": " + Lang.ui("reset-defaults-desc", "все настройки модуля вернутся к значениям по умолчанию (клавиша и состояние сохраняются)."),
            () -> {
                module.resetSettings();
                Toasts.show(Lang.ui("toast-reset", "Настройки сброшены"));
            }));
        buttons.add(new HeaderButton(() -> io.github.qan4ur.vetmos.config.ConfigManager.favorite(module.name) ? "★" : "☆",
            () -> Lang.isEnglish() ? "Pin favorite" : "В избранное", () -> io.github.qan4ur.vetmos.config.ConfigManager.toggleFavorite(module.name)));
        buttons.add(new HeaderButton(() -> Lang.isEnglish() ? "Details" : "Подписи",
            () -> Lang.isEnglish() ? "Toggle details" : "Показать или скрыть описания", () -> compactRows = !compactRows));
        buttons.add(new HeaderButton(() -> "✕", () -> Lang.ui("close-desc", "Закрыть окно (Esc)."), this::close));
    }

    private static SettingWidget<?> create(Setting<?> s) {
        if (s instanceof BoolSetting b) return new BoolWidget(b);
        if (s instanceof IntSetting i) return new SliderWidget(i);
        if (s instanceof DoubleSetting d) return new SliderWidget(d);
        if (s instanceof EnumSetting<?> en) return new EnumWidget(en);
        if (s instanceof ColorSetting c) return new ColorWidget(c);
        if (s instanceof io.github.qan4ur.vetmos.setting.KeySetting k) return new KeySettingWidget(k);
        return null;
    }

    public void close() {
        blurInputs();
        open.set(false);
        if (KeybindWidget.listening == keybind) KeybindWidget.listening = null;
    }

    public boolean isClosing() {
        return !open.on();
    }

    /** Fully closed: the screen drops the window. */
    public boolean isDead() {
        return !open.on() && open.raw() <= 0;
    }

    public boolean isOver(double mx, double my) {
        return open.on() && Paint.inside(mx, my, x, y, w, h);
    }

    // ---------------------------------------------------------------- layout helpers

    private List<Widget> currentWidgets() {
        List<Widget> list = new ArrayList<>();
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) {
            if (!groups.isEmpty()) for (Widget wd : byGroup.get(groups.get(tab))) if (wd.visible()) list.add(wd);
            return list;
        }
        for (String g : groups) {
            List<Widget> matches = new ArrayList<>();
            for (Widget wd : byGroup.get(g)) {
                if (!wd.visible() || !(wd instanceof DescribedWidget dw)) continue;
                Setting<?> s = dw.inner.setting();
                if (s.displayTitle().toLowerCase(Locale.ROOT).contains(q) || s.title.toLowerCase(Locale.ROOT).contains(q)
                    || s.displayDescription().toLowerCase(Locale.ROOT).contains(q) || s.name.contains(q)) matches.add(wd);
            }
            if (!matches.isEmpty()) {
                list.add(headers.get(g));
                list.addAll(matches);
            }
        }
        return list;
    }

    /** The focused macro text field, if any (gets keyboard input before everything else). */
    public TextInput focusedInput() {
        return macroEditor != null && open.on() ? macroEditor.focused() : null;
    }

    /** The macro editor tab is shown (typing then doesn't auto-focus the settings search). */
    public void blurInputs() {
        if (macroEditor != null) macroEditor.blurAll();
    }

    private String groupTitle(String g) {
        if (MACRO_TAB.equals(g)) return Lang.ui("macros-tab", "Макросы");
        List<Widget> list = byGroup.get(g);
        for (Widget wd : list) if (wd instanceof DescribedWidget dw) return dw.inner.setting().displayGroup();
        return g;
    }

    // ---------------------------------------------------------------- render

    public void render(DrawContext ctx, int mx, int my, Tooltip tip, int x, int y, int w, int h) {
        open.update();
        time += Anim.dt;
        float e = open.on() ? Anim.easeOutCubic(open.raw()) : Anim.easeInOutCubic(open.raw());
        if (e <= 0) return;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        if (!open.on()) mx = my = Widget.NO_MOUSE;

        float old = Paint.alpha;
        Paint.alpha = old * e;
        ctx.enableScissor(x, y, x + w, y + h);
        try {
            Paint.surface(ctx, x, y, w, h);
            if (expanded) {
                Paint.text(ctx, Paint.styledBold(module.displayTitle()), x + 12, y + 10, Palette.TEXT);
                Paint.textRight(ctx, Lang.isEnglish() ? "Click or Esc to return" : "Клик или Esc для возврата", x + w - 12, y + 10, Palette.TEXT_SECONDARY);
                int cx = x + w / 2, cy = y + h / 2 + 9;
                var transform = ctx.getMatrices();
                transform.pushMatrix();
                try {
                    transform.translate(cx, cy);
                    float zoom = Math.min(2.4f, Math.min((w - 32f) / prevW, (h - 42f) / previewH));
                    transform.scale(zoom, zoom);
                    drawSample(ctx, -prevW / 2, -previewH / 2, prevW, previewH);
                } finally { transform.popMatrix(); }
                return;
            }
            renderHeader(ctx, mx, my, tip);
            tabsX = x + 10;
            tabsY = y + HEADER_H + 5;
            int contentW = w - 20;
            tabsH = groups.size() > 1 ? TAB_H : 0;
            if (tabsH > 0) renderTabs(ctx, mx, my, tabsX, tabsY, contentW, tip);
            int top = tabsY + tabsH + 6, available = y + h - top - 9;
            prevX = tabsX;
            prevW = Math.min(188, contentW * (macroEditor == null ? 39 : 29) / 100);
            renderPreview(ctx, mx, my, tip, prevX, top, prevW, available);
            renderSettings(ctx, mx, my, tip, prevX + prevW + 14, top, contentW - prevW - 14, available);
        } finally {
            ctx.disableScissor();
            Paint.alpha = old;
        }
    }

    private void renderHeader(DrawContext ctx, int mx, int my, Tooltip tip) {
        Paint.text(ctx, Paint.trim(Paint.styledBold(module.displayTitle()), w - 46), x + 8, y + 7, Palette.TEXT);
        int swX = x + w - 32, swY = y + 4;
        int bx = x + w - 7;
        int cy = y + 18;
        for (int i = buttons.size() - 1; i >= 0; i--) {
            HeaderButton button = buttons.get(i);
            String label = button.label.get();
            button.w = Paint.width(label) + 12;
            bx -= button.w;
            button.x = bx;
            button.y = cy;
            button.h = 14;
            bx -= 3;
        }
        keybind.w = Math.min(88, Math.max(50, bx - x - 8));
        keybind.x = x + 8;
        keybind.y = cy - 1;
        Paint.rect(ctx, x + 7, y + HEADER_H - 1, w - 14, 1, 0x1CFFFFFF);

        boolean swHov = Paint.inside(mx, my, swX - 2, swY - 2, 27, 16);
        switchHover = Anim.approach(switchHover, swHov ? 1 : 0, 18);
        switchT = Anim.approach(switchT, module.isEnabled() ? 1 : 0, 16);
        float se = Anim.easeInOutCubic(switchT);
        int tw = 23, th = 12;
        Paint.toggle(ctx, swX, swY, tw, th, se, switchHover);
        if (swHov) tip.offer("win-switch", module.isEnabled() ? Lang.ui("module-on", "Модуль включён — нажмите, чтобы выключить.") : Lang.ui("module-off", "Модуль выключен — нажмите, чтобы включить."));
        switchX = swX;
        switchY = swY;

        keybind.render(ctx, mx, my, tip);
        for (HeaderButton b : buttons) b.render(ctx, mx, my, tip);
    }

    private int switchX, switchY;

    private void renderTabs(DrawContext ctx, int mx, int my, int tx, int ty, int width, Tooltip tip) {
        tabWidth = width / groups.size();
        Paint.round(ctx, tx, ty, width, TAB_H, 6, 0xFF080808);
        int target = tx + tab * tabWidth;
        if (tabAnimX < 0) tabAnimX = target;
        tabAnimX = Anim.approach(tabAnimX, target, 22);
        if (query.isBlank()) Paint.round(ctx, Math.round(tabAnimX) + 1, ty + 1, tabWidth - 2, TAB_H - 2, 5, 0xFF303030);
        for (int i = 0; i < groups.size(); i++) {
            int bx = tx + i * tabWidth;
            boolean hovered = Paint.inside(mx, my, bx, ty, tabWidth, TAB_H);
            String title = groupTitle(groups.get(i));
            if (hovered && Paint.width(title) > tabWidth - 5) tip.offer(groups.get(i), title);
            Paint.textCentered(ctx, Paint.trim(title, tabWidth - 5), bx + tabWidth / 2, ty + 5,
                i == tab || hovered ? Palette.TEXT : Palette.TEXT_MUTED);
        }
    }

    private void renderSettings(DrawContext ctx, int mx, int my, Tooltip tip, int sx, int sy, int sw, int sh) {
        listX = sx;
        listY = sy;
        listW = sw;
        listH = sh;
        visible = currentWidgets();
        contentH = 2;
        for (Widget wd : visible) {
            wd.w = listW - 6;
            if (wd instanceof DescribedWidget row) row.compact = compactRows;
            contentH += wd.height();
        }
        contentH += 4;
        float maxScroll = Math.max(0, contentH - listH);
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
        scroll = Math.max(0, Math.min(maxScroll, Anim.approach(scroll, scrollTarget, 16)));

        ctx.enableScissor(listX - 2, listY, listX + listW + 2, listY + listH);
        // tab switch: the content cross-fades and slides in a little
        tabFade = Anim.approach(tabFade, 1, 12);
        float tf = Anim.easeOutCubic(tabFade);
        float oldA = Paint.alpha;
        Paint.alpha = oldA * (0.25f + 0.75f * tf);
        var lm = ctx.getMatrices();
        lm.pushMatrix();
        lm.translate((1 - tf) * 6, 0);
        boolean in = Paint.inside(mx, my, listX - 2, listY, listW + 4, listH);
        int wmx = in ? mx : Widget.NO_MOUSE, wmy = in ? my : Widget.NO_MOUSE;
        int cy = listY + 2 - Math.round(scroll);
        if (visible.isEmpty()) {
            String msg = groups.isEmpty() ? Lang.ui("no-settings", "У этого модуля нет настроек.") : Lang.ui("nothing-found", "Ничего не найдено");
            Paint.textCentered(ctx, msg, listX + listW / 2, listY + 12, Palette.TEXT_MUTED);
        }
        for (Widget wd : visible) {
            wd.x = listX + 1;
            wd.y = cy;
            wd.w = listW - 6;
            int hh = wd.height();
            if (cy + hh > listY && cy < listY + listH) wd.render(ctx, wmx, wmy, tip);
            cy += hh;
        }
        lm.popMatrix();
        Paint.alpha = oldA;
        ctx.disableScissor();

        if (contentH > listH) {
            int trackH = listH - 4;
            int thumbH = Math.max(14, Math.round(trackH * (listH / (float) contentH)));
            int thumbY = listY + 2 + Math.round((trackH - thumbH) * (scroll / Math.max(1, maxScroll)));
            Paint.rect(ctx, listX + listW - 3, listY + 2, 2, trackH, 0x30FFFFFF);
            Paint.rect(ctx, listX + listW - 3, thumbY, 2, thumbH, 0xC0D0D0D0);
        }
    }

    private void renderPreview(DrawContext ctx, int mx, int my, Tooltip tip, int px, int py, int pw, int ph) {
        boolean dual = module.name.equals("hit-particles") || module.name.equals("hit-sounds");
        boolean action = dual || module.name.equals("custom-crosshair") || module.name.equals("target-hud");
        int reserved = (resetPosition == null ? 0 : 39) + (action ? 19 : 0);
        int boxH = Math.max(50, ph - reserved - (macroEditor == null ? 32 : 0));
        previewH = boxH;
        boolean crosshair = module.name.equals("custom-crosshair");
        boolean hits = module.name.equals("hit-particles");
        drawSample(ctx, px, py, pw, boxH);
        if (macroEditor == null && Paint.inside(mx, my, px + pw - 18, py, 18, 16))
            tip.offer("expand", Lang.isEnglish() ? "Click to enlarge" : "Нажмите, чтобы увеличить");
        if (module instanceof HudModule) {
            moveButton.x = px;
            moveButton.y = py + boxH + 3;
            moveButton.w = pw;
            moveButton.render(ctx, mx, my, tip);
            resetPosition.x = px;
            resetPosition.y = py + boxH + 21;
            resetPosition.w = pw;
            resetPosition.render(ctx, mx, my, tip);
        }

        int dy = py + boxH + (resetPosition != null ? 40 : 6);
        previewButtonY = -1;
        if (action) {
            previewButtonY = dy;
            if (dual) {
                for (int i = 0; i < 2; i++) {
                    int left = px + i * pw / 2;
                    Paint.round(ctx, left, dy, pw / 2 - 2, 15, 4, (i == 1) == alternatePreview ? 0xFF393939 : 0xFF1D1D1D);
                    String name = i == 0 ? (Lang.isEnglish() ? "Hit" : "Удар") : (Lang.isEnglish() ? "Crit" : "Крит");
                    Paint.textCentered(ctx, (hits ? "" : "▶ ") + name, left + pw / 4, dy + 3, Palette.TEXT);
                }
            } else renderPreviewAction(ctx, mx, my, crosshair ? (Lang.isEnglish() ? "Switch background" : "Сменить фон")
                : (Lang.isEnglish() ? "Simulate damage" : "Получить урон"));
            dy += 18;
        }
        shadesY = 0;
        if (hits) {
            shadesY = dy + 9;
            Paint.text(ctx, Lang.isEnglish() ? "Colour" : "Цвет", px + 2, shadesY - 4, Palette.TEXT_SECONDARY);
            for (int i = 0; i < 5; i++) {
                int colour = io.github.qan4ur.vetmos.util.Theme.PRESETS[i * 3 / 2];
                int sx = shadeX(i);
                Paint.circle(ctx, sx, shadesY, 5, colour);
                if (colour == shadeTarget().get() || Paint.inside(mx, my, sx - 7, shadesY - 7, 14, 14))
                    Paint.ring(ctx, sx, shadesY, 7, 0xffeeeeee);
            }
            return;
        }
        int maxY = py + ph;
        List<OrderedText> lines = Paint.wrap(module.displayDescription(), Math.round(pw / 0.86f));
        var m = ctx.getMatrices();
        for (OrderedText line : lines) {
            if (dy + 7 > maxY) break;
            m.pushMatrix();
            m.translate(px, dy);
            m.scale(0.86f, 0.86f);
            Paint.line(ctx, line, 0, 0, Palette.TEXT_MUTED);
            m.popMatrix();
            dy += 9;
        }
    }

    private void drawSample(DrawContext ctx, int px, int py, int pw, int boxH) {
        Paint.inset(ctx, px, py, pw, boxH);
        boolean light = module.name.equals("custom-crosshair") && alternatePreview;
        if (light) Paint.round(ctx, px, py, pw, boxH, 6, 0xffdddddd);
        if (macroEditor == null) {
            for (int gx = px + 7; gx < px + pw - 4; gx += 8)
                for (int gy = py + 7; gy < py + boxH - 4; gy += 8)
                    Paint.rect(ctx, gx, gy, 1, 1, 0x18FFFFFF);
        }
        int color = light ? 0xff303030 : 0xffbcbcbc;
        Paint.textScaled(ctx, Lang.ui("preview", "Предпросмотр"), px + 6, py + 5, .83f, color);
        if (macroEditor == null && !expanded) Paint.textRight(ctx, "+", px + pw - 7, py + 4, color);
        if (module instanceof HudModule hud) renderHudPreview(ctx, hud, px, py, pw, boxH);
        else if (macroEditor != null) renderMacroHowTo(ctx, px, py, pw, boxH);
        else if (module instanceof io.github.qan4ur.vetmos.modules.combat.HitParticles particles) {
            PreviewScene.crystal(ctx, px + pw / 2, py + (boxH + 12) / 2, Math.min(18, boxH / 5));
            particles.drawPreview(ctx, px, py + 12, pw, boxH - 12, time - previewStart, alternatePreview);
        } else {
            ctx.enableScissor(px, py + 13, px + pw, py + boxH);
            try {
                PreviewScene.render(module, ctx, px + pw / 2, py + boxH / 2 + 5, pw - 10, boxH - 14, time - previewStart);
            } finally { ctx.disableScissor(); }
        }
    }

    private void renderHudPreview(DrawContext ctx, HudModule hud, int x, int y, int w, int h) {
        ctx.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
        var matrices = ctx.getMatrices();
        matrices.pushMatrix();
        boolean failed = false;
        try {
            double hw = Math.max(1, hud.getHudWidth()), hh = Math.max(1, hud.getHudHeight());
            float scale = (float) Math.min(2, Math.min((w - 12) / hw, (h - 17) / hh));
            matrices.translate((float) (x + (w - hw * scale) / 2), (float) (y + 6 + (h - hh * scale) / 2));
            matrices.scale(scale, scale);
            float delta = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(true);
            if (hud instanceof io.github.qan4ur.vetmos.modules.hud.TargetHud card && previewStart > 0) {
                card.renderDamagePreview(ctx, time - previewStart);
            } else {
                hud.renderHud(ctx, delta, true);
            }
        } catch (RuntimeException ignored) {
            failed = true;
        } finally {
            matrices.popMatrix();
            ctx.disableScissor();
        }
        if (failed) {
            String label = Lang.ui("preview-error", "\u041f\u0440\u0435\u0434\u043f\u0440\u043e\u0441\u043c\u043e\u0442\u0440 \u043d\u0435\u0434\u043e\u0441\u0442\u0443\u043f\u0435\u043d");
            Paint.textCentered(ctx, Paint.trim(label, w - 8), x + w / 2, y + h / 2 - 4, Palette.TEXT_MUTED);
        }
    }

    private void renderPreviewAction(DrawContext ctx, int mx, int my, String label) {
        boolean hovered = Paint.inside(mx, my, prevX, previewButtonY, prevW, 14);
        Paint.field(ctx, prevX, previewButtonY, prevW, 14, hovered ? 1 : 0, 0);
        Paint.textCentered(ctx, Paint.trim(label, prevW - 6), prevX + prevW / 2, previewButtonY + 3, Palette.TEXT);
    }

    private void renderMacroHowTo(DrawContext ctx, int px, int py, int pw, int boxH) {
        String[] steps = {
            Lang.ui("macro-howto-1", "1. «+ Добавить макрос»."),
            Lang.ui("macro-howto-2", "2. Назначьте клавишу или кнопку мыши."),
            Lang.ui("macro-howto-3", "3. Впишите текст: сообщение, /команду сервера или .команду Vetmos."),
            Lang.ui("macro-howto-4", "4. Нажмите клавишу в игре (меню закрыто). Отправку подтвердите повторным нажатием."),
        };
        int ty = py + 12;
        var m = ctx.getMatrices();
        for (String st : steps) {
            for (OrderedText line : Paint.wrap(st, Math.round((pw - 10) / 0.7f))) {
                if (ty + 7 > py + boxH - 2) return;
                m.pushMatrix();
                m.translate(px + 5, ty);
                m.scale(0.7f, 0.7f);
                Paint.line(ctx, line, 0, 0, Palette.TEXT_SECONDARY);
                m.popMatrix();
                ty += 7;
            }
            ty += 3;
        }
    }

    // ---------------------------------------------------------------- input

    public boolean mouseClicked(double mx, double my, int button) {
        if (!open.on() || !Paint.inside(mx, my, x, y, w, h)) return false;
        if (collapsePreview()) return true;
        if (macroEditor != null && !(visible.contains(macroEditor) && macroEditor.isHovered(mx, my)
            && Paint.inside(mx, my, listX - 2, listY, listW + 4, listH))) macroEditor.blurAll();
        for (HeaderButton b : buttons) if (b.click(mx, my, button)) return true;
        if (keybind.mouseClicked(mx, my, button)) return true;
        if (button == 0 && shadesY > 0) for (int i = 0; i < 5; i++) {
            if (Paint.inside(mx, my, shadeX(i) - 7, shadesY - 7, 14, 14)) {
                shadeTarget().set(io.github.qan4ur.vetmos.util.Theme.PRESETS[i * 3 / 2]);
                previewStart = time;
                return true;
            }
        }
        if (button == 0 && previewButtonY > 0 && Paint.inside(mx, my, prevX, previewButtonY, prevW, 14)) {
            boolean dual = module.name.equals("hit-particles") || module.name.equals("hit-sounds");
            alternatePreview = dual ? mx >= prevX + prevW / 2 : !alternatePreview;
            if (module instanceof io.github.qan4ur.vetmos.modules.combat.HitSounds sounds) sounds.preview(alternatePreview);
            if (dual && groups.contains("Криты")) {
                tab = alternatePreview ? groups.indexOf("Криты") : 0;
                scrollTarget = scroll = 0;
            }
            previewStart = time;
            return true;
        }
        if (button == 0 && Paint.inside(mx, my, switchX - 2, switchY - 2, 27, 16)) {
            module.toggle();
            Widget.click(module.isEnabled() ? 1.25f : 0.9f);
            return true;
        }
        if (Paint.inside(mx, my, x, y, w, HEADER_H)) return true;
        if (macroEditor == null && button == 0 && Paint.inside(mx, my, prevX, tabsY + tabsH + 6, prevW, previewH)) {
            expanded = true;
            previewStart = time;
            if (module instanceof io.github.qan4ur.vetmos.modules.combat.HitSounds sounds) sounds.preview(alternatePreview);
            return true;
        }
        if (groups.size() > 1) {
            for (int i = 0; i < groups.size(); i++) {
                if (button == 0 && my < tabsY + tabsH && Paint.inside(mx, my, tabsX + i * tabWidth, tabsY, tabWidth, TAB_H)) {
                    if (tab != i) {
                        tab = i;
                        if (groups.get(i).equals("Криты") || i == 0) alternatePreview = i != 0;
                        previewStart = time;
                        LAST_TAB.put(module.name, i);
                        scroll = scrollTarget = 0;
                        tabFade = 0;
                        Widget.click(1.15f);
                    }
                    if (!query.isBlank() && onGroup != null) onGroup.run();
                    query = "";
                    return true;
                }
            }
        }
        if (Paint.inside(mx, my, listX - 2, listY, listW + 4, listH)) {
            for (Widget wd : visible) if (wd.mouseClicked(mx, my, button)) {
                previewStart = time;
                return true;
            }
            return true;
        }
        if (moveButton != null && moveButton.mouseClicked(mx, my, button)) return true;
        if (resetPosition != null && resetPosition.mouseClicked(mx, my, button)) return true;
        return true;
    }

    public void mouseDragged(double mx, double my, int button) {
        for (List<Widget> list : byGroup.values()) for (Widget wd : list) wd.mouseDragged(mx, my, button);
    }

    public void mouseReleased(double mx, double my, int button) {
        for (List<Widget> list : byGroup.values()) for (Widget wd : list) wd.mouseReleased(mx, my, button);
    }

    public boolean mouseScrolled(double mx, double my, double amount) {
        if (!isOver(mx, my)) return false;
        if (expanded) return true;
        if (Paint.inside(mx, my, listX - 2, listY, listW + 4, listH)) {
            for (Widget wd : visible) if (wd.mouseScrolled(mx, my, amount)) return true;
        }
        scrollTarget -= (float) (amount * 24);
        return true;
    }

    /** A small text button in the header. */
    private static final class HeaderButton {
        final java.util.function.Supplier<String> label, tooltip;
        final Runnable action;
        int x, y, w, h;
        float hover, flash;

        HeaderButton(java.util.function.Supplier<String> label, java.util.function.Supplier<String> tooltip, Runnable action) {
            this.label = label;
            this.tooltip = tooltip;
            this.action = action;
        }

        void render(DrawContext ctx, int mx, int my, Tooltip tip) {
            boolean hov = Paint.inside(mx, my, x, y, w, h);
            hover = Anim.approach(hover, hov ? 1 : 0, 18);
            flash = Anim.approach(flash, 0, 6);
            ButtonWidget.draw(ctx, x, y, w, h, Paint.trim(label.get(), w - 6), hover, flash);
            if (hov) tip.offer(this, tooltip.get());
        }

        boolean click(double mx, double my, int button) {
            if (button != 0 || !Paint.inside(mx, my, x, y, w, h)) return false;
            flash = 1;
            Widget.click(1.1f);
            action.run();
            return true;
        }
    }
}
