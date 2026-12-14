package io.github.qan4ur.vetmos.modules.world;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.setting.ColorSetting;
import io.github.qan4ur.vetmos.setting.IntSetting;
import net.minecraft.particle.DustParticleEffect;

public class AmbientDust extends Module {
    private final ColorSetting tint = color("Основное", "color", "Цвет", "Оттенок пыли вокруг игрока.", 0xFFC4CCD8);
    private final IntSetting count = integer("Основное", "amount", "Плотность", "Число частиц за всплеск.", 2, 1, 12);

    public enum Kind { DUST, ASH, SNOW }
    private final io.github.qan4ur.vetmos.setting.EnumSetting<Kind> kind = enumeration("Основное", "kind", "Стиль", "Тип фоновых частиц.", Kind.DUST);
    private final IntSetting range = integer("Основное", "range", "Дальность", "Радиус в блоках.", 6, 2, 20);

    public AmbientDust() {
        super("ambient-dust", "Пыль в воздухе", "Медленно дрейфующие частицы вокруг игрока.", Category.WORLD);
    }

    @Override public void onTick() {
        var player = mc.player;
        if (player == null || player.age % 4 != 0) return;
        var random = player.getRandom();
        net.minecraft.particle.ParticleEffect dust = switch (kind.get()) {
            case DUST -> new DustParticleEffect(tint.get() & 0xFFFFFF, 0.5f);
            case ASH -> net.minecraft.particle.ParticleTypes.ASH;
            case SNOW -> net.minecraft.particle.ParticleTypes.SNOWFLAKE;
        };
        for (int i = 0; i < count.get(); i++) {
            mc.particleManager.addParticle(dust, player.getX() + (random.nextDouble() * 2 - 1) * range.get(),
                player.getY() + random.nextDouble() * 4, player.getZ() + (random.nextDouble() * 2 - 1) * range.get(), 0.015, 0.012, 0);
        }
    }
}
