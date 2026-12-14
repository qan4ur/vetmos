package io.github.qan4ur.vetmos.modules.hud.info;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.*;
import io.github.qan4ur.vetmos.util.Lang;
import java.util.List;
import io.github.qan4ur.vetmos.hud.HudPosition;

public final class SessionHud extends InfoHudModule {
    public SessionHud() {
        super("session-hud", "Сессия", "Время игры, атаки, смерти и сработавшие тотемы.");
        Lang.en(name, "Session stats");
        Lang.en(name + "#desc", "Elapsed time, attacks, deaths and totem pops.");
    }

    private long started;
    private int attacks, deaths, pops;
    private boolean dead;
    @Override protected void onEnable() { resetSession(); }
    @Override public void onJoin() { resetSession(); }

    private void resetSession() {
        started = System.nanoTime();
        deaths = attacks = pops = 0;
        dead = false;
    }

    @Override public void onTick() {
        if (mc.player.isDead() && !dead) deaths++;
        dead = mc.player.isDead();
    }
    @Override public void onAttack(net.minecraft.entity.Entity target) {
        if (target instanceof net.minecraft.entity.LivingEntity) attacks++;
    }
    @Override public void onEntityStatus(net.minecraft.entity.Entity entity, byte status) {
        if (entity == mc.player && status == 35) pops++;
    }
    @Override public HudPosition defaultHudPosition() {
        return new HudPosition(HudPosition.AnchorX.RIGHT, HudPosition.AnchorY.TOP, -5, 48);
    }
    @Override protected void collect(List<Line> out, boolean preview) {
        long seconds = started == 0 ? 0 : (System.nanoTime() - started) / 1_000_000_000;
        out.add(new Line(Lang.isEnglish() ? "Time" : "Время", String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)));
        out.add(new Line(Lang.isEnglish() ? "Attacks" : "Атаки", Integer.toString(attacks)));
        out.add(new Line(Lang.isEnglish() ? "Deaths" : "Смерти", Integer.toString(deaths)));
        out.add(new Line(Lang.isEnglish() ? "Pops" : "Тотемы", Integer.toString(pops)));
    }
}
