package io.github.qan4ur.vetmos.modules.world;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.*;
import io.github.qan4ur.vetmos.util.Lang;

public final class Weather extends Module {
    public Weather() {
        super("custom-weather", "Погода", "Меняет осадки только у вас на экране.", Category.WORLD);
        Lang.en(name, "Weather");
        Lang.en(name + "#desc", "Local precipitation type and intensity.");
    }

    public enum Type { CLEAR, RAIN, SNOW }
    public final EnumSetting<Type> type = enumeration("Основное", "type", "Осадки", "Ясно, дождь или снег.", Type.SNOW);
    public final DoubleSetting intensity = decimal("Основное", "intensity", "Интенсивность", "Плотность осадков.", .55, .05, 1);
}
