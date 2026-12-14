package io.github.qan4ur.vetmos.mixin;

import io.github.qan4ur.vetmos.module.ModuleManager;
import io.github.qan4ur.vetmos.modules.render.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

@Mixin(net.minecraft.client.gui.hud.InGameHud.class)
public abstract class HotbarMixin {
    @Redirect(method = "renderHotbar", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
    private void vetmos$hotbar(DrawContext ctx, RenderPipeline pipeline, Identifier texture, int x, int y, int w, int h) {
        Hotbar bar = ModuleManager.get(Hotbar.class);
        if (bar == null || !bar.isEnabled() || texture.getPath().contains("attack_indicator")) {
            ctx.drawGuiTexture(pipeline, texture, x, y, w, h);
            return;
        }
        bar.draw(ctx, x, y, w, h, texture.getPath().endsWith("hotbar_selection"));
    }
}
