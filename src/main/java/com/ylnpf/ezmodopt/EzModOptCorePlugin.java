package com.ylnpf.ezmodopt;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;
import com.ylnpf.ezmodopt.boot.BackgroundBootstrapManager;
import com.ylnpf.ezmodopt.boot.BadAppleLogPlayer;
import com.ylnpf.ezmodopt.render.SplashLogoRenderer;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;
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

    static {
        BackgroundBootstrapManager.markEarlyBootStart();
    }

    @Override
    public String getMixinConfig() {
        return "mixins.ezmodopt.early.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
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
