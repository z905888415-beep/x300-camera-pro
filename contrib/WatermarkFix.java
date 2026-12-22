package io.github.z905888415_beep.x300camerapro;

import android.content.Context;
import android.util.Log;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/** PD2509 16.3.2.62, WMVersion.V7. Unlocks all bundled local V7 photo templates across 3 ROMs. */
public final class WatermarkFix {
    private static final String TAG = "X300Fix";
    private static final String BASE = "com.android.camera.featureconfig.configuration.watermark.";
    private static final String CFG = "com.android.camera.featureconfig.FeatureConfig_meat_PD2509";

    // Ultra / X300s / S60 Pro, Zeiss, Blue, Retro, Travel & AuraLight (12 local templates)
    private static final String[] PRO_IDS = {
        "BORDER_ZEISS_UP_DOWN_PHOTO",
        "BORDER_BLUE_IMG",
        "BLUE_ZEISS_INSIDE_PHOTO",
        "BORDER_TONE",
        "CUSTOM_DUALFRAME_PHOTO",
        "RETRO_TIMESTAMP_PHOTO",
        "LOCATION_BLUR_PHOTO",
        "GEOGRAPHIC_PHOTO",
        "SIGNIN_PHOTO",
        "BORDER_PHOTO_AURALIGHT",
        "MASTER_PHOTO_AURALIGHT",
        "FEATURE_PHOTO_AURALIGHT"
    };

    // Collab: S60 LuoXiaoHei / Sky + Disney 2026 x5 (7 local templates)
    private static final String[] COLLAB_IDS = {
        "BORDER_PHOTO_LUOXIAOHEI",
        "BORDER_PHOTO_SKY",
        "DISNEY_MICKEY_PHOTO_2026",
        "DISNEY_JUDY_PHOTO_2026",
        "DISNEY_PLUTO_PHOTO_2026",
        "DISNEY_CHIP_DALE_PHOTO_2026",
        "DISNEY_DONALD_DUCK_PHOTO_2026"
    };

    // Campus / Graduation (13 local templates, optional)
    private static final String[] CAMPUS_IDS = {
        "BORDER_CAMPUS_SUBJECT_PHOTO",
        "CAMPUS_BADGE_PHOTO",
        "BORDER_CAMPUS_BADGE_UP_DOWN_PHOTO",
        "CAMPUS_MESSAGE_PHOTO",
        "BORDER_CAMPUS_MESSAGE_UP_DOWN_PHOTO",
        "BORDER_HUAKE_CAMPUS_PHOTO",
        "BORDER_HUAKE_CAMPUS_UP_DOWN_PHOTO",
        "CAMPUS_BADGE_HUAKE_PHOTO",
        "BORDER_CAMPUS_BADGE_HUAKE_UP_DOWN_PHOTO",
        "BORDER_ZHEJIANG_CAMPUS_PHOTO",
        "BORDER_ZHEJIANG_CAMPUS_UP_DOWN_PHOTO",
        "CAMPUS_BADGE_ZHEJIANG_PHOTO",
        "BORDER_CAMPUS_BADGE_ZHEJIANG_UP_DOWN_PHOTO"
    };

    private final LinkedHashSet<String> allowed = new LinkedHashSet<>();
    private final Method getId, getAll, selected, setSelected, setEndTime, photo;
    private final Method resource, setResourceFile, getItems, setItems, assetsMap;
    private final Method uriToFile, fileExists, androidCtxInst, androidCtxGet;
    private final Field pool;
    private final Constructor<?> copy;
    private final Class<?> json, tmpl, utils, cfgCls, pendingCls;
    private final Map<String, Boolean> assetCache = new ConcurrentHashMap<>();
    private final AtomicBoolean loggedSupport = new AtomicBoolean();
    private final Set<String> loggedResolved = Collections.synchronizedSet(new HashSet<>());
    private volatile String lastStrToTmplLog = "";

