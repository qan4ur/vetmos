package io.github.qan4ur.vetmos.gui;

import io.github.qan4ur.vetmos.config.ConfigManager;
import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.modules.client.InterfaceModule;
import io.github.qan4ur.vetmos.util.Lang;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.util.*;
import java.util.function.Supplier;

/** The main ClickGUI with category tabs, a scrolling module list and inline settings. */
public class ClickGuiScreen extends Screen {
    private static final int BAR_H = 26;
    private static final int TABS_H = 25;
    private static final Category[] CATEGORIES = Category.values();
    private static Category lastCategory = Category.HUD;
    private static String lastQuery = "";

    private final Screen parent;
    private final List<ModuleEntry> entries = new ArrayList<>();
    private List<ModuleEntry> shown = List.of();
    private int filter;
    private final java.util.Set<String> folded = new java.util.HashSet<>();
    private final java.util.List<Section> sections = new ArrayList<>();
    private final java.util.List<ModuleEntry> clickable = new ArrayList<>();
    private int totalHeight;
    private record Section(String label, int y) {}

    private String section(Module m) {
        if (!search.text().isBlank() || filter != 0) return "";
        if (ConfigManager.favorite(m.name)) return Lang.isEnglish() ? "Pinned" : "Избранное";
        boolean en = Lang.isEnglish();
        return switch (m.name) {
            case "fps-hud", "ping-hud", "info-bar", "speed-hud", "direction-hud", "clock-hud", "coords-hud", "biome-hud", "marker-hud", "session-hud" ->
                en ? "Information" : "Информация";
            case "titles-hud", "boss-bar-hud", "scoreboard-hud", "action-bar-hud" -> en ? "Vanilla HUD" : "Интерфейс игры";
            case "hit-particles", "hit-color", "hit-sounds", "damage-numbers" -> en ? "Hits" : "Удары";
            case "view-model", "low-fire", "low-shield", "swing-animations", "no-hurt-cam" -> en ? "First person" : "От первого лица";
            case "ambient-dust", "landing-ring", "trails", "custom-weather" -> en ? "Atmosphere" : "Атмосфера";
            default -> switch (m.category) {
                case HUD -> en ? "Player" : "Игрок";
                case COMBAT -> en ? "Combat" : "Сражение";
                case RENDER, WORLD -> en ? "Visuals" : "Визуал";
                default -> "";
            };
        };
    }
    private Category category = lastCategory;
    private String renderedQuery = "";
    private float moduleScroll;
    private int bodyX, bodyY, bodyW, bodyH, moduleW;
    private Module revealModule;

    private final SearchField search = new SearchField();
    private final Tooltip tooltip = new Tooltip();
    private final Anim.Toggle open = new Anim.Toggle(0.22f, false);
    private final PalettePopover palette = new PalettePopover();
    private final ProfilePopover profiles = new ProfilePopover(this::rebuild);
    private final WelcomeOverlay welcome = new WelcomeOverlay();
    private SettingsWindow window;
    private final BarButton hudBtn, helpBtn, langBtn, paletteBtn, profileBtn;
    private final List<BarButton> barButtons = new ArrayList<>();
    private boolean closing;
    private boolean swallowChar;
    private int barX, barY, barW;
    private float openScale = 1;
    /** UI fit scale: the whole GUI is laid out in virtual coordinates (vw x vh) and drawn scaled by this factor. */
    private float baseFit = 1;
    private boolean resizing;
    private float fit = 1;
    private int vw, vh;

    public ClickGuiScreen() {
        this(null, null);
    }

