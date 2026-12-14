package io.github.qan4ur.vetmos.modules.world;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.*;
import io.github.qan4ur.vetmos.util.Lang;

public final class Trails extends Module {
    public Trails() {
        super("trails", "След движения", "Градиентный след за вашим персонажем.", Category.WORLD);
        Lang.en(name, "Trails");
        Lang.en(name + "#desc", "A two-tone trail behind your character.");
    }

    private final ColorSetting start = color("Цвета", "start", "Начало", "Первый цвет.", 0xffffffff);
    private final ColorSetting end = color("Цвета", "end", "Конец", "Второй цвет.", 0xff777777);
    private final DoubleSetting size = decimal("Основное", "size", "Размер", "Ширина следа.", .7, .2, 2);
    private final BoolSetting first = bool("Основное", "first-person", "От первого лица", "Рисовать также от первого лица.", false);
    private net.minecraft.util.math.Vec3d last;
    @Override public void onTick() {
        var pos = mc.player.getPos().add(0, .18, 0);
        var from = last;
        last = pos;
        if (from == null || (!first.get() && mc.options.getPerspective().isFirstPerson())) return;
        double d = from.distanceTo(pos);
        if (d < .035 || d > 4) return;
        var dust = new net.minecraft.particle.DustColorTransitionParticleEffect(start.get() & 0xffffff, end.get() & 0xffffff, size.getFloat());
        int n = Math.min(10, (int) Math.ceil(d * 12));
        for (int i = 0; i < n; i++) {
            var v = from.lerp(pos, (double) i / n);
            mc.particleManager.addParticle(dust, v.x, v.y, v.z, 0, .01, 0);
        }
    }
    @Override public void onLeave() { last = null; }
    @Override protected void onDisable() { last = null; }
}