    private WatermarkFix(ClassLoader loader, boolean wmPro, boolean wmCollab, boolean wmCampus) throws Exception {
        if (wmPro) allowed.addAll(Arrays.asList(PRO_IDS));
        if (wmCollab) allowed.addAll(Arrays.asList(COLLAB_IDS));
        if (wmCampus) allowed.addAll(Arrays.asList(CAMPUS_IDS));

        json = Class.forName(BASE + "WatermarkOnlineJSON", false, loader);
        tmpl = Class.forName(BASE + "WMOnlineTempl", false, loader);
        utils = Class.forName("com.android.camera.utils.watermark.WatermarkUtils", false, loader);
        cfgCls = Class.forName(CFG, false, loader);
        pendingCls = Class.forName(BASE + "WMOnlineTemplateConfig", false, loader);
        pool = Class.forName(BASE + "WatermarkOnlinePool", false, loader).getField("onLinePool");
        copy = tmpl.getConstructor(tmpl);
        getId = tmpl.getMethod("getTemplateId");
        getAll = json.getMethod("getAllSupportTmpl");
        selected = tmpl.getMethod("isSelected");
        setSelected = tmpl.getMethod("setSelected", boolean.class);
        setEndTime = tmpl.getMethod("setEndTime", String.class);
        photo = tmpl.getMethod("isPhoto");
        resource = tmpl.getMethod("getResourceFile");
        setResourceFile = tmpl.getMethod("setResourceFile", String.class);
        getItems = tmpl.getMethod("getWmOnLineItems");
        setItems = tmpl.getMethod("setWmOnLineItems", List.class);
        assetsMap = utils.getDeclaredMethod("getWatermarkAssetsMap");
        assetsMap.setAccessible(true);

        Class<?> transferCls = Class.forName("com.android.camera.utils.watermark.WMTransferDataUtils", false, loader);
        uriToFile = transferCls.getMethod("getUriToFileName", String.class);
        fileExists = transferCls.getMethod("getCameraORGalleryFileNameIsExist", String.class);

        Class<?> androidCtxCls = Class.forName("com.android.camera.globalclass.AndroidContext", false, loader);
        androidCtxInst = androidCtxCls.getMethod("instance");
        androidCtxGet = androidCtxCls.getMethod("get");
    }

    public static void install(ClassLoader loader, boolean wmPro, boolean wmCollab, boolean wmCampus) {
        if (!wmPro && !wmCollab && !wmCampus) return;
        try {
            new WatermarkFix(loader, wmPro, wmCollab, wmCampus).attach();
        } catch (Throwable t) {
            Log.w(TAG, "WM V7 skipped: " + t);
        }
    }

    @SuppressWarnings("unchecked")
    private String assetDirFor(String id) {
        try {
            Map<String, String> map = (Map<String, String>) assetsMap.invoke(null);
            return map == null ? null : map.get(id);
        } catch (Throwable t) {
            return null;
        }
    }

    private Context getAppContext() {
        try {
            Object inst = androidCtxInst.invoke(null);
            return inst == null ? null : (Context) androidCtxGet.invoke(inst);
        } catch (Throwable t) {
            return null;
        }
    }