    /**
     * @param parent screen to return to on close (may be null)
     * @param focus  module whose settings window opens right away (may be null)
     */
    public ClickGuiScreen(Screen parent, Module focus) {
        super(Text.literal("Vetmos"));
        this.parent = parent;
        search.placeholder = () -> Lang.isEnglish() ? "Modules and settings" : "Модули и настройки";
        search.setText(focus == null ? lastQuery : "");
        buildEntries();

        hudBtn = new BarButton(() -> vw < 520 ? "HUD" : Lang.ui("hud-editor", "Редактор HUD"),
            () -> Lang.ui("hud-editor-desc", "Перетаскивайте элементы HUD мышью, меняйте их размер колёсиком."), this::openHudEditor);
        helpBtn = new BarButton(() -> "?", () -> Lang.ui("help-desc", "Показать краткую справку."), () -> welcome.show());
        langBtn = new BarButton(() -> Lang.isEnglish() ? "EN" : "RU", () -> Lang.ui("lang-desc", "Язык интерфейса: русский / English."), this::toggleLanguage);
        paletteBtn = new BarButton(() -> "", () -> Lang.ui("visual-palette-desc", "\u0410\u043a\u0446\u0435\u043d\u0442 \u0438 \u0433\u0440\u0430\u0434\u0438\u0435\u043d\u0442 \u0438\u0433\u0440\u043e\u0432\u044b\u0445 \u0432\u0438\u0437\u0443\u0430\u043b\u043e\u0432."), () -> togglePopover(palette));
        profileBtn = new BarButton(() -> "☰ " + ConfigManager.currentProfile() + " ▾", () -> Lang.ui("profiles-desc", "Профили настроек: переключение, создание, удаление."), () -> togglePopover(profiles));
        paletteBtn.active = palette::isOpen;
        profileBtn.active = profiles::isOpen;
        BarButton closeBtn = new BarButton(() -> "\u00d7", () -> Lang.ui("close-desc", "Esc"), this::close);
        barButtons.addAll(List.of(profileBtn, paletteBtn, langBtn, helpBtn, hudBtn, closeBtn));
        search.onEnter = () -> {
            if (!shown.isEmpty()) openSettings(shown.getFirst().module);
        };

        if (focus != null) {
            category = focus.category;
            revealModule = focus;
            window = newWindow(focus, false);
        }

        if (focus == null && search.text().isBlank()) {
            entries.stream().map(entry -> entry.module).filter(this::inFilter)
                .findFirst().ifPresent(module -> window = newWindow(module, true));
        }

        if (!ConfigManager.isWelcomeShown()) {
            welcome.show();
            GuiHooks.markShown();
        }
    }

    private void buildEntries() {
        entries.clear();
        for (Category value : CATEGORIES) {
            for (Module module : ModuleManager.inCategory(value)) {
                entries.add(new ModuleEntry(module, this::openSettings));
            }
        }
    }

    /** Rebuild controls after switching profiles or changing filters. */
    private void rebuild() {
        buildEntries();
        if (window != null && !window.isClosing()) {
            Module module = ModuleManager.get(window.module.name);
            window = module != null ? newWindow(module, true) : null;
            revealModule = module;
        }
    }

    private void openSettings(Module module) {
        if (window == null || window.module != module || window.isClosing()) {
            window = newWindow(module, window != null && !window.isClosing());
        }
        search.setFocused(false);
        palette.hide();
        profiles.hide();
    }

    private void toggleLanguage() {
        InterfaceModule ui = ModuleManager.get(InterfaceModule.class);
        if (ui != null) ui.language.set(Lang.isEnglish() ? InterfaceModule.Language.RU : InterfaceModule.Language.EN);
    }

    private void togglePopover(Popover p) {
        BarButton anchor = p == palette ? paletteBtn : profileBtn;
        Popover other = p == palette ? profiles : palette;
        other.hide();
        if (p.isOpen()) p.hide();
        else p.show(anchor.x + anchor.w - p.w, barY + BAR_H + 4);
    }

    @Override
    protected void init() {
        computeFit();
        if (animateNextOpen) {
            // back from the single-element positioning mode: animate in again
            animateNextOpen = false;
            open.snap(false);
        }
        if (!closing) open.set(true);
    }

    /** Module whose positioning mode opens once the close animation ends. */
    private Module pendingMove;
    private boolean animateNextOpen;

    private SettingsWindow newWindow(Module m, boolean instant) {
        SettingsWindow w = new SettingsWindow(m, instant);
        w.onGroup = () -> {
            search.setText("");
            category = m.category;
            filter = 0;
            revealModule = m;
        };
        w.moveAction = () -> startMove(m);
        return w;
    }

    /** "Переместить" in a HUD module's settings window: fade the GUI out, then position just that element. */
    private void startMove(Module m) {
        if (closing) return;
        KeybindWidget.listening = null;
        palette.hide();
        profiles.hide();
        saveState();
        pendingMove = m;
        closing = true;
        open.set(false);
    }

