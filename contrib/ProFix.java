package io.github.z905888415_beep.x300camerapro;

import android.content.Context;
import android.util.Log;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/** PD2509, VivoCamera 16.3.2.62. Pro Photo/Video V4 + native VideoLogLUT.cube fallback + Humanities 3.5 Pro. */
public final class ProFix {
    private static final String TAG = "X300Fix";
    private static final String PKG = "com.android.camera.";
    private static final String CFG = PKG + "featureconfig.FeatureConfig_meat_PD2509";
    private static final String BUSINESS = PKG + "setting.SettingBusinessContext";
    private static final String VIDEO = "video_advanced";
    private static final String VALUE = "item_value", ICON = "item_icon", TITLE = "item_title";
    private static final String CUBE_PATH = "/odm/etc/camera/VideoLogLUT.cube";
    private static final String LEGACY_SWITCH = "pref_video_log_lut_switch";
    private static final String V4_SWITCH = "pref_log_lut_switch_state";
    private static volatile byte[] sCube33Bytes;
    private static volatile boolean sCubeLoadTried;

    private ProFix() {}

    private static void error(String where, Throwable t) {
        Log.i(TAG, "pro: " + where + " skipped: " + t.getClass().getSimpleName() + " " + t.getMessage());
    }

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

    private static boolean hook(ClassLoader cl, String type, String name,
                                XC_MethodHook callback, Class<?>... args) {
        try {
            Method m = findMethod(Class.forName(type, false, cl), name, args);
            XposedBridge.hookMethod(m, callback);
            return true;
        } catch (Throwable t) {
            error(type + "." + name, t);
            return false;
        }
    }

