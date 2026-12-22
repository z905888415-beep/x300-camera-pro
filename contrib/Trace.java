package io.github.z905888415_beep.x300camerapro;

import android.content.Context;
import android.util.Log;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 日志。这台手机不让 adb 看相机进程的 logcat，所以另有一份写文件的：
 * 事先建好空文件 /sdcard/Android/data/com.android.camera/files/x300-log.txt 才写，没有这个文件就只走 logcat。
 */
final class Trace {
    private static final String TAG = "X300Fix";
    private static final int FULL = 512 * 1024;
    /** One thread keeps the lines in order and the disk away from the camera's own threads. */
    private static ExecutorService writer;
    private static volatile File file;
    /** What was said before the camera had a context; null once it is known whether there is a file. */
    private static List<String> early = new ArrayList<>();

    private Trace() {}

    /** Whether lines go to the file, for details too costly to collect otherwise. */
    static boolean filing() {
        return file != null;
    }

    static void i(String text) {
        Log.i(TAG, text);
        write(text);
    }

    static void w(String text) {
        Log.w(TAG, text);
        write("! " + text);
    }

    static void w(String text, Throwable t) {
        Log.w(TAG, text, t);
        write("! " + text + ": " + t);
    }

    static void install(ClassLoader cl) throws Exception {
        XposedBridge.hookMethod(Class.forName("com.android.camera.CameraApp", false, cl).getDeclaredMethod("onCreate"), new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam p) {
                open((Context) p.thisObject);
            }
        });
    }

    private static synchronized void open(Context context) {
        if (early == null) return;
        List<String> said = early;
        early = null;
        File folder = context.getExternalFilesDir(null), wanted = folder == null ? null : new File(folder, "x300-log.txt");
        if (wanted == null || !wanted.exists()) return;
        writer = Executors.newSingleThreadExecutor(job -> {
            Thread t = new Thread(job, "x300-log");
            t.setDaemon(true);
            return t;
        });
        file = wanted;
        for (String line : said) append(wanted, line);
    }

    private static void write(String text) {
        File to = file;
        if (to == null && early == null) return;
        String line = new SimpleDateFormat("HH:mm:ss.SSS ", Locale.US).format(new Date())
                + Thread.currentThread().getName() + " | " + text + "\n";
        if (to == null) {
            synchronized (Trace.class) {
                if (early != null && early.size() < 200) early.add(line);
            }
        } else {
            append(to, line);
        }
    }

    private static void append(File to, String line) {
        writer.execute(() -> {
            if (to.length() > FULL) return;
            try (FileOutputStream out = new FileOutputStream(to, true)) {
                out.write(line.getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) {
                // A log that cannot be written must not matter to the camera.
            }
        });
    }
}
