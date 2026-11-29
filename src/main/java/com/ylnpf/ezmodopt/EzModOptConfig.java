package com.ylnpf.ezmodopt;

import com.ylnpf.ezmodopt.render.SplashLogoRenderer;
import net.minecraftforge.common.config.Configuration;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;

public final class EzModOptConfig {

    public static final Logger LOGGER = LogManager.getLogger("EzModOpt");

    private static Configuration config;
    private static File configFile;

    public static boolean enableDiskAtlasCache = true;
    public static boolean enableOmniOcularAsync = true;
    public static boolean enableMcefLazyInit = true;
    public static boolean enableBootStats = true;

    public static boolean enableSplashIntroLogo = true;
    public static boolean enableMainMenuBootToast = true;

    public static boolean enableBadAppleLog = true;
    public static String badAppleProfile = "standard";
    public static int badAppleFps = 10;

    public static boolean enableMemoryGuard = true;
    public static boolean enableMcefIdleSleep = true;
    public static int mcefIdleTimeoutSeconds = 120;
    public static int highHeapWarnPercent = 88;

    private EzModOptConfig() {}

    public static Configuration getRawConfig() {
        return config;
    }

    public static synchronized void load(File file) {
        configFile = file;
        config = new Configuration(file);
        config.load();
        syncFromConfig(true);
    }

    public static synchronized void reload() {
        if (configFile != null) {
            config = new Configuration(configFile);
            config.load();
            syncFromConfig(true);
        }
    }

    public static synchronized void syncFromConfig(boolean saveIfChanged) {
        if (config == null) {
            return;
        }
        try {

            enableDiskAtlasCache = config.getBoolean(
                "enableDiskAtlasCache", "boot_turbo", true,
                "磁盘持久化图集缓存：基于 Mod 与资源包指纹缓存已解码贴图，大幅缩短二次启动资源加载耗时。"
            );
            enableOmniOcularAsync = config.getBoolean(
                "enableOmniOcularAsync", "boot_turbo", true,
                "OmniOcular 异步初始化：将 XML 与脚本初始化移至后台线程，优先进入主菜单。"
            );
            enableMcefLazyInit = config.getBoolean(
                "enableMcefLazyInit", "boot_turbo", true,
                "MCEF2 按需懒加载：启动时不拉起 Chromium 内核，直到使用网页屏幕时再加载，节省启动时间与 500MB~2GB 原生内存。"
            );
            enableBootStats = config.getBoolean(
                "enableBootStats", "boot_turbo", true,
                "在日志中输出启动加速汇总信息。"
            );

            enableSplashIntroLogo = config.getBoolean(
                "enableSplashIntroLogo", "splash_ui", true,
                "启动时展示 YLNPF Studio 3A 风格白底开机片头并丝滑淡出（支持 config/ezmodopt_logo.png 自定义）。"
            );
            enableMainMenuBootToast = config.getBoolean(
                "enableMainMenuBootToast", "splash_ui", true,
                "首次进入主界面时在右上角展示极简耗时与后台补全状态悬浮窗。"
            );

            enableBadAppleLog = config.getBoolean(
                "enableBadAppleLog", "bad_apple", true,
                "默认开启：游戏启动期间在日志中以精准节拍播放 Bad Apple 字符动画，进入主菜单自动停止。"
            );
            badAppleProfile = config.getString(
                "badAppleProfile", "bad_apple", "standard",
                "Bad Apple 画面比例预设：standard (4:3 原片比例), wide (16:9 宽屏), compact (小窗), off (关闭)",
                new String[] { "standard", "wide", "compact", "off" }
            ).toLowerCase();
            badAppleFps = config.getInt(
                "badAppleFps", "bad_apple", 10, 2, 24,
                "Bad Apple 日志播放帧率（默认 10 FPS，与原片 3 分 39 秒时间轴同步）。"
            );

            enableMemoryGuard = config.getBoolean(
                "enableMemoryGuard", "mem_guard", true,
                "启用低开销客户端内存守护监控。"
            );
            enableMcefIdleSleep = config.getBoolean(
                "enableMcefIdleSleep", "mem_guard", true,
                "当无活跃 WebDisplays 网页屏幕时自动释放闲置状态。"
            );
            mcefIdleTimeoutSeconds = config.getInt(
                "mcefIdleTimeoutSeconds", "mem_guard", 120, 30, 3600,
                "无活跃网页屏幕超过该秒数后触发闲置清理。"
            );
            highHeapWarnPercent = config.getInt(
                "highHeapWarnPercent", "mem_guard", 88, 70, 98,
                "Java 堆内存占用超过该百分比时触发温和缓存裁剪。"
            );

            SplashLogoRenderer.setEnabled(enableSplashIntroLogo);
        } catch (Throwable t) {
            LOGGER.warn("Failed to sync config, using defaults", t);
        } finally {
            if (saveIfChanged && config.hasChanged()) {
                config.save();
            }
        }
    }
}