    private void computeFit() {
        if (resizing) return;
        baseFit = Math.max(.15f, Math.min(1f, Math.min(width / 690f, height / 340f)));
        float requested = ModuleManager.get(InterfaceModule.class).guiScale.getFloat() * baseFit;
        fit = Math.max(.15f, Math.min(requested, Math.min(width / 638f, height / 310f)));
        vw = Math.round(width / fit);
        vh = Math.round(height / fit);
    }

    private void layout() {
        barW = Math.min(vw - 8, Math.min(790, Math.max(628, (int) (width / baseFit * .91f))));
        int shellH = Math.min(vh - 8, Math.min(402, (int) (height / baseFit * .89f)));
        barX = (vw - barW) / 2;
        barY = (vh - shellH) / 2;
        bodyX = barX + 8;
        bodyY = barY + BAR_H + TABS_H + 4;
        bodyW = barW - 16;
        bodyH = shellH - (bodyY - barY) - 8;
        moduleW = Math.min(187, bodyW * 26 / 100);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float a = closing ? Anim.easeInOutCubic(open.raw()) : Anim.easeOutCubic(open.raw());
        if (client != null && client.world == null) {
            ctx.fillGradient(0, 0, width, height, 0xFF0C0C0C, 0xFF161616);
        } else {
            if (ModuleManager.get(InterfaceModule.class).blur.get()) applyBlur(ctx);
            ctx.fill(0, 0, width, height, Anim.alpha(0x66000000, a));
        }
        ctx.fillGradient(0, height - height / 3, width, height, 0x00000000, Anim.alpha(0x30000000, a));
    }

    /** Screen -> virtual GUI coordinates (undo the fit scale and the open-animation scale). */
    private double tx(double mx) {
        return vw / 2.0 + (mx - width / 2.0) / (openScale * fit);
    }

    private double ty(double my) {
        float e = closing ? Anim.easeInOutCubic(open.raw()) : Anim.easeOutCubic(open.raw());
        return vh / 2.0 + (my - height / 2.0) / (openScale * fit) - (1 - e) * 6;
    }

