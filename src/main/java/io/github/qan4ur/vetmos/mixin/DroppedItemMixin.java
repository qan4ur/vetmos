package io.github.qan4ur.vetmos.mixin;

import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.modules.render.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.entity.ItemEntity;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

@Mixin(net.minecraft.client.render.entity.ItemEntityRenderer.class)
public abstract class DroppedItemMixin {
    @org.spongepowered.asm.mixin.Unique private boolean vetmos$ground;

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
    private void vetmos$grounded(ItemEntity item, ItemEntityRenderState state, float delta, CallbackInfo ci) {
        vetmos$ground = item.isOnGround();
    }

    @Redirect(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"))
    private void vetmos$height(MatrixStack m, float x, float y, float z) {
        m.translate(x, vetmos$ground && ModuleManager.isEnabled(ItemPhysics.class) ? .09f : y, z);
    }

    @Redirect(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V"))
    private void vetmos$spin(MatrixStack m, org.joml.Quaternionfc orientation, ItemEntityRenderState state, MatrixStack stack, net.minecraft.client.render.VertexConsumerProvider provider, int light) {
        ItemPhysics physics = ModuleManager.get(ItemPhysics.class);
        if (physics == null || !physics.isEnabled()) {
            m.multiply(orientation);
            return;
        }
        m.multiply(RotationAxis.POSITIVE_Y.rotation(state.uniqueOffset));
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(vetmos$ground ? 90 : state.age * physics.speed.getFloat() * 12));
    }
}
