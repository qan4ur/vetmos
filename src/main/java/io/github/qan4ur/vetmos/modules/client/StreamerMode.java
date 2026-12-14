package io.github.qan4ur.vetmos.modules.client;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.*;
import io.github.qan4ur.vetmos.util.Lang;

public final class StreamerMode extends Module {
    public StreamerMode() {
        super("streamer-mode", "Режим стримера", "Скрывает чат, список игроков, F3, скорборд и координаты Vetmos.", Category.CLIENT);
        Lang.en(name, "Streamer mode");
        Lang.en(name + "#desc", "Hide chat, player list, debug details, scoreboard and Vetmos coordinates.");
    }

    public static boolean active() { return ModuleManager.isEnabled(StreamerMode.class); }
}
