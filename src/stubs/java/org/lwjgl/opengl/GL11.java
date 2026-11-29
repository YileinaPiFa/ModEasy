package org.lwjgl.opengl;

import java.nio.ByteBuffer;

public class GL11 {
    public static final int GL_ALL_ATTRIB_BITS = 0x000FFFFF;
    public static final int GL_PROJECTION = 0x1701;
    public static final int GL_MODELVIEW = 0x1700;
    public static final int GL_DEPTH_TEST = 0x0B71;
    public static final int GL_LIGHTING = 0x0B50;
    public static final int GL_ALPHA_TEST = 0x0BC0;
    public static final int GL_BLEND = 0x0BE2;
    public static final int GL_SRC_ALPHA = 0x0302;
    public static final int GL_ONE_MINUS_SRC_ALPHA = 0x0303;
    public static final int GL_TEXTURE_2D = 0x0DE1;
    public static final int GL_QUADS = 0x0007;
    public static final int GL_TEXTURE_MIN_FILTER = 0x2801;
    public static final int GL_TEXTURE_MAG_FILTER = 0x2800;
    public static final int GL_LINEAR = 0x2601;
    public static final int GL_TEXTURE_WRAP_S = 0x2802;
    public static final int GL_TEXTURE_WRAP_T = 0x2803;
    public static final int GL_CLAMP = 0x2900;
    public static final int GL_RGBA8 = 0x8058;
    public static final int GL_RGBA = 0x1908;
    public static final int GL_UNSIGNED_BYTE = 0x1401;

    public static void glPushAttrib(int mask) {}
    public static void glPopAttrib() {}
    public static void glMatrixMode(int mode) {}
    public static void glPushMatrix() {}
    public static void glPopMatrix() {}
    public static void glLoadIdentity() {}
    public static void glOrtho(double l, double r, double b, double t, double n, double f) {}
    public static void glDisable(int cap) {}
    public static void glEnable(int cap) {}
    public static void glBlendFunc(int sfactor, int dfactor) {}
    public static void glColor4f(float r, float g, float b, float a) {}
    public static void glBegin(int mode) {}
    public static void glEnd() {}
    public static void glVertex2f(float x, float y) {}
    public static void glTexCoord2f(float s, float t) {}
    public static int glGenTextures() { return 0; }
    public static void glBindTexture(int target, int texture) {}
    public static void glTexParameteri(int target, int pname, int param) {}
    public static void glTexImage2D(int target, int level, int internalformat, int width, int height, int border, int format, int type, ByteBuffer pixels) {}
    public static void glDeleteTextures(int texture) {}
}
