package com.ylnpf.ezmodopt.memory;

import com.ylnpf.ezmodopt.EzModOptConfig;
import com.ylnpf.ezmodopt.EzModOptMod;
import com.ylnpf.ezmodopt.boot.BackgroundBootstrapManager;
import com.ylnpf.ezmodopt.boot.McefLazyController;
import com.ylnpf.ezmodopt.render.DynamicFrameBudget;
import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.event.world.WorldEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class MemoryGuard {

    private static final Logger LOGGER = LogManager.getLogger("EzModOpt-MemGuard");
    private int tickCounter = 0;
    private long lastHighMemLogMs = 0L;

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            DynamicFrameBudget.onRenderFrameStart();
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        tickCounter++;
        if ((tickCounter % 20) == 0 && EzModOptConfig.enableMemoryGuard) {
            if (EzModOptConfig.enableMcefIdleSleep) {
                McefLazyController.tickIdleCheck(EzModOptConfig.mcefIdleTimeoutSeconds);
            }
            checkHeapPressure();
        }
    }

    @SubscribeEvent
    public void onClientConnectedToServer(FMLNetworkEvent.ClientConnectedToServerEvent event) {

        BackgroundBootstrapManager.awaitAllBeforeJoin(6000L);
    }

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        BackgroundBootstrapManager.awaitAllBeforeJoin(6000L);
    }

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (event != null && EzModOptMod.MODID.equals(event.modID)) {
            EzModOptConfig.syncFromConfig(true);
            LOGGER.info("[EzModOpt] Configuration saved via in-game Config GUI.");
        }
    }

    private void checkHeapPressure() {
        Runtime rt = Runtime.getRuntime();
        long max = rt.maxMemory();
        long used = rt.totalMemory() - rt.freeMemory();
        if (max <= 0L) return;
        int pct = (int) ((used * 100L) / max);
        if (pct >= EzModOptConfig.highHeapWarnPercent) {
            long now = System.currentTimeMillis();
            if (now - lastHighMemLogMs > 60_000L) {
                lastHighMemLogMs = now;
                LOGGER.warn(
                    "High Java heap usage detected: {}% ({} MB / {} MB). Trimming idle MCEF buffers if unused.",
                    pct, used / (1024L * 1024L), max / (1024L * 1024L)
                );
                if (EzModOptConfig.enableMcefIdleSleep) {
                    McefLazyController.trimIdleBuffers();
                }
            }
        }
    }

    public static String getMemorySummary() {
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long totalMb = rt.totalMemory() / (1024L * 1024L);
        long maxMb = rt.maxMemory() / (1024L * 1024L);
        int pct = maxMb > 0 ? (int) ((usedMb * 100L) / maxMb) : 0;
        return String.format("Heap: %dMB / %dMB (%d%%, committed %dMB)", usedMb, maxMb, pct, totalMb);
    }
}
