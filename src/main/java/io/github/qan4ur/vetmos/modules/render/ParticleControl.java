package io.github.qan4ur.vetmos.modules.render;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.setting.*;
import io.github.qan4ur.vetmos.util.Lang;
import net.minecraft.particle.*;

public final class ParticleControl extends Module {
    public ParticleControl() {
        super("particle-control", "Фильтр частиц", "Лимит за игровой тик и плотность отдельных эффектов.", Category.RENDER);
        Lang.en(name, "Particle control");
        Lang.en(name + "#desc", "Limit particles per tick and reduce individual effects.");
    }

    public final IntSetting limit = integer("Основное", "limit", "Лимит за тик", "Общий предел новых частиц.", 160, 10, 1000);
    private final IntSetting explosion = density("explosion", "Взрывы", 40);
    private final IntSetting effect = density("effect", "Зелья", 45);
    private final IntSetting crit = density("crit", "Криты", 80);
    private final IntSetting totem = density("totem", "Тотемы", 70);
    private int used;

    private IntSetting density(String id, String title, int amount) {
        return integer("Основное", id, title, "Сколько процентов оставить.", amount, 0, 100);
    }

    @Override public void onTick() { used = 0; }
    @Override protected void onDisable() { used = 0; }

    public boolean allow(ParticleType<?> kind) {
        if (!isEnabled()) return true;
        if (used >= limit.get()) return false;
        int keep = kind == ParticleTypes.EXPLOSION || kind == ParticleTypes.EXPLOSION_EMITTER ? explosion.get()
            : kind == ParticleTypes.TOTEM_OF_UNDYING ? totem.get()
            : kind == ParticleTypes.CRIT || kind == ParticleTypes.ENCHANTED_HIT ? crit.get()
            : kind == ParticleTypes.EFFECT || kind == ParticleTypes.ENTITY_EFFECT || kind == ParticleTypes.INSTANT_EFFECT ? effect.get() : 100;
        if (keep < 100 && java.util.concurrent.ThreadLocalRandom.current().nextInt(100) >= keep) return false;
        used++;
        return true;
    }
}
