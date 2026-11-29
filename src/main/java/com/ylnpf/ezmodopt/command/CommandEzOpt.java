package com.ylnpf.ezmodopt.command;

import com.ylnpf.ezmodopt.EzModOptConfig;
import com.ylnpf.ezmodopt.EzModOptMod;
import com.ylnpf.ezmodopt.boot.BackgroundBootstrapManager;
import com.ylnpf.ezmodopt.boot.BootProfiler;
import com.ylnpf.ezmodopt.boot.DiskAtlasCache;
import com.ylnpf.ezmodopt.boot.McefLazyController;
import com.ylnpf.ezmodopt.memory.HeapDeduplicator;
import com.ylnpf.ezmodopt.memory.JvmGcAdvisor;
import com.ylnpf.ezmodopt.memory.MemoryGuard;
import com.ylnpf.ezmodopt.memory.OmniOcularTooltipCache;
import com.ylnpf.ezmodopt.render.DynamicFrameBudget;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;

import java.util.Arrays;
import java.util.List;

public class CommandEzOpt extends CommandBase {

    @Override
    public String func_71517_b() {
        return "ezopt";
    }

    @Override
    public List func_71514_a() {
        return Arrays.asList("ct", "ezmodopt");
    }

    @Override
    public boolean func_71519_b(ICommandSender sender) {
        return true;
    }

    @Override
    public String func_71518_a(ICommandSender sender) {
        return "/ezopt <status|boot|gc|mcef|clearcache|reload>";
    }

