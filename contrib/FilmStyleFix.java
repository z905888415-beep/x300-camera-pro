package io.github.z905888415_beep.x300camerapro;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * PD2509 / VivoCamera 16.3.2.62.
 * Enables merged Film Style mode (isSupportMultiStyleMergeFilm + isSupportVideoMultiStyle + isSupportFilmWatermark)
 * and synthesizes 33^3 float32 3D LUT Ashmem buffers from bundled 1024x32 PNG LUT strips when ODM .bin files are absent.
 */
public final class FilmStyleFix {
    private static final String TAG = "X300Fix";
    private static final String CAM = "com.android.camera.";
    private static final String CFG = CAM + "featureconfig.FeatureConfig_meat_PD2509";

    private static final Map<String, String> FILM_PNG_MAP = new HashMap<>();
    private static final Map<String, byte[]> LUT_CACHE = new HashMap<>();
    private static boolean installed;

    static {
        FILM_PNG_MAP.put("film_style_classic", "movielut/new_filter_classicmovie.png");
        FILM_PNG_MAP.put("film_style_modern", "movielut/new_movie_lut_modern_film.png");
        FILM_PNG_MAP.put("film_style_sunny_day", "movielut/new_movie_lut_sunny_day.png");
        FILM_PNG_MAP.put("film_style_afterglow", "movielut/new_movie_lut_5207.png");
        FILM_PNG_MAP.put("film_style_muted", "newfilter/filter_muted.png");
        FILM_PNG_MAP.put("film_style_vibrant", "newfilter/filter_vibrant.png");
    }

    private FilmStyleFix() {}

