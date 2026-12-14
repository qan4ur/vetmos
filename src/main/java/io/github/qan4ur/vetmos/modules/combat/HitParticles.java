package io.github.qan4ur.vetmos.modules.combat;

import io.github.qan4ur.vetmos.module.Category;
import io.github.qan4ur.vetmos.module.Module;
import io.github.qan4ur.vetmos.setting.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.random.Random;

/** Spawns client-only particles on the entity you hit. Nothing is sent to the server. */
public class HitParticles extends HitFeedback {
    private static final String GENERAL = "Основное";
    private static final String CRITS = "Криты";
    private static final String COLORS = "Цвета";

    // General

    private final EnumSetting<Kind> kind = enumeration(GENERAL, "particle", "Частица", "Тип частиц.", Kind.DUST);

    private final BoolSetting normalHits = bool(GENERAL, "normal-hits", "Обычные удары", "Частицы при обычных (не критических) ударах.", true);

    private final IntSetting amount = integer(GENERAL, "amount", "Количество", "Частиц за обычный удар.", 12, 1, 200)
        .visibleWhen(normalHits::get);

    private final DoubleSetting spread = decimal(GENERAL, "spread", "Разброс", "Насколько далеко от хитбокса цели появляются частицы.", 0.6, 0, 3);

    private final DoubleSetting speed = decimal(GENERAL, "speed", "Скорость", "Начальная скорость частиц.", 0.15, 0, 2);

    private final DoubleSetting size = decimal(GENERAL, "size", "Размер", "Размер частиц пыли.", 1.0, 0.1, 4)
        .visibleWhen(() -> kind.get().custom() || kind.get() == Kind.DUST || (this.crits.get() && (this.critKind.get().custom() || this.critKind.get() == Kind.DUST)));

    // Crits

    private final BoolSetting crits = bool(CRITS, "crits", "Криты", "Частицы при критических ударах.", true);

    private final IntSetting critAmount = integer(CRITS, "crit-amount", "Количество при крите", "Частиц за критический удар.", 25, 1, 300)
        .visibleWhen(crits::get);

    private final EnumSetting<Kind> critKind = enumeration(CRITS, "crit-particle", "Частица крита", "Тип частиц при критическом ударе.", Kind.DUST)
        .visibleWhen(crits::get);

    // Colors

    private final ColorSetting color = color(COLORS, "color", "Цвет", "Цвет пыли при обычных ударах.", ColorSetting.rgb(200, 200, 200));

    private final ColorSetting critColor = color(COLORS, "crit-color", "Цвет крита", "Цвет пыли при критических ударах.", ColorSetting.rgb(255, 255, 255));

    private final Random random = Random.create();

    public HitParticles() {
        super("hit-particles", "Частицы удара", "Свои частицы на цели при ударе (только у тебя на экране).", Category.COMBAT);
    }

    @Override
    public void onAttack(Entity entity) {
        if (mc.player == null || mc.world == null) return;
        if (!(entity instanceof LivingEntity target) || !target.isAlive()) return;

        attack(target, isCrit());
    }

    @Override protected void feedback(LivingEntity target, boolean crit) {
        if (crit && !crits.get()) return;
        if (!crit && !normalHits.get()) return;

        Kind k = crit ? critKind.get() : kind.get();
        int count = crit ? critAmount.get() : amount.get();
        if (k.custom()) {
            if (bursts.size() >= 8) bursts.removeFirst();
            bursts.add(new Burst(target, k, Math.min(64, count), (crit ? critColor : color).get(), mc.player.age));
            return;
        }
        ParticleEffect effect = k.effect((crit ? critColor : color).get() & 0xFFFFFF, size.getFloat());

        double sp = spread.get();
        double halfW = target.getWidth() / 2.0 + sp * 0.5;
        double v = speed.get();

        for (int i = 0; i < count; i++) {
            double x = target.getX() + (random.nextDouble() * 2 - 1) * halfW;
            double y = target.getBodyY(random.nextDouble()) + (random.nextDouble() * 2 - 1) * sp * 0.5;
            double z = target.getZ() + (random.nextDouble() * 2 - 1) * halfW;

            double vx = (random.nextDouble() * 2 - 1) * v;
            double vy = random.nextDouble() * v;
            double vz = (random.nextDouble() * 2 - 1) * v;

            mc.particleManager.addParticle(effect, x, y, z, vx, vy, vz);
        }
    }

