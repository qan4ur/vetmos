package io.github.qan4ur.vetmos.mixin;

import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.modules.render.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(net.minecraft.client.gui.hud.PlayerListHud.class)
public abstract class PrivateTabMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void vetmos$private(CallbackInfo ci) {
        if (io.github.qan4ur.vetmos.modules.client.StreamerMode.active()) ci.cancel();
    }
}
