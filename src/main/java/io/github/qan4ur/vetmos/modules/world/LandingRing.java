package io.github.qan4ur.vetmos.modules.world;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.setting.ColorSetting;
import io.github.qan4ur.vetmos.setting.DoubleSetting;
import net.minecraft.particle.DustParticleEffect;

public class LandingRing extends Module {
    private final ColorSetting tint = color("Основное", "color", "Цвет", "Цвет кольца.", 0xFFE5E5E5);
    private final DoubleSetting radius = decimal("Основное", "radius", "Радиус", "Радиус кольца в блоках.", 0.8, 0.3, 2);
    private boolean airborne;

    public LandingRing() {
        super("landing-ring", "Кольцо приземления", "Кольцо пыли под ногами после прыжка.", Category.WORLD);
    }

    @Override
    public void onTick() {
        var player = mc.player;
        if (player == null) return;
        if (airborne && player.isOnGround()) {
            var dust = new DustParticleEffect(tint.get() & 0xFFFFFF, 0.6f);
            for (int i = 0; i < 40; i++) {
                double angle = i * Math.PI / 20;
                mc.particleManager.addParticle(dust, player.getX() + radius.get() * Math.cos(angle),
                    player.getY() + 0.08, player.getZ() + radius.get() * Math.sin(angle), 0, 0.01, 0);
            }
        }
        airborne = !player.isOnGround() && player.fallDistance > 0 && !player.isTouchingWater();
    }

    @Override public void onLeave() { airborne = false; }
    @Override protected void onDisable() { airborne = false; }
}
