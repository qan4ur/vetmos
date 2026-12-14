package io.github.qan4ur.vetmos.modules.combat;

import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.setting.BoolSetting;
import net.minecraft.entity.LivingEntity;

/** Optional best-effort damage feedback. A simultaneous third-party hit is indistinguishable. */
abstract class HitFeedback extends Module {
    private final BoolSetting waitForDamage = bool("Основное", "on-damage", "При уроне цели",
        "Дождаться реакции цели на урон вместо мгновенного эффекта при атаке.", false);
    private LivingEntity pending;
    private boolean critical;
    private int hurt, remaining;
    private float health;

    HitFeedback(String key, String title, String description, Category category) {
        super(key, title, description, category);
    }

    protected void attack(LivingEntity target, boolean crit) {
        pending = null;
        if (!waitForDamage.get()) {
            feedback(target, crit);
            return;
        }
        pending = target;
        remaining = 8;
        hurt = target.hurtTime;
        health = target.getHealth() + target.getAbsorptionAmount();
        critical = crit;
    }

    @Override public void onTick() {
        if (pending == null) return;
        LivingEntity target = pending;
        if (target.getWorld() != mc.world || target.isRemoved() || --remaining < 0) pending = null;
        else if (target.hurtTime > hurt || target.getHealth() + target.getAbsorptionAmount() < health) {
            pending = null;
            feedback(target, critical);
        } else hurt = target.hurtTime;
    }

    @Override protected void onDisable() { pending = null; }
    @Override public void onLeave() { pending = null; }
    protected abstract void feedback(LivingEntity target, boolean crit);
}
