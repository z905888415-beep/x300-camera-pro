package io.github.z905888415_beep.x300camerapro;

import android.os.Build;
import android.util.Log;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.io.File;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import static io.github.z905888415_beep.x300camerapro.Options.*;

public final class HookEntry implements IXposedHookLoadPackage {
    private static boolean matches(String path) throws Exception {
        if (!"PD2509".equals(Build.DEVICE)) return false;
        long[] crcs = {844059970L, 921201345L, 1050932661L, 892073929L, 1524128442L, 3693432446L, 3548852362L, 2060332872L};
        try (ZipFile zip = new ZipFile(path)) {
            for (int i = 0; i < crcs.length; i++) {
                ZipEntry dex = zip.getEntry("classes" + (i == 0 ? "" : Integer.toString(i + 1)) + ".dex");
                if (dex == null || dex.getCrc() != crcs[i]) return false;
            }
            return zip.getEntry("classes9.dex") == null;
        }
    }

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        if (!CAM.equals(p.packageName) || !CAM.equals(p.processName)) return;
        try {
            if (p.appInfo == null || !matches(p.appInfo.sourceDir)) {
                Log.w(TAG, "unsupported camera; unchanged");
                return;
            }
            XSharedPreferences prefs = new XSharedPreferences("io.github.z905888415_beep.x300camerapro", PREF);
            prefs.reload();
            String value = prefs.getString(KEY, null);
            final int b = bits(value);
            if (value == null || !value.matches(VALUE_PATTERN) || (b == 0 && !value.endsWith(":0"))) {
                File f = prefs.getFile();
                Log.w(TAG, "no valid shared preference; using stock file="
                        + (f == null ? "null" : f.getAbsolutePath() + " canRead=" + f.canRead() + " exists=" + f.exists()));
                return;
            }
            ClassLoader c = p.classLoader;
            try { Trace.install(c); } catch (Throwable t) { Log.w(TAG, "file log unavailable", t); }
            Trace.i("CONFIG " + value + " source=LSPosed target=PD2509/16.3.2.62 v2.5.4");
            String model = cleanModel(prefs.getString(MODEL_KEY, ""));
            if (b == 0 && model.isEmpty()) {
                Log.i(TAG, "STOCK no hooks");
                return;
            }
            try { ModelNameFix.install(c, model); } catch (Throwable t) { Log.w(TAG, "model text skipped", t); }
            try { ProFix.install(c, (b & PRO_VIDEO) != 0, (b & HUMAN) != 0); } catch (Throwable t) { Log.w(TAG, "pro skipped", t); }
            try { FilterFix.install(c, (b & PHOTO_ULTRA) != 0, (b & PHOTO_CLASSIC) != 0); } catch (Throwable t) { Log.w(TAG, "filter skipped", t); }
            try { StyleFix.install(c, (b & PORTRAIT_S60) != 0); } catch (Throwable t) { Log.w(TAG, "style skipped", t); }
            try { VideoStyleFix.install(c, (b & VIDEO_LUT) != 0); } catch (Throwable t) { Log.w(TAG, "video styles skipped", t); }
            try { WatermarkFix.install(c, (b & WM_PRO) != 0, (b & WM_COLLAB) != 0, (b & WM_CAMPUS) != 0); } catch (Throwable t) { Log.w(TAG, "watermark skipped", t); }
            if ((b & FILM_STYLE) != 0) {
                try { FilmStyleFix.install(c); } catch (Throwable t) { Log.w(TAG, "film style skipped", t); }
            }
            if ((b & (FILM_STYLE | VIDEO_LUT)) != 0) {
                try { FilmWatermarkFix.install(c); } catch (Throwable t) { Log.w(TAG, "film border skipped", t); }
                try { AppLook.install(c); } catch (Throwable t) { Log.w(TAG, "looks skipped", t); }
            }
        } catch (Throwable t) {
            Log.w(TAG, "configuration failed; no further changes", t);
        }
    }
}
