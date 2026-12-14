package io.github.qan4ur.vetmos.modules.combat;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.*;
import io.github.qan4ur.vetmos.util.Lang;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

public final class TargetRender extends Module {
    public TargetRender() {
        super("target-render", "Подсветка цели", "Декоративный эффект вокруг видимой цели после удара.", Category.COMBAT);
        Lang.en(name, "Target render");
        Lang.en(name + "#desc", "Cosmetic particles around a visible target after an attack.");
    }

    public enum Style { ORBIT, RING, CRYSTALS }
    public final EnumSetting<Style> style = enumeration("Основное", "style", "Стиль", "Орбита, кольцо или кристаллы.", Style.ORBIT);
    public final DoubleSetting radius = decimal("Основное", "radius", "Радиус", "Расстояние от цели.", .65, .3, 1.4);
    public final DoubleSetting duration = decimal("Основное", "duration", "Время", "Длительность эффекта в секундах.", 2, .3, 5);
    public final ColorSetting tint = color("Основное", "tint", "Цвет", "Цвет частиц.", 0xffeeeeee);
    private LivingEntity target;
    private int ticks;
    @Override public void onAttack(Entity e) {
        if (e instanceof LivingEntity living && living.isAlive()) {
            target = living;
            ticks = (int) (20 * duration.get());
        }
    }
    @Override public void onTick() {
        if (target == null) return;
        if (--ticks <= 0 || target.getWorld() != mc.world || !target.isAlive() || target.isRemoved()
            || target.isInvisibleTo(mc.player) || mc.player.squaredDistanceTo(target) > 100 || !mc.player.canSee(target)) {
            target = null;
            return;
        }
        float size = Math.min(1, ticks / 9f) * .56f;
        var dust = new net.minecraft.particle.DustParticleEffect(tint.get() & 0xffffff, size);
        double phase = mc.player.age * .18;
        int n = style.get() == Style.RING ? 14 : 3;
        for (int i = 0; i < n; i++) {
            double a = phase + Math.PI * 2 * i / n;
            double x = target.getX() + Math.cos(a) * radius.get();
            double z = target.getZ() + Math.sin(a) * radius.get();
            double y = target.getBodyY(.5 + .34 * Math.sin(style.get() == Style.RING ? phase : a));
            if (style.get() == Style.CRYSTALS) {
                for (int j = 0; j < 8; j++) {
                    double u = j * Math.PI / 4;
                    mc.particleManager.addParticle(dust, x + .11 * Math.cos(u), y + .22 * Math.sin(u), z + .11 * Math.cos(u), 0, 0, 0);
                }
            } else mc.particleManager.addParticle(dust, x, y, z, 0, 0, 0);
        }
    }
    @Override public void onLeave() { target = null; }
    @Override protected void onDisable() { target = null; }
}
