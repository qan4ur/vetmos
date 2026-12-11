package io.github.qan4ur.vetmos.gui;

import com.google.gson.*;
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
    private static final int HEADER_H = 41;
    private static final int TAB_W = 64, TAB_H = 18;
    private static final Gson GSON = new GsonBuilder().create();
    private static final String COPY_KEY = "vetmos-module";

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
    final SearchField search = new SearchField();
    private int tab;
    private float scroll, scrollTarget;
    private float switchT, switchHover, tabAnimY = -1, tabFade = 1;
    private final float[] tabHover;

    // layout of the last frame (virtual coordinates)
    private int x, y, w, h;
    private int listX, listY, listW, listH, contentH;
    private int prevX, prevW, tabsX, tabsY, tabsH;
    private List<Widget> visible = new ArrayList<>();
    private float time;
    private static final net.minecraft.item.ItemStack PREVIEW_SWORD = net.minecraft.item.Items.IRON_SWORD.getDefaultStack();
    private boolean alternatePreview;
    private int previewButtonY;
    private float previewStart;
    private static boolean compactRows;

    public SettingsWindow(Module module, boolean instant) {
        this.module = module;
        if (instant) open.snap(true);
        else open.set(true);
        switchT = module.isEnabled() ? 1 : 0;
        search.placeholder = () -> Lang.ui("search-settings", "Поиск настроек…");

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
        tabHover = new float[groups.size()];
        tab = Math.min(LAST_TAB.getOrDefault(module.name, 0), Math.max(0, groups.size() - 1));

        keybind = new KeybindWidget(module);
        keybind.compact = true;
        resetPosition = module instanceof HudModule
            ? new ButtonWidget(() -> Lang.ui("reset-position", "Сбросить позицию"), () -> Lang.ui("reset-position-desc", "Вернуть элемент HUD на место по умолчанию."), () -> HudManager.resetPosition(module))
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
        buttons.add(new HeaderButton(() -> Lang.ui("copy", "Копировать"), () -> Lang.ui("copy-desc", "Скопировать настройки модуля в буфер обмена (Ctrl+C)."), this::copySettings));
        buttons.add(new HeaderButton(() -> Lang.ui("paste", "Вставить"), () -> Lang.ui("paste-desc", "Вставить настройки модуля из буфера обмена (Ctrl+V)."), this::pasteSettings));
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

    // ---------------------------------------------------------------- copy / paste

    public void copySettings() {
        JsonObject root = new JsonObject();
        root.addProperty(COPY_KEY, module.name);
        JsonObject settings = new JsonObject();
        for (Setting<?> s : module.getSettings()) settings.add(s.name, s.toJson());
        root.add("settings", settings);
        MinecraftClient.getInstance().keyboard.setClipboard(GSON.toJson(root));
        Toasts.show(Lang.ui("toast-copied-settings", "Настройки скопированы"));
    }

    public void pasteSettings() {
        String clip = MinecraftClient.getInstance().keyboard.getClipboard();
        try {
            JsonObject root = JsonParser.parseString(clip == null ? "" : clip).getAsJsonObject();
            if (!root.has(COPY_KEY) || !root.has("settings")) throw new IllegalStateException();
            String from = root.get(COPY_KEY).getAsString();
            if (!from.equals(module.name)) {
                Toasts.show(Lang.ui("toast-other-module", "Это настройки другого модуля") + ": " + from, true);
                return;
            }
            JsonObject settings = root.getAsJsonObject("settings");
            for (Setting<?> s : module.getSettings()) if (settings.has(s.name)) s.fromJson(settings.get(s.name));
            Toasts.show(Lang.ui("toast-pasted-settings", "Настройки вставлены"));
        } catch (RuntimeException e) {
            Toasts.show(Lang.ui("toast-no-settings", "В буфере нет настроек Vetmos"), true);
        }
    }

    // ---------------------------------------------------------------- layout helpers

    private List<Widget> currentWidgets() {
        List<Widget> list = new ArrayList<>();
        String q = search.text().trim().toLowerCase(Locale.ROOT);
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
            renderHeader(ctx, mx, my, tip);
            tabsX = x + 7;
            tabsY = y + HEADER_H + 5;
            tabsH = h - HEADER_H - 12;
            boolean hasTabs = groups.size() > 1;
            int contentX = hasTabs ? tabsX + TAB_W + 7 : tabsX;
            int contentW = x + w - 8 - contentX;
            if (hasTabs) renderTabs(ctx, mx, my, tabsX, tabsY, tabsH, tip);

            if (module instanceof io.github.qan4ur.vetmos.modules.hud.TargetHud) {
                renderTargetPreview(ctx, mx, my, tip, contentX, tabsY, contentW);
                renderSettings(ctx, mx, my, tip, contentX, tabsY + 60, contentW, tabsH - 60);
            } else {
                prevW = Math.min(130, contentW / 3);
                prevX = x + w - prevW - 8;
                renderSettings(ctx, mx, my, tip, contentX, tabsY, prevX - 7 - contentX, tabsH);
                renderPreview(ctx, mx, my, tip, prevX, tabsY, prevW, tabsH);
            }
        } finally {
            ctx.disableScissor();
            Paint.alpha = old;
        }
    }

    private void renderTargetPreview(DrawContext ctx, int mx, int my, Tooltip tip, int x, int y, int w) {
        int actionsW = Math.min(105, w / 3);
        prevX = x + w - actionsW;
        prevW = actionsW;
        int cardW = w - actionsW - 6;
        Paint.surface(ctx, x, y, cardW, 53);
        Paint.text(ctx, Lang.ui("preview", "\u041f\u0440\u0435\u0434\u043f\u0440\u043e\u0441\u043c\u043e\u0442\u0440"), x + 5, y + 4, Palette.TEXT_MUTED);
        renderHudPreview(ctx, (HudModule) module, x, y, cardW, 53);
        moveButton.x = resetPosition.x = prevX;
        moveButton.w = resetPosition.w = actionsW;
        moveButton.y = y;
        resetPosition.y = y + 18;
        moveButton.render(ctx, mx, my, tip);
        resetPosition.render(ctx, mx, my, tip);
        previewButtonY = y + 36;
        renderPreviewAction(ctx, mx, my, Lang.isEnglish() ? "Simulate damage" : "\u041f\u043e\u043b\u0443\u0447\u0438\u0442\u044c \u0443\u0440\u043e\u043d");
    }

    private void renderHeader(DrawContext ctx, int mx, int my, Tooltip tip) {
        Paint.text(ctx, Paint.trim(Paint.styledBold(module.displayTitle()), w - 46), x + 8, y + 7, Palette.TEXT);
        int swX = x + w - 28, swY = y + 6;
        int bx = x + w - 7;
        int cy = y + 22;
        for (int i = buttons.size() - 1; i >= 0; i--) {
            HeaderButton button = buttons.get(i);
            String label = button.label.get();
            button.w = Math.min(64, Paint.width(label) + 10);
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

        boolean swHov = Paint.inside(mx, my, swX - 2, swY - 3, 22, 14);
        switchHover = Anim.approach(switchHover, swHov ? 1 : 0, 18);
        switchT = Anim.approach(switchT, module.isEnabled() ? 1 : 0, 16);
        float se = Anim.easeInOutCubic(switchT);
        int tw = 18, th = 9;
        Paint.toggle(ctx, swX, swY, tw, th, se, switchHover);
        if (swHov) tip.offer("win-switch", module.isEnabled() ? Lang.ui("module-on", "Модуль включён — нажмите, чтобы выключить.") : Lang.ui("module-off", "Модуль выключен — нажмите, чтобы включить."));
        switchX = swX;
        switchY = swY;

        keybind.render(ctx, mx, my, tip);
        for (HeaderButton b : buttons) b.render(ctx, mx, my, tip);
    }

    private int switchX, switchY;

    private void renderTabs(DrawContext ctx, int mx, int my, int tx, int ty, int th, Tooltip tip) {
        boolean searching = !search.text().isBlank();
        Paint.surface(ctx, tx, ty, TAB_W, th);
        int target = ty + 3 + tab * TAB_H;
        if (tabAnimY < 0) tabAnimY = target;
        tabAnimY = Anim.approach(tabAnimY, target, 22);
        ctx.enableScissor(tx, ty, tx + TAB_W, ty + th);
        for (int i = 0; i < groups.size(); i++) {
            int ry = ty + 3 + i * TAB_H;
            boolean hov = Paint.inside(mx, my, tx + 2, ry, TAB_W - 4, TAB_H - 1) && my < ty + th;
            tabHover[i] = Anim.approach(tabHover[i], hov ? 1 : 0, 18);
            if (tabHover[i] > 0.01f) Paint.rect(ctx, tx + 2, ry, TAB_W - 4, TAB_H - 1, Anim.withAlpha(0xFFFFFFFF, Math.round(14 * tabHover[i])));
            if (i > 0) Paint.rect(ctx, tx + 6, ry - 1, TAB_W - 12, 1, 0x1EFFFFFF);
            boolean sel = i == tab && !searching;
            int c = searching ? Palette.TEXT_FAINT : sel ? Palette.TEXT : Anim.mix(Palette.TEXT_MUTED, Palette.TEXT_IDLE, tabHover[i]);
            Paint.text(ctx, Paint.trim(groupTitle(groups.get(i)), TAB_W - 14), tx + 8, ry + 4, c);
        }
        if (!searching) {
            int ay = Math.round(tabAnimY);
            Paint.rect(ctx, tx + 2, ay, TAB_W - 4, TAB_H - 1, Palette.accentA(24));
            Paint.rect(ctx, tx + 3, ay + 3, 2, TAB_H - 7, Palette.TEXT_SECONDARY);
        }
        ctx.disableScissor();
    }

    private void renderSettings(DrawContext ctx, int mx, int my, Tooltip tip, int sx, int sy, int sw, int sh) {
        search.x = sx;
        search.y = sy;
        String mode = Lang.isEnglish() ? "Details" : "Подписи";
        int modeWidth = Paint.width(mode) + 10;
        search.w = sw - modeWidth - 3;
        search.h = 14;
        search.render(ctx, mx, my);
        int modeX = sx + search.w + 3;
        Paint.field(ctx, modeX, sy, modeWidth, 14, Paint.inside(mx, my, modeX, sy, modeWidth, 14) ? 1 : 0, compactRows ? 0 : 0.35f);
        Paint.textCentered(ctx, mode, modeX + modeWidth / 2, sy + 3, compactRows ? Palette.TEXT_MUTED : Palette.TEXT);

        listX = sx;
        listY = sy + 18;
        listW = sw;
        listH = sh - 18;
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
        int boxH = Math.min(ph - (resetPosition != null ? 40 : 0), Math.max(70, ph * 3 / 5));
        if (resetPosition == null && macroEditor == null) boxH = Math.min(boxH, 92);
        if (macroEditor != null) boxH = Math.min(ph - 24, 160);
        Paint.inset(ctx, px, py, pw, boxH);
        boolean crosshair = module instanceof io.github.qan4ur.vetmos.modules.render.CustomCrosshair;
        boolean hits = module instanceof io.github.qan4ur.vetmos.modules.combat.HitParticles;
        if (crosshair && alternatePreview) Paint.rect(ctx, px + 1, py + 1, pw - 2, boxH - 2, 0xFFD9D9D9);
        // faint grid
        for (int gx = px + 8; gx < px + pw; gx += 8) Paint.rect(ctx, gx, py + 1, 1, boxH - 2, 0x08FFFFFF);
        for (int gy = py + 8; gy < py + boxH; gy += 8) Paint.rect(ctx, px + 1, gy, pw - 2, 1, 0x08FFFFFF);
        Paint.textScaled(ctx, Lang.ui("preview", "Предпросмотр"), px + 4, py + 3, 0.65f, 0xFF8A8A8A);

        if (module instanceof HudModule hud) {
            renderHudPreview(ctx, hud, px, py, pw, boxH);
            moveButton.x = px;
            moveButton.y = py + boxH + 3;
            moveButton.w = pw;
            moveButton.render(ctx, mx, my, tip);
            Paint.rect(ctx, px, py + boxH + 3 + 2 + 13 - 2, pw, 2, Palette.accent()); // prominent: accent bottom line
            resetPosition.x = px;
            resetPosition.y = py + boxH + 21;
            resetPosition.w = pw;
            resetPosition.render(ctx, mx, my, tip);
        } else if (macroEditor != null) {
            renderMacroHowTo(ctx, px, py, pw, boxH);
        } else if (module instanceof io.github.qan4ur.vetmos.modules.combat.HitParticles particles) {
            ctx.drawItem(PREVIEW_SWORD,
                px + pw / 2 - 8, py + (boxH + 12) / 2 - 8);
            particles.drawPreview(ctx, px, py + 12, pw, boxH - 12, time - previewStart, alternatePreview);
        } else {
            // placeholder: a big category glyph, the state and the module's colours
            float pulse = 0.5f + 0.5f * (float) Math.sin(time * 2);
            int cx = px + pw / 2, cy = py + boxH / 2 - 8;
            int r = 13;
            Paint.circle(ctx, cx, cy, r, module.isEnabled() ? Anim.withAlpha(Palette.accent(), Math.round(40 + 20 * pulse)) : 0x20FFFFFF);
            Paint.ring(ctx, cx, cy, r, module.isEnabled() ? Palette.accent() : 0x50FFFFFF);
            String icon = module.category.displayTitle().substring(0, 1);
            var m = ctx.getMatrices();
            m.pushMatrix();
            m.translate(cx, cy);
            m.scale(2, 2);
            Paint.text(ctx, icon, -Paint.width(icon) / 2, -4, module.isEnabled() ? Palette.TEXT : Palette.TEXT_MUTED);
            m.popMatrix();
            String state = module.isEnabled() ? Lang.ui("state-on", "Включён") : Lang.ui("state-off", "Выключен");
            Paint.textCentered(ctx, state, cx, cy + r + 5, module.isEnabled() ? Palette.accent() : Palette.TEXT_MUTED);
            List<Integer> colors = new ArrayList<>();
            for (Setting<?> st : module.getSettings()) if (st instanceof ColorSetting c && st.isVisible()) colors.add(c.get());
            int n = Math.min(colors.size(), (pw - 8) / 12);
            int sx = cx - n * 12 / 2;
            for (int i = 0; i < n; i++) {
                Paint.checker(ctx, sx + i * 12 + 1, py + boxH - 12, 10, 8, 2);
                Paint.rect(ctx, sx + i * 12 + 1, py + boxH - 12, 10, 8, colors.get(i));
                Paint.outline(ctx, sx + i * 12, py + boxH - 13, 12, 10, 0, 0x50FFFFFF);
            }
        }

        // the module description, always visible
        int dy = py + boxH + (resetPosition != null ? 40 : 6);
        previewButtonY = -1;
        if (crosshair || hits) {
            previewButtonY = dy;
            String action = crosshair ? (Lang.isEnglish() ? "Switch background" : "Сменить фон")
                : (alternatePreview ? (Lang.isEnglish() ? "Play hit" : "Показать удар") : (Lang.isEnglish() ? "Play crit" : "Показать крит"));
            renderPreviewAction(ctx, mx, my, action);
            dy += 18;
        }
        int maxY = py + ph;
        List<OrderedText> lines = Paint.wrap(module.displayDescription(), Math.round(pw / 0.75f));
        var m = ctx.getMatrices();
        for (OrderedText line : lines) {
            if (dy + 7 > maxY) break;
            m.pushMatrix();
            m.translate(px, dy);
            m.scale(0.75f, 0.75f);
            Paint.line(ctx, line, 0, 0, Palette.TEXT_MUTED);
            m.popMatrix();
            dy += 7;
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
            Lang.ui("macro-howto-4", "4. Нажмите клавишу в игре (меню закрыто). ▶ тест — отправить сразу."),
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
        if (macroEditor != null && !(visible.contains(macroEditor) && macroEditor.isHovered(mx, my)
            && Paint.inside(mx, my, listX - 2, listY, listW + 4, listH))) macroEditor.blurAll();
        for (HeaderButton b : buttons) if (b.click(mx, my, button)) return true;
        if (keybind.mouseClicked(mx, my, button)) return true;
        if (button == 0 && previewButtonY > 0 && Paint.inside(mx, my, prevX, previewButtonY, prevW, 14)) {
            alternatePreview = !alternatePreview;
            previewStart = time;
            return true;
        }
        if (button == 0 && Paint.inside(mx, my, switchX - 2, switchY - 3, 22, 14)) {
            module.toggle();
            Widget.click(module.isEnabled() ? 1.25f : 0.9f);
            return true;
        }
        if (Paint.inside(mx, my, x, y, w, HEADER_H)) return true;
        if (button == 0 && Paint.inside(mx, my, search.x + search.w + 3, search.y, listW - search.w - 3, 14)) {
            compactRows = !compactRows;
            return true;
        }
        search.mouseClicked(mx, my, button);
        if (groups.size() > 1) {
            for (int i = 0; i < groups.size(); i++) {
                if (button == 0 && my < tabsY + tabsH && Paint.inside(mx, my, tabsX + 2, tabsY + 3 + i * TAB_H, TAB_W - 4, TAB_H - 1)) {
                    if (tab != i) {
                        tab = i;
                        LAST_TAB.put(module.name, i);
                        scroll = scrollTarget = 0;
                        tabFade = 0;
                        Widget.click(1.15f);
                    }
                    search.setText("");
                    return true;
                }
            }
        }
        if (Paint.inside(mx, my, listX - 2, listY, listW + 4, listH)) {
            for (Widget wd : visible) if (wd.mouseClicked(mx, my, button)) return true;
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
