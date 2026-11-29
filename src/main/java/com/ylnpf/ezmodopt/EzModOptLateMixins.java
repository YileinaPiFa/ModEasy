package com.ylnpf.ezmodopt;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@LateMixin
public class EzModOptLateMixins implements ILateMixinLoader {

    private static final Logger LOGGER = LogManager.getLogger("EzModOpt-Mixins");

    @Override
    public String getMixinConfig() {
        return "mixins.ezmodopt.late.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedMods) {
        EzModOptCorePlugin.enforceClientSide();
        List<String> mixins = new ArrayList<>();

        if (containsAny(loadedMods, "angelica")) {
            mixins.add("MixinAngelicaAtlasLoadSession");
            LOGGER.info("[EzModOpt] Angelica detected -> enabling DiskAtlasCache mixin (shadow pass untouched).");
        }

        if (containsAny(loadedMods, "OmniOcularUnofficial", "OmniOcular")) {
            mixins.add("MixinOmniOcularClientProxy");
            mixins.add("MixinOmniOcularJSEngine");
            LOGGER.info("[EzModOpt] OmniOcular detected -> enabling async startup & JS cache mixins.");
        }

        if (containsAny(loadedMods, "MCEF", "WebDisplay", "WebDisplays")) {
            mixins.add("MixinMcefClientProxy");
            LOGGER.info("[EzModOpt] MCEF/WebDisplays detected -> enabling on-demand lazy Chromium mixin.");
        }

        return mixins;
    }

    private static boolean containsAny(Set<String> loadedMods, String... candidates) {
        if (loadedMods == null) {
            return false;
        }
        for (String c : candidates) {
            if (loadedMods.contains(c)) {
                return true;
            }
            for (String loaded : loadedMods) {
                if (loaded != null && loaded.equalsIgnoreCase(c)) {
                    return true;
                }
            }
        }
        return false;
    }
}
