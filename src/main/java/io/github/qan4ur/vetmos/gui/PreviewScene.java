package io.github.qan4ur.vetmos.gui;

import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.modules.combat.TargetRender;
import io.github.qan4ur.vetmos.modules.render.*;
import io.github.qan4ur.vetmos.modules.world.Weather;
import io.github.qan4ur.vetmos.setting.ColorSetting;
import io.github.qan4ur.vetmos.util.Lang;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** Local visual samples. These never enable modules, send chat or mutate the world. */
final class PreviewScene {
    private static final ItemStack TOTEM = Items.TOTEM_OF_UNDYING.getDefaultStack();
    private static final ItemStack SHIELD = Items.SHIELD.getDefaultStack();
    private static final ItemStack SWORD = Items.IRON_SWORD.getDefaultStack();
    private static final ItemStack GEM = Items.DIAMOND.getDefaultStack();

    static void crystal(DrawContext c, int x, int y, int r) {
        for (int i = 3; i > 0; i--) Paint.circle(c, x, y, r + i * 4, 0x09ffffff);
        for (int i = -r; i <= r; i++) {
            int width = (int) ((r - Math.abs(i)) * .68);
            int edge = x - width / 4;
            c.fill(x - width, y + i, edge, y + i + 1, i < 0 ? 0xffffffff : 0xff7e7e7e);
            c.fill(edge, y + i, x + width + 1, y + i + 1, i < 0 ? 0xffbebebe : 0xff494949);
            if (i < 0) c.fill(edge, y + i, edge + 1, y + i + 1, 0xffeeeeee);
        }
    }

    private static double value(Module mod, String name, double fallback) {
        var setting = mod.getSetting(name);
        return setting != null && setting.get() instanceof Number v ? v.doubleValue() : fallback;
    }

    private static void item(DrawContext c, ItemStack item, int x, int y, double scale, double angle) {
        if (scale <= 0) return;
        var m = c.getMatrices();
        m.pushMatrix();
        try {
            m.translate(x, y);
            m.rotate((float) angle);
            m.scale((float) scale, (float) scale);
            c.drawItem(item, -8, -8);
        } finally { m.popMatrix(); }
    }