    /**
     * Vanilla crit conditions (PlayerEntity#attack), evaluated before the attack resets the cooldown:
     * charged > 0.9, falling, airborne, not climbing, not in water, not blind, not riding, not sprinting.
     */
    private boolean isCrit() {
        return mc.player.getAttackCooldownProgress(0.5f) > 0.9f
            && mc.player.fallDistance > 0
            && !mc.player.isOnGround()
            && !mc.player.isClimbing()
            && !mc.player.isTouchingWater()
            && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
            && !mc.player.hasVehicle()
            && !mc.player.isSprinting();
    }

    public void drawPreview(net.minecraft.client.gui.DrawContext ctx, int x, int y, int width, int height, double time, boolean critical) {
        if (critical && !crits.get()) return;
        if (!critical && !normalHits.get()) return;
        int count = critical ? critAmount.get() : amount.get();
        Kind particle = critical ? critKind.get() : kind.get();
        int rgb = switch (particle) {
            case SHARDS, BUBBLES, STARS, WAVE, DUST -> (critical ? critColor : color).get();
            case CRIT -> 0xCFA477;
            case ENCHANTED_HIT, SOUL_FIRE -> 0x60DCED;
            case HEART -> 0xFF5555;
            case FLAME -> 0xFFAC49;
        };
        if (particle.custom()) {
            ctx.enableScissor(x, y, x + width, y + height);
            try {
                sprites(ctx, particle, x + width / 2, y + height / 2, Math.min(count, 64), rgb, (.32 + .23 * Math.sin(time * 3.2)), 1.28);
            } finally { ctx.disableScissor(); }
            return;
        }
        double phase = time % 1.0;
        int radius = particle == Kind.DUST ? Math.max(2, Math.round(size.getFloat() * 2)) : 3;
        for (int i = 0; i < count; i++) {
            double angle = i * 2.399963;
            double distance = Math.sqrt((i + 0.5) / count) * (8 + spread.get() * 13 + phase * (18 + speed.get() * 35));
            int px = x + width / 2 + (int) (Math.cos(angle) * distance);
            int py = y + height / 2 + (int) (Math.sin(angle) * distance - phase * 4);
            if (px > x && px + radius < x + width && py > y && py + radius < y + height) {
                int alpha = (int) (60 + 195 * (1 - phase));
                ctx.fill(px, py, px + radius, py + radius, alpha << 24 | rgb & 0xFFFFFF);
            }
        }
    }

    public enum Kind {
        SHARDS("Осколки"), STARS("Звёзды"), WAVE("Волна"), BUBBLES("Пузыри"),
        DUST("Пыль"),
        CRIT("Крит"),
        ENCHANTED_HIT("Зачарованный удар"),
        HEART("Сердце"),
        FLAME("Пламя"),
        SOUL_FIRE("Огонь душ");

        private final String title;

        Kind(String title) {
            this.title = title;
        }

        boolean custom() { return this == SHARDS || this == STARS || this == WAVE || this == BUBBLES; }

        ParticleEffect effect(int rgb, float scale) {
            return switch (this) {
                case SHARDS, BUBBLES, STARS, WAVE, DUST -> new DustParticleEffect(rgb, scale);
                case CRIT -> ParticleTypes.CRIT;
                case ENCHANTED_HIT -> ParticleTypes.ENCHANTED_HIT;
                case HEART -> ParticleTypes.HEART;
                case FLAME -> ParticleTypes.FLAME;
                case SOUL_FIRE -> ParticleTypes.SOUL_FIRE_FLAME;
            };
        }

