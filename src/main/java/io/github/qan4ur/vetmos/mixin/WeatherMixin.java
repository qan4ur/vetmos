package io.github.qan4ur.vetmos.mixin;

import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.modules.render.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import io.github.qan4ur.vetmos.modules.world.Weather;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

@Mixin(net.minecraft.client.render.WeatherRendering.class)
public abstract class WeatherMixin {
    @org.spongepowered.asm.mixin.injection.Redirect(method = "renderPrecipitation(Lnet/minecraft/world/World;Lnet/minecraft/client/render/VertexConsumerProvider;IFLnet/minecraft/util/math/Vec3d;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getRainGradient(F)F"))
    private float vetmos$rain(World world, float delta) {
        Weather w = ModuleManager.get(Weather.class);
        if (w == null || !w.isEnabled() || !world.getDimension().hasSkyLight()) return world.getRainGradient(delta);
        return w.type.get() == Weather.Type.CLEAR ? 0 : w.intensity.getFloat();
    }

    @Inject(method = "getPrecipitationAt", at = @At("RETURN"), cancellable = true)
    private void vetmos$type(World world, net.minecraft.util.math.BlockPos pos, CallbackInfoReturnable<Biome.Precipitation> cir) {
        Weather w = ModuleManager.get(Weather.class);
        if (w == null || !w.isEnabled() || !world.getDimension().hasSkyLight() || !world.isChunkLoaded(pos)) return;
        cir.setReturnValue(switch (w.type.get()) {
            case CLEAR -> Biome.Precipitation.NONE;
            case RAIN -> Biome.Precipitation.RAIN;
            case SNOW -> Biome.Precipitation.SNOW;
        });
    }
}
