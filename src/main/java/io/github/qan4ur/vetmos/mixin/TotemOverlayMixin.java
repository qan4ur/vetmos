package io.github.qan4ur.vetmos.mixin;

import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.modules.render.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.client.util.math.MatrixStack;

@Mixin(net.minecraft.client.gui.hud.InGameOverlayRenderer.class)
public abstract class TotemOverlayMixin {
    @org.spongepowered.asm.mixin.Shadow private net.minecraft.item.ItemStack floatingItem;

    @Inject(method = "renderFloatingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;scale(FFF)V"))
    private void vetmos$resize(MatrixStack matrices, float delta, CallbackInfo ci) {
        CustomTotem t = ModuleManager.get(CustomTotem.class);
        if (t == null || !t.isEnabled() || floatingItem == null || !floatingItem.isOf(net.minecraft.item.Items.TOTEM_OF_UNDYING)) return;
        matrices.translate(t.x.getFloat(), t.y.getFloat(), 0);
        float s = Math.max(.001f, t.size.getFloat());
        matrices.scale(s, s, s);
    }
}