    private static boolean change(ClassLoader cl, String type, final String name, final Object value) {
        try {
            Class<?> targetCls = Class.forName(type, false, cl);
            final Method m = findMethod(targetCls, name);
            final boolean isInherited = m.getDeclaringClass() != targetCls;
            XposedBridge.hookMethod(m, new XC_MethodHook() {
                private final AtomicBoolean first = new AtomicBoolean();
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.hasThrowable()) return;
                    if (isInherited && (p.thisObject == null || !p.thisObject.getClass().getName().contains("PD2509"))) return;
                    Object old = p.getResult();
                    p.setResult(value);
                    if (first.compareAndSet(false, true)) {
                        Log.i(TAG, "pro: " + (p.thisObject != null ? p.thisObject.getClass().getSimpleName() : "?")
                                + "." + name + " " + old + " -> " + value + (isInherited ? " (inherited)" : ""));
                    }
                }
            });
            return true;
        } catch (Throwable t) {
            error(type + "." + name, t);
            return false;
        }
    }

    private static int index(List<?> rows) {
        for (int i = 0; i < rows.size(); i++) {
            Object row = rows.get(i);
            if (row instanceof Map && VIDEO.equals(((Map<?, ?>) row).get(VALUE))) return i;
        }
        return -1;
    }

    private static void modes(final ClassLoader cl) {
        hook(cl, BUSINESS, "filterBottomOrMoreModule", new XC_MethodHook() {
            private String last;
            @Override
            @SuppressWarnings("unchecked")
            protected void afterHookedMethod(MethodHookParam p) {
                if (p.hasThrowable()) return;
                try {
                    Context c = (Context) XposedHelpers.getObjectField(p.thisObject, "mContext");
                    Object bottomPref = XposedHelpers.getObjectField(p.thisObject, "mBottomModules");
                    Object morePref = XposedHelpers.getObjectField(p.thisObject, "mMoreModules");
                    List<?> bottom = bottomPref == null ? null : (List<?>) XposedHelpers.getObjectField(bottomPref, "mDataItems");
                    List<Map<String, Object>> more = morePref == null ? null : (List<Map<String, Object>>) XposedHelpers.getObjectField(morePref, "mDataItems");
                    List<Map<String, Object>> moreOrig = morePref == null ? null : (List<Map<String, Object>>) XposedHelpers.getObjectField(morePref, "mOriginalDataItems");
                    if (more != null && c != null) {
                        int at = index(more);
                        if (at >= 0 && (bottom == null || index(bottom) < 0)) {
                            Map<String, Object> row = more.get(at);
                            int icon = c.getResources().getIdentifier("mode_new_video_advanced", "drawable", c.getPackageName());
                            int title = c.getResources().getIdentifier("mode_pro_advancedvideo", "string", c.getPackageName());
                            if (icon != 0 && title != 0) {
                                String label = c.getString(title);
                                if (!Integer.valueOf(icon).equals(row.get(ICON)) || !label.equals(row.get(TITLE))) {
                                    HashMap<String, Object> fixed = new HashMap<>(row);
                                    fixed.put(ICON, icon);
                                    fixed.put(TITLE, label);
                                    fixed.put("item_title_resid", title);
                                    more.set(at, fixed);
                                    if (moreOrig != null) {
                                        int atOrig = index(moreOrig);
                                        if (atOrig >= 0) moreOrig.set(atOrig, fixed);
                                    }
                                    Trace.i("pro: native " + VIDEO + " row icon " + row.get(ICON) + " -> " + icon + ", title=" + label);
                                }
                            }
                        }
                    }
                    int bi = bottom == null ? -1 : index(bottom);
                    int mi = more == null ? -1 : index(more);
                    String state = "pro: native " + VIDEO + " bottomIndex=" + bi + " moreIndex=" + mi;
                    if (!state.equals(last)) { last = state; Trace.i(state); }
                } catch (Throwable t) { error("mode metadata", t); }
            }
        });

        hook(cl, PKG + "ui.commonui.moreui.j", "V0", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (p.hasThrowable()) return;
                try {
                    Object rows = XposedHelpers.getObjectField(p.thisObject, "C");
                    if (rows instanceof List) {
                        Log.i(TAG, "pro: MoreUI.V0 rendered model " + VIDEO + " index=" + ((List<?>) rows).indexOf(VIDEO));
                    }
                } catch (Throwable t) { error("MoreUI.V0", t); }
            }
        });

        hook(cl, PKG + "videoadvanced.ui.toolbar.AdvancedToolbar", "setToolbarItems", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (!p.hasThrowable() && p.args[0] instanceof List) {
                    Log.i(TAG, "pro: AdvancedToolbar items=" + ((List<?>) p.args[0]).size());
                }
            }
        }, List.class);
    }

    private static List<String> replaceSwitchKey(List<String> src, boolean[] changed) {
        if (src == null || !src.contains(LEGACY_SWITCH)) return src;
        ArrayList<String> out = new ArrayList<>(src.size());
        for (String item : src) {
            if (LEGACY_SWITCH.equals(item)) {
                if (!out.contains(V4_SWITCH)) out.add(V4_SWITCH);
                changed[0] = true;
            } else {
                out.add(item);
            }
        }
        return out;
    }

    private static void patchOrdersConfig(ClassLoader cl, String methodName, String configClassName) {
        try {
            Class<?> cfgCls = Class.forName(configClassName, false, cl);
            final Constructor<?> ctor = cfgCls.getConstructor(List.class, List.class, List.class, List.class);
            final Method getFront = cfgCls.getMethod("getFrontConfig");
            final Method getBack = cfgCls.getMethod("getBackConfig");
            final Method getPro = cfgCls.getMethod("getProConfig");
            final Method getCommon = cfgCls.getMethod("getCommonConfig");
            hook(cl, CFG, methodName, new XC_MethodHook() {
                @Override
                @SuppressWarnings("unchecked")
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.hasThrowable() || p.getResult() == null) return;
                    String mod = (String) p.args[0];
                    if (!"video".equals(mod) && !VIDEO.equals(mod)) return;
                    try {
                        Object cfg = p.getResult();
                        boolean[] ch = new boolean[1];
                        List<String> f = replaceSwitchKey((List<String>) getFront.invoke(cfg), ch);
                        List<String> b = replaceSwitchKey((List<String>) getBack.invoke(cfg), ch);
                        List<String> pr = replaceSwitchKey((List<String>) getPro.invoke(cfg), ch);
                        List<String> cm = replaceSwitchKey((List<String>) getCommon.invoke(cfg), ch);
                        if (ch[0]) {
                            p.setResult(ctor.newInstance(f, b, pr, cm));
                            Log.i(TAG, "pro: " + methodName + "(" + mod + ") " + LEGACY_SWITCH + " -> " + V4_SWITCH);
                        }
                    } catch (Throwable t) { error(methodName + " patch", t); }
                }
            }, String.class);
        } catch (Throwable t) { error(methodName, t); }
    }

    private static synchronized byte[] loadCube33Bytes() {
        if (sCubeLoadTried) return sCube33Bytes;
        sCubeLoadTried = true;
        File file = new File(CUBE_PATH);
        if (!file.exists() || !file.canRead()) {
            Log.w(TAG, "pro lut: missing " + CUBE_PATH);
            return null;
        }
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            int size = 0;
            float[] src = null;
            int idx = 0;
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("TITLE")
                        || line.startsWith("DOMAIN_MIN") || line.startsWith("DOMAIN_MAX")) {
                    continue;
                }
                if (line.startsWith("LUT_3D_SIZE")) {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 2) {
                        size = Integer.parseInt(parts[1]);
                        src = new float[size * size * size * 3];
                    }
                    continue;
                }
                if (src == null) continue;
                String[] parts = line.split("\\s+");
                if (parts.length >= 3 && idx + 2 < src.length) {
                    src[idx++] = Float.parseFloat(parts[0]);
                    src[idx++] = Float.parseFloat(parts[1]);
                    src[idx++] = Float.parseFloat(parts[2]);
                }
            }
            if (size < 2 || src == null || idx != src.length) {
                Log.w(TAG, "pro lut: invalid cube size=" + size + " read=" + idx);
                return null;
            }
            int dstSize = 33;
            float[] dst = new float[dstSize * dstSize * dstSize * 3];
            int di = 0;
            float scale = (size - 1) / (float) (dstSize - 1);
            for (int b = 0; b < dstSize; b++) {
                float fb = b * scale;
                int b0 = Math.min(size - 1, (int) fb);
                int b1 = Math.min(size - 1, b0 + 1);
                float tb = fb - b0;
                for (int g = 0; g < dstSize; g++) {
                    float fg = g * scale;
                    int g0 = Math.min(size - 1, (int) fg);
                    int g1 = Math.min(size - 1, g0 + 1);
                    float tg = fg - g0;
                    for (int r = 0; r < dstSize; r++) {
                        float fr = r * scale;
                        int r0 = Math.min(size - 1, (int) fr);
                        int r1 = Math.min(size - 1, r0 + 1);
                        float tr = fr - r0;
                        for (int c = 0; c < 3; c++) {
                            float c000 = src[((b0 * size + g0) * size + r0) * 3 + c];
                            float c001 = src[((b0 * size + g0) * size + r1) * 3 + c];
                            float c010 = src[((b0 * size + g1) * size + r0) * 3 + c];
                            float c011 = src[((b0 * size + g1) * size + r1) * 3 + c];
                            float c100 = src[((b1 * size + g0) * size + r0) * 3 + c];
                            float c101 = src[((b1 * size + g0) * size + r1) * 3 + c];
                            float c110 = src[((b1 * size + g1) * size + r0) * 3 + c];
                            float c111 = src[((b1 * size + g1) * size + r1) * 3 + c];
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
            sCube33Bytes = bb.array();
            Log.i(TAG, "pro lut: cached " + CUBE_PATH + " " + size + "^3 -> 33^3 bytes=" + sCube33Bytes.length);
            return sCube33Bytes;
        } catch (Throwable t) {
            error("loadCube33Bytes", t);
            return null;
        }
    }

    private static String entityId(Object entity) {
        if (entity == null) return null;
        try {
            Field f = entity.getClass().getField("id");
            Object v = f.get(entity);
            return v instanceof String ? (String) v : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void installLogLutFallback(ClassLoader cl) {
        try {
            Class<?> mgrCls = Class.forName(PKG + "additionnew.baseLogLut.LogLutParamsManager", false, cl);
            Class<?> entityCls = Class.forName(PKG + "entity.VideoLogLutDataEntity", false, cl);
            Class<?> camCtlCls = Class.forName(PKG + "cameradevice.api.ICameraController", false, cl);
            final Method createShm = Class.forName(PKG + "utils.module.video.LutFileUtil", false, cl)
                    .getDeclaredMethod("createSharedMemory", byte[].class, int.class);
            createShm.setAccessible(true);

            XC_MethodHook fallbackHook = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.hasThrowable() || p.getResult() != null) return;
                    String id = entityId(p.args[0]);
                    if (!"rec_709".equals(id) && !"hdr".equals(id)) return;
                    byte[] bytes = loadCube33Bytes();
                    if (bytes == null) return;
                    try {
                        Object lutData = createShm.invoke(null, bytes, bytes.length);
                        if (lutData != null) {
                            p.setResult(lutData);
                            Log.i(TAG, "pro lut fallback VideoLogLUT.cube (33^3) for id=" + id + " via " + p.method.getName());
                        }
                    } catch (Throwable t) {
                        error("createSharedMemory fallback", t);
                    }
                }
            };
            hook(cl, mgrCls.getName(), "getVideoStyleLutFdParams", fallbackHook, entityCls);
            hook(cl, mgrCls.getName(), "getMultiLutFdParams", fallbackHook, entityCls, boolean.class, boolean.class);

            hook(cl, mgrCls.getName(), "setLutData", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    Log.i(TAG, "pro lut setLutData id=" + entityId(p.args[1]) + " ok=" + p.getResult()
                            + (p.hasThrowable() ? " err=" + p.getThrowable() : ""));
                }
            }, camCtlCls, entityCls);

            hook(cl, mgrCls.getName(), "setMultiLutData", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    Log.i(TAG, "pro lut setMultiLutData id=" + entityId(p.args[1]) + " ok=" + p.getResult()
                            + (p.hasThrowable() ? " err=" + p.getThrowable() : ""));
                }
            }, camCtlCls, entityCls);

            hook(cl, PKG + "additionnew.videoLogLut.VideoLogLutAddition", "getVideoLogLutPreviewParam",
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            if (p.hasThrowable() || !(p.getResult() instanceof int[])) return;
                            Log.i(TAG, "pro lut previewParam id=" + entityId(p.args[0])
                                    + " arr=" + Arrays.toString((int[]) p.getResult()));
                        }
                    }, entityCls);
        } catch (Throwable t) {
            error("installLogLutFallback", t);
        }
    }

    private static void inspectHumanities(ClassLoader cl, final String method, final String key) {
        try {
            Class<?> cls = Class.forName(PKG + "setting.SettingSupportManager", false, cl);
            XposedBridge.hookAllMethods(cls, method, new XC_MethodHook() {
                private String last;
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    if (p.hasThrowable()) return;
                    try {
                        Object sm = XposedHelpers.getObjectField(p.thisObject, "mSetting");
                        Object pref = XposedHelpers.callMethod(sm, "findListPreferenceFromKey", key);
                        if (pref == null) return;
                        Object rows = XposedHelpers.callMethod(pref, "getDataItems");
                        if (!(rows instanceof List)) return;
                        List<Object> values = new ArrayList<>();
                        for (Object row : (List<?>) rows) {
                            if (row instanceof Map) values.add(((Map<?, ?>) row).get(TITLE));
                        }
                        String state = "pro: " + key + " items=" + values;
                        if (!state.equals(last)) { last = state; Log.i(TAG, state); }
                    } catch (Throwable t) { error(method, t); }
                }
            });
        } catch (Throwable t) { error(method, t); }
    }

    public static void install(ClassLoader cl, boolean proVideo, boolean humanitiesPro) {
        if (proVideo) {
            if (change(cl, CFG, "getAdvancedModuleVersion", 4)) {
                change(cl, CFG + "$$MEAT", "getAdvancedModuleVersion", 4);
                modes(cl);
            }
            change(cl, CFG, "isSupportNewAdvancedAWBUI", true);
            change(cl, CFG, "isSupportVideoLogLutOnHDR", true);
            patchOrdersConfig(cl, "getSideButtonOrdersConfig", PKG + "featureconfig.configuration.toolbox.SideButtonOrdersConfig");
            patchOrdersConfig(cl, "getToolsButtonOrdersConfig", PKG + "featureconfig.configuration.toolbox.ToolsButtonOrdersConfig");
            installLogLutFallback(cl);
        }
        if (humanitiesPro) {
            try {
                Class.forName(PKG + "humanities.ui.moduleui.addition.PhotometerAdditionUI", false, cl);
                if (change(cl, CFG, "isSupportHumanities3P5ProTools", true)) {
                    inspectHumanities(cl, "resetHumanityPhotometer", "pref_humanities_photometer");
                    inspectHumanities(cl, "resetHumanityPreviewSize", "pref_humanities_preview_size");
                }
            } catch (Throwable t) { error("humanities UI", t); }
        }
    }
}
