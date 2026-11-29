package com.ylnpf.ezmodopt.render;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class SplashLogoRenderer {

    private static final Logger LOGGER = LogManager.getLogger("EzModOpt-Splash");

    private static final float HOLD_BLACK_END = 0.35f;
    private static final float FADE_IN_END    = 1.25f;
    private static final float HOLD_LOGO_END  = 2.85f;
    private static final float FADE_OUT_END   = 4.20f;

    private static volatile boolean enabled = true;
    private static volatile boolean finished = false;
    private static volatile File gameDir = null;
    private static long startTimeNanos = 0L;

    private static boolean textureInitialized = false;
    private static int textureId = 0;
    private static int texWidth = 1024;
    private static int texHeight = 512;

    private SplashLogoRenderer() {}

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static void setGameDir(File dir) {
        gameDir = dir;
    }

    public static void renderOverlay() {
        if (!enabled || finished) {
            return;
        }

        long now = System.nanoTime();
        if (startTimeNanos == 0L) {
            startTimeNanos = now;
        }

        float elapsed = (now - startTimeNanos) / 1_000_000_000.0f;
        if (elapsed >= FADE_OUT_END) {
            cleanupTexture();
            finished = true;
            return;
        }

        int screenW = Display.getWidth();
        int screenH = Display.getHeight();
        if (screenW <= 0 || screenH <= 0) {
            return;
        }

        if (!textureInitialized) {
            initLogoTexture();
        }

        float bgAlpha;
        float logoAlpha;
        float scale;

        if (elapsed < HOLD_BLACK_END) {
            bgAlpha = 1.0f;
            logoAlpha = 0.0f;
            scale = 0.92f;
        } else if (elapsed < FADE_IN_END) {
            float t = (elapsed - HOLD_BLACK_END) / (FADE_IN_END - HOLD_BLACK_END);
            float eased = easeOutCubic(t);
            bgAlpha = 1.0f;
            logoAlpha = eased;
            scale = 0.92f + 0.08f * eased;
        } else if (elapsed < HOLD_LOGO_END) {
            float t = (elapsed - FADE_IN_END) / (HOLD_LOGO_END - FADE_IN_END);
            bgAlpha = 1.0f;
            logoAlpha = 1.0f;
            scale = 1.00f + 0.03f * t;
        } else {
            float t = (elapsed - HOLD_LOGO_END) / (FADE_OUT_END - HOLD_LOGO_END);
            float eased = easeInOutCubic(t);

            float logoT = Math.min(1.0f, t * 1.25f);
            bgAlpha = 1.0f - eased;
            logoAlpha = 1.0f - easeInOutCubic(logoT);
            scale = 1.03f + 0.03f * eased;
        }

        drawFullScreenOverlay(screenW, screenH, bgAlpha, logoAlpha, scale);
    }

    private static void drawFullScreenOverlay(int screenW, int screenH, float bgAlpha, float logoAlpha, float scale) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glOrtho(0.0d, screenW, screenH, 0.0d, -1.0d, 1.0d);

        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();

        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1.0f, 1.0f, 1.0f, clamp01(bgAlpha));
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(0.0f, 0.0f);
        GL11.glVertex2f(0.0f, screenH);
        GL11.glVertex2f(screenW, screenH);
        GL11.glVertex2f(screenW, 0.0f);
        GL11.glEnd();

        if (textureId != 0 && logoAlpha > 0.005f) {
            float aspect = (float) texWidth / (float) Math.max(1, texHeight);
            float maxW = screenW * 0.62f;
            float maxH = screenH * 0.42f;
            float drawW = maxW;
            float drawH = drawW / aspect;
            if (drawH > maxH) {
                drawH = maxH;
                drawW = drawH * aspect;
            }
            drawW *= scale;
            drawH *= scale;

            float x0 = (screenW - drawW) * 0.5f;
            float y0 = (screenH - drawH) * 0.5f;
            float x1 = x0 + drawW;
            float y1 = y0 + drawH;

            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId);
            GL11.glColor4f(1.0f, 1.0f, 1.0f, clamp01(logoAlpha));

            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(0.0f, 0.0f);
            GL11.glVertex2f(x0, y0);
            GL11.glTexCoord2f(0.0f, 1.0f);
            GL11.glVertex2f(x0, y1);
            GL11.glTexCoord2f(1.0f, 1.0f);
            GL11.glVertex2f(x1, y1);
            GL11.glTexCoord2f(1.0f, 0.0f);
            GL11.glVertex2f(x1, y0);
            GL11.glEnd();
        }

        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    private static void initLogoTexture() {
        textureInitialized = true;
        try {
            BufferedImage img = loadCustomLogoOrFallback();
            if (img == null) {
                return;
            }
            texWidth = img.getWidth();
            texHeight = img.getHeight();

            int[] pixels = new int[texWidth * texHeight];
            img.getRGB(0, 0, texWidth, texHeight, pixels, 0, texWidth);

            ByteBuffer buf = ByteBuffer.allocateDirect(texWidth * texHeight * 4).order(ByteOrder.nativeOrder());
            for (int argb : pixels) {
                buf.put((byte) ((argb >> 16) & 0xFF));
                buf.put((byte) ((argb >> 8) & 0xFF));
                buf.put((byte) (argb & 0xFF));
                buf.put((byte) ((argb >> 24) & 0xFF));
            }
            buf.flip();

            textureId = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_CLAMP);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP);
            GL11.glTexImage2D(
                GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8,
                texWidth, texHeight, 0,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf
            );
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        } catch (Throwable t) {
            LOGGER.warn("Failed to initialize splash logo texture", t);
            textureId = 0;
        }
    }

    private static BufferedImage loadCustomLogoOrFallback() {

        java.util.List<File> candidates = new java.util.ArrayList<>();
        if (gameDir != null) {
            candidates.add(new File(new File(gameDir, "config"), "ezmodopt_logo.png"));
            candidates.add(new File(gameDir, "ezmodopt_logo.png"));
        }
        candidates.add(new File("config/ezmodopt_logo.png"));
        candidates.add(new File("ezmodopt_logo.png"));
        for (File f : candidates) {
            if (f.isFile() && f.canRead()) {
                try {
                    BufferedImage loaded = ImageIO.read(f);
                    if (loaded != null) {
                        LOGGER.info("Loaded custom splash logo from {}", f.getAbsolutePath());
                        return loaded;
                    }
                } catch (Throwable t) {
                    LOGGER.warn("Failed to read custom logo {}, using bundled studio logo", f, t);
                }
            }
        }

        try (java.io.InputStream in = SplashLogoRenderer.class.getResourceAsStream("/assets/ezmodopt/textures/splash_logo.png")) {
            if (in != null) {
                BufferedImage bundled = ImageIO.read(in);
                if (bundled != null) {
                    LOGGER.info("Loaded bundled YLNPF Studio splash logo.");
                    return bundled;
                }
            }
        } catch (Throwable t) {
            LOGGER.warn("Failed to load bundled splash logo, falling back to procedural logo", t);
        }
        return generateDefaultStudioLogo();
    }

    private static BufferedImage generateDefaultStudioLogo() {
        int w = 1024;
        int h = 512;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        int cx = w / 2;
        int cy = 135;
        int r = 52;
        int[] hx = new int[6];
        int[] hy = new int[6];
        for (int i = 0; i < 6; i++) {
            double ang = Math.toRadians(60 * i - 30);
            hx[i] = cx + (int) Math.round(r * Math.cos(ang));
            hy[i] = cy + (int) Math.round(r * Math.sin(ang));
        }
        g.setStroke(new BasicStroke(4.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(new GradientPaint(cx - r, cy - r, new Color(110, 215, 255, 235), cx + r, cy + r, new Color(180, 140, 255, 235)));
        g.drawPolygon(hx, hy, 6);

        int ir = 22;
        int[] dx = { cx, cx + ir, cx, cx - ir };
        int[] dy = { cy - ir, cy, cy + ir, cy };
        g.setPaint(new GradientPaint(cx, cy - ir, new Color(255, 255, 255, 230), cx, cy + ir, new Color(100, 210, 255, 210)));
        g.fillPolygon(dx, dy, 4);

        Font titleFont = new Font("SansSerif", Font.BOLD, 86);
        g.setFont(titleFont);
        String mainTitle = "Y  L  N  P  F";
        FontMetrics fmTitle = g.getFontMetrics();
        int titleX = (w - fmTitle.stringWidth(mainTitle)) / 2;
        int titleY = 292;

        g.setColor(new Color(80, 180, 255, 65));
        g.drawString(mainTitle, titleX, titleY + 3);

        g.setPaint(new GradientPaint(0, titleY - 70, new Color(255, 255, 255, 255), 0, titleY + 10, new Color(185, 215, 245, 255)));
        g.drawString(mainTitle, titleX, titleY);

        LinearGradientPaint lineGrad = new LinearGradientPaint(
            new Point2D.Float(w * 0.22f, 326),
            new Point2D.Float(w * 0.78f, 326),
            new float[] { 0.0f, 0.5f, 1.0f },
            new Color[] { new Color(100, 200, 255, 0), new Color(130, 220, 255, 220), new Color(100, 200, 255, 0) }
        );
        g.setPaint(lineGrad);
        g.fillRect((int) (w * 0.22f), 324, (int) (w * 0.56f), 3);

        Font subFont = new Font("Microsoft YaHei", Font.PLAIN, 28);
        g.setFont(subFont);
        String subTitle = "\u6a21\u7ec4\u8f7b\u800c\u6613\u4e3e\u554a  \u00b7  GTNH PERFORMANCE ENGINE";
        FontMetrics fmSub = g.getFontMetrics();
        int subX = (w - fmSub.stringWidth(subTitle)) / 2;
        int subY = 374;
        g.setColor(new Color(195, 215, 235, 215));
        g.drawString(subTitle, subX, subY);

        g.dispose();
        return img;
    }

    private static void cleanupTexture() {
        if (textureId != 0) {
            try {
                GL11.glDeleteTextures(textureId);
            } catch (Throwable ignored) {
            }
            textureId = 0;
        }
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - clamp01(t);
        return 1.0f - inv * inv * inv;
    }

    private static float easeInOutCubic(float t) {
        t = clamp01(t);
        return t < 0.5f ? 4.0f * t * t * t : 1.0f - (float) Math.pow(-2.0f * t + 2.0f, 3) / 2.0f;
    }

    private static float clamp01(float v) {
        return v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);
    }
}
