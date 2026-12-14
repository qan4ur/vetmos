package io.github.qan4ur.vetmos.mixin;

import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.modules.render.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.particle.*;
import net.minecraft.client.particle.Particle;

@Mixin(net.minecraft.client.particle.ParticleManager.class)
public abstract class ParticleEffectsMixin {
    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;", at = @At("HEAD"), cancellable = true)
    private void vetmos$filter(ParticleEffect effect, double x, double y, double z, double dx, double dy, double dz, CallbackInfoReturnable<Particle> cir) {
        var filter = ModuleManager.get(ParticleControl.class);
        if (filter != null && !filter.allow(effect.getType())) {
            cir.setReturnValue(null);
            return;
        }
        if (effect.getType() != ParticleTypes.TOTEM_OF_UNDYING) return;
        CustomTotem t = ModuleManager.get(CustomTotem.class);
        if (t != null && t.local(x, y, z) && java.util.concurrent.ThreadLocalRandom.current().nextInt(100) >= t.amount.get())
            cir.setReturnValue(null);
    }

    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;", at = @At("RETURN"))
    private void vetmos$tint(ParticleEffect effect, double x, double y, double z, double dx, double dy, double dz, CallbackInfoReturnable<Particle> cir) {
        if (effect.getType() != ParticleTypes.TOTEM_OF_UNDYING || cir.getReturnValue() == null) return;
        CustomTotem t = ModuleManager.get(CustomTotem.class);
        if (t == null || !t.local(x, y, z)) return;
        int rgb = t.tint.get();
        cir.getReturnValue().setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
    }
}