    private Popover openPopover() {
        if (palette.isOpen()) return palette;
        if (profiles.isOpen()) return profiles;
        return null;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Anim.frame();
        open.update();
        if (closing && open.raw() <= 0) {
            finishClose();
            return;
        }
        if (window != null && window.isDead()) window = null;
        float e = closing ? Anim.easeInOutCubic(open.raw()) : Anim.easeOutCubic(open.raw());
        openScale = 0.94f + 0.06f * e;
        float oldAlpha = Paint.alpha;
        Paint.alpha = e;
        boolean oldStyle = Palette.oled;
        Palette.oled = true;
        try {
            GuiRaster.beginFrame();
            computeFit();
            Palette.surface = switch (ModuleManager.get(InterfaceModule.class).style.get()) {
                case OLED -> 0xFF101010;
                case GRAPHITE -> 0xFF202020;
                case SILVER -> 0xFF323232;
            };
            layout();

            int mx = (int) Math.round(tx(mouseX)), my = (int) Math.round(ty(mouseY));
            if (closing || welcome.isOpen()) mx = my = Widget.NO_MOUSE;

            // Only the foreground control gets hover input under a popover.
            Popover pop = openPopover();
            boolean overPop = pop != null && pop.isOver(mx, my);
            int baseX = overPop ? Widget.NO_MOUSE : mx, baseY = overPop ? Widget.NO_MOUSE : my;

            Matrix3x2fStack m = ctx.getMatrices();
            m.pushMatrix();
            try {
                // scissor rectangles are transformed by the matrix too (DrawContext.enableScissor), so clipping follows the scale
                m.translate(width / 2f, height / 2f);
                m.scale(openScale * fit, openScale * fit);
                m.translate(-vw / 2f, -vh / 2f + (1 - e) * 6);

                int shellH = bodyY + bodyH + 8 - barY;
                Paint.round(ctx, barX + 1, barY + 2, barW, shellH, 11, 0x36000000);
                Paint.roundGradient(ctx, barX, barY, barW, shellH, 11, 0xFF090909, 0xFF050505);
                Paint.outline(ctx, barX, barY, barW, shellH, 11, 0x35FFFFFF);
                renderTopBar(ctx, baseX, baseY);
                renderCategories(ctx, baseX, baseY);
                renderModules(ctx, baseX, baseY);
                int settingsX = bodyX + moduleW + 8;
                int settingsW = bodyW - moduleW - 8;
                if (window != null) {
                    window.render(ctx, overPop ? Widget.NO_MOUSE : mx, overPop ? Widget.NO_MOUSE : my,
                        tooltip, settingsX, bodyY, settingsW, bodyH);
                } else {
                    Paint.surface(ctx, settingsX, bodyY, settingsW, bodyH);
                    Paint.textCentered(ctx, Lang.ui("select-module", "\u0412\u044b\u0431\u0435\u0440\u0438\u0442\u0435 \u043c\u043e\u0434\u0443\u043b\u044c, \u0447\u0442\u043e\u0431\u044b \u043e\u0442\u043a\u0440\u044b\u0442\u044c \u043d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438."),
                        settingsX + settingsW / 2, bodyY + bodyH / 2 - 4, Palette.TEXT_MUTED);
                }
                palette.render(ctx, overPop && pop == palette ? mx : Widget.NO_MOUSE, overPop && pop == palette ? my : Widget.NO_MOUSE, tooltip, vw, vh);
                profiles.render(ctx, overPop && pop == profiles ? mx : Widget.NO_MOUSE, overPop && pop == profiles ? my : Widget.NO_MOUSE, tooltip, vw, vh);
                Toasts.render(ctx, vw / 2, vh - 16);
                welcome.render(ctx, (int) Math.round(tx(mouseX)), (int) Math.round(ty(mouseY)), vw, vh);

            } finally {
                m.popMatrix();
            }

            ctx.createNewRootLayer();
            if (!closing && !welcome.isVisible()) tooltip.render(ctx, mouseX, mouseY, width, height);
            else tooltip.render(ctx, Widget.NO_MOUSE, Widget.NO_MOUSE, width, height); // reset hover state
        } finally {
            Palette.oled = oldStyle;
            Paint.alpha = oldAlpha;
        }
    }

    private void renderTopBar(DrawContext ctx, int mx, int my) {
        Paint.rect(ctx, barX + 1, barY + BAR_H - 1, barW - 2, 1, 0x18FFFFFF);
        int moonX = barX + 14, moonY = barY + BAR_H / 2;
        Paint.circle(ctx, moonX, moonY, 5, Palette.TEXT);
        Paint.circle(ctx, moonX + 3, moonY - 2, 4, 0xFF111111);
        var title = Paint.styledBold("Vetmos");
        float titleScale = 1.3f;
        Paint.textScaled(ctx, title, barX + 24, barY + 7, titleScale, Palette.TEXT);
        int titleEnd = barX + 24 + Math.round(Paint.width(title) * titleScale) + 12;

        // right-side buttons, laid out right to left
        int bx = barX + barW - 4;
        for (int i = barButtons.size() - 1; i >= 0; i--) {
            BarButton b = barButtons.get(i);
            String label = b.label.get();
            if (b == paletteBtn) b.w = 18;
            else if (b == profileBtn) b.w = Math.min(110, Paint.width(label) + 12);
            else b.w = Math.max(18, Paint.width(label) + 12);
            bx -= b.w;
            b.x = bx;
            b.y = barY + 3;
            b.h = BAR_H - 6;
            bx -= 3;
        }
        for (BarButton b : barButtons) b.render(ctx, mx, my);
        // palette swatch inside its button
        int pc = paletteBtn.x + paletteBtn.w / 2, pcy = paletteBtn.y + paletteBtn.h / 2;
        Paint.circle(ctx, pc, pcy, 4, Palette.TEXT_SECONDARY);
        Paint.ring(ctx, pc, pcy, 4, 0x60FFFFFF);

        // search between the title and the buttons
        int right = profileBtn.x - 6;
        search.w = Math.max(50, Math.min(160, right - titleEnd));
        search.h = BAR_H - 6;
        search.x = Math.max(titleEnd, Math.min(right - search.w, barX + (barW - search.w) / 2));
        search.y = barY + 3;
        search.render(ctx, mx, my);

        for (BarButton b : barButtons) if (b.hovered) tooltip.offer(b, b.tooltip.get());
    }

