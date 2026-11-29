package com.ylnpf.ezmodopt.gui;

import com.ylnpf.ezmodopt.EzModOptConfig;
import com.ylnpf.ezmodopt.EzModOptMod;
import cpw.mods.fml.client.config.DummyConfigElement;
import cpw.mods.fml.client.config.GuiConfig;
import cpw.mods.fml.client.config.IConfigElement;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Configuration;

import java.util.ArrayList;
import java.util.List;

public class EzModOptConfigGui extends GuiConfig {

    public EzModOptConfigGui(GuiScreen parentScreen) {
        super(
            parentScreen,
            buildElements(),
            EzModOptMod.MODID,
            false,
            false,
            EzModOptMod.NAME + " v" + EzModOptMod.VERSION + " - \u914d\u7f6e (by YLNPF)"
        );
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static List<IConfigElement> buildElements() {
        List<IConfigElement> list = new ArrayList<>();
        Configuration cfg = EzModOptConfig.getRawConfig();
        if (cfg == null) {
            return list;
        }
        addCategory(list, cfg, "boot_turbo", "\u542f\u52a8\u52a0\u901f (BootTurbo)");
        addCategory(list, cfg, "splash_ui", "\u5f00\u673a\u7247\u5934\u4e0e\u4e3b\u9875\u5f39\u7a97 (Splash & UI)");
        addCategory(list, cfg, "bad_apple", "Bad Apple \u65e5\u5fd7\u64ad\u653e\u5668");
        addCategory(list, cfg, "mem_guard", "\u5185\u5b58\u5b88\u62a4 (MemGuard)");
        return list;
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static void addCategory(List<IConfigElement> list, Configuration cfg, String key, String displayName) {
        List<IConfigElement> children = new ConfigElement(cfg.getCategory(key)).getChildElements();
        list.add(new DummyConfigElement.DummyCategoryElement(displayName, "ezmodopt.cfg." + key, children));
    }
}
