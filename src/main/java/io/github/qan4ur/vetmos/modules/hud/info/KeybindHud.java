package io.github.qan4ur.vetmos.modules.hud.info;

import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.KeySetting;
import io.github.qan4ur.vetmos.util.Keys;
import java.util.List;

public class KeybindHud extends InfoHudModule {
    public KeybindHud() {
        super("keybind-hud", "Бинды", "Показывает назначенные клавиши модулей.");
    }

    @Override protected void collect(List<Line> out, boolean preview) {
        for (Module module : ModuleManager.all()) {
            if (module.getKey() != Keys.NONE) out.add(new Line(Keys.name(module.getKey()), module.displayTitle()));
            if (module.isEnabled()) {
                for (var setting : module.getSettings()) {
                    if (setting instanceof KeySetting key && key.get() != Keys.NONE)
                        out.add(new Line(Keys.name(key.get()), module.displayTitle()));
                }
            }
        }
        if (out.isEmpty() && preview) out.add(new Line("C", "Zoom"));
    }
}