        @Override
        public String toString() {
            return io.github.qan4ur.vetmos.util.Lang.tr("enum:Kind." + name(), title);
        }
    }

    private record Burst(LivingEntity target, Kind kind, int count, int rgb, int tick) {}
    private final java.util.ArrayDeque<Burst> bursts = new java.util.ArrayDeque<>();

    @Override public void onInit() {
        io.github.qan4ur.vetmos.modules.hud.HudRender2.initProjection();
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(
            io.github.qan4ur.vetmos.Vetmos.id("hit-bursts"), (ctx, counter) -> {
                if (!isEnabled() || bursts.isEmpty() || mc.player == null || mc.options.hudHidden) return;
                float dt = counter.getTickProgress(true);
                for (Burst b : bursts) {
                    LivingEntity target = b.target;
                    if (target.isRemoved() || target.isInvisibleTo(mc.player) || !mc.player.canSee(target)) continue;
                    var pos = target.getLerpedPos(dt);
                    float[] xy = io.github.qan4ur.vetmos.modules.hud.HudRender2.project(pos.x, pos.y + target.getHeight() * .55, pos.z);
                    if (xy == null) continue;
                    double t = (mc.player.age + dt - b.tick) / 14.0;
                    double scale = Math.clamp(3.0 / Math.max(.1, mc.player.distanceTo(target)), .3, 1.5);
                    sprites(ctx, b.kind, (int) xy[0], (int) xy[1], b.count, b.rgb, t, scale);
                }
            });
    }

    @Override public void onTick() {
        super.onTick();
        while (!bursts.isEmpty() && (bursts.getFirst().tick + 14 <= mc.player.age || bursts.getFirst().tick > mc.player.age))
            bursts.removeFirst();
    }

    @Override public void onLeave() { super.onLeave(); bursts.clear(); }
    @Override protected void onDisable() { super.onDisable(); bursts.clear(); }

    private void sprites(net.minecraft.client.gui.DrawContext ctx, Kind kind, int cx, int cy, int n, int rgb, double t, double scale) {
        if (t < 0 || t >= 1) return;
        int ink = ((int) (255 * (1 - t * t)) << 24) | rgb & 0xffffff;
        int r = Math.clamp((int) Math.round(2.4 * size.get() * scale), 1, 7);
        double range = (12 + spread.get() * 14 + (22 + speed.get() * 32) * (1 - Math.pow(1 - t, 3))) * scale;
        for (int i = 0; i < n; i++) {
            double a = kind == Kind.WAVE ? i * Math.PI * 2 / n : i * 2.39996;
            double d = kind == Kind.WAVE ? range : range * (.3 + (i * 47 % 67) / 95.0);
            int x = cx + (int) (Math.cos(a) * d);
            int y = cy + (int) ((kind == Kind.WAVE ? .32 : 1) * Math.sin(a) * d + (t * t * 20 - t * 16) * scale);
            int glow = (ink & 0xffffff) | ((ink >>> 24) / 15 << 24);
            io.github.qan4ur.vetmos.gui.Paint.circle(ctx, x, y, r + 2, glow);
            if (kind == Kind.BUBBLES) io.github.qan4ur.vetmos.gui.Paint.ring(ctx, x, y, r, ink);
            else if (kind == Kind.STARS) {
                ctx.fill(x - r, y, x + r + 1, y + 1, ink);
                ctx.fill(x, y - r - 1, x + 1, y + r + 2, ink);
            } else if (kind == Kind.SHARDS) {
                var matrix = ctx.getMatrices();
                matrix.pushMatrix();
                try {
                    matrix.translate(x, y);
                    matrix.rotate((float) a);
                    int length = i % 3 == 0 ? r + 1 : r;
                    for (int j = -length; j <= length; j++)
                        ctx.fill(j, 0, j + 1, 1 + (j + length) / 3, ink);
                } finally { matrix.popMatrix(); }
            } else ctx.fill(x - r, y - 1, x + r, y + 1, ink);
        }
    }

}