    static void render(Module mod, DrawContext c, int x, int y, int w, int h, float time) {
        int ink = 0xffeeeeee;
        for (var s : mod.getSettings()) if (s instanceof ColorSetting color && color.isVisible()) {
            ink = color.get();
            break;
        }
        double cycle = time % 1.6 / 1.6;
        int unit = Math.min(w, h) / 3;
        if (mod instanceof CustomTotem t) {
            x += (int) (t.x.get() * w * .25);
            y -= (int) (t.y.get() * h * .25);
            item(c, TOTEM, x, y, unit * t.size.get() / 9, .13 * Math.sin(time * 5));
            for (int i = 0; i < t.amount.get() / 2; i++) {
                int r = (int) (unit * (.55 + (i * .62 + cycle) % 1));
                Paint.circle(c, x + (int) (r * Math.cos(i * 2.4)), y + (int) (r * Math.sin(i * 2.4)), 1, ink);
            }
        } else if (mod instanceof Hotbar bar) {
            int left = x - w / 2 + 1, top = y - 10;
            int step = (w - 2) / 9;
            Paint.round(c, left, top, step * 9, 20, bar.radius.get(), bar.opacity.get() * 255 / 100 << 24);
            double slot = 4 + Math.sin(time * 1.5) * 3;
            int offset = (int) (step * (bar.smooth.get() ? slot : Math.round(slot)));
            Paint.outline(c, left + offset, top, step, 20, bar.radius.get(), 0xffffffff);
            for (int i = 0; i < 9; i++) item(c, i == 0 ? SWORD : i == 1 ? TOTEM : GEM, left + step / 2 + i * step, y, step / 21f, 0);
            if (bar.durability.get()) Paint.textScaled(c, "86%", left, top - 7, .65f, 0xffffffff);
        } else if (mod instanceof ViewModel view) {
            for (int side : new int[]{-1, 1}) {
                var hand = side < 0 ? view.left : view.right;
                item(c, side < 0 ? SHIELD : SWORD, x + side * w / 4 + (int) (hand.x.get() * w / 4),
                    y - (int) (hand.y.get() * h / 3), hand.size.get() * 2.2 / (1.2 - hand.z.get() * .4), -Math.toRadians(hand.angle.get()));
            }
        } else if (mod instanceof Weather weather) {
            if (weather.type.get() == Weather.Type.CLEAR) Paint.circle(c, x, y, 12, 0xffeeeeee);
            else for (int i = 0; i < weather.intensity.get() * 90; i++) {
                int dx = x - w / 2 + (i * 47) % w;
                boolean snow = weather.type.get() == Weather.Type.SNOW;
                int dy = y - h / 2 + (int) (i * 31 + time * (snow ? 24 : 130)) % h;
                Paint.rect(c, dx, dy, snow ? 2 : 1, snow ? 2 : 7, 0xaaffffff);
            }
        } else if (mod instanceof TargetRender t) {
            crystal(c, x, y, 12);
            int n = t.style.get() == TargetRender.Style.RING ? 36 : 3;
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n + time * 2;
                int dx = x + (int) (Math.cos(a) * w * t.radius.get() * .33);
                int dy = y + (int) (Math.sin(a) * (n > 3 ? 6 : 19));
                if (t.style.get() == TargetRender.Style.CRYSTALS) crystal(c, dx, dy, 6);
                else Paint.circle(c, dx, dy, n > 3 ? 1 : 3, ink);
            }
        } else switch (mod.name) {
            case "hit-sounds" -> {
                double volume = value(mod, "volume", 1);
                for (int i = -12; i <= 12; i++) {
                    int size = (int) (volume * (4 + 12 * Math.abs(Math.sin(i * .46 + time * 5))) * (1 - Math.abs(i) / 14.0));
                    Paint.round(c, x + i * 4, y - size, 2, 2 * size + 1, 1, 0xffeeeeee);
                }
            }
            case "item-physics" -> item(c, GEM, x, y - (int) (unit * Math.pow(1 - cycle, 3)), 2,
                Math.min(1, cycle * 2) * Math.PI * 2 * value(mod, "speed", 1));
            case "low-shield" -> item(c, SHIELD, x, y + (int) (value(mod, "lower", .3) * 20), 3 * value(mod, "scale", 1), 0);
            case "swing-animations" -> item(c, SWORD, x + (int) (value(mod, "main-offset-x", 0) * unit),
                y - (int) (value(mod, "main-offset-y", 0) * unit), 2.5 * value(mod, "main-scale", 1),
                Math.sin(time * 20 / Math.max(1, value(mod, "swing-duration", 6))) * .65 - Math.toRadians(value(mod, "main-rotation-z", 0)));
            case "glint-color", "hit-color" -> {
                item(c, SWORD, x, y, 2.6, 0);
                for (int i = -15; i <= 15; i++) {
                    int alpha = (int) ((ink >>> 24) * (.4 + .4 * Math.cos(i * .28 + time * 4)));
                    Paint.rect(c, x + i, y - i - 3, 3, 6, alpha << 24 | ink & 0xffffff);
                }
            }
            case "no-hurt-cam" -> item(c, GEM, x, y, 2, Math.sin(time * 6) * value(mod, "strength", 0) * .004);
            case "low-hp-warning" -> {
                double a = .6 + .4 * Math.sin(time * 6.28 * value(mod, "pulse-speed", 1));
                int alpha = (int) (a * value(mod, "max-alpha", 160));
                int size = (int) Math.min(h / 2, value(mod, "thickness", 70) * .4);
                Paint.gradientV(c, x - w / 2, y - h / 2, w, size, alpha << 24 | ink & 0xffffff, ink & 0xffffff);
                Paint.gradientV(c, x - w / 2, y + h / 2 - size, w, size, ink & 0xffffff, alpha << 24 | ink & 0xffffff);
                Paint.textCentered(c, "4 ♥", x, y - 4, ink);
            }
            case "custom-sky-fog" -> {
                int sky = (int) value(mod, "sky-color", 0xff676767);
                int fog = (int) value(mod, "fog-color", 0xffcccccc);
                Paint.gradientV(c, x - w / 2, y - h / 2, w, h * 2 / 3, sky | 0xff000000, fog | 0xff000000);
                Paint.gradientV(c, x - w / 2, y + h / 6, w, h / 3, fog | 0xff000000, 0xff222222);
                double phase = value(mod, "time", 6000) * Math.PI / 12000;
                Paint.circle(c, x + (int) (Math.cos(phase) * w / 3), y - (int) (Math.sin(phase) * h / 3), 5, 0xffffffff);
            }
            case "inventory-sort", "shift-drag" -> {
                for (int k = 0; k < 6; k++) {
                    int dx = x - 48 + k * 19;
                    Paint.round(c, dx - 9, y - 9, 18, 18, 3, 0x22ffffff);
                    boolean sorting = mod.name.equals("inventory-sort");
                    boolean shifted = cycle > k / 7.0;
                    if (!sorting && shifted) continue;
                    item(c, (sorting && cycle > .5 ? k < 3 : k % 2 == 0) ? GEM : SWORD, dx, y, .88, 0);
                }
            }
            case "chat-tweaks" -> {
                var chat = (io.github.qan4ur.vetmos.modules.client.ChatTweaks) mod;
                var message = chat.decorate(net.minecraft.text.Text.literal("Vetmos"), chat.stackingEnabled() ? 3 : 1);
                Paint.textCentered(c, message, x, y - 4, Palette.TEXT);
            }
            case "streamer-mode" -> Paint.textCentered(c, "Player   ·   ***", x, y - 4, Palette.TEXT);
            case "interface" -> {
                Paint.circle(c, x, y - 6, 12, 0xffffffff);
                Paint.circle(c, x + 5, y - 10, 10, Palette.surface);
                Paint.textCentered(c, "Vetmos", x, y + 12, 0xffffffff);
            }
            case "zoom" -> {
                crystal(c, x, y, (int) (6 + Math.min(21, value(mod, "factor", 3) * 3 * (1 - Math.cos(time * 2)) / 2)));
                Paint.ring(c, x, y, unit, ink);
            }
            case "low-fire" -> {
                int height = (int) (h * (1 - value(mod, "offset", .3)) / 2);
                for (int i = 0; i < w; i += 4) {
                    int size = (int) (height * (.78 + .22 * Math.sin(i + 4 * time)));
                    Paint.rect(c, x - w / 2 + i, y + h / 2 - size, 4, size, (int) (255 * Math.min(1, value(mod, "opacity", 100) / 100)) << 24 | 0xffffff);
                }
            }
            case "hitboxes", "block-outline", "world-border" -> {
                int width = mod.name.equals("block-outline") ? 36 : 24;
                if (mod.getSetting("fill") != null && Boolean.TRUE.equals(mod.getSetting("fill").get()))
                    Paint.rect(c, x - width / 2, y - 18, width, 36, 0x44000000 | ink & 0xffffff);
                for (int i = 0; i < Math.min(5, value(mod, "line-width", 1)); i++)
                    Paint.outline(c, x - width / 2 - i, y - 18 - i, width + i * 2, 36 + i * 2, 1, ink);
            }
            case "damage-numbers", "totem-pop-counter" -> {
                item(c, mod.name.startsWith("totem") ? TOTEM : SWORD, x, y + 9, 1.4, 0);
                Paint.textCentered(c, mod.name.startsWith("totem") ? "× 3" : "− 6.5", x, y - 11 - (int) (cycle * 13), ink);
            }
            case "landing-ring", "trails", "ambient-dust", "particle-control", "kill-effect" -> {
                int n = (int) Math.min(72, value(mod, "limit", 100) / 4 + value(mod, "amount", 5));
                for (int i = 0; i < n; i++) {
                    double phase = (cycle + i * .618) % 1;
                    int dx = (int) (Math.cos(i * 2.4) * unit * phase);
                    int dy = (int) (Math.sin(i * 2.4) * unit * phase);
                    if (mod.name.equals("landing-ring")) {
                        dx = (int) (Math.cos(i * 6.28 / n) * unit * cycle * value(mod, "radius", .8));
                        dy = (int) (Math.sin(i * 6.28 / n) * unit * cycle * .4);
                    } else if (mod.name.equals("trails")) {
                        dx = i * 3 - n;
                        dy = (int) (12 * Math.sin(time * 3 - i * .19));
                    }
                    Paint.circle(c, x + dx, y + dy, 1, ink);
                }
            }
            default -> {
                crystal(c, x, y - 6, 12);
                Paint.round(c, x - 23, y + 17, 46, 3, 1, ink);
                Paint.textCentered(c, Paint.trim(mod.displayTitle(), w - 6), x, y + 24, Palette.TEXT_SECONDARY);
            }
        }
    }
}
