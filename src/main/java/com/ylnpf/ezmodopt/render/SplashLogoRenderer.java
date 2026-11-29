package com.ylnpf.ezmodopt.render;

import com.ylnpf.ezmodopt.EzModOptMod;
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
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class SplashLogoRenderer {

    private static final Logger LOGGER = LogManager.getLogger("EzModOpt-Splash");

    private static final float S1_START = 0.25f;
    private static final float S1_IN    = 0.95f;
    private static final float S1_HOLD  = 2.35f;
    private static final float S1_END   = 3.15f;

    private static final float S2_START = 3.30f;
    private static final float S2_IN    = 4.00f;
    private static final float S2_HOLD  = 5.55f;
    private static final float S2_END   = 6.35f;

    private static final float S3_START = 6.50f;
    private static final float S3_IN    = 7.20f;
    private static final float S3_HOLD  = 9.10f;
    private static final float S3_END   = 9.95f;

    private static final float BG_FADE_END = 10.65f;

    private static volatile boolean enabled = true;
    private static volatile boolean earlyConfigChecked = false;
    private static volatile boolean finished = false;
    private static volatile File gameDir = null;
    private static long startTimeNanos = 0L;

    private static boolean texturesInitialized = false;
    private static int logoTexId = 0;
    private static int logoTexW = 1024;
    private static int logoTexH = 512;

    private static int infoTexId = 0;
    private static int infoTexW = 1280;
    private static int infoTexH = 720;

    private static int noticeTexId = 0;
    private static int noticeTexW = 1280;
    private static int noticeTexH = 720;

    private SplashLogoRenderer() {}

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static void setGameDir(File dir) {
        gameDir = dir;
        checkEarlyConfig(dir);
    }

    private static void checkEarlyConfig(File dir) {
        if (earlyConfigChecked || dir == null) {
            return;
        }
        earlyConfigChecked = true;
        File cfg = new File(new File(dir, "config"), "ezmodopt.cfg");
        if (!cfg.isFile()) {
            return;
        }
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(cfg), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.startsWith("B:enableSplashIntroLogo=")) {
                    enabled = Boolean.parseBoolean(trimmed.substring("B:enableSplashIntroLogo=".length()).trim());
                    break;
                }
            }
        } catch (Throwable ignored) {
        }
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
        if (elapsed >= BG_FADE_END) {
            cleanupTextures();
            finished = true;
            return;
        }

        int screenW = Display.getWidth();
        int screenH = Display.getHeight();
        if (screenW <= 0 || screenH <= 0) {
            return;
        }

        if (!texturesInitialized) {
            initAllTextures(screenW, screenH);
        }

        float bgAlpha = 1.0f;
        if (elapsed > S3_HOLD) {
            float bgT = (elapsed - S3_HOLD) / (BG_FADE_END - S3_HOLD);
            bgAlpha = 1.0f - easeInOutCubic(bgT);
        }

        int activeTex = 0;
        int activeW = screenW;
        int activeH = screenH;
        float contentAlpha = 0.0f;
        float scale = 1.0f;
        float maxWRatio = 1.0f;
        float maxHRatio = 1.0f;

        if (elapsed >= S1_START && elapsed < S1_END) {
            activeTex = logoTexId;
            activeW = logoTexW;
            activeH = logoTexH;
            contentAlpha = slideAlpha(elapsed, S1_START, S1_IN, S1_HOLD, S1_END);
            scale = slideScale(elapsed, S1_START, S1_IN, S1_END, 0.94f, 1.00f, 1.03f);
            maxWRatio = 0.64f;
            maxHRatio = 0.44f;
        } else if (elapsed >= S2_START && elapsed < S2_END) {
            activeTex = infoTexId;
            activeW = infoTexW;
            activeH = infoTexH;
            contentAlpha = slideAlpha(elapsed, S2_START, S2_IN, S2_HOLD, S2_END);
            scale = slideScale(elapsed, S2_START, S2_IN, S2_END, 0.98f, 1.00f, 1.01f);
            maxWRatio = 1.0f;
            maxHRatio = 1.0f;
        } else if (elapsed >= S3_START && elapsed < S3_END) {
            activeTex = noticeTexId;
            activeW = noticeTexW;
            activeH = noticeTexH;
            contentAlpha = slideAlpha(elapsed, S3_START, S3_IN, S3_HOLD, S3_END);
            scale = 1.0f;
            maxWRatio = 1.0f;
            maxHRatio = 1.0f;
        }

        drawFullScreenOverlay(screenW, screenH, bgAlpha, activeTex, activeW, activeH, contentAlpha, scale, maxWRatio, maxHRatio);
    }

    private static float slideAlpha(float t, float start, float inEnd, float holdEnd, float end) {
        if (t < start || t >= end) {
            return 0.0f;
        }
        if (t < inEnd) {
            return easeOutCubic((t - start) / (inEnd - start));
        }
        if (t < holdEnd) {
            return 1.0f;
        }
        return 1.0f - easeInOutCubic((t - holdEnd) / (end - holdEnd));
    }

    private static float slideScale(float t, float start, float inEnd, float end, float s0, float s1, float s2) {
        if (t < inEnd) {
            float eased = easeOutCubic((t - start) / (inEnd - start));
            return s0 + (s1 - s0) * eased;
        }
        float p = clamp01((t - inEnd) / Math.max(0.001f, end - inEnd));
        return s1 + (s2 - s1) * p;
    }

    private static void drawFullScreenOverlay(
        int screenW, int screenH, float bgAlpha,
        int texId, int texW, int texH,
        float contentAlpha, float scale, float maxWRatio, float maxHRatio
    ) {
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

        if (texId != 0 && contentAlpha > 0.005f) {
            float aspect = (float) texW / (float) Math.max(1, texH);
            float maxW = screenW * maxWRatio;
            float maxH = screenH * maxHRatio;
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
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
            GL11.glColor4f(1.0f, 1.0f, 1.0f, clamp01(contentAlpha));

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

    private static void initAllTextures(int screenW, int screenH) {
        texturesInitialized = true;
        int canvasW = Math.max(854, Math.min(2560, screenW));
        int canvasH = Math.max(480, Math.min(1440, screenH));
        try {
            BufferedImage logoImg = loadCustomLogoOrFallback();
            if (logoImg != null) {
                logoTexW = logoImg.getWidth();
                logoTexH = logoImg.getHeight();
                logoTexId = uploadTexture(logoImg);
            }

            BufferedImage infoImg = generateModInfoSlide(canvasW, canvasH);
            infoTexW = infoImg.getWidth();
            infoTexH = infoImg.getHeight();
            infoTexId = uploadTexture(infoImg);

            BufferedImage noticeImg = generateHealthyGameNoticeSlide(canvasW, canvasH);
            noticeTexW = noticeImg.getWidth();
            noticeTexH = noticeImg.getHeight();
            noticeTexId = uploadTexture(noticeImg);
        } catch (Throwable t) {
            LOGGER.warn("Failed to initialize splash intro textures", t);
        }
    }

    private static int uploadTexture(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        int[] pixels = new int[w * h];
        img.getRGB(0, 0, w, h, pixels, 0, w);

        ByteBuffer buf = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder());
        for (int argb : pixels) {
            buf.put((byte) ((argb >> 16) & 0xFF));
            buf.put((byte) ((argb >> 8) & 0xFF));
            buf.put((byte) (argb & 0xFF));
            buf.put((byte) ((argb >> 24) & 0xFF));
        }
        buf.flip();

        int id = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, id);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_CLAMP);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP);
        GL11.glTexImage2D(
            GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8,
            w, h, 0,
            GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf
        );
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        return id;
    }

    private static Font fitFont(Graphics2D g, String family, int style, int desiredSize, String[] lines, int maxWidth) {
        int size = desiredSize;
        while (size > 14) {
            Font f = new Font(family, style, size);
            FontMetrics fm = g.getFontMetrics(f);
            boolean fits = true;
            for (String s : lines) {
                if (fm.stringWidth(s) > maxWidth) {
                    fits = false;
                    break;
                }
            }
            if (fits) {
                return f;
            }
            size -= 2;
        }
        return new Font(family, style, 14);
    }

    private static BufferedImage generateModInfoSlide(int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        int maxTextW = (int) (w * 0.86f);
        String line1 = "\u6a21\u7ec4 \u8f7b\u800c\u6613\u4e3e\u554a " + EzModOptMod.VERSION;
        String line2 = "GitHub\uff1ahttps://github.com/YileinaPiFa/ModEasy";

        Font titleFont = fitFont(g, "Microsoft YaHei", Font.BOLD, Math.max(30, (int) (h * 0.095f)), new String[] { line1 }, maxTextW);
        Font urlFont = fitFont(g, "Microsoft YaHei", Font.PLAIN, Math.max(20, (int) (h * 0.050f)), new String[] { line2 }, maxTextW);

        FontMetrics fm1 = g.getFontMetrics(titleFont);
        FontMetrics fm2 = g.getFontMetrics(urlFont);
        int gap = Math.max(22, (int) (h * 0.055f));
        int totalH = fm1.getHeight() + gap + fm2.getHeight();
        int topY = (h - totalH) / 2;

        int y1 = topY + fm1.getAscent();
        g.setFont(titleFont);
        g.setColor(new Color(20, 22, 28, 255));
        g.drawString(line1, (w - fm1.stringWidth(line1)) / 2, y1);

        int divY = topY + fm1.getHeight() + gap / 2;
        int divW = (int) (w * 0.56f);
        int divX = (w - divW) / 2;
        LinearGradientPaint divider = new LinearGradientPaint(
            new Point2D.Float(divX, divY),
            new Point2D.Float(divX + divW, divY),
            new float[] { 0.0f, 0.5f, 1.0f },
            new Color[] { new Color(40, 45, 55, 0), new Color(40, 45, 55, 160), new Color(40, 45, 55, 0) }
        );
        g.setPaint(divider);
        g.fillRect(divX, divY, divW, Math.max(2, h / 260));

        int y2 = topY + fm1.getHeight() + gap + fm2.getAscent();
        g.setFont(urlFont);
        g.setColor(new Color(65, 72, 84, 245));
        g.drawString(line2, (w - fm2.stringWidth(line2)) / 2, y2);

        g.dispose();
        return img;
    }

    private static BufferedImage generateHealthyGameNoticeSlide(int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        int maxTextW = (int) (w * 0.86f);
        String header = "\u5065\u5eb7\u6e38\u620f\u5fe0\u544a";
        String[] lines = new String[] {
            "\u62b5\u5236\u4e0d\u826f\u6e38\u620f\uff0c\u62d2\u7edd\u76d7\u7248\u6e38\u620f",
            "\u6ce8\u610f\u81ea\u6211\u4fdd\u62a4\uff0c\u8c28\u9632\u53d7\u9a97\u4e0a\u5f53",
            "\u9002\u5ea6\u6e38\u620f\u76ca\u8111\uff0c\u6c89\u8ff7\u6e38\u620f\u4f24\u8eab",
            "\u5408\u7406\u5b89\u6392\u65f6\u95f4\uff0c\u4eab\u53d7\u5065\u5eb7\u751f\u6d3b"
        };

        Font headerFont = fitFont(g, "Microsoft YaHei", Font.BOLD, Math.max(32, (int) (h * 0.098f)), new String[] { header }, maxTextW);
        Font bodyFont = fitFont(g, "Microsoft YaHei", Font.PLAIN, Math.max(24, (int) (h * 0.068f)), lines, maxTextW);

        FontMetrics fmH = g.getFontMetrics(headerFont);
        FontMetrics fmB = g.getFontMetrics(bodyFont);
        int headerGap = Math.max(24, (int) (h * 0.060f));
        int lineStep = (int) (fmB.getHeight() * 1.32f);
        int totalH = fmH.getHeight() + headerGap + lineStep * (lines.length - 1) + fmB.getHeight();
        int topY = (h - totalH) / 2;

        g.setFont(headerFont);
        g.setColor(new Color(20, 22, 28, 255));
        g.drawString(header, (w - fmH.stringWidth(header)) / 2, topY + fmH.getAscent());

        g.setFont(bodyFont);
        g.setColor(new Color(48, 54, 64, 248));
        int y = topY + fmH.getHeight() + headerGap + fmB.getAscent();
        for (String line : lines) {
            g.drawString(line, (w - fmB.stringWidth(line)) / 2, y);
            y += lineStep;
        }

        g.dispose();
        return img;
    }

    private static BufferedImage loadCustomLogoOrFallback() {
        List<File> candidates = new ArrayList<>();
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
        try (InputStream in = SplashLogoRenderer.class.getResourceAsStream("/assets/ezmodopt/textures/splash_logo.png")) {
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
        g.setPaint(new GradientPaint(cx - r, cy - r, new Color(25, 30, 40, 235), cx + r, cy + r, new Color(60, 70, 85, 235)));
        g.drawPolygon(hx, hy, 6);

        Font titleFont = new Font("SansSerif", Font.BOLD, 86);
        g.setFont(titleFont);
        String mainTitle = "Y  L  N  P  F";
        FontMetrics fmTitle = g.getFontMetrics();
        int titleX = (w - fmTitle.stringWidth(mainTitle)) / 2;
        int titleY = 292;
        g.setColor(new Color(18, 20, 26, 255));
        g.drawString(mainTitle, titleX, titleY);

        g.dispose();
        return img;
    }

    private static void cleanupTextures() {
        logoTexId = deleteTex(logoTexId);
        infoTexId = deleteTex(infoTexId);
        noticeTexId = deleteTex(noticeTexId);
    }

    private static int deleteTex(int id) {
        if (id != 0) {
            try {
                GL11.glDeleteTextures(id);
            } catch (Throwable ignored) {
            }
        }
        return 0;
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
