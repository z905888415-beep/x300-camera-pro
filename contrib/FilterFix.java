package io.github.z905888415_beep.x300camerapro;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.Log;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/** PD2509 / VivoCamera 16.3.2.62. Never mutate the shared FilterDataBase. */
public final class FilterFix {
    private static final String TAG = "X300Fix";
    private static final String CAM = "com.android.camera.";
    private static final String KEY = "pref_camera_filter_key";

    // Style-color / tone items added before divider (Ultra/X300s/X500)
    private static final String[] ULTRA_BASIC = {
        "warm_light", "cold_shadow", "sunny", "stylecolor_new_zeiss_nature"
    };
    // Cinema / film / B&W items added after divider in photo & advanced.
    // layer_black is left out: selecting it makes the X300 camera fail to open.
    private static final String[] ULTRA_FILMS = {
        "classicmovie", "modern", "muted", "vibrant",
        "american_movies", "france_movies", "japanese_movies", "silent",
        "classic_film", "retro_film", "high_contrast_black_white"
    };
    // Additional hidden city / travel / classic filters already bundled in X300 APK
    private static final String[] CLASSIC_PACK = {
        "blackgold_city", "cyberpunk", "kamakura_story", "provence",
        "old_dream", "whispers_of_autumn", "withequanimity", "morocco",
        "shinjuku", "clearsky", "moonlight", "cedar", "asakusa",
        "smalltown", "blackcurrant", "bubble", "greenland", "feeling", "rosa"
    };

    private static final Set<String> TRACED_IDS = new HashSet<>();
    private static final ThreadLocal<String> scopedMode = new ThreadLocal<>();
    private static final ThreadLocal<String> renderId = new ThreadLocal<>();
    private static volatile String lastRequest, lastPreview;
    private static boolean installed;

    private FilterFix() {}

    private static Class<?> load(ClassLoader cl, String suffix) throws ClassNotFoundException {
        return Class.forName(CAM + suffix, false, cl);
    }

    private static boolean valid(Context ctx, Class<?> arrays, String id) {
        try {
            int res = arrays.getField("cfg_filter_" + id).getInt(null);
            TypedArray a = ctx.getResources().obtainTypedArray(res);
            try {
                return a.length() >= 6 && a.getString(0) != null
                        && a.getString(2) != null && a.getString(2).contains("filterValue")
                        && a.getResourceId(3, 0) != 0;
            } finally {
                a.recycle();
            }
        } catch (Throwable e) {
            Log.i(TAG, "filter skip missing " + id + ": " + e.getClass().getSimpleName());
            return false;
        }
    }

    private static boolean target(String mode) {
        return "photo".equals(mode) || "advanced".equals(mode) || "humanities".equals(mode);
    }

    private static void report(String stage, String mode, Object result) {
        if (!(result instanceof List)) return;
        try {
            List<?> rows = (List<?>) result;
            List<String> hits = new ArrayList<>();
            for (Object row : rows) {
                if (row == null) continue;
                String id = (String) row.getClass().getField("id").get(row);
                if (TRACED_IDS.contains(id)) {
                    hits.add(id + "=" + row.getClass().getField("name").get(row));
                }
            }
            Log.i(TAG, "filter " + stage + " mode=" + mode + " rows=" + rows.size() + " present=" + hits.size());
        } catch (Throwable e) {
            Log.i(TAG, "filter report: " + e);
        }
    }

