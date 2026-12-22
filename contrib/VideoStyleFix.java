package io.github.z905888415_beep.x300camerapro;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.Log;
import android.view.ViewGroup;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.json.JSONObject;

/** PD2509 16.3.2.62. Extend rear Video / Movie Portrait MovieLutDao requests with all 22 local movielut PNGs. */
public final class VideoStyleFix {
    private static final String CAM = "com.android.camera.";
    private static final String KEY = "pref_camera_movie_lut_key";
    private static final String TAG = "X300Fix";
    private static final ThreadLocal<String> SCOPE = new ThreadLocal<>();

    // {id, exact movieValue, base PNG in assets/movielut/, skin PNG in assets/movielut/}
    private static final String[][] STYLES = {
        {"5207", "402", "new_movie_lut_5207", "new_movie_lut_5207"},
        {"5219", "401", "new_movie_lut_5219", "new_movie_lut_5219"},
        {"stylecolor_new_zeiss_nature", "197", "new_movie_lut_new_zeiss_nature", "new_movie_lut_new_zeiss_nature_skin"},
        {"stylecolor_zeiss_nature", "195", "new_filter_zeiss_nature", "new_filter_zeiss_nature"},
        {"stylecolor_film", "194", "new_filter_stylecolor_film", "new_filter_stylecolor_film"},
        {"stylecolor_black_and_white", "193", "new_filter_black_and_white", "new_filter_black_and_white"},
        {"classicmovie", "159", "new_filter_classicmovie", "new_filter_classicmovie_skin"},
        {"ricoh_gr", "198", "new_filter_ricoh_gr", "new_filter_ricoh_gr_skin"},
        {"fushi_cc", "196", "new_filter_fushi_cc", "new_filter_fushi_cc_skin"},
        {"modern_film", "403", "new_movie_lut_modern_film", "new_movie_lut_modern_film_skin"},
        {"sunny_day", "404", "new_movie_lut_sunny_day", "new_movie_lut_sunny_day_skin"},
        {"cold_silver_salt", "408", "new_movie_lut_cold_silver_salt", "new_movie_lut_cold_silver_salt_skin"},
        {"daylight_film", "409", "new_movie_lut_daylight_film", "new_movie_lut_daylight_film_skin"},
        {"natural_portrait", "179", "new_filter_natural_portrait", "new_filter_natural_portrait_skin"},
        {"warm_time", "181", "new_filter_warm_time", "new_filter_warm_time_skin"},
        {"summer_sea_breeze", "175", "new_filter_summer_sea", "new_filter_summer_sea_skin"},
        {"retro_color", "173", "new_filter_black_mist", "new_filter_black_mist_skin"},
        {"harbor_wind_night", "177", "new_filter_hk_night", "new_filter_hk_night_skin"},
        {"blackgold_city", "163", "new_filter_blackgold_city", "new_filter_blackgold_city_skin"},
        {"cyberpunk", "167", "new_filter_cyberpunk", "new_filter_cyberpunk_skin"},
        {"provence", "165", "new_filter_provence", "new_filter_provence_skin"},
        {"withequanimity", "157", "new_filter_withequanimity", "new_filter_withequanimity_skin"}
    };

    // Film Style already lists these looks under its own ids, so adding them again would only duplicate rows.
    private static final String[][] FILM_TWINS = {
        {"film_style_classic", "classicmovie"},
        {"film_style_modern", "modern_film"},
        {"film_style_sunny_day", "sunny_day"},
        {"film_style_afterglow", "5207"}
    };

    /** 某款滤镜的颜色表在相机安装包里的路径；不是这 22 款就返回 null。 */
    static String stylePng(String id) {
        for (String[] style : STYLES) {
            if (style[0].equals(id)) return "movielut/" + style[2] + ".png";
        }
        return null;
    }

    private static boolean hasFilmTwin(List<String> base, String id) {
        for (String[] twin : FILM_TWINS) {
            if (twin[1].equals(id)) return base.contains(twin[0]);
        }
        return false;
    }

    private static volatile List<String> checked;
    private static volatile int lastValue = -1;
    private static boolean installed;

    private VideoStyleFix() {}

    private static Class<?> cls(ClassLoader cl, String suffix) throws ClassNotFoundException {
        return Class.forName(CAM + suffix, false, cl);
    }

