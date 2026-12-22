package io.github.z905888415_beep.x300camerapro;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 录像滤镜里由相机 App 上色的那些。
 *
 * X300 的驱动只认原厂那几款录像滤镜（冷白、负片、正片、清透蓝调、西柚、晚风、马卡龙、优格），
 * 其余编号一律不理，不管分辨率多少。颜色表本身都在相机安装包里，所以这里换一条路：
 * 预览交给相机自带的 VICameraLUTNode，录像由 {@link LookPainter} 在画面送进编码器之前上色，两边用同一张表。
 */
final class AppLook {
    static final String KEY = "pref_camera_movie_lut_key";
    private static final String CAM = "com.android.camera.";
    /** 预览渲染器按滤镜编号找颜色表；带这个前缀的编号后面直接跟表的路径。 */
    private static final String PREFIX = "x300:";
    private static final int FASTEST = 60;

    /** 当前应由 App 上色的滤镜；没有就是 null。录像渲染线程每帧读它。 */
    static volatile AppLook now;
    private static ClassLoader loader;
    private static boolean installed;
    private static boolean onScreen;

    final String id, asset;
    /** 0..1 */
    final float level;

    private AppLook(String id, String asset, float level) {
        this.id = id;
        this.asset = asset;
        this.level = level;
    }

    @Override
    public String toString() {
        return id + "@" + Math.round(level * 100) + " " + asset;
    }

    /** 这款滤镜的颜色表；驱动自己会上色的和未知的返回 null。 */
    static String assetOf(String id) {
        if (id == null) return null;
        String film = FilmStyleFix.filmPng(id);
        return film != null ? film : VideoStyleFix.stylePng(id);
    }

    /** 从设置里读出录像模式当前该由 App 上色的滤镜。HDR、Log 和高于 60 帧时不处理。 */
    static AppLook current(Object settings) {
        // Called from places that hide the forced flags; the settings behind this need them back.
        StockRoute.suspend();
        try {
            if (!"video".equals(call(call(settings, "getCurrentModuleId"), "getModuleId"))) return null;
            String id = selected(settings);
            String asset = assetOf(id);
            if (asset == null) return null;
            Object depend = call(settings, "getDependManager");
            for (String other : new String[]{"isDolbyHdrOpen", "isHdrTenPlusOpen", "isVideoLogModeOn", "isVideoDoubleVisionOn"}) {
                if (Boolean.TRUE.equals(call(depend, other))) return null;
            }
            if (framesPerSecond(settings) > FASTEST) return null;
            Object entity = call(call(settings, "findCameraPreferenceFromKey", KEY), "getPreferenceDataByID", id);
            int level = 100;
            if (entity != null) {
                Object extra = entity.getClass().getField("extra").get(entity);
                level = extra.getClass().getField("currentLevel").getInt(extra);
            }
            // Film styles have no strength of their own unless the user set one.
            if (level <= 0 && id.startsWith("film_style_")) level = 100;
            return new AppLook(id, asset, Math.max(0, Math.min(100, level)) / 100f);
        } catch (Throwable t) {
            Trace.w("look: not readable: " + t);
            return null;
        } finally {
            StockRoute.leave();
        }
    }

    static String selected(Object settings) {
        Object id = call(settings, "getSettingValueFromKey", KEY, new Class<?>[0]);
        return id instanceof String ? (String) id : null;
    }

    private static int framesPerSecond(Object settings) {
        try {
            return Integer.parseInt(String.valueOf(
                    call(settings, "getSettingValueFromKey", "pref_video_frame_rate_key_value", new Class<?>[0])).trim());
        } catch (NumberFormatException e) {
            return 30;
        }
    }

    private static Object call(Object target, String name, Object... args) {
        return XposedHelpers.callMethod(target, name, args);
    }

    static Context appContext(ClassLoader cl) {
        try {
            Class<?> holder = Class.forName(CAM + "globalclass.AndroidContext", false, cl);
            return (Context) holder.getMethod("get").invoke(holder.getMethod("instance").invoke(null));
        } catch (Throwable t) {
            return null;
        }
    }