    private int tabEdge(int index) {
        return barX + 8 + (barW - 16) * index / (CATEGORIES.length + 2);
    }

    private void renderCategories(DrawContext ctx, int mx, int my) {
        int y = barY + BAR_H + 4;
        for (int i = 0; i < CATEGORIES.length + 2; i++) {
            Category value = i < CATEGORIES.length ? CATEGORIES[i] : null;
            int x = tabEdge(i) + 2;
            int w = tabEdge(i + 1) - x - 2;
            boolean active = (filter == 0 ? value == category : i == CATEGORIES.length + filter - 1) && search.text().isBlank();
            boolean hovered = Paint.inside(mx, my, x, y, w, 18);
            if (active || hovered) Paint.round(ctx, x, y, w, 18, 5, active ? 0x22FFFFFF : 0x12FFFFFF);
            if (active) Paint.round(ctx, x + w / 4, y + 16, w / 2, 2, 1, Palette.TEXT_SECONDARY);
            String label = value != null ? value.displayTitle() : i == CATEGORIES.length
                ? (Lang.isEnglish() ? "★ Pinned" : "Избранное") : (Lang.isEnglish() ? "Enabled" : "Активные");
            Paint.textCentered(ctx, Paint.trim(label, w - 3), x + w / 2, y + 4,
                active || hovered ? Palette.TEXT : Palette.TEXT_SECONDARY);
        }
    }

    private boolean inFilter(Module module) {
        return switch (filter) {
            case 1 -> ConfigManager.favorite(module.name);
            case 2 -> module.isEnabled();
            default -> module.category == category;
        };
    }

    private float maxModuleScroll() {
        return Math.max(0, totalHeight - (bodyH - 12));
    }

    private void renderModules(DrawContext ctx, int mx, int my) {
        Paint.surface(ctx, bodyX, bodyY, moduleW, bodyH);
        String query = search.text().strip();
        if (!query.equals(renderedQuery)) {
            renderedQuery = query;
            moduleScroll = 0;
        }
        var order = java.util.Comparator.<ModuleEntry>comparingInt(entry -> query.isEmpty()
            ? (ConfigManager.favorite(entry.module.name) ? 0 : 1) : entry.matches(query) ? 0 : 1).thenComparing(e -> section(e.module));
        shown = entries.stream().filter(entry -> query.isEmpty() ? inFilter(entry.module)
            : entry.matches(query) || entry.settingMatches(query)).sorted(order).toList();
        clickable.clear();
        sections.clear();
        if (!query.isEmpty() && !shown.isEmpty() && (window == null || shown.stream().noneMatch(e -> e.module == window.module)))
            window = newWindow(shown.getFirst().module, true);
        if (window != null) {
            ModuleEntry selected = shown.stream().filter(e -> e.module == window.module).findFirst().orElse(null);
            window.filter(selected != null && !query.isEmpty() && !selected.matches(query) ? query : "");
        }
        if (shown.isEmpty()) {
            Paint.textCentered(ctx, Paint.trim(Lang.ui("nothing-found", "\u041d\u0438\u0447\u0435\u0433\u043e \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d\u043e"), moduleW - 12),
                bodyX + moduleW / 2, bodyY + 12, Palette.TEXT_MUTED);
            return;
        }
        if (revealModule != null) folded.remove(section(revealModule));
        totalHeight = 0;
        String previous = "";
        for (ModuleEntry entry : shown) {
            String group = section(entry.module);
            if (!group.equals(previous)) {
                totalHeight += 17;
                previous = group;
            }
            if (folded.contains(group)) continue;
            if (entry.module == revealModule) moduleScroll = Math.max(0, totalHeight - 17);
            totalHeight += ModuleEntry.ROW_H;
        }
        revealModule = null;
        float maxScroll = maxModuleScroll();
        moduleScroll = Math.clamp(moduleScroll, 0, maxScroll);
        int top = bodyY + 6, bottom = bodyY + bodyH - 6;
        int y = top - Math.round(moduleScroll);
        ctx.enableScissor(bodyX + 3, top, bodyX + moduleW - 3, bottom);
        try {
            previous = "";
            for (ModuleEntry entry : shown) {
                String group = section(entry.module);
                if (!group.equals(previous)) {
                    sections.add(new Section(group, y));
                    Paint.text(ctx, (folded.contains(group) ? "›  " : "−  ") + group, bodyX + 12, y + 4, Palette.TEXT_MUTED);
                    y += 17;
                    previous = group;
                }
                if (folded.contains(group)) continue;
                clickable.add(entry);
                boolean selected = window != null && !window.isClosing() && entry.module == window.module;
                entry.render(ctx, bodyX + 5, y, moduleW - 12, mx, my, tooltip, top, bottom, selected);
                y += ModuleEntry.ROW_H;
            }
        } finally {
            ctx.disableScissor();
        }
        if (maxScroll > 0) {
            int trackH = bottom - top;
            int thumbH = Math.max(12, Math.round(trackH * trackH / (float) (trackH + maxScroll)));
            int thumbY = top + Math.round((trackH - thumbH) * moduleScroll / maxScroll);
            Paint.round(ctx, bodyX + moduleW - 5, thumbY, 2, thumbH, 1, 0x55FFFFFF);
        }
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closing) return true;
        if (KeybindWidget.listening != null) return KeybindWidget.listening.handleMouse(button);
        double mx = tx(mouseX), my = ty(mouseY);
        if (welcome.mouseClicked(mx, my, button)) return true;