    private static Method findMethod(Class<?> cls, String name, Class<?>... args) throws NoSuchMethodException {
        for (Class<?> cur = cls; cur != null && cur != Object.class; cur = cur.getSuperclass()) {
            try {
                Method m = cur.getDeclaredMethod(name, args);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {}
        }
        throw new NoSuchMethodException(cls.getName() + "." + name);
    }

    private static void forceTrue(ClassLoader cl, final String methodName) {
        try {
            Class<?> targetCls = Class.forName(CFG, false, cl);
            final Method m = findMethod(targetCls, methodName);
            final boolean inherited = m.getDeclaringClass() != targetCls;
            XposedBridge.hookMethod(m, new XC_MethodHook() {
                private final AtomicBoolean first = new AtomicBoolean();
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.hasThrowable()) return;
                    if (inherited && (p.thisObject == null || !p.thisObject.getClass().getName().contains("PD2509"))) return;
                    Object old = p.getResult();
                    p.setResult(Boolean.TRUE);
                    if (first.compareAndSet(false, true)) {
                        Log.i(TAG, "film: " + methodName + " " + old + " -> true" + (inherited ? " (inherited)" : ""));
                    }
                }
            });
        } catch (Throwable t) {
            Log.w(TAG, "film hook " + methodName + " skipped: " + t.getMessage());
        }
    }

    private static Context getAppContext(ClassLoader cl) {
        try {
            Class<?> ac = Class.forName(CAM + "globalclass.AndroidContext", false, cl);
            Object inst = ac.getMethod("instance").invoke(null);
            return (Context) ac.getMethod("get").invoke(inst);
        } catch (Throwable t) {
            return null;
        }
    }

    private static synchronized byte[] loadFilmLut33(Context ctx, String id) {
        byte[] cached = LUT_CACHE.get(id);
        if (cached != null) return cached;
        String asset = FILM_PNG_MAP.get(id);
        if (asset == null) asset = FILM_PNG_MAP.get("film_style_classic");
        Bitmap bmp = null;
        try (InputStream is = ctx.getAssets().open(asset)) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inScaled = false;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            bmp = BitmapFactory.decodeStream(is, null, opts);
            if (bmp == null || bmp.getWidth() != 1024 || bmp.getHeight() != 32) {
                Log.w(TAG, "film: unexpected LUT PNG " + asset);
                return null;
            }
            int[] px = new int[1024 * 32];
            bmp.getPixels(px, 0, 1024, 0, 0, 1024, 32);
            // Source layout empirically verified on VivoCamera 16.3.2.62:
            // x = b * 32 + r, y = g (32x32x32 horizontal strip)
            int srcSize = 32;
            int dstSize = 33;
            float[] dst = new float[dstSize * dstSize * dstSize * 3];
            int di = 0;
            float scale = (srcSize - 1) / (float) (dstSize - 1);
            for (int b = 0; b < dstSize; b++) {
                float fb = b * scale;
                int b0 = Math.min(srcSize - 1, (int) fb);
                int b1 = Math.min(srcSize - 1, b0 + 1);
                float tb = fb - b0;
                for (int g = 0; g < dstSize; g++) {
                    float fg = g * scale;
                    int g0 = Math.min(srcSize - 1, (int) fg);
                    int g1 = Math.min(srcSize - 1, g0 + 1);
                    float tg = fg - g0;
                    for (int r = 0; r < dstSize; r++) {
                        float fr = r * scale;
                        int r0 = Math.min(srcSize - 1, (int) fr);
                        int r1 = Math.min(srcSize - 1, r0 + 1);
                        float tr = fr - r0;

                        int p000 = px[g0 * 1024 + b0 * 32 + r0];
                        int p001 = px[g0 * 1024 + b0 * 32 + r1];
                        int p010 = px[g1 * 1024 + b0 * 32 + r0];
                        int p011 = px[g1 * 1024 + b0 * 32 + r1];
                        int p100 = px[g0 * 1024 + b1 * 32 + r0];
                        int p101 = px[g0 * 1024 + b1 * 32 + r1];
                        int p110 = px[g1 * 1024 + b1 * 32 + r0];
                        int p111 = px[g1 * 1024 + b1 * 32 + r1];

                        for (int ch = 0; ch < 3; ch++) {
                            int shift = ch == 0 ? 16 : (ch == 1 ? 8 : 0);
                            float c000 = ((p000 >>> shift) & 255) / 255f;
                            float c001 = ((p001 >>> shift) & 255) / 255f;
                            float c010 = ((p010 >>> shift) & 255) / 255f;
                            float c011 = ((p011 >>> shift) & 255) / 255f;
                            float c100 = ((p100 >>> shift) & 255) / 255f;
                            float c101 = ((p101 >>> shift) & 255) / 255f;
                            float c110 = ((p110 >>> shift) & 255) / 255f;
                            float c111 = ((p111 >>> shift) & 255) / 255f;
                            float c00 = c000 + (c001 - c000) * tr;
                            float c01 = c010 + (c011 - c010) * tr;
                            float c10 = c100 + (c101 - c100) * tr;
                            float c11 = c110 + (c111 - c110) * tr;
                            float c0 = c00 + (c01 - c00) * tg;
                            float c1 = c10 + (c11 - c10) * tg;
                            dst[di++] = c0 + (c1 - c0) * tb;
                        }
                    }
                }
            }
            ByteBuffer bb = ByteBuffer.allocate(dst.length * 4);
            bb.order(ByteOrder.nativeOrder());
            bb.asFloatBuffer().put(dst);
            byte[] bytes = bb.array();
            LUT_CACHE.put(id, bytes);
            Log.i(TAG, "film: synthesized 33^3 LUT from " + asset + " id=" + id + " bytes=" + bytes.length);
            return bytes;
        } catch (Throwable t) {
            Log.w(TAG, "film: load PNG LUT failed " + asset + ": " + t);
            return null;
        } finally {
            if (bmp != null) bmp.recycle();
        }
    }

    public static synchronized void install(final ClassLoader cl) {
        if (installed) return;
        forceTrue(cl, "isSupportMultiStyleMergeFilm");
        forceTrue(cl, "isSupportVideoMultiStyle");
        forceTrue(cl, "isSupportFilmWatermark");
        forceTrue(cl, "isSupportVideo24Fps");

        try {
            Class<?> mgrCls = Class.forName(CAM + "additionnew.videoLogLut.MovieLutParamsManager", false, cl);
            Class<?> camCtlCls = Class.forName(CAM + "cameradevice.api.ICameraController", false, cl);
            final Method createShm = Class.forName(CAM + "utils.module.video.LutFileUtil", false, cl)
                    .getDeclaredMethod("createSharedMemory", byte[].class, int.class);
            createShm.setAccessible(true);

            Method getFilm = mgrCls.getDeclaredMethod("getFilmLutFdParams", String.class, boolean.class);
            getFilm.setAccessible(true);
            XposedBridge.hookMethod(getFilm, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.hasThrowable() || p.getResult() != null) return;
                    String id = (String) p.args[0];
                    Context ctx = getAppContext(cl);
                    if (ctx == null) return;
                    byte[] bytes = loadFilmLut33(ctx, id);
                    if (bytes == null) return;
                    try {
                        Object lutData = createShm.invoke(null, bytes, bytes.length);
                        if (lutData != null) {
                            p.setResult(lutData);
                            Log.i(TAG, "film: getFilmLutFdParams fallback id=" + id + " dolby=" + p.args[1]);
                        }
                    } catch (Throwable t) {
                        Log.w(TAG, "film: createSharedMemory failed: " + t);
                    }
                }
            });

            Method setFilm = mgrCls.getDeclaredMethod("setFilmLutData", camCtlCls, String.class, boolean.class);
            setFilm.setAccessible(true);
            XposedBridge.hookMethod(setFilm, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    Log.i(TAG, "film setFilmLutData id=" + p.args[1] + " dolby=" + p.args[2]
                            + " ok=" + p.getResult() + (p.hasThrowable() ? " err=" + p.getThrowable() : ""));
                }
            });
            installed = true;
            Log.i(TAG, "film style hooks installed (MultiStyleMergeFilm)");
        } catch (Throwable t) {
            Log.w(TAG, "film style install failed: " + t);
        }
    }
}
