package io.github.qan4ur.vetmos.modules.render;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.*;
import io.github.qan4ur.vetmos.util.Lang;

public final class CustomTotem extends Module {
    public CustomTotem() {
        super("custom-totem", "Анимация тотема", "Размер, смещение и частицы своего тотема.", Category.RENDER);
        Lang.en(name, "Totem animation");
        Lang.en(name + "#desc", "Resize and move the totem animation and tune its particles.");
    }

    public final DoubleSetting size = decimal("Основное", "size", "Размер", "Размер тотема на экране.", .45, 0, 1.5);
    public final DoubleSetting x = decimal("Основное", "x", "По горизонтали", "Смещение от центра.", 0, -1, 1);
    public final DoubleSetting y = decimal("Основное", "y", "По вертикали", "Смещение от центра.", -.3, -1, 1);
    public final ColorSetting tint = color("Частицы", "tint", "Цвет", "Цвет вспышки.", 0xffeeeeee);
    public final IntSetting amount = integer("Частицы", "density", "Плотность", "Доля частиц в процентах.", 35, 0, 100);

    public boolean local(double x, double y, double z) {
        return isEnabled() && mc.player != null && mc.player.squaredDistanceTo(x, y, z) < 4;
    }
}
