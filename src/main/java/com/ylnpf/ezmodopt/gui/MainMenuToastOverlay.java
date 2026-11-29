package com.ylnpf.ezmodopt.gui;

import com.ylnpf.ezmodopt.EzModOptConfig;
import com.ylnpf.ezmodopt.EzModOptMod;
import com.ylnpf.ezmodopt.boot.BackgroundBootstrapManager;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.client.event.GuiScreenEvent;
import org.lwjgl.opengl.GL11;

public class MainMenuToastOverlay {

    private static final float FADE_IN_SEC = 0.40f;
    private static final float HOLD_AFTER_DONE_SEC = 4.50f;
    private static final float FADE_OUT_SEC = 0.70f;

    private boolean firstMenuTriggered = false;
    private long toastStartNs = 0L;
    private long allDoneNs = 0L;
    private boolean dismissed = false;

    @SubscribeEvent
    public void onGuiDrawPost(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (dismissed || event == null) {
            return;
        }
        GuiScreen gui = extractGui(event);
        if (gui == null || !isMainMenuScreen(gui)) {
            return;
        }

        long now = System.nanoTime();
        if (!firstMenuTriggered) {
            firstMenuTriggered = true;
            toastStartNs = now;
            BackgroundBootstrapManager.onMainMenuReached();
        }

        if (!EzModOptConfig.enableMainMenuBootToast) {
            dismissed = true;
            return;
        }

        boolean done = BackgroundBootstrapManager.isAllDone();
        boolean hasFailures = BackgroundBootstrapManager.hasFailures();
        if (done && allDoneNs == 0L) {
            allDoneNs = now;
        }

        float alpha = 1.0f;
        float sinceStart = (now - toastStartNs) / 1_000_000_000.0f;
        if (sinceStart < FADE_IN_SEC) {
            alpha = sinceStart / FADE_IN_SEC;
        } else if (allDoneNs > 0L) {
            float sinceDone = (now - allDoneNs) / 1_000_000_000.0f;
            if (sinceDone >= HOLD_AFTER_DONE_SEC + FADE_OUT_SEC) {
                dismissed = true;
                return;
            }
            if (sinceDone > HOLD_AFTER_DONE_SEC) {
                alpha = 1.0f - ((sinceDone - HOLD_AFTER_DONE_SEC) / FADE_OUT_SEC);
            }
        }

        renderToastCard(gui, done, hasFailures, clamp01(alpha));
    }

    private void renderToastCard(GuiScreen gui, boolean allDone, boolean hasFailures, float alpha) {
        if (alpha <= 0.02f) {
            return;
        }
        try {
            Minecraft mc = Minecraft.func_71410_x();
            if (mc == null || mc.field_71466_p == null) {
                return;
            }
            FontRenderer fr = mc.field_71466_p;

            String line1 = EzModOptMod.NAME;
            String line2 = String.format("\u8fdb\u5165\u4e3b\u9875\u8017\u65f6: %.1f \u79d2", BackgroundBootstrapManager.getMainMenuElapsedSeconds());
            String line3;
            if (!allDone) {
                line3 = "\u540e\u53f0\u8865\u5168\u4e2d...";
            } else if (hasFailures) {
                line3 = "\u540e\u53f0\u8865\u5168\u5f02\u5e38 (" + BackgroundBootstrapManager.getFailedCount() + " \u9879\u5931\u8d25)";
            } else {
                line3 = "\u540e\u53f0\u8865\u5168\u5b8c\u6210";
            }

            int w1 = fr.func_78256_a(line1);
            int w2 = fr.func_78256_a(line2);
            int w3 = fr.func_78256_a(line3);
            int boxW = Math.max(150, Math.max(w1, Math.max(w2, w3)) + 22);
            int boxH = 44;

            int screenW = gui.field_146294_l;
            if (screenW <= 0) {
                return;
            }
            int x0 = screenW - boxW - 10;
            int y0 = 10;
            int x1 = x0 + boxW;
            int y1 = y0 + boxH;

            int slideOffset = (int) ((1.0f - alpha) * 14.0f);
            x0 += slideOffset;
            x1 += slideOffset;

            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_TEXTURE_2D);

            GL11.glColor4f(0.08f, 0.09f, 0.12f, 0.84f * alpha);
            drawQuad(x0, y0, x1, y1);

            if (!allDone) {
                GL11.glColor4f(0.95f, 0.72f, 0.22f, 0.95f * alpha);
            } else if (hasFailures) {
                GL11.glColor4f(0.92f, 0.30f, 0.30f, 0.95f * alpha);
            } else {
                GL11.glColor4f(0.25f, 0.85f, 0.48f, 0.95f * alpha);
            }
            drawQuad(x0, y0, x0 + 3, y1);

            GL11.glEnable(GL11.GL_TEXTURE_2D);

            int textAlpha = Math.max(8, (int) (alpha * 255.0f)) << 24;
            int titleColor = textAlpha | 0xFFFFFF;
            int timeColor = textAlpha | 0xD8E4F0;
            int statusRgb = !allDone ? 0xFFCC44 : (hasFailures ? 0xFF6666 : 0x55FF88);
            int statusColor = textAlpha | statusRgb;

            fr.func_78261_a(line1, x0 + 10, y0 + 6, titleColor);
            fr.func_78261_a(line2, x0 + 10, y0 + 18, timeColor);
            fr.func_78261_a(line3, x0 + 10, y0 + 30, statusColor);

            GL11.glPopAttrib();
        } catch (Throwable ignored) {
        }
    }

    private static void drawQuad(int x0, int y0, int x1, int y1) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(x0, y1);
        GL11.glVertex2f(x1, y1);
        GL11.glVertex2f(x1, y0);
        GL11.glVertex2f(x0, y0);
        GL11.glEnd();
    }

    private static GuiScreen extractGui(GuiScreenEvent event) {
        try {
            Object obj = event.getClass().getField("gui").get(event);
            if (obj instanceof GuiScreen) {
                return (GuiScreen) obj;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean isMainMenuScreen(GuiScreen gui) {
        String name = gui.getClass().getName();
        return name.contains("GuiMainMenu") || name.contains("GuiCustom") || name.endsWith(".MainMenu");
    }

    private static float clamp01(float v) {
        return v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);
    }
}
