package io.github.qan4ur.vetmos.util;

final class LangEnVisuals {
    private LangEnVisuals() {}
    private static void setting(String module, String id, String title, String hint) {
        Lang.en(module + "." + id, title);
        Lang.en(module + "." + id + "#desc", hint);
    }

    static void register() {
        Lang.en("group:Правая", "Right");
        Lang.en("group:Левая", "Left");
        Lang.en("group:Частицы", "Particles");
        Lang.en("enum:Kind.SHARDS", "Shards");
        Lang.en("enum:Kind.BUBBLES", "Bubbles");
        Lang.en("enum:Kind.WAVE", "Wave");
        Lang.en("enum:Kind.STARS", "Stars");
        Lang.en("enum:HitSound.CUSTOM", "Resource pack");
        for (String id : new String[]{"hit-sounds", "hit-particles"})
            setting(id, "on-damage", "Wait for damage", "Wait for the target to react to damage before playing the effect.");
        for (String hand : new String[]{"left-", "right-"}) {
            setting("view-model", hand + "x", "X", "Horizontal position.");
            setting("view-model", hand + "y", "Y", "Vertical position.");
            setting("view-model", hand + "z", "Z", "Depth.");
            setting("view-model", hand + "angle", "Rotation", "Angle in degrees.");
            setting("view-model", hand + "size", "Scale", "Scale this hand's item.");
        }
        setting("target-render", "style", "Style", "Orbit, ring or crystals.");
        setting("target-render", "radius", "Radius", "Distance to target.");
        setting("target-render", "duration", "Duration", "Effect duration in seconds.");
        setting("target-render", "tint", "Colour", "Particle colour.");
        setting("combo-counter", "label-mode", "Label", "Text after the combo number.");
        setting("combo-counter", "show-background", "Panel", "Draw a panel behind the combo.");
        setting("crosshair-hp-indicator", "highlight-low-health", "Highlight low HP", "Change the number colour at low health.");
        setting("target-hud", "show-absorption", "Absorption", "Include absorption in the health display.");
        setting("custom-crosshair", "use-target-color", "Highlight target", "Change colour over a target.");
        setting("custom-crosshair", "crosshair-outline", "Crosshair outline", "Draw the crosshair outline.");
        setting("custom-crosshair", "outline", "Bar outline", "Draw the attack bar outline.");
        setting("target-hud", "style", "Style", "Classic, compact or flat.");
        setting("custom-hotbar", "radius", "Corners", "Corner radius in pixels.");
        setting("custom-hotbar", "opacity", "Opacity", "Background opacity.");
        setting("custom-hotbar", "smooth", "Smooth selection", "Slide between selected slots.");
        setting("custom-hotbar", "durability", "Durability", "Show the remaining percentage above each tool.");
        setting("custom-totem", "size", "Size", "Scale the totem animation.");
        setting("custom-totem", "x", "Horizontal", "Horizontal offset.");
        setting("custom-totem", "y", "Vertical", "Vertical offset.");
        setting("custom-totem", "tint", "Colour", "Particle colour.");
        setting("custom-totem", "density", "Density", "Percentage of particles to keep.");
        setting("particle-control", "limit", "Limit per tick", "Maximum new particles per tick.");
        for (String key : new String[]{"explosion", "effect", "crit", "totem"})
            setting("particle-control", key, switch (key) {
                case "explosion" -> "Explosions";
                case "effect" -> "Potions";
                case "crit" -> "Critical hits";
                default -> "Totems";
            }, "Percentage of particles to keep.");
        for (String key : new String[]{"fps", "ping", "clock", "speed", "coords", "direction", "biome"})
            setting("info-bar", key, key.equals("fps") ? "FPS" : Character.toUpperCase(key.charAt(0)) + key.substring(1), "Show on the bar.");
        setting("custom-weather", "type", "Weather", "Choose clear skies, rain or snow.");
        setting("custom-weather", "intensity", "Intensity", "Precipitation intensity.");
        setting("ambient-dust", "range", "Range", "Radius in blocks.");
        setting("ambient-dust", "kind", "Style", "Type of ambient particles.");
        setting("landing-ring", "spark", "Sparks", "Bright sparks along the circle.");
        setting("trails", "start", "Start", "Starting colour.");
        setting("trails", "end", "End", "End colour.");
        setting("trails", "first-person", "First person", "Also draw in first person.");
        setting("trails", "size", "Size", "Trail width.");
        setting("armor-hud", "warn-sound", "Warning sound", "Play once when durability crosses the threshold.");
        setting("item-physics", "speed", "Spin", "Tumbling speed in the air.");
        setting("zoom", "preset", "Preset", "Pick a zoom factor.");
        setting("interface", "style", "Theme", "Three monochrome themes.");
        setting("interface", "gui-scale", "Menu scale", "Adjust panel size independently of the HUD.");
        setting("interface", "blur", "Blur", "Use the Minecraft menu blur setting.");
    }
}
