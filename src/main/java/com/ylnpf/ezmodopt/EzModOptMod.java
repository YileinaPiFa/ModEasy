package com.ylnpf.ezmodopt;

import com.ylnpf.ezmodopt.boot.BootProfiler;
import com.ylnpf.ezmodopt.boot.DiskAtlasCache;
import com.ylnpf.ezmodopt.command.CommandEzOpt;
import com.ylnpf.ezmodopt.gui.MainMenuToastOverlay;
import com.ylnpf.ezmodopt.memory.MemoryGuard;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLLoadCompleteEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.common.MinecraftForge;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;

@Mod(
    modid = EzModOptMod.MODID,
    name = EzModOptMod.NAME,
    version = EzModOptMod.VERSION,
    acceptableRemoteVersions = "*",
    guiFactory = "com.ylnpf.ezmodopt.gui.EzModOptGuiFactory"
)
public class EzModOptMod {

    public static final String MODID = "ezmodopt";
    public static final String NAME = "\u6a21\u7ec4\u8f7b\u800c\u6613\u4e3e\u554a";
    public static final String VERSION = "1.2.2";
    public static final Logger LOGGER = LogManager.getLogger("EzModOpt");

    private static File gameDir;

    public static File getGameDir() {
        return gameDir;
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (event.getSide().isServer()) {
            String msg = "[\u6a21\u7ec4\u8f7b\u800c\u6613\u4e3e\u554a / EzModOpt] \u672c\u6a21\u7ec4\u4e3a\u7eaf\u5ba2\u6237\u7aef\u6a21\u7ec4\uff0c\u7981\u6b62\u5728\u670d\u52a1\u7aef\u8fd0\u884c\uff01\u8bf7\u4ece\u670d\u52a1\u7aef mods \u76ee\u5f55\u79fb\u9664\u672c\u6a21\u7ec4\u540e\u91cd\u542f\u3002(Client-only mod cannot run on a dedicated server.)";
            LOGGER.fatal(msg);
            throw new IllegalStateException(msg);
        }
        BootProfiler.markModPreInit();
        File configDir = event.getModConfigurationDirectory();
        gameDir = configDir.getParentFile();
        EzModOptConfig.load(new File(configDir, "ezmodopt.cfg"));
        if (EzModOptConfig.enableDiskAtlasCache) {
            DiskAtlasCache.prepare(gameDir);
        }
        LOGGER.info("[EzModOpt] Initialized {} v{} by YLNPF", NAME, VERSION);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (!event.getSide().isClient()) {
            return;
        }
        try {
            Object handler = ClientCommandHandler.instance;
            java.lang.reflect.Method reg = handler.getClass().getMethod("func_71560_a", net.minecraft.command.ICommand.class);
            reg.invoke(handler, new CommandEzOpt());
        } catch (Throwable t) {
            LOGGER.warn("[EzModOpt] Failed to register /ezopt client command", t);
        }
        MemoryGuard guard = new MemoryGuard();
        FMLCommonHandler.instance().bus().register(guard);
        MinecraftForge.EVENT_BUS.register(guard);
        MinecraftForge.EVENT_BUS.register(new MainMenuToastOverlay());
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {

    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        if (!event.getSide().isClient()) {
            return;
        }

        BootProfiler.markLoadComplete();
        if (EzModOptConfig.enableBootStats) {
            LOGGER.info("[EzModOpt] {}", BootProfiler.buildSummaryLine());
        }
    }
}
