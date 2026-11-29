package com.ylnpf.ezmodopt.mixin;

import com.ylnpf.ezmodopt.EzModOptConfig;
import com.ylnpf.ezmodopt.boot.OmniOcularAsyncBridge;
import me.exz.omniocular.config.Config;
import me.exz.omniocular.handler.XMLConfigHandler;
import me.exz.omniocular.proxy.ClientProxy;
import me.exz.omniocular.waila.PluginEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ClientProxy.class, remap = false)
public abstract class MixinOmniOcularClientProxy {

    @Redirect(
        method = "init",
        at = @At(
            value = "INVOKE",
            target = "Lme/exz/omniocular/handler/XMLConfigHandler;releasePreConfigFiles()V"
        ),
        require = 0
    )
    private void ezmodopt$skipSyncRelease() throws Exception {
        if (!EzModOptConfig.enableOmniOcularAsync) {
            XMLConfigHandler.releasePreConfigFiles();
        }

    }

    @Redirect(
        method = "init",
        at = @At(
            value = "INVOKE",
            target = "Lme/exz/omniocular/handler/XMLConfigHandler;mergeConfig()V"
        ),
        require = 0
    )
    private void ezmodopt$asyncInitConfigs() {
        if (!EzModOptConfig.enableOmniOcularAsync) {
            XMLConfigHandler.mergeConfig();
            return;
        }
        OmniOcularAsyncBridge.submitInitTask(() -> {
            try {
                XMLConfigHandler.releasePreConfigFiles();
            } catch (Throwable ignored) {
            }
            XMLConfigHandler.mergeConfig();
        });
    }

    @Redirect(
        method = "postInit",
        at = @At(
            value = "INVOKE",
            target = "Lme/exz/omniocular/handler/XMLConfigHandler;parseConfigFiles()V"
        ),
        require = 0
    )
    private void ezmodopt$skipSyncParse() {
        if (!EzModOptConfig.enableOmniOcularAsync) {
            XMLConfigHandler.parseConfigFiles();
        }
    }

    @Redirect(
        method = "postInit",
        at = @At(
            value = "INVOKE",
            target = "Lme/exz/omniocular/waila/PluginEngine;init()V"
        ),
        require = 0
    )
    private void ezmodopt$skipSyncPluginInit() {
        if (!EzModOptConfig.enableOmniOcularAsync) {
            PluginEngine.init();
        }
    }

    @Redirect(
        method = "postInit",
        at = @At(
            value = "INVOKE",
            target = "Lme/exz/omniocular/config/Config;preprocess()V"
        ),
        require = 0
    )
    private void ezmodopt$asyncPostInitChain() {
        if (!EzModOptConfig.enableOmniOcularAsync) {
            Config.preprocess();
            return;
        }
        OmniOcularAsyncBridge.submitPostInitTask(() -> {
            XMLConfigHandler.parseConfigFiles();
            PluginEngine.init();
            Config.preprocess();
        });
    }
}
