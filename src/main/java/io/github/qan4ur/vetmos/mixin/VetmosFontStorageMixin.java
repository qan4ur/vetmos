package io.github.qan4ur.vetmos.mixin;

import io.github.qan4ur.vetmos.util.Fonts;
import net.minecraft.client.font.FontStorage;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(FontStorage.class)
public abstract class VetmosFontStorageMixin {
    @Shadow @Final private Identifier id;

    @ModifyArg(
        method = "bake(Lnet/minecraft/client/font/RenderableGlyph;)Lnet/minecraft/client/font/BakedGlyph;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/texture/TextureManager;registerTexture(Lnet/minecraft/util/Identifier;Lnet/minecraft/client/texture/AbstractTexture;)V"),
        index = 1
    )
    private AbstractTexture vetmos$filterUiGlyphs(AbstractTexture texture) {
        if (Fonts.UI.equals(id) || Fonts.UI_BOLD.equals(id)) texture.setFilter(true, false);
        return texture;
    }
}
