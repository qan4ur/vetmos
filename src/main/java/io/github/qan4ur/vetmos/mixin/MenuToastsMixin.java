package io.github.qan4ur.vetmos.mixin;

import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.modules.render.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(net.minecraft.client.toast.ToastManager.class)
public abstract class MenuToastsMixin {
    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private void vetmos$clearMenu(net.minecraft.client.gui.DrawContext ctx, CallbackInfo ci) {
        var screen = net.minecraft.client.MinecraftClient.getInstance().currentScreen;
        if (screen instanceof io.github.qan4ur.vetmos.gui.ClickGuiScreen ||
            screen instanceof io.github.qan4ur.vetmos.gui.HudEditorScreen) ci.cancel();
    }
}
