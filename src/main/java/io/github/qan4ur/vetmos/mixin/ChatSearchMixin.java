package io.github.qan4ur.vetmos.mixin;

import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.modules.render.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(net.minecraft.client.gui.screen.ChatScreen.class)
public abstract class ChatSearchMixin {
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void vetmos$openHistory(int key, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        var chat = io.github.qan4ur.vetmos.modules.client.ChatTweaks.active();
        if (chat == null || io.github.qan4ur.vetmos.modules.client.StreamerMode.active()) return;
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_F && net.minecraft.client.gui.screen.Screen.hasControlDown()) {
            var mc = net.minecraft.client.MinecraftClient.getInstance();
            mc.setScreen(new io.github.qan4ur.vetmos.gui.ChatSearchScreen(mc.currentScreen, chat));
            cir.setReturnValue(true);
        }
    }
}