    @Override
    public void func_71515_b(ICommandSender sender, String[] args) {
        if (args == null || args.length == 0 || "help".equalsIgnoreCase(args[0])) {
            send(sender, "\u00a76[" + EzModOptMod.NAME + " v" + EzModOptMod.VERSION + " by YLNPF]");
            send(sender, "\u00a7e/ezopt status \u00a77- \u67e5\u770b\u5e27\u7387\u3001\u540e\u53f0\u8865\u5168\u3001\u5185\u5b58\u4e0e MCEF2 \u72b6\u6001");
            send(sender, "\u00a7e/ezopt gc \u00a77- \u67e5\u770b JVM GC \u7edf\u8ba1\u4e0e\u542f\u52a8\u53c2\u6570\u4f53\u68c0\u5efa\u8bae");
            send(sender, "\u00a7e/ezopt boot \u00a77- \u67e5\u770b\u8fdb\u5165\u4e3b\u9875\u8017\u65f6\u4e0e\u56fe\u96c6\u7f13\u5b58\u7edf\u8ba1");
            send(sender, "\u00a7e/ezopt mcef <status|check> \u00a77- \u68c0\u6d4b MCEF2 \u6fc0\u6d3b\u4e0e\u95f2\u7f6e\u72b6\u6001");
            send(sender, "\u00a7e/ezopt clearcache \u00a77- \u4e0b\u6b21\u542f\u52a8\u65f6\u91cd\u5efa\u78c1\u76d8\u56fe\u96c6\u7f13\u5b58");
            send(sender, "\u00a7e/ezopt reload \u00a77- \u70ed\u91cd\u8f7d config/ezmodopt.cfg");
            return;
        }

        String sub = args[0].toLowerCase();
        if ("status".equals(sub)) {
            String bgStatus;
            if (!BackgroundBootstrapManager.isAllDone()) {
                bgStatus = "\u8fdb\u884c\u4e2d (\u5269\u4f59 " + BackgroundBootstrapManager.getPendingCount() + ")";
            } else if (BackgroundBootstrapManager.hasFailures()) {
                bgStatus = "\u5f02\u5e38 (" + BackgroundBootstrapManager.getFailedCount() + " \u9879\u5931\u8d25: " + BackgroundBootstrapManager.getFailedTaskNames() + ")";
            } else {
                bgStatus = "\u5df2\u5b8c\u6210";
            }
            send(sender, "\u00a76[" + EzModOptMod.NAME + " v" + EzModOptMod.VERSION + "]");
            send(sender, String.format(
                "\u00a7b\u6e32\u67d3: \u00a7f~%.1f FPS (%.1f ms) | \u540e\u53f0\u8865\u5168: %s",
                DynamicFrameBudget.getEstimatedFps(),
                DynamicFrameBudget.getAvgFrameMs(),
                bgStatus
            ));
            send(sender, "\u00a7b\u5185\u5b58: \u00a7f" + MemoryGuard.getMemorySummary()
                + " | \u5b57\u7b26\u4e32\u53bb\u91cd: " + HeapDeduplicator.getDeduplicatedStrings()
                + " | JS\u7f13\u5b58\u547d\u4e2d: " + OmniOcularTooltipCache.getHits());
            send(sender, "\u00a7bMCEF2: \u00a7f" + (McefLazyController.isEngineActivated()
                ? "\u5df2\u6fc0\u6d3b (\u6d3b\u8dc3\u6d4f\u89c8\u5668: " + McefLazyController.getActiveBrowserCount() + ")"
                : "\u672a\u542f\u52a8 (\u61d2\u52a0\u8f7d\u8282\u7701\u539f\u751f\u5185\u5b58\u4e2d)"));
        } else if ("gc".equals(sub)) {
            send(sender, "\u00a76[" + EzModOptMod.NAME + "] JVM GC \u4f53\u68c0:");
            send(sender, "\u00a7f" + JvmGcAdvisor.getGcRuntimeSummary());
            for (String advice : JvmGcAdvisor.diagnoseJvmArgs()) {
                send(sender, "\u00a7e- " + advice);
            }
        } else if ("boot".equals(sub)) {
            send(sender, String.format(
                "\u00a76[" + EzModOptMod.NAME + "] \u00a7f\u8fdb\u5165\u4e3b\u9875\u8017\u65f6: \u00a7a%.1f \u79d2",
                BackgroundBootstrapManager.getMainMenuElapsedSeconds()
            ));
            send(sender, "\u00a7f" + BootProfiler.buildSummaryLine());
            send(sender, "\u00a77\u78c1\u76d8\u56fe\u96c6\u7d22\u5f15\u6761\u76ee\u6570: " + DiskAtlasCache.getIndexedCount());
        } else if ("mcef".equals(sub)) {
            if (args.length >= 2 && ("check".equalsIgnoreCase(args[1]) || "sleep".equalsIgnoreCase(args[1]))) {
                send(sender, "\u00a7a" + McefLazyController.checkIdleStatus());
            } else {
                send(sender, "\u00a7fMCEF2 \u61d2\u52a0\u8f7d\u8df3\u8fc7\u542f\u52a8: " + McefLazyController.isDeferredAtStartup()
                    + " | \u5f15\u64ce\u5df2\u6fc0\u6d3b: " + McefLazyController.isEngineActivated()
                    + " | \u6d3b\u8dc3\u6d4f\u89c8\u5668: " + McefLazyController.getActiveBrowserCount());
            }
        } else if ("clearcache".equals(sub)) {
            DiskAtlasCache.requestClearOnNextBoot();
            send(sender, "\u00a7a\u5df2\u6807\u8bb0\u5728\u4e0b\u6b21\u542f\u52a8\u65f6\u6e05\u7a7a\u5e76\u91cd\u5efa\u78c1\u76d8\u56fe\u96c6\u7f13\u5b58\u3002");
        } else if ("reload".equals(sub)) {
            EzModOptConfig.reload();
            send(sender, "\u00a7a\u5df2\u70ed\u91cd\u8f7d config/ezmodopt.cfg");
        } else {
            send(sender, "\u00a7c\u672a\u77e5\u5b50\u547d\u4ee4\uff0c\u8bf7\u8f93\u5165 /ezopt help \u67e5\u770b\u5e2e\u52a9\u3002");
        }
    }

    private static void send(ICommandSender sender, String msg) {
        if (sender != null) {
            sender.func_145747_a(new ChatComponentText(msg));
        }
    }
}
