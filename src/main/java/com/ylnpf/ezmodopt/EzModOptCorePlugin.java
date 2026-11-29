package com.ylnpf.ezmodopt;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;
import com.ylnpf.ezmodopt.boot.BackgroundBootstrapManager;
import com.ylnpf.ezmodopt.boot.BadAppleLogPlayer;
import com.ylnpf.ezmodopt.render.SplashLogoRenderer;
import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;
import cpw.mods.fml.relauncher.Side;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

@IFMLLoadingPlugin.MCVersion("1.7.10")
@IFMLLoadingPlugin.Name("EzModOptCore")
public class EzModOptCorePlugin implements IFMLLoadingPlugin, IEarlyMixinLoader {

    private static final Logger LOGGER = LogManager.getLogger("EzModOpt-Early");
    private static final String SERVER_BLOCK_MSG =
        "[\u6a21\u7ec4\u8f7b\u800c\u6613\u4e3e\u554a / EzModOpt] \u672c\u6a21\u7ec4\u4e3a\u7eaf\u5ba2\u6237\u7aef\u6a21\u7ec4\uff0c\u7981\u6b62\u5728\u670d\u52a1\u7aef\u8fd0\u884c\uff01\u8bf7\u4ece\u670d\u52a1\u7aef mods \u76ee\u5f55\u79fb\u9664\u672c\u6a21\u7ec4\u540e\u91cd\u542f\u3002(Client-only mod cannot run on a dedicated server.)";

    static {
        enforceClientSide();
        BackgroundBootstrapManager.markEarlyBootStart();
    }

    public static void enforceClientSide() {
        Side side = FMLLaunchHandler.side();
        if (side != null && side.isServer()) {
            LOGGER.fatal(SERVER_BLOCK_MSG);
            throw new IllegalStateException(SERVER_BLOCK_MSG);
        }
    }

    @Override
    public String getMixinConfig() {
        return "mixins.ezmodopt.early.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
        enforceClientSide();
        try {
            if (this.getClass().getClassLoader().getResource("alexiil/mods/load/MinecraftDisplayer.class") != null) {
                LOGGER.info("[EzModOpt] BetterLoadingScreen detected -> enabling YLNPF Studio splash intro mixin.");
                return Collections.singletonList("MixinBlsDisplayer");
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[0];
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
        enforceClientSide();
        File mcLocation = null;
        if (data != null && data.get("mcLocation") instanceof File) {
            mcLocation = (File) data.get("mcLocation");
            SplashLogoRenderer.setGameDir(mcLocation);
        }
        BadAppleLogPlayer.startIfEnabled(mcLocation);
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
