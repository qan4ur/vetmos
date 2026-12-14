package io.github.qan4ur.vetmos.util;

import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.modules.client.InterfaceModule;

import java.util.HashMap;
import java.util.Map;

/**
 * Interface language. Russian texts live in the code (module/setting titles and descriptions);
 * English texts come from the table below, keyed by:
 * <ul>
 *   <li>{@code module} and {@code module#desc} - module title / description</li>
 *   <li>{@code module.setting} and {@code module.setting#desc} - setting title / description</li>
 *   <li>{@code group:Основное} - setting group title</li>
 *   <li>{@code category:COMBAT} - category title</li>
 *   <li>{@code ui:some-key} - fixed GUI strings (see {@link #ui(String, String)})</li>
 * </ul>
 * Missing English entries fall back to the Russian text.
 */
public final class Lang {
    private static final Map<String, String> EN = new HashMap<>();

    private Lang() {}

    public static boolean isEnglish() {
        try {
            InterfaceModule m = ModuleManager.get(InterfaceModule.class);
            return m != null && m.language.get() == InterfaceModule.Language.EN;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** English text for the key, or the given Russian text when Russian is selected or no translation exists. */
    public static String tr(String key, String russian) {
        if (!isEnglish()) return russian;
        String en = EN.get(key);
        return en != null ? en : russian;
    }

    /** Fixed GUI string: {@code Lang.ui("reset", "Сбросить")}. */
    public static String ui(String key, String russian) {
        return tr("ui:" + key, russian);
    }

    /** Registers an English translation. */
    public static void en(String key, String english) {
        EN.put(key, english);
    }

    static {
        LangEn.register();        // existing modules, groups, categories, chat/commands
        LangEnInfo.register();    // info HUD + item counter modules
        LangEnTweaks.register();  // combat / chat tweak modules
        LangEnCombat.register();  // damage numbers, hitboxes
        LangEnVanilla.register(); // movable vanilla HUD (scoreboard, boss bar, titles)
        LangEnZoom.register();    // zoom
        en("zoom.scope", "Zoom scale");
        en("zoom.scope#desc", "Show tick marks and magnification below the crosshair.");
        en("landing-ring", "Landing ring");
        en("landing-ring#desc", "A ring of dust at your feet when you land.");
        en("landing-ring.color", "Colour");
        en("landing-ring.color#desc", "Tint of the landing ring.");
        en("landing-ring.radius", "Radius");
        en("landing-ring.radius#desc", "Ring radius in blocks.");
        en("ambient-dust", "Ambient dust");
        en("ambient-dust#desc", "Drifting particles around the player.");
        en("ambient-dust.color", "Colour");
        en("ambient-dust.color#desc", "Tint of the drifting dust.");
        en("ambient-dust.amount", "Density");
        en("ambient-dust.amount#desc", "Particles emitted in each burst.");
        en("keybind-hud", "Keybinds");
        en("keybind-hud#desc", "Shows assigned module keys.");
        en("marker-hud", "Markers");
        en("marker-hud#desc", "Direction and distance to saved points and last death. Use .mark X Y Z [name].");
        LangEnMacros.register();
        LangEnVisuals.register();  // macros
        io.github.qan4ur.vetmos.gui.GuiLang.register(); // fixed GUI strings (ui:...)
    }
}
