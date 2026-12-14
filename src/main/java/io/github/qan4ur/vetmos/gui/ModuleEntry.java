package io.github.qan4ur.vetmos.gui;

import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.util.Lang;
import net.minecraft.client.gui.DrawContext;

import java.util.Locale;
import java.util.function.Consumer;

/** A module row with separate controls for selection and enabling the module. */
public class ModuleEntry {
    public static final int ROW_H = 22;
    private static final int SWITCH_W = 21;
    private static final int SWITCH_H = 11;

    public final Module module;
    private final Consumer<Module> openSettings;
    private float hover, toggleHover, on;

    private int x, y, w, clipTop, clipBottom;

    public ModuleEntry(Module module, Consumer<Module> openSettings) {
        this.module = module;
        this.openSettings = openSettings;
        this.on = module.isEnabled() ? 1 : 0;
    }

    /** Matches the displayed title, the Russian title and the command name. */
    public boolean matches(String query) {
        if (query == null || query.isBlank()) return true;
        String q = query.toLowerCase(Locale.ROOT).trim();
        return module.displayTitle().toLowerCase(Locale.ROOT).contains(q)
            || module.title.toLowerCase(Locale.ROOT).contains(q)
            || module.name.toLowerCase(Locale.ROOT).contains(q)
            || module.name.replace('-', ' ').toLowerCase(Locale.ROOT).contains(q);
    }

    boolean settingMatches(String query) {
        String q = query.toLowerCase(Locale.ROOT);
        for (var s : module.getSettings()) {
            if (s.isVisible() && (s.name.contains(q) || s.displayTitle().toLowerCase(Locale.ROOT).contains(q)
                || s.title.toLowerCase(Locale.ROOT).contains(q) || s.displayDescription().toLowerCase(Locale.ROOT).contains(q))) return true;
        }
        return false;
    }

    private boolean toggleHit(double mx, double my) {
        return Paint.inside(mx, my, x + w - SWITCH_W - 10, y, SWITCH_W + 10, ROW_H - 2);
    }

    public void render(DrawContext ctx, int x, int y, int w, int mx, int my, Tooltip tip,
                       int clipTop, int clipBottom, boolean selected) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.clipTop = clipTop;
        this.clipBottom = clipBottom;
        if (y + ROW_H <= clipTop || y >= clipBottom) return;
        boolean hovered = my >= clipTop && my < clipBottom && Paint.inside(mx, my, x, y, w, ROW_H - 2);
        boolean overToggle = hovered && toggleHit(mx, my);
        hover = Anim.approach(hover, hovered ? 1 : 0, 18);
        toggleHover = Anim.approach(toggleHover, overToggle ? 1 : 0, 18);
        on = Anim.approach(on, module.isEnabled() ? 1 : 0, 14);

        int fill = Anim.mix(selected ? 0x25FFFFFF : 0x00FFFFFF, selected ? 0x37FFFFFF : 0x17FFFFFF, hover);
        Paint.round(ctx, x, y, w, ROW_H - 2, 5, fill);
        if (selected) Paint.round(ctx, x + 2, y + 3, 2, ROW_H - 8, 1, Palette.TEXT_SECONDARY);
        Paint.text(ctx, Paint.trim((io.github.qan4ur.vetmos.config.ConfigManager.favorite(module.name) ? "★ " : "") + module.displayTitle(), w - SWITCH_W - 19), x + 10, y + 6,
            selected ? Palette.TEXT : Palette.TEXT_SECONDARY);
        Paint.toggle(ctx, x + w - SWITCH_W - 5, y + (ROW_H - 2 - SWITCH_H) / 2,
            SWITCH_W, SWITCH_H, Anim.easeInOutCubic(on), toggleHover);

        if (overToggle) {
            tip.offer(module.name + "#toggle", module.isEnabled()
                ? Lang.ui("module-on", "\u041c\u043e\u0434\u0443\u043b\u044c \u0432\u043a\u043b\u044e\u0447\u0451\u043d")
                : Lang.ui("module-off", "\u041c\u043e\u0434\u0443\u043b\u044c \u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d"));
        } else if (hovered) {
            tip.offer(module, module.displayTitle(), module.displayDescription());
        }
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (my < clipTop || my >= clipBottom || !Paint.inside(mx, my, x, y, w, ROW_H - 2)) return false;
        if (button == 0 && toggleHit(mx, my)) {
            module.toggle();
            Widget.click(module.isEnabled() ? 1.25f : 0.9f);
            return true;
        }
        if (button == 0 || button == 1) {
            openSettings.accept(module);
            Widget.click(1.1f);
            return true;
        }
        return false;
    }
}