    private boolean isDownloadedOnDisk(String rf) {
        if (rf == null || rf.isEmpty()) return false;
        try {
            String name = (String) uriToFile.invoke(null, rf);
            return name != null && !name.isEmpty() && Boolean.TRUE.equals(fileExists.invoke(null, name));
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean hasAssetsCached(Context context, String id) {
        Boolean cached = assetCache.get(id);
        if (cached != null) return cached;
        if (context == null) return false;
        boolean ok = hasAssets(context, id);
        assetCache.put(id, ok);
        return ok;
    }

    private void attach() throws Exception {
        // 1. Sync supportWatermarkTmpl() so FeatureManager.isSupportWatermarkTmpl() returns true everywhere
        XposedBridge.hookMethod(cfgCls.getDeclaredMethod("supportWatermarkTmpl"), new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (p.hasThrowable() || !(p.getResult() instanceof String[])) return;
                String[] orig = (String[]) p.getResult();
                LinkedHashSet<String> merged = new LinkedHashSet<>(Arrays.asList(orig));
                int before = merged.size();
                merged.addAll(allowed);
                if (merged.size() > before) {
                    p.setResult(merged.toArray(new String[0]));
                    if (loggedSupport.compareAndSet(false, true)) {
                        Log.i(TAG, "WM supportWatermarkTmpl " + before + " -> " + merged.size());
                    }
                }
            }
        });

        // 2. Suppress pending download state for bundled local APKs so cards never show download arrows
        XposedBridge.hookMethod(pendingCls.getMethod("putPending", String.class, tmpl), new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                if (!(p.args[0] instanceof String)) return;
                String id = (String) p.args[0];
                if (allowed.contains(id) && hasAssetsCached(getAppContext(), id)) {
                    p.setResult(null);
                }
            }
        });
        XposedBridge.hookMethod(pendingCls.getMethod("hasPending", String.class), new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (!Boolean.TRUE.equals(p.getResult()) || !(p.args[0] instanceof String)) return;
                String id = (String) p.args[0];
                if (allowed.contains(id) && hasAssetsCached(getAppContext(), id)) {
                    p.setResult(Boolean.FALSE);
                }
            }
        });

        // 3. Inject missing local templates directly into coreMap via strToTmpl and sanitize undownloaded URLs
        XposedBridge.hookMethod(json.getMethod("strToTmpl", String.class), new XC_MethodHook() {
            @Override
            @SuppressWarnings("unchecked")
            protected void afterHookedMethod(MethodHookParam p) {
                if (p.hasThrowable() || !(p.getResult() instanceof LinkedHashMap)) return;
                try {
                    Map<String, Object> map = (Map<String, Object>) p.getResult();
                    if (!map.containsKey("DEFAULT_PHOTO")) return;
                    Context ctx = getAppContext();
                    Map<?, ?> onlinePool = (Map<?, ?>) pool.get(null);
                    if (ctx == null || onlinePool == null) return;

                    List<String> injected = new ArrayList<>();
                    List<String> cleaned = new ArrayList<>();
                    for (String id : allowed) {
                        if (!hasAssetsCached(ctx, id)) continue;
                        Object poolObj = onlinePool.get(id);
                        Object existing = map.get(id);
                        if (existing != null) {
                            setEndTime.invoke(existing, "");
                            String rf = (String) resource.invoke(existing);
                            if (rf != null && !rf.isEmpty() && !isDownloadedOnDisk(rf)) {
                                setResourceFile.invoke(existing, "");
                                if (poolObj != null) {
                                    Object curItems = getItems.invoke(existing);
                                    if (!(curItems instanceof List) || ((List<?>) curItems).isEmpty()) {
                                        Object cloned = copy.newInstance(poolObj);
                                        Object defItems = getItems.invoke(cloned);
                                        if (defItems instanceof List) {
                                            setItems.invoke(existing, defItems);
                                        }
                                    }
                                }
                                cleaned.add(id);
                            }
                        } else {
                            if (poolObj == null || !Boolean.TRUE.equals(photo.invoke(poolObj))) continue;
                            Object entry = copy.newInstance(poolObj);
                            setSelected.invoke(entry, false);
                            setEndTime.invoke(entry, "");
                            setResourceFile.invoke(entry, "");
                            map.put(id, entry);
                            injected.add(id);
                        }
                    }
                    if (!injected.isEmpty() || !cleaned.isEmpty()) {
                        String summary = "WM strToTmpl injected=" + injected.size() + " " + injected
                                + " cleaned=" + cleaned.size() + " " + cleaned + " total=" + map.size();
                        if (!summary.equals(lastStrToTmplLog)) {
                            lastStrToTmplLog = summary;
                            Log.i(TAG, summary);
                        }
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "WM strToTmpl skipped: " + t);
                }
            }
        });

        // 4. Recognize bundled local APKs whenever not downloaded on disk
        XposedBridge.hookMethod(utils.getMethod("isInsideTemplateResource", tmpl), new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (!Boolean.FALSE.equals(p.getResult()) || p.args[0] == null) return;
                try {
                    String id = (String) getId.invoke(p.args[0]);
                    if (!allowed.contains(id)) return;
                    String file = (String) resource.invoke(p.args[0]);
                    if (isDownloadedOnDisk(file)) return;
                    String dir = assetDirFor(id);
                    if (dir != null && dir.startsWith(id + "-")) p.setResult(true);
                } catch (Throwable t) { Log.w(TAG, "WM resource unchanged: " + t); }
            }
        });

        XposedBridge.hookMethod(utils.getMethod("resolveApkName", tmpl), new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                if (p.args[0] == null) return;
                try {
                    String id = (String) getId.invoke(p.args[0]);
                    if (allowed.contains(id)) {
                        String dir = assetDirFor(id);
                        boolean ok = dir != null && dir.equals(p.getResult());
                        String key = id + ":" + ok + ":" + p.getResult();
                        if (loggedResolved.add(key)) {
                            Log.i(TAG, "WM resource " + id + " local=" + ok + " resolved=" + p.getResult());
                        }
                    }
                } catch (Throwable t) { Log.w(TAG, "WM resource readback skipped: " + t); }
            }
        });

        // 5. Clear endTime & undownloaded resourceFile when persisting selection
        for (final String name : new String[]{"updateCurrentTmpl", "updateOtherTmpl"}) {
            XposedBridge.hookMethod(json.getMethod(name, tmpl), new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        Object item = p.args[0];
                        if (item == null) return;
                        String id = (String) getId.invoke(item);
                        if (!allowed.contains(id) || !Boolean.TRUE.equals(photo.invoke(item))) return;
                        setEndTime.invoke(item, "");
                        String rf = (String) resource.invoke(item);
                        if (rf != null && !rf.isEmpty() && !isDownloadedOnDisk(rf)) {
                            setResourceFile.invoke(item, "");
                        }
                        Map<String, Object> state = stateOf(p.thisObject);
                        if (!state.containsKey(id) && state.containsKey("DEFAULT_PHOTO")) {
                            state.put(id, item);
                            Log.i(TAG, "WM editor added " + id + " to " + name);
                        }
                    } catch (Throwable t) { Log.w(TAG, "WM editor skipped: " + t); }
                }
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        Object item = p.args[0];
                        if (item == null) return;
                        String id = (String) getId.invoke(item);
                        if (!allowed.contains(id)) return;
                        Object saved = stateOf(p.thisObject).get(id);
                        if (saved != null) {
                            Log.i(TAG, "WM " + name + " id=" + id + " selected=" + selected.invoke(saved));
                        }
                    } catch (Throwable t) { Log.w(TAG, "WM readback skipped: " + t); }
                }
            });
        }

        // 6. Fallback: clear endTime on already-present enabled items when WatermarkOnlineJSON loads
        XposedBridge.hookMethod(json.getDeclaredConstructor(String.class), new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                try {
                    Map<String, Object> state = stateOf(p.thisObject);
                    if (state == null) return;
                    for (String id : allowed) {
                        Object existing = state.get(id);
                        if (existing != null) setEndTime.invoke(existing, "");
                    }
                } catch (Throwable ignored) {}
            }
        });

        Log.i(TAG, "WM V7 ready count=" + allowed.size());
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> stateOf(Object j) throws Exception {
        return (Map<String, Object>) getAll.invoke(j);
    }

    private boolean hasAssets(Context context, String id) {
        String dir = assetDirFor(id);
        if (dir == null || dir.isEmpty()) return false;
        String prefix = dir + "/";
        // The coordinates template is drawn from PAG files and ships without photo.apk, on the X500 as well.
        String[] parts = "GEOGRAPHIC_PHOTO".equals(id) ? new String[]{"edit.apk"} : new String[]{"photo.apk", "edit.apk"};
        for (String name : parts) {
            try (InputStream in = context.getAssets().open(prefix + name)) {
                if (in.read() != 'P' || in.read() != 'K' || in.read() != 3 || in.read() != 4) return false;
            } catch (Exception missing) {
                return false;
            }
        }
        return true;
    }
}