    /** 1024x32 的颜色表，用完由调用者回收。 */
    Bitmap strip() {
        Context context = appContext(loader);
        if (context == null) return null;
        try (InputStream in = context.getAssets().open(asset)) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap strip = BitmapFactory.decodeStream(in, null, options);
            if (strip == null || (strip.getWidth() == 1024 && strip.getHeight() == 32)) return strip;
            strip.recycle();
        } catch (Throwable t) {
            Trace.w("look: " + asset + ": " + t);
        }
        return null;
    }

    static synchronized void install(ClassLoader cl) {
        if (installed) return;
        loader = cl;
        try {
            final Class<?> filter = Class.forName(CAM + "additionnew.filter.FilterAddition", false, cl);
            final Class<?> entity = Class.forName(CAM + "entity.MovieLutDataEntity", false, cl);
            final Class<?> table = Class.forName("w7.a", false, cl);
            final Constructor<?> newTable = table.getDeclaredConstructor(String.class, String.class, String.class, String.class, boolean.class);
            newTable.setAccessible(true);
            final Class<?> requests = Class.forName(CAM + "constant.glrender.RenderRequestType", false, cl);
            final Object request = requests.getField("PREVIEW_FILTER_RENDER_REQUEST").get(null);
            final Method ask = Class.forName(CAM + "glrender.api.IRenderController", false, cl)
                    .getMethod("setPreviewRenderRequest", requests, Object[].class);
            final Field settings = field(filter, "mSettingManager"), render = field(filter, "mRenderController");
            final Field idField = entity.getField("id");
            // Checked here so a changed camera build leaves everything stock instead of half working.
            Method lookup = Class.forName("w7.c", false, cl).getDeclaredMethod("a", Context.class, String.class, boolean.class);
            Method update = filter.getDeclaredMethod("updateMovieLutRequest", entity);
            Method redraw = filter.getDeclaredMethod("updateFilterRender");
            Method param = filter.getDeclaredMethod("getMovieLutParam", entity);

            XposedBridge.hookMethod(lookup, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) throws Throwable {
                    String id = (String) p.args[1];
                    if (id == null || !id.startsWith(PREFIX)) return;
                    String asset = id.substring(PREFIX.length());
                    // A fresh object every time: the renderer skips the table when it gets the same one twice.
                    p.setResult(newTable.newInstance("x300_look", asset, null, null, false));
                }
            });
            XC_MethodHook refresh = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        show(settings.get(p.thisObject), render.get(p.thisObject), ask, request);
                    } catch (Throwable t) {
                        Trace.w("look: preview unchanged: " + t);
                    }
                }
            };
            XposedBridge.hookMethod(update, refresh);
            XposedBridge.hookMethod(redraw, refresh);
            // The driver has no table for these numbers; tell it "no filter" so nothing can ever be applied twice.
            XposedBridge.hookMethod(param, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) throws Throwable {
                    if (p.hasThrowable() || p.args[0] == null || !(p.getResult() instanceof int[])) return;
                    int[] lut = (int[]) p.getResult();
                    String id = (String) idField.get(p.args[0]);
                    if (assetOf(id) != null) lut[0] = 0;
                    if (Trace.filing()) Trace.i("look: driver gets " + id + " " + Arrays.toString(lut));
                }
            });
            keepOnPreview(cl, requests);
            followSettings(cl, filter, settings, render, ask, request);
            restartWhenNeeded(cl);
            installed = true;
            Trace.i("look: ready");
        } catch (Throwable t) {
            Trace.w("look: unavailable: " + t);
        }
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
                // Declared further up.
            }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }

    private static synchronized void show(Object settings, Object render, Method ask, Object request) throws Exception {
        boolean video = "video".equals(call(call(settings, "getCurrentModuleId"), "getModuleId"));
        AppLook look = video ? current(settings) : null;
        AppLook before = now;
        now = look;
        if (look != null) {
            ask.invoke(render, request, new Object[]{PREFIX + look.asset, look.level});
        } else if (onScreen && video) {
            ask.invoke(render, request, new Object[]{"0", 0f});
        }
        // Leaving video mode builds a new render session, which starts without any table.
        onScreen = look != null;
        if (look == null ? before != null : before == null || !look.toString().equals(before.toString())) {
            Trace.i("look: " + (look == null ? "off" : look));
        }
    }

    /**
     * 相机每次建立拍摄会话都会再发一次"普通预览"，把滤镜那次请求盖掉；电影风格每选一次就重建会话，所以预览一直没有颜色。
     * 这里不和它抢先后：不管谁要求重画，只要当前该由 App 上色，就换成带颜色表的那种预览。
     */
    private static void keepOnPreview(ClassLoader cl, Class<?> requests) throws Exception {
        final Map<Object, Object> coloured = new HashMap<>();
        coloured.put(requests.getField("PREVIEW_NORMAL_RENDER_REQUEST").get(null),
                requests.getField("PREVIEW_FILTER_RENDER_REQUEST").get(null));
        coloured.put(requests.getField("PREVIEW_EFFECT_ADJUSTER_RENDER_REQUEST").get(null),
                requests.getField("PREVIEW_EFFECT_ALL_RENDER_REQUEST").get(null));
        Class<?> builder = Class.forName("o7.v", false, cl), core = Class.forName("l7.l", false, cl);
        Class<?> rb = Class.forName("com.vivo.viengine.session.RenderRequestBuilder", false, cl);
        final Field coreField = field(builder, "b");
        final Method settings = core.getMethod("m0"), values = core.getMethod("i0");
        Class<?> state = values.getReturnType();
        final Field table = field(state, "n");
        final Method setTable = state.getMethod("j4", String.class), setLevel = state.getMethod("h4", float.class);
        final ThreadLocal<Object[]> frame = new ThreadLocal<>();
        XC_MethodHook hook = new XC_MethodHook() {
            private String last;
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                Object builderObj = p.args[0];
                String methodName = p.method == null ? null : p.method.getName();
                if (builderObj != null) {
                    Object[] cached = frame.get();
                    if (cached != null && cached[0] == builderObj) {
                        if (cached[1] != null) p.args[1] = cached[1];
                        if ("i".equals(methodName)) frame.remove();
                        return;
                    }
                }
                Object wanted = coloured.get(p.args[1]);
                if (wanted == null && !coloured.containsValue(p.args[1])) {
                    if (builderObj != null) {
                        if ("i".equals(methodName)) frame.remove();
                        else frame.set(new Object[]{builderObj, null});
                    }
                    return;
                }
                try {
                    Object engine = coreField.get(p.thisObject), manager = settings.invoke(engine);
                    if (manager == null) return;
                    Object current = values.invoke(engine);
                    AppLook look = current(manager);
                    if (look != null) {
                        setTable.invoke(current, PREFIX + look.asset);
                        setLevel.invoke(current, look.level);
                        if (wanted != null) p.args[1] = wanted;
                    } else if (String.valueOf(table.get(current)).startsWith(PREFIX)) {
                        setTable.invoke(current, "0");
                    }
                    if (builderObj != null) {
                        if ("i".equals(methodName)) frame.remove();
                        else frame.set(new Object[]{builderObj, p.args[1]});
                    }
                    if ("h".equals(methodName)) {
                        String line = "look: preview " + p.args[1] + (wanted != null && look != null ? " (was plain) " : " ") + look;
                        if (!line.equals(last)) {
                            last = line;
                            Trace.i(line);
                        }
                    }
                } catch (Throwable t) {
                    if (builderObj != null) frame.remove();
                    Trace.w("look: preview left as asked", t);
                }
            }
        };
        for (String n : new String[]{"h", "g", "i"}) {
            XposedBridge.hookMethod(builder.getDeclaredMethod(n, rb, requests), hook);
        }
    }

    /** 换了滤镜或强度，但相机自己没有因此重画预览时补一次。 */
    private static void followSettings(ClassLoader cl, Class<?> filter, final Field settings, final Field render,
                                       final Method ask, final Object request) throws Exception {
        Class<?> list = Class.forName(CAM + "setting.api.PreferenceList", false, cl);
        final Method has = list.getMethod("isSupport", String.class);
        XposedBridge.hookMethod(filter.getDeclaredMethod("onSettingChanged", list), new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                try {
                    boolean ours = false;
                    for (String key : new String[]{KEY, "pref_camera_movie_lut_intensities_key", "pref_movie_lut_film_mode"}) {
                        ours |= Boolean.TRUE.equals(has.invoke(p.args[0], key));
                    }
                    if (!ours) return;
                    AppLook look = current(settings.get(p.thisObject)), shown = now;
                    if (String.valueOf(look).equals(String.valueOf(shown))) return;
                    show(settings.get(p.thisObject), render.get(p.thisObject), ask, request);
                } catch (Throwable t) {
                    Trace.w("look: change not shown", t);
                }
            }
        });
    }

    /**
     * 录像画面要先经过上色引擎，而引擎只能在建立拍摄会话时接进去。
     * 从原厂滤镜或"鲜明"换到 App 上色的滤镜时，如果引擎还没接上，就让相机按它换分辨率时的流程重建一次会话。
     * 反过来换到原厂滤镜时也重建：旧会话是按"驱动不上色"建的，录像那一路可能一直没有颜色。
     */
    private static void restartWhenNeeded(ClassLoader cl) throws Exception {
        Class<?> type = Class.forName(CAM + "setting.SettingBusinessProcessor", false, cl);
        Class<?> item = Class.forName(CAM + "setting.SettingBusinessProcessor$CameraAndModuleItem", false, cl);
        XposedBridge.hookMethod(type.getDeclaredMethod("checkChangeSession", List.class, item), new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (Trace.filing()) Trace.i("look: settings " + p.args[0] + " rebuild=" + p.getResult());
                if (p.hasThrowable() || !Boolean.FALSE.equals(p.getResult())) return;
                if (!(p.args[0] instanceof List) || !((List<?>) p.args[0]).contains(KEY)) return;
                try {
                    Object settings = call(p.thisObject, "setting");
                    boolean toApp = FilmWatermarkFix.canConnect() && current(settings) != null;
                    boolean toDriver = !toApp && FilmWatermarkFix.connected() && FilmStyleFix.driverLook(selected(settings));
                    if (!toApp && !toDriver) return;
                    p.setResult(true);
                    Trace.i("look: rebuilding the session, colour now comes from the " + (toApp ? "app" : "driver"));
                } catch (Throwable t) {
                    Trace.w("look: session unchanged: " + t);
                }
            }
        });
    }
}
