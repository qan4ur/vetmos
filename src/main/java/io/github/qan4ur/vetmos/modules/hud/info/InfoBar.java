package io.github.qan4ur.vetmos.modules.hud.info;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.*;
import io.github.qan4ur.vetmos.util.Lang;
import java.util.List;
import io.github.qan4ur.vetmos.hud.HudPosition;

public final class InfoBar extends InfoHudModule {
    public InfoBar() {
        super("info-bar", "Инфопанель", "Выбранные показатели в одной строке.");
        Lang.en(name, "Info bar");
        Lang.en(name + "#desc", "Combine selected stats on one line.");
    }

    private final BoolSetting fps = field("fps", "FPS", true);
    private final BoolSetting ping = field("ping", "Пинг", true);
    private final BoolSetting clock = field("clock", "Время", true);
    private final BoolSetting speed = field("speed", "Скорость", false);
    private final BoolSetting coords = field("coords", "Координаты", false);
    private final BoolSetting direction = field("direction", "Направление", false);
    private final BoolSetting biome = field("biome", "Биом", false);
    private BoolSetting field(String key, String name, boolean initial) {
        return bool("Элементы", key, name, "Показывать в строке.", initial);
    }

    private static final java.time.format.DateTimeFormatter TIME = java.time.format.DateTimeFormatter.ofPattern("HH:mm");
    private String text = "FPS · ms";
    @Override public void onTick() {
        if (mc.player.age % 5 == 0) text = format(false);
    }

    private String format(boolean preview) {
        var words = new java.util.StringJoiner("   ·   ");
        if (fps.get()) words.add(mc.getCurrentFps() + " FPS");
        if (ping.get()) {
            var entry = noWorld() ? null : mc.player.networkHandler.getPlayerListEntry(mc.player.getUuid());
            words.add((entry != null ? entry.getLatency() : 0) + " ms");
        }
        if (clock.get()) words.add(java.time.LocalTime.now().format(TIME));
        if (speed.get()) words.add(String.format(java.util.Locale.ROOT, "%.1f m/s", noWorld() ? 0 : mc.player.getVelocity().horizontalLength() * 20));
        if (coords.get() && !io.github.qan4ur.vetmos.modules.client.StreamerMode.active())
            words.add(noWorld() ? "0 64 0" : mc.player.getBlockPos().toShortString());
        if (direction.get()) words.add(noWorld() ? "N" : mc.player.getHorizontalFacing().asString().toUpperCase(java.util.Locale.ROOT));
        if (biome.get()) words.add(noWorld() ? "Plains" : mc.world.getBiome(mc.player.getBlockPos()).getKey()
            .map(k -> net.minecraft.text.Text.translatable(net.minecraft.util.Util.createTranslationKey("biome", k.getValue())).getString()).orElse(""));
        return words.toString();
    }
    @Override public HudPosition defaultHudPosition() {
        return new HudPosition(HudPosition.AnchorX.CENTER, HudPosition.AnchorY.TOP, 0, 5);
    }
    @Override protected void collect(List<Line> out, boolean preview) {
        out.add(new Line("", preview || mc.currentScreen != null || io.github.qan4ur.vetmos.modules.client.StreamerMode.active() && coords.get()
            ? format(true) : text));
    }
}