    private static void traceRender(ClassLoader cl) {
        try {
            Class<?> entity = load(cl, "additionnew.api.filter.FilterDataEntity");
            final Field idField = entity.getField("id");
            XposedBridge.hookMethod(load(cl, "additionnew.filter.FilterAddition").getDeclaredMethod(
                    "setFilterRenderRequest", boolean.class, entity,
                    load(cl, "additionnew.filter.FilterAddition$StyleFilterRenderMode")), new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    renderId.remove();
                    try {
                        String id = p.args[1] == null ? null : (String) idField.get(p.args[1]);
                        if (id != null && TRACED_IDS.contains(id)) {
                            renderId.set(id);
                            if (!id.equals(lastRequest)) {
                                lastRequest = id;
                                Log.i(TAG, "filter render-request id=" + id + " source=" + p.args[2]);
                            }
                        } else {
                            lastRequest = null;
                            lastPreview = null;
                        }
                    } catch (Throwable ignored) {}
                }
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    renderId.remove();
                }
            });
            Class<?> type = load(cl, "constant.glrender.RenderRequestType");
            XposedBridge.hookMethod(Class.forName("m7.q", false, cl).getDeclaredMethod(
                    "g", type, Object[].class), new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    String id = renderId.get();
                    if (id == null || id.equals(lastPreview) || p.hasThrowable()) return;
                    if (!(p.args[0] instanceof Enum) || !"PREVIEW_FILTER_RENDER_REQUEST".equals(
                            ((Enum<?>) p.args[0]).name()) || !(p.args[1] instanceof Object[])) return;
                    Object[] args = (Object[]) p.args[1];
                    if (args.length < 2 || !(args[0] instanceof String) || !(args[1] instanceof Float)) return;
                    lastPreview = id;
                    Log.i(TAG, "filter preview-actor id=" + id + " filterValue=" + args[0] + " level=" + args[1]);
                }
            });
        } catch (Throwable e) {
            Log.i(TAG, "filter render diagnostic unavailable: " + e);
        }
    }

    @SuppressWarnings("unchecked")
    public static synchronized void install(final ClassLoader cl, final boolean ultraPack, final boolean classicPack) {
        if (installed || (!ultraPack && !classicPack)) return;
        TRACED_IDS.clear();
        if (ultraPack) {
            for (String s : ULTRA_BASIC) TRACED_IDS.add(s);
            for (String s : ULTRA_FILMS) TRACED_IDS.add(s);
            TRACED_IDS.add("humanity_gelatin_silver");
        }
        if (classicPack) {
            for (String s : CLASSIC_PACK) TRACED_IDS.add(s);
        }
        try {
            final Class<?> module = load(cl, "setting.CameraModuleIdInfo");
            final Class<?> lens = load(cl, "setting.CameraIdInfo");
            final Method moduleId = module.getMethod("getModuleId");
            final Method isFront = lens.getMethod("isFront");
            final Class<?> pref = load(cl, "setting.preference.UIListPreference");
            final Method key = pref.getMethod("getKey");
            final Field context = load(cl, "setting.preference.ListPreference").getDeclaredField("mContext");
            context.setAccessible(true);
            final Class<?> arrays = load(cl, "additionnew.R$array");
            final Class<?> db = load(cl, "featureconfig.configuration.database.FilterDataBase");
            final Field hiRes = db.getField("high_resolution_names_string_X300_ricoh");
            Method reset = load(cl, "setting.SettingSupportManager").getDeclaredMethod(
                    "resetFilters", Map.class, module, lens);
            Method init = pref.getDeclaredMethod("initPreferenceData", List.class);

            XposedBridge.hookMethod(reset, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    scopedMode.remove();
                    try {
                        String mode = (String) moduleId.invoke(p.args[1]);
                        if (target(mode) && Boolean.FALSE.equals(isFront.invoke(p.args[2]))) scopedMode.set(mode);
                    } catch (Throwable e) { Log.i(TAG, "filter scope: " + e); }
                }
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    scopedMode.remove();
                }
            });

            XposedBridge.hookMethod(init, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    String mode = scopedMode.get();
                    if (mode == null || !(p.args[0] instanceof List)) return;
                    try {
                        if (!KEY.equals(key.invoke(p.thisObject)) || p.args[0] == hiRes.get(null)) return;
                        List<String> original = (List<String>) p.args[0];
                        if (!original.contains("ricoh_gr") || !original.contains("stylecolor_film")) return;
                        Context ctx = (Context) context.get(p.thisObject);
                        List<String> out = new ArrayList<>(original);
                        int split = out.indexOf("divider");
                        if (split < 0) split = out.size();
                        if (ultraPack) {
                            for (String id : ULTRA_BASIC) {
                                if (!out.contains(id) && valid(ctx, arrays, id)) out.add(split++, id);
                            }
                        }
                        List<String> styles = new ArrayList<>();
                        if ("humanities".equals(mode)) {
                            if (ultraPack) styles.add("humanity_gelatin_silver");
                        } else {
                            if (ultraPack) {
                                for (String id : ULTRA_FILMS) styles.add(id);
                            }
                            if (classicPack) {
                                for (String id : CLASSIC_PACK) styles.add(id);
                            }
                        }
                        int cursor = split;
                        for (String id : styles) {
                            if (out.contains(id) || !valid(ctx, arrays, id)) continue;
                            if (cursor == split) {
                                if (out.size() == split) {
                                    if (!valid(ctx, arrays, "divider")) break;
                                    out.add("divider");
                                }
                                cursor++;
                            }
                            out.add(cursor++, id);
                        }
                        List<String> delta = new ArrayList<>(out);
                        delta.removeAll(original);
                        delta.remove("divider");
                        if (!delta.isEmpty()) p.args[0] = out;
                        Log.i(TAG, "filter input mode=" + mode + " before=" + original.size()
                                + " after=" + out.size() + " added=" + delta.size() + " " + delta);
                    } catch (Throwable e) { Log.i(TAG, "filter unchanged: " + e); }
                }
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    String mode = scopedMode.get();
                    if (mode == null) return;
                    try {
                        if (KEY.equals(key.invoke(p.thisObject))) report("preference", mode, p.getResult());
                    } catch (Throwable e) { Log.i(TAG, "filter preference: " + e); }
                }
            });

            installed = true;
            Log.i(TAG, "filter hooks installed ultra=" + ultraPack + " classic=" + classicPack);
        } catch (Throwable e) {
            Log.i(TAG, "filter install failed: " + e);
            return;
        }
        try {
            XposedBridge.hookMethod(load(cl, "additionnew.filter.FilterAdapter").getDeclaredConstructor(
                    List.class, Supplier.class, int.class, boolean.class, String.class, boolean.class),
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            String mode = (String) p.args[4];
                            if (target(mode) && Boolean.FALSE.equals(p.args[5])) report("adapter", mode, p.args[0]);
                        }
                    });
        } catch (Throwable e) {
            Log.i(TAG, "filter adapter diagnostic unavailable: " + e);
        }
        traceRender(cl);
    }
}
