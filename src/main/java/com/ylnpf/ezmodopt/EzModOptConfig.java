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
    public static boolean enableMcefIdleCheck = true;
    public static boolean enableHeapStringDedup = true;
    public static boolean enableTooltipJsCache = true;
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
                "磁盘持久化图集缓存：递归校验 Mod 与资源包内容指纹，二次启动跳过重复解码。"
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
                "默认开启：启动时依次淡入淡出展示自定义LOGO、模组信息页与健康游戏忠告（可关闭，支持 config/ezmodopt_logo.png 自定义）。"
            );
            enableMainMenuBootToast = config.getBoolean(
                "enableMainMenuBootToast", "splash_ui", true,
                "首次进入主界面时在右上角展示耗时与后台补全状态悬浮窗。"
            );

            enableBadAppleLog = config.getBoolean(
                "enableBadAppleLog", "bad_apple", true,
                "默认开启：游戏启动期间在日志中播放 Bad Apple 字符动画，进入主菜单自动停止。"
            );
            badAppleProfile = config.getString(
                "badAppleProfile", "bad_apple", "standard",
                "Bad Apple 画面比例预设：standard (4:3), wide (16:9), compact (小窗), off (关闭)",
                new String[] { "standard", "wide", "compact", "off" }
            ).toLowerCase();
            badAppleFps = config.getInt(
                "badAppleFps", "bad_apple", 10, 2, 24,
                "Bad Apple 日志播放帧率（默认 10 FPS）。"
            );

            enableMemoryGuard = config.getBoolean(
                "enableMemoryGuard", "mem_guard", true,
                "启用低开销 Java 堆内存水位监控（独立于 MCEF2 闲置检测）。"
            );
            enableMcefIdleCheck = config.getBoolean(
                "enableMcefIdleCheck", "mem_guard", true,
                "独立开关：定期检测 MCEF2 活跃浏览器数并记录闲置状态（CEF 不支持同进程重启，仅做状态检测）。"
            );
            enableHeapStringDedup = config.getBoolean(
                "enableHeapStringDedup", "mem_guard", true,
                "加载完成后后台对重复语言字符串进行去重驻留，压低老年代常驻堆水位。"
            );
            enableTooltipJsCache = config.getBoolean(
                "enableTooltipJsCache", "mem_guard", true,
                "对 OmniOcular 的 Nashorn JS 提示计算做 120ms 短周期缓存，降低年轻代 GC 分配频率。"
            );
            mcefIdleTimeoutSeconds = config.getInt(
                "mcefIdleTimeoutSeconds", "mem_guard", 120, 30, 3600,
                "无活跃网页屏幕超过该秒数后记录一次闲置状态。"
            );
            highHeapWarnPercent = config.getInt(
                "highHeapWarnPercent", "mem_guard", 88, 70, 98,
                "Java 堆内存占用超过该百分比时记录告警。"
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
