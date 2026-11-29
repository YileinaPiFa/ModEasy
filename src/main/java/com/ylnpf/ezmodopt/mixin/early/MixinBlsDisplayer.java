package com.ylnpf.ezmodopt.mixin.early;

import alexiil.mods.load.MinecraftDisplayer;
import com.ylnpf.ezmodopt.render.SplashLogoRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MinecraftDisplayer.class, remap = false)
public abstract class MixinBlsDisplayer {

    @Inject(method = "displayProgressInWorkerThread", at = @At("RETURN"), require = 0)
    private void ezmodopt$renderSplashIntroLogo(
        String text, float percent, String subText, float subPercent, CallbackInfo ci
    ) {
        SplashLogoRenderer.renderOverlay();
    }
}
