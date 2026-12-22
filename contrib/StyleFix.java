package io.github.z905888415_beep.x300camerapro;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.Log;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONObject;

/** PD2509 / VivoCamera 16.3.2.62. Adds S60 Polaroid 4-film styles + S60 portrait filters + Ultra scenery style. */
public final class StyleFix {
    private static final String TAG = "X300Fix";
    private static final String CAM = "com.android.camera.";
    private static final String CFG = CAM + "featureconfig.FeatureConfig_meat_PD2509";

    private static final String[] PORTRAIT_REAR = {
        // S60 拍立得 4 款胶片滤镜 (生动/冷胶/拾遗/暖阳)
        "new_texture_for_polaroid_fs_v4",
        "new_texture_for_polaroid_fs_v40",
        "new_texture_for_polaroid_fr",
        "new_texture_for_polaroid_bll",
        // S60 专属人像风格
        "live_clear_sky",
        "live_fever_movie",
        "ricoh_gr_blue",
        "hanabi_filter",
        "ricoh_gr_green",
        "french_impression",
        "ccd_vintage_rear",
        "back_low_light_portrait",
        // X300 Ultra 缺失
        "stylecolor_new_zeiss_nature"
    };

    private static final String[] PORTRAIT_FRONT = {
        "new_texture_for_polaroid_fs_v4_front",
        "new_texture_for_polaroid_fs_v40_front",
        "new_texture_for_polaroid_fr_front",
        "new_texture_for_polaroid_bll_front",
        "live_clear_sky_front",
        "live_fever_movie_front",
        "ricoh_gr_blue",
        "hanabi_filter",
        "ricoh_gr_green",
        "ccd_vintage_front",
        "front_low_light_portrait",
        "stylecolor_new_zeiss_nature"
    };

    private static final String[] SCENERY_REAR = {
        "stylecolor_new_zeiss_nature"
    };

    private static final Map<String, Boolean> validCache = new HashMap<>();
    private static final Set<String> loggedModes = Collections.synchronizedSet(new HashSet<>());
    private static boolean installed;

    private StyleFix() {}

    private static boolean checkArray(Context ctx, Class<?> arrays, String id, boolean checkChildren) {
        String cacheKey = id + ":" + checkChildren;
        Boolean cached = validCache.get(cacheKey);
        if (cached != null) return cached;
        boolean ok = false;
        try {
            int res = arrays.getField("cfg_style_" + id).getInt(null);
            TypedArray a = ctx.getResources().obtainTypedArray(res);
            try {
                if (a.length() >= 8 && a.getString(0) != null && a.getString(2) != null) {
                    ok = true;
                    if (checkChildren) {
                        String jsonStr = a.getString(2).trim();
                        if (jsonStr.startsWith("{")) {
                            JSONObject obj = new JSONObject(jsonStr);
                            String children = obj.optString("childStyle", "");
                            if (!children.isEmpty()) {
                                for (String ch : children.split(",")) {
                                    String cid = ch.trim();
                                    if (!cid.isEmpty() && !checkArray(ctx, arrays, cid, false)) {
                                        ok = false;
                                        break;
                                    }
                                }
                            }
                        }
                    }
                }
            } finally {
                a.recycle();
            }
        } catch (Throwable e) {
            Log.i(TAG, "style skip invalid " + id + ": " + e.getClass().getSimpleName());
            ok = false;
        }
        validCache.put(cacheKey, ok);
        return ok;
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

    public static synchronized void install(final ClassLoader cl, boolean enabled) {
        if (installed || !enabled) return;
        try {
            final Class<?> arrays = Class.forName(CAM + "additionnew.R$array", false, cl);
            Method m = Class.forName(CFG, false, cl).getDeclaredMethod(
                    "getStyleVersion", String.class, boolean.class, String.class, Object[].class);
            XposedBridge.hookMethod(m, new XC_MethodHook() {
                @Override
                @SuppressWarnings("unchecked")
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.hasThrowable() || !(p.getResult() instanceof ArrayList)) return;
                    String mode = (String) p.args[0];
                    boolean isFront = Boolean.TRUE.equals(p.args[1]);
                    Object[] extra = (Object[]) p.args[3];
                    if ("portrait".equals(mode) && extra != null && extra.length > 0
                            && extra[0] instanceof Integer && ((Integer) extra[0]) == 5) {
                        return; // high-res portrait list
                    }
                    if ("scenery".equals(mode) && extra != null && extra.length > 0
                            && extra[0] instanceof Integer && ((Integer) extra[0]) == 4) {
                        return; // remosaic scenery list
                    }
                    String[] candidates;
                    if ("portrait".equals(mode)) {
                        candidates = isFront ? PORTRAIT_FRONT : PORTRAIT_REAR;
                    } else if ("scenery".equals(mode) && !isFront) {
                        candidates = SCENERY_REAR;
                    } else {
                        return;
                    }
                    Context ctx = getAppContext(cl);
                    if (ctx == null) return;
                    List<String> orig = (List<String>) p.getResult();
                    ArrayList<String> out = new ArrayList<>(orig);
                    List<String> added = new ArrayList<>();
                    for (String id : candidates) {
                        if (!out.contains(id) && checkArray(ctx, arrays, id, true)) {
                            out.add(id);
                            added.add(id);
                        }
                    }
                    if (!added.isEmpty()) {
                        p.setResult(out);
                        String logKey = mode + ":" + isFront + ":" + orig.size() + "->" + out.size();
                        if (loggedModes.add(logKey)) {
                            Log.i(TAG, "style mode=" + mode + " front=" + isFront
                                    + " " + orig.size() + "->" + out.size() + " added=" + added);
                        }
                    }
                }
            });
            installed = true;
            Log.i(TAG, "style hooks installed (S60 Polaroid + S60 Portrait + Ultra Scenery)");
        } catch (Throwable t) {
            Log.w(TAG, "style install failed: " + t);
        }
    }
}