    private static boolean png(Context c, String name) {
        try (InputStream s = c.getAssets().open("movielut/" + name + ".png")) {
            return s.read() == 137 && s.read() == 80 && s.read() == 78 && s.read() == 71;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static synchronized List<String> checkedStyles(Context c, Class<?> arrays) {
        if (checked != null) return checked;
        List<String> good = new ArrayList<>();
        for (String[] style : STYLES) {
            try {
                int res = arrays.getField("cfg_movielut_" + style[0]).getInt(null);
                TypedArray a = c.getResources().obtainTypedArray(res);
                try {
                    if (a.length() < 7 || a.getString(0) == null || a.getResourceId(5, 0) == 0
                            || new JSONObject(a.getString(2)).optInt("movieValue", -1) != Integer.parseInt(style[1])) {
                        continue;
                    }
                    if (png(c, style[2]) && png(c, style[3])) good.add(style[0]);
                } finally {
                    a.recycle();
                }
            } catch (Throwable e) {
                Log.i(TAG, "movie LUT skipped " + style[0] + ": " + e.getClass().getSimpleName());
            }
        }
        checked = good;
        Log.i(TAG, "movie LUT validated " + good.size() + "/" + STYLES.length + " styles");
        return good;
    }

    private static void report(String where, Object result) {
        if (!(result instanceof List) || checked == null) return;
        try {
            List<String> hits = new ArrayList<>();
            for (Object row : (List<?>) result) {
                if (row == null || !row.getClass().getName().equals(CAM + "entity.MovieLutDataEntity")) continue;
                Object id = row.getClass().getField("id").get(row);
                if (!checked.contains(id)) continue;
                Object extra = row.getClass().getField("extra").get(row);
                hits.add(id + "=" + row.getClass().getField("name").get(row) + "/"
                        + extra.getClass().getField("movieValue").get(extra));
            }
            Log.i(TAG, "movie LUT " + where + " rows=" + ((List<?>) result).size() + " hits=" + hits.size());
        } catch (Throwable e) {
            Log.i(TAG, "movie LUT item probe: " + e);
        }
    }

    private static void observe(ClassLoader cl) {
        try {
            Method ui = cls(cl, "additionnew.movielut.MovieLutRecyclerViewManager").getDeclaredMethod(
                    "init", ViewGroup.class, Context.class, List.class, int.class);
            XposedBridge.hookMethod(ui, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (!p.hasThrowable()) report("picker", p.args[2]);
                }
            });
        } catch (Throwable e) {
            Log.i(TAG, "movie LUT picker probe: " + e);
        }
        try {
            Method map = cls(cl, "additionnew.filter.MovieLutAddition")
                    .getDeclaredMethod("mapMovieLutParams", int[].class);
            XposedBridge.hookMethod(map, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.hasThrowable() || !(p.args[0] instanceof int[])) return;
                    int[] values = (int[]) p.args[0];
                    if (values.length < 3 || values[0] == lastValue) return;
                    lastValue = values[0];
                    Log.i(TAG, "movie LUT native params=" + Arrays.toString(values));
                }
            });
        } catch (Throwable e) {
            Log.i(TAG, "movie LUT params probe: " + e);
        }
    }

    public static synchronized void install(ClassLoader cl, boolean enabled) {
        if (installed || !enabled) return;
        try {
            Class<?> module = cls(cl, "setting.CameraModuleIdInfo");
            Class<?> lens = cls(cl, "setting.CameraIdInfo");
            final Method getId = module.getMethod("getModuleId");
            final Method front = lens.getMethod("isFront");
            final Class<?> arrays = cls(cl, "additionnew.R$array");
            Class<?> pref = cls(cl, "setting.preference.UIListPreference");
            final Field context = cls(cl, "setting.preference.ListPreference").getDeclaredField("mContext");
            context.setAccessible(true);
            final Method key = pref.getMethod("getKey");
            Method reset = cls(cl, "setting.SettingSupportManager").getDeclaredMethod("resetMovieLut", module, lens);
            Method init = pref.getDeclaredMethod("initPreferenceData", List.class);

            XposedBridge.hookMethod(reset, new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    SCOPE.remove();
                    try {
                        String id = (String) getId.invoke(p.args[0]);
                        if (("video".equals(id) || "movie_effect".equals(id))
                                && Boolean.FALSE.equals(front.invoke(p.args[1]))) {
                            SCOPE.set(id);
                        }
                    } catch (Throwable e) {
                        Log.i(TAG, "movie LUT scope: " + e);
                    }
                }
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    SCOPE.remove();
                }
            });

            XposedBridge.hookMethod(init, new XC_MethodHook() {
                @Override
                @SuppressWarnings("unchecked")
                protected void beforeHookedMethod(MethodHookParam p) {
                    String mode = SCOPE.get();
                    if (mode == null || !(p.args[0] instanceof List)) return;
                    try {
                        if (!KEY.equals(key.invoke(p.thisObject))) return;
                        List<String> base = (List<String>) p.args[0];
                        boolean isStandard = base.contains("cold_white") && base.contains("negative") && base.contains("positive");
                        if (!isStandard) return;
                        List<String> changed = new ArrayList<>(base);
                        int pos = changed.indexOf("add");
                        if (pos < 0) pos = changed.size();
                        for (String id : checkedStyles((Context) context.get(p.thisObject), arrays)) {
                            if (!changed.contains(id) && !hasFilmTwin(base, id)) changed.add(pos++, id);
                        }
                        if (changed.size() == base.size()) return;
                        p.args[0] = changed;
                        Log.i(TAG, "movie LUT request " + mode + " " + base.size() + " -> " + changed.size());
                    } catch (Throwable e) {
                        Log.i(TAG, "movie LUT unchanged: " + e);
                    }
                }
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    String mode = SCOPE.get();
                    if (mode == null || p.hasThrowable()) return;
                    try {
                        if (KEY.equals(key.invoke(p.thisObject))) report(mode, p.getResult());
                    } catch (Throwable e) {
                        Log.i(TAG, "movie LUT result: " + e);
                    }
                }
            });

            installed = true;
            observe(cl);
        } catch (Throwable e) {
            Log.i(TAG, "movie LUT hooks unavailable: " + e);
        }
    }
}
