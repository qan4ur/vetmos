package io.github.qan4ur.vetmos.modules.world;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.setting.ColorSetting;
import io.github.qan4ur.vetmos.setting.DoubleSetting;
import net.minecraft.particle.DustParticleEffect;

public class LandingRing extends Module {
    private final ColorSetting tint = color("Основное", "color", "Цвет", "Цвет кольца.", 0xFFE5E5E5);
    private final DoubleSetting radius = decimal("Основное", "radius", "Радиус", "Радиус кольца в блоках.", 0.8, 0.3, 2);
    private final io.github.qan4ur.vetmos.setting.BoolSetting spark = bool("Основное", "spark", "Искры", "Светящиеся искры по окружности.", false);
    private net.minecraft.util.math.Vec3d origin;
    private int frame;
    private boolean airborne;

    public LandingRing() {
        super("landing-ring", "Кольцо приземления", "Кольцо пыли под ногами после прыжка.", Category.WORLD);
    }

    @Override
    public void onTick() {
        var player = mc.player;
        if (player == null) return;
        if (airborne && player.isOnGround()) {
            origin = player.getPos();
            frame = 1;
        }
        if (frame > 0) {
            net.minecraft.particle.ParticleEffect dust = spark.get() ? net.minecraft.particle.ParticleTypes.END_ROD
                : new DustParticleEffect(tint.get() & 0xFFFFFF, .7f - .075f * frame);
            double r = radius.get() * (1 - Math.pow(1 - frame / 6.0, 2));
            for (int i = 0; i < 18; i++) {
                double angle = i * Math.PI / 9 + frame * .1;
                mc.particleManager.addParticle(dust, origin.x + r * Math.cos(angle),
                    origin.y + 0.08, origin.z + r * Math.sin(angle), 0, 0.01, 0);
            }
            if (++frame > 6) frame = 0;
        }
        airborne = !player.isOnGround() && player.fallDistance > 0 && !player.isTouchingWater();
    }

    @Override public void onLeave() { airborne = false; frame = 0; }
    @Override protected void onDisable() { airborne = false; frame = 0; }
}
