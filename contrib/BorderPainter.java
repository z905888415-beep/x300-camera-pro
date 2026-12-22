package io.github.z905888415_beep.x300camerapro;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.opengl.GLES20;
import android.opengl.GLUtils;

/** 在编码器画面的上下留黑处画电影边框。draw() 只能在持有 EGL 上下文的渲染线程调用。 */
final class BorderPainter {
    private static final String VERTEX = "attribute vec4 aPos;varying vec2 vUv;"
            + "void main(){gl_Position=vec4(aPos.xy,0.0,1.0);vUv=aPos.zw;}";
    private static final String FRAGMENT = "precision highp float;uniform sampler2D uTex;uniform float uGain;"
            + "varying vec2 vUv;void main(){gl_FragColor=vec4(texture2D(uTex,vUv).rgb*uGain,1.0);}";
    // x, y, u, v. The first strip reads upright; the second is turned by 180 degrees.
    private static final float[] QUADS = {
        -1, -1, 0, 1, 1, -1, 1, 1, -1, 1, 0, 0, 1, 1, 1, 0,
        -1, -1, 1, 0, 1, -1, 0, 0, -1, 1, 1, 1, 1, 1, 0, 1
    };

    private Bitmap pending;
    private int width, height, bar;
    private boolean turned;
    private float gain = 1f;
    private int program, texture, buffer;
    private boolean broken;

    /** 新一段录像开始时调用。turned 表示手机反向横拿，成片会被播放器转 180°，所以边框要先反着画。 */
    synchronized void configure(Bitmap bottom, int width, int height, int bar, boolean turned, float gain) {
        this.pending = bottom;
        this.width = width;
        this.height = height;
        this.bar = bar;
        this.turned = turned;
        this.gain = gain;
    }

    synchronized void draw() {
        if (broken || bar <= 0 || width <= 0) return;
        GlState state = new GlState();
        try {
            if (program == 0) {
                program = GlState.program(VERTEX, FRAGMENT);
                buffer = GlState.vertices(QUADS);
            }
            upload();

            GLES20.glEnable(GLES20.GL_SCISSOR_TEST);
            GLES20.glClearColor(0f, 0f, 0f, 1f);
            GLES20.glScissor(0, 0, width, bar);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
            GLES20.glScissor(0, height - bar, width, bar);
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
            GLES20.glDisable(GLES20.GL_SCISSOR_TEST);

            if (texture != 0) {
                GLES20.glDisable(GLES20.GL_BLEND);
                // Row 0 of the default framebuffer is the bottom line of the picture.
                GLES20.glViewport(0, turned ? height - bar : 0, width, bar);
                GLES20.glUseProgram(program);
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
                GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTex"), 0);
                GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uGain"), gain);
                GlState.quad(program, buffer, turned ? 4 : 0);
            }
        } catch (RuntimeException e) {
            broken = true;
            Trace.w("film border: drawing disabled: " + e);
        } finally {
            state.restore("film border");
        }
    }

    private void upload() {
        Bitmap next = pending;
        if (next == null) return;
        pending = null;
        if (texture == 0) texture = GlState.texture();
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, next, 0);
        next.recycle();
    }

    /** 把相机排好的左、中、右三块文字合成一条黑底横条；太高或太宽时整体缩小。都没有时居中写 fallback。 */
    static Bitmap bottomBar(Bitmap left, Bitmap center, Bitmap right, String fallback, int width, int bar) {
        Bitmap out = Bitmap.createBitmap(width, bar, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(Color.BLACK);
        Bitmap[] parts = {usable(left), usable(center), usable(right)};
        int total = 0, tallest = 0;
        for (Bitmap part : parts) {
            if (part == null) continue;
            total += part.getWidth();
            tallest = Math.max(tallest, part.getHeight());
        }
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        if (total == 0) {
            if (fallback != null) {
                paint.setColor(Color.WHITE);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(bar * 0.36f);
                canvas.drawText(fallback, width / 2f, bar / 2f - (paint.ascent() + paint.descent()) / 2f, paint);
            }
            return out;
        }
        float scale = Math.min(1f, Math.min(bar / (float) tallest, width / (float) total));
        for (int i = 0; i < parts.length; i++) {
            if (parts[i] == null) continue;
            float w = parts[i].getWidth() * scale, h = parts[i].getHeight() * scale;
            float x = i == 0 ? 0 : i == 1 ? (width - w) / 2f : width - w;
            float y = (bar - h) / 2f;
            canvas.drawBitmap(parts[i], null, new RectF(x, y, x + w, y + h), paint);
        }
        return out;
    }

    private static Bitmap usable(Bitmap b) {
        if (b == null || b.isRecycled() || b.getWidth() <= 0 || b.getHeight() <= 0) return null;
        // A software canvas cannot draw hardware bitmaps.
        return b.getConfig() == Bitmap.Config.HARDWARE ? b.copy(Bitmap.Config.ARGB_8888, false) : b;
    }

    /** glReadPixels 的结果是自下而上的；HLG 画面顺便压到普通照片的亮度范围。 */
    static Bitmap snapshot(byte[] data, int width, int height, boolean hlg) {
        int[] argb = new int[width * height];
        Tone tone = hlg ? new Tone() : null;
        for (int y = 0; y < height; y++) {
            int in = (height - 1 - y) * width * 4;
            int out = y * width;
            for (int x = 0; x < width; x++, in += 4) {
                int r = data[in] & 255, g = data[in + 1] & 255, b = data[in + 2] & 255;
                argb[out + x] = hlg
                        ? tone.map(r | g << 8 | b << 16 | (data[in + 3] & 255) << 24)
                        : 0xff000000 | r << 16 | g << 8 | b;
            }
        }
        Bitmap picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        picture.setPixels(argb, 0, width, 0, 0, width, height);
        return picture;
    }

    /** BT.2020 HLG 10-bit -> sRGB. 75% 信号（HLG 标准白）对应照片白，往上平滑收住。 */
    private static final class Tone {
        private final float[] linear = new float[1024];
        private final int[] srgb = new int[4096];

        Tone() {
            for (int i = 0; i < 1024; i++) {
                double v = i / 1023.0;
                double l = v <= 0.5 ? v * v / 3 : (Math.exp((v - 0.55991073) / 0.17883277) + 0.28466892) / 12;
                linear[i] = (float) (l / 0.26496256);
            }
            for (int i = 0; i < 4096; i++) {
                double v = i / 4095.0;
                double s = v <= 0.0031308 ? v * 12.92 : 1.055 * Math.pow(v, 1 / 2.4) - 0.055;
                srgb[i] = (int) Math.round(s * 255);
            }
        }

        private int out(float v) {
            if (v > 0.8f) v = 0.8f + 0.2f * (float) (1 - Math.exp((0.8f - v) / 0.2f));
            return srgb[v <= 0 ? 0 : Math.min(4095, (int) (v * 4095 + 0.5f))];
        }

        int map(int rgba1010102) {
            float r = linear[rgba1010102 & 1023], g = linear[rgba1010102 >>> 10 & 1023], b = linear[rgba1010102 >>> 20 & 1023];
            return 0xff000000
                    | out(1.6605f * r - 0.5876f * g - 0.0728f * b) << 16
                    | out(-0.1246f * r + 1.1329f * g - 0.0083f * b) << 8
                    | out(-0.0182f * r - 0.1006f * g + 1.1187f * b);
        }
    }
}
