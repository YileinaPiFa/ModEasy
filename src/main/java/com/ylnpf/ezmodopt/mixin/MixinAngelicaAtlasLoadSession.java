package com.ylnpf.ezmodopt.mixin;

import com.gtnewhorizons.angelica.textures.atlas.AtlasLoadSession;
import com.ylnpf.ezmodopt.EzModOptConfig;
import com.ylnpf.ezmodopt.boot.DiskAtlasCache;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.awt.image.BufferedImage;

@Mixin(value = AtlasLoadSession.class, remap = false)
public abstract class MixinAngelicaAtlasLoadSession {

    @Shadow
    private IResourceManager manager;

    @Inject(method = "decode", at = @At("HEAD"), cancellable = true, require = 0)
    private void ezmodopt$tryDecodeFromDiskCache(
        ResourceLocation location, CallbackInfoReturnable<AtlasLoadSession.Decoded> cir
    ) {
        if (!DiskAtlasCache.isReadyForRead() || location == null) {
            return;
        }
        try {
            DiskAtlasCache.CachedHit hit = DiskAtlasCache.get(location.toString());
            if (hit != null && hit.image != null) {
                IResource res;
                if (hit.hasMcmeta && this.manager != null) {
                    res = this.manager.func_110536_a(location);
                } else {
                    res = new DiskAtlasCache.StaticCachedResource();
                }
                cir.setReturnValue(new AtlasLoadSession.Decoded(location, res, hit.image));
            }
        } catch (Throwable ignored) {

        }
    }

    @Inject(method = "decode", at = @At("RETURN"), require = 0)
    private void ezmodopt$recordDecodedTexture(
        ResourceLocation location, CallbackInfoReturnable<AtlasLoadSession.Decoded> cir
    ) {
        if (!EzModOptConfig.enableDiskAtlasCache || location == null) {
            return;
        }
        try {
            AtlasLoadSession.Decoded decoded = cir.getReturnValue();
            if (decoded != null) {
                BufferedImage img = decoded.image();
                IResource res = decoded.resource();
                boolean hasMeta = res != null && res.func_110528_c();
                if (img != null) {
                    DiskAtlasCache.recordForWrite(location.toString(), img, hasMeta);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    @Inject(method = "close", at = @At("TAIL"), require = 0)
    private void ezmodopt$flushCacheOnSessionClose(CallbackInfo ci) {
        DiskAtlasCache.scheduleAsyncFlush();
    }
}
