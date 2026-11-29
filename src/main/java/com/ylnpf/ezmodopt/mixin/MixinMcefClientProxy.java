package com.ylnpf.ezmodopt.mixin;

import com.ylnpf.ezmodopt.EzModOptConfig;
import com.ylnpf.ezmodopt.boot.McefLazyController;
import net.montoyo.mcef.client.ClientProxy;
import net.montoyo.mcef.client.RemoteEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.File;

@Mixin(value = ClientProxy.class, remap = false)
public abstract class MixinMcefClientProxy {

    @Shadow
    private boolean startLocalEngine(File rootDir) {
        return false;
    }

    @Shadow
    private void fallbackToLocal(File rootDir) {
    }

    @Redirect(
        method = "onInit",
        at = @At(
            value = "INVOKE",
            target = "Lnet/montoyo/mcef/client/ClientProxy;startLocalEngine(Ljava/io/File;)Z"
        ),
        require = 0
    )
    private boolean ezmodopt$deferLocalCefOnInit(ClientProxy self, File rootDir) {
        if (EzModOptConfig.enableMcefLazyInit) {
            McefLazyController.markDeferredAtStartup();
            return false;
        }
        return this.startLocalEngine(rootDir);
    }

    @Redirect(
        method = "onInit",
        at = @At(
            value = "INVOKE",
            target = "Lnet/montoyo/mcef/client/ClientProxy;fallbackToLocal(Ljava/io/File;)V"
        ),
        require = 0
    )
    private void ezmodopt$deferFallbackCefOnInit(ClientProxy self, File rootDir) {
        if (EzModOptConfig.enableMcefLazyInit) {
            McefLazyController.markDeferredAtStartup();
            return;
        }
        this.fallbackToLocal(rootDir);
    }

    @Redirect(
        method = "onInit",
        at = @At(
            value = "INVOKE",
            target = "Lnet/montoyo/mcef/client/RemoteEngine;detectAndCreate()Lnet/montoyo/mcef/client/RemoteEngine;"
        ),
        require = 0
    )
    private RemoteEngine ezmodopt$deferRemoteCefOnInit() {
        if (EzModOptConfig.enableMcefLazyInit) {
            McefLazyController.markDeferredAtStartup();
            return null;
        }
        return RemoteEngine.detectAndCreate();
    }

    @Inject(method = "ensureEngine", at = @At("HEAD"), require = 0)
    private void ezmodopt$onEngineRequested(CallbackInfoReturnable<?> cir) {
        McefLazyController.markEngineActivated();
    }
}
