package io.github.qan4ur.vetmos.modules.render;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.*;
import io.github.qan4ur.vetmos.util.Lang;
import io.github.qan4ur.vetmos.gui.Paint;
import net.minecraft.client.gui.DrawContext;

public final class Hotbar extends Module {
    public Hotbar() {
        super("custom-hotbar", "Хотбар", "Скругления, плавное выделение слота и прочность предметов.", Category.RENDER);
        Lang.en(name, "Hotbar");
        Lang.en(name + "#desc", "Rounded slots, smooth selection and durability.");
    }

    public final IntSetting radius = integer("Основное", "radius", "Скругление", "Радиус в пикселях.", 6, 0, 10);
    public final IntSetting opacity = integer("Основное", "opacity", "Непрозрачность", "Плотность фона.", 76, 0, 100);
    public final BoolSetting smooth = bool("Основное", "smooth", "Анимация", "Плавно перемещать выделение.", true);
    public final BoolSetting durability = bool("Основное", "durability", "Прочность", "Процент прочности над слотом.", false);
    private float slot = -1;
    private long last;

    public void draw(DrawContext ctx, int x, int y, int w, int h, boolean selected) {
        if (!selected) {
            Paint.round(ctx, x, y, w, h, radius.get(), (opacity.get() * 255 / 100) << 24 | 0x0b0b0b);
            return;
        }
        int target = mc.player.getInventory().getSelectedSlot();
        long now = System.nanoTime();
        double dt = (now - last) * 1e-9;
        slot = slot < 0 || !smooth.get() || dt > .4 ? target : (float) (slot + (target - slot) * (1 - Math.exp(-23 * dt)));
        last = now;
        int left = x + 2 + Math.round((slot - target) * 20);
        Paint.round(ctx, left, y + 2, 20, 20, radius.get(), 0x44ffffff);
        Paint.outline(ctx, left, y + 2, 20, 20, radius.get(), 0xe0ffffff);
        if (durability.get()) for (int i = 0; i < 9; i++) {
            var item = mc.player.getInventory().getStack(i);
            if (!item.isDamageable()) continue;
            int percent = Math.round(100f * (item.getMaxDamage() - item.getDamage()) / item.getMaxDamage());
            Paint.textScaled(ctx, percent + "%", x + 6 + (i - target) * 20, y - 5, .65f, 0xffffffff);
        }
    }
}
