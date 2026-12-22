package io.github.z905888415_beep.x300camerapro;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * PD2509 / VivoCamera 16.3.2.62.
 * Enables merged Film Style mode (isSupportMultiStyleMergeFilm + isSupportVideoMultiStyle + isSupportFilmWatermark)
 * and synthesizes 33^3 float32 3D LUT Ashmem buffers from bundled 1024x32 PNG LUT strips when ODM .bin files are absent.
 *
 * The forced flags also move the capture pipeline onto the X500 route, which sends the HAL a LUT index with zero
 * strength and never opens the segmentation session. The X300 HAL then ignores every style. {@link #keepStockColourRoute}
 * leaves the UI on the new route and puts the pipeline back on the X300 one.
 */
public final class FilmStyleFix {
    private static final String CAM = "com.android.camera.";
    private static final String CFG = CAM + "featureconfig.FeatureConfig_meat_PD2509";

    private static final Map<String, String> FILM_PNG_MAP = new HashMap<>();
    private static final Map<String, byte[]> LUT_CACHE = new HashMap<>();
    private static final List<String> LIMITED_KEYS = Arrays.asList("pref_video_quality_back_key_value",
            "pref_video_quality_front_key_value", "pref_video_frame_rate_key_value");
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
        forceTrue(cl, methodName, 0);
    }

    private static void forceTrue(ClassLoader cl, final String methodName, final int routeFlag) {
        try {
            Class<?> targetCls = Class.forName(CFG, false, cl);
            final Method m = findMethod(targetCls, methodName);
            final boolean inherited = m.getDeclaringClass() != targetCls;
            XposedBridge.hookMethod(m, new XC_MethodHook() {
                private final AtomicBoolean first = new AtomicBoolean();
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.hasThrowable() || (routeFlag != 0 && StockRoute.hides(routeFlag))) return;
                    if (inherited && (p.thisObject == null || !p.thisObject.getClass().getName().contains("PD2509"))) return;
                    Object old = p.getResult();
                    p.setResult(Boolean.TRUE);
                    if (first.compareAndSet(false, true)) {
                        Trace.i("film: " + methodName + " " + old + " -> true" + (inherited ? " (inherited)" : ""));
                    }
                }
            });
        } catch (Throwable t) {
            Trace.w("film hook " + methodName + " skipped: " + t.getMessage());
        }
    }

    /** 电影风格的颜色表在相机安装包里的路径；不是电影风格就返回 null。 */
    static String filmPng(String id) {
        return FILM_PNG_MAP.get(id);
    }

    /**
     * The X300 HAL applies video filters only up to 1080p 30 fps. The stock rules know that: choosing a filter switches 4K
     * to 1080p, and choosing 4K drops the filter. The forced flag tells them 4K is fine, which leaves a filter that does nothing.
     * Only the rules' own checks see the stock flag; whatever they write is announced with the forced flags back in place.
     * Looks coloured by the app ({@link AppLook}) work at any resolution, so they keep the forced answer.
     */
    private static void keepStockResolutionRule(ClassLoader cl) throws Exception {
        final String rules = CAM + "setting.rule.states.";
        final XC_MethodHook write = new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                if (StockRoute.hides(StockRoute.RULE)) StockRoute.suspend();
                else StockRoute.enter(0);
            }
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                StockRoute.leave();
                if (!Trace.filing() || !Boolean.TRUE.equals(p.getResult())) return;
                String key = String.valueOf(XposedHelpers.callMethod(p.thisObject, "getKey"));
                if (AppLook.KEY.equals(key) || LIMITED_KEYS.contains(key)) {
                    Trace.i("rule: " + p.method.getName() + " " + key + " = " + p.args[0]);
                }
            }
        };
        Class<?> pref = Class.forName(CAM + "setting.preference.ListPreference", false, cl);
        XposedBridge.hookMethod(findMethod(pref, "setValue", String.class, boolean.class), write);
        XposedBridge.hookMethod(findMethod(pref, "setOverrideValue", String.class, boolean.class), write);

        Class<?>[] args = {String.class, int.class, boolean.class, boolean.class};
        for (String name : new String[]{"VideoBackQualityRuleState", "VideoFrontQualityRuleState", "MovieLutRuleState"}) {
            // The filter's own rule needs the stock answer only when the resolution was what changed.
            final boolean onlyResolution = name.startsWith("MovieLut");
            XposedBridge.hookMethod(findMethod(Class.forName(rules + name, false, cl), "changeState", args), new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    boolean stock = !onlyResolution || "pref_video_quality_back_key_value".equals(p.args[0])
                            || "pref_video_quality_front_key_value".equals(p.args[0]);
                    if (stock && AppLook.assetOf(chosen(p.thisObject)) != null) stock = false;
                    StockRoute.enter(stock ? StockRoute.VIDEO_STYLE | StockRoute.RULE : 0);
                }
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    StockRoute.leave();
                }
            });
        }
        letResolutionWin(cl);
    }

    /**
     * 开着原厂滤镜时选 4K 或 60 帧，原厂会关掉滤镜并切过去；强制开关让别的规则插手，结果滤镜关了、分辨率却没变，要点第二次。
     * 所以这种情况下整轮规则都按原厂走，直到把结果告诉界面。
     */
    private static void letResolutionWin(ClassLoader cl) throws Exception {
        Class<?> manager = Class.forName(CAM + "setting.rule.SettingRuleManager", false, cl);
        Class<?> state = Class.forName(CAM + "setting.rule.RuleStateBase", false, cl);
        final Method key = state.getMethod("getKey");
        XposedBridge.hookMethod(manager.getDeclaredMethod("triggerStateChange", state), new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                boolean stock = StockRoute.hides(StockRoute.WHOLE_RUN);
                try {
                    if (!stock) stock = LIMITED_KEYS.contains((String) key.invoke(p.args[0])) && driverLook(chosen(p.args[0]));
                } catch (Throwable t) {
                    Trace.w("film: rule key unreadable: " + t);
                }
                StockRoute.enter(stock ? StockRoute.WHOLE_RUN | StockRoute.VIDEO_STYLE | StockRoute.RULE : 0);
            }
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                StockRoute.leave();
            }
        });
        XposedBridge.hookMethod(Class.forName(CAM + "setting.SettingManager", false, cl)
                .getDeclaredMethod("onSettingsChange", String.class, List.class), new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                StockRoute.outside();
            }
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                StockRoute.leave();
            }
        });
    }

    /** 由驱动上色、因此受 1080p 30 帧限制的滤镜。 */
    static boolean driverLook(String id) {
        return id != null && !"none".equals(id) && !"stylecolor_vivid".equals(id) && AppLook.assetOf(id) == null;
    }

    private static String chosen(Object rule) {
        try {
            return AppLook.selected(XposedHelpers.callMethod(XposedHelpers.getObjectField(rule, "mTriggerListener"), "getSetting"));
        } catch (Throwable t) {
            return null;
        }
    }

    private static void keepStockColourRoute(ClassLoader cl) throws Exception {
        final Class<?> entity = Class.forName(CAM + "entity.MovieLutDataEntity", false, cl);
        final Field idField = entity.getField("id");
        final Class<?> lutDb = Class.forName(CAM + "featureconfig.configuration.database.MovieLutDateBase", false, cl);
        final Class<?> filter = Class.forName(CAM + "additionnew.filter.FilterAddition", false, cl);
        final Class<?> multi = Class.forName(CAM + "additionnew.movielut.MultiStyleLutAddition", false, cl);

        StockRoute.wrap(cl, filter.getName(), StockRoute.VIDEO_STYLE | StockRoute.MERGE_FILM,
                "configSessionParam", "configPreviewParam", "onSettingChanged", "updateFilterRender",
                "updateMovieLutRequest", "setMovieLutRenderRequest", "isPassMultiStyleRoute",
                "isSupportVideoMovieLutRequest", "needUpdateMovieLutRequest", "getMovieLutParam");
        // These also ask isFilmWatermarkOn(), which needs the merged-film flag, so only the style flag is hidden.
        StockRoute.wrap(cl, CAM + "additionnew.beauty.BeautyAddition", StockRoute.VIDEO_STYLE,
                "configSessionParam", "configPreviewParam");
        StockRoute.wrap(cl, CAM + "additionnew.twopass.TwoPassAddition", StockRoute.VIDEO_STYLE, "isNeedOpenTwoPass");
        StockRoute.wrap(cl, "xa.l", StockRoute.VIDEO_STYLE, "t");
        // The switch word sent with every preview frame. With the forced flags it says "colours come through shared memory",
        // and the HAL then ignores the filter index above. B4 picks the night frame rate from the same two flags.
        StockRoute.wrap(cl, "xa.l", StockRoute.VIDEO_STYLE | StockRoute.MERGE_FILM, "J4", "B4");
        StockRoute.wrap(cl, "x9.w", StockRoute.VIDEO_STYLE, "K0");
        try {
            keepStockResolutionRule(cl);
        } catch (Throwable t) {
            Trace.w("film: resolution rule unchanged: " + t);
        }

        // Imported .cube styles have no HAL index; they stay on the shared-memory route.
        XposedBridge.hookMethod(findMethod(filter, "needUpdateMovieLutRequest", entity), new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) throws Throwable {
                if (p.args[0] != null && isImported(lutDb, (String) idField.get(p.args[0]))) p.setResult(Boolean.FALSE);
            }
        });
        final Method current = findMethod(multi, "getMovieLutDataEntity");
        Class<?> preview = Class.forName(CAM + "cameradevice.api.param.PreviewParam", false, cl);
        XposedBridge.hookMethod(findMethod(multi, "updateMovieLutRequest", preview), new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) throws Throwable {
                Object style = current.invoke(p.thisObject);
                if (style == null || !isImported(lutDb, (String) idField.get(style))) p.setResult(null);
            }
        });
        XposedBridge.hookMethod(findMethod(multi, "updateFilmModePreviewParam", preview), new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                p.setResult(null);
            }
        });
        XposedBridge.hookMethod(findMethod(multi, "getVideoMovieLutPreviewParam", entity), new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (p.hasThrowable() || !(p.getResult() instanceof int[])) return;
                int[] lut = (int[]) p.getResult();
                if (lut.length < 3 || lut[0] == 0) return;
                if (lut[1] == 0) lut[1] = 100;
                if (lut[2] == 0) lut[2] = 100;
            }
        });
        Trace.i("film: X300 colour route kept");
    }

    private static boolean isImported(Class<?> lutDb, String id) throws Exception {
        Field field = lutDb.getDeclaredField("import_movie_lut_names_string_import");
        field.setAccessible(true);
        Object names = field.get(null);
        return names instanceof List && ((List<?>) names).contains(id);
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
                Trace.w("film: unexpected LUT PNG " + asset);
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
            Trace.i("film: synthesized 33^3 LUT from " + asset + " id=" + id + " bytes=" + bytes.length);
            return bytes;
        } catch (Throwable t) {
            Trace.w("film: load PNG LUT failed " + asset + ": " + t);
            return null;
        } finally {
            if (bmp != null) bmp.recycle();
        }
    }

    public static synchronized void install(final ClassLoader cl) {
        if (installed) return;
        forceTrue(cl, "isSupportMultiStyleMergeFilm", StockRoute.MERGE_FILM);
        forceTrue(cl, "isSupportVideoMultiStyle", StockRoute.VIDEO_STYLE);
        forceTrue(cl, "isSupportFilmWatermark");
        forceTrue(cl, "isSupportVideo24Fps");
        try {
            keepStockColourRoute(cl);
        } catch (Throwable t) {
            Trace.w("film: colour route unchanged: " + t);
        }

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
                    Context ctx = AppLook.appContext(cl);
                    if (ctx == null) return;
                    byte[] bytes = loadFilmLut33(ctx, id);
                    if (bytes == null) return;
                    try {
                        Object lutData = createShm.invoke(null, bytes, bytes.length);
                        if (lutData != null) {
                            p.setResult(lutData);
                            Trace.i("film: getFilmLutFdParams fallback id=" + id + " dolby=" + p.args[1]);
                        }
                    } catch (Throwable t) {
                        Trace.w("film: createSharedMemory failed: " + t);
                    }
                }
            });

            Method setFilm = mgrCls.getDeclaredMethod("setFilmLutData", camCtlCls, String.class, boolean.class);
            setFilm.setAccessible(true);
            XposedBridge.hookMethod(setFilm, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    Trace.i("film setFilmLutData id=" + p.args[1] + " dolby=" + p.args[2]
                            + " ok=" + p.getResult() + (p.hasThrowable() ? " err=" + p.getThrowable() : ""));
                }
            });
            installed = true;
            Trace.i("film style hooks installed (MultiStyleMergeFilm)");
        } catch (Throwable t) {
            Trace.w("film style install failed: " + t);
        }
    }
}