        Popover pop = openPopover();
        if (pop != null) {
            if (pop.mouseClicked(mx, my, button)) return true;
            pop.hide();
            BarButton anchor = pop == palette ? paletteBtn : profileBtn;
            if (Paint.inside(mx, my, anchor.x, anchor.y, anchor.w, anchor.h)) return true; // the click closed it
        }
        boolean inWindow = window != null && window.isOver(mx, my);
        if (window != null && !inWindow) window.blurInputs();
        for (BarButton b : barButtons) if (b.click(mx, my, button)) return true;
        if (search.mouseClicked(mx, my, button)) return true;

        resizing = button == 0 && window != null && window.module instanceof InterfaceModule && window.isOver(mx, my);
        if (window != null && window.mouseClicked(mx, my, button)) return true;

        if (button == 0 && my >= barY + BAR_H && my < bodyY) {
            for (int i = 0; i < CATEGORIES.length + 2; i++) {
                if (mx >= tabEdge(i) && mx < tabEdge(i + 1)) {
                    filter = Math.max(0, i - CATEGORIES.length + 1);
                    if (filter == 0) category = CATEGORIES[i];
                    search.setText("");
                    moduleScroll = 0;
                    Module first = entries.stream().map(entry -> entry.module)
                        .filter(this::inFilter).findFirst().orElse(null);
                    if (first != null) openSettings(first);
                    else window = null;
                    return true;
                }
            }
        }
        if (button == 0 && Paint.inside(mx, my, bodyX, bodyY + 6, moduleW, bodyH - 12)) {
            for (Section section : sections) if (my >= section.y && my < section.y + 17) {
                if (!folded.remove(section.label)) folded.add(section.label);
                return true;
            }
        }
        for (ModuleEntry entry : clickable) if (entry.mouseClicked(mx, my, button)) return true;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        resizing = false;
        double mx = tx(mouseX), my = ty(mouseY);
        if (window != null) window.mouseReleased(mx, my, button);
        palette.mouseReleased(mx, my, button);
        profiles.mouseReleased(mx, my, button);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (closing || welcome.isOpen()) return true;
        double mx = tx(mouseX), my = ty(mouseY);
        if (window != null) window.mouseDragged(mx, my, button);
        palette.mouseDragged(mx, my, button);
        profiles.mouseDragged(mx, my, button);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (closing || welcome.isOpen()) return true;
        double mx = tx(mouseX), my = ty(mouseY);
        Popover pop = openPopover();
        if (pop != null && pop.mouseScrolled(mx, my, verticalAmount)) return true;
        if (window != null && window.mouseScrolled(mx, my, verticalAmount)) return true;
        if (Paint.inside(mx, my, bodyX, bodyY, moduleW, bodyH)) {
            moduleScroll = Math.clamp(moduleScroll - (float) verticalAmount * ModuleEntry.ROW_H * 2, 0, maxModuleScroll());
        }
        return true;
    }

    /** The text field that receives typing right now, or null. */
    private TextInput typingTarget() {
        if (window != null && !window.isClosing() && window.focusedInput() != null) return window.focusedInput();
        Popover pop = openPopover();
        if (pop != null && pop.focusedField() != null) return pop.focusedField();
        return search;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        swallowChar = false;
        if (closing) return true;
        if (KeybindWidget.listening != null) {
            swallowChar = true;
            return KeybindWidget.listening.handleKey(keyCode);
        }
        if (welcome.isOpen()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) welcome.finish();
            swallowChar = true;
            return true;
        }
        Popover pop = openPopover();
        TextInput target = typingTarget();

        // a macro field is focused: it takes every key; Esc only unfocuses it (no module binds, no closing)
        if (target instanceof TextField tf && tf.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) tf.setFocused(false);
            else tf.keyPressed(keyCode);
            return true;
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (pop != null) {
                pop.hide();
                return true;
            }
            if (target.isFocused() && !target.text().isEmpty()) {
                target.setText("");
                target.setFocused(false);
                return true;
            }
            if (window != null && !window.isClosing()) {
                if (window.collapsePreview()) return true;
                window.close();
                return true;
            }
            close();
            return true;
        }
        if (Screen.hasControlDown() && keyCode == GLFW.GLFW_KEY_F) {
            target.setFocused(true);
            swallowChar = true;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !target.text().isEmpty()) target.setFocused(true);
        if (target.keyPressed(keyCode)) return true;
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (swallowChar) {
            swallowChar = false;
            return true;
        }
        if (closing || KeybindWidget.listening != null || welcome.isOpen()) return true;
        TextInput target = typingTarget();
        if (target instanceof TextField) return target.charTyped(chr);
        if (chr == ' ' && target.text().isEmpty()) return true;
        Popover pop = openPopover();
        if (pop != null && pop.focusedField() == null) return true; // don't type into hidden fields under a popover
        return target.charTyped(chr);
    }

    private void openHudEditor() {
        saveState();
        if (client == null) return;
        if (parent instanceof HudEditorScreen) client.setScreen(parent);
        else client.setScreen(new HudEditorScreen(this));
    }

    @Override
    public void close() {
        if (closing) return;
        KeybindWidget.listening = null;
        saveState();
        closing = true;
        open.set(false);
    }

    private void finishClose() {
        if (client == null) return;
        if (pendingMove != null) {
            Module m = pendingMove;
            pendingMove = null;
            animateNextOpen = true;
            client.setScreen(new MoveElementScreen(this, m));
            return;
        }
        client.setScreen(parent);
    }

    @Override
    public void removed() {
        KeybindWidget.listening = null;
        closing = false;
        open.snap(true);
        saveState();
    }

    private void saveState() {
        lastCategory = category;
        lastQuery = search.text();
    }

    /** A top-bar button. */
    private static final class BarButton {
        final Supplier<String> label, tooltip;
        final Runnable action;
        java.util.function.BooleanSupplier active = () -> false;
        int x, y, w, h;
        float hover, flash;
        boolean hovered;

        BarButton(Supplier<String> label, Supplier<String> tooltip, Runnable action) {
            this.label = label;
            this.tooltip = tooltip;
            this.action = action;
        }

        void render(DrawContext ctx, int mx, int my) {
            hovered = Paint.inside(mx, my, x, y, w, h);
            hover = Anim.approach(hover, hovered || active.getAsBoolean() ? 1 : 0, 16);
            flash = Anim.approach(flash, 0, 6);
            Paint.round(ctx, x, y, w, h, 4, Anim.withAlpha(0xFFFFFFFF, Math.round(12 + 25 * Math.max(hover, flash))));
            Paint.textCentered(ctx, Paint.trim(label.get(), w - 6), x + w / 2, y + (h - 8) / 2, Palette.TEXT);
            if (active.getAsBoolean()) Paint.round(ctx, x + 4, y + h - 2, w - 8, 1, 0, Palette.accent());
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
