package io.github.z905888415_beep.x300camerapro;

import android.util.Log;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;

/**
 * Film Style 需要两个机型开关在界面和设置里为 true，但 X300 的 HAL 只认原厂的调色路径。
 * 这里按线程、按方法临时"藏起"强制值：进入相机管线方法时，被藏的开关返回 X300 原值。
 */
final class StockRoute {
    /** isSupportVideoMultiStyle */
    static final int VIDEO_STYLE = 1;
    /** isSupportMultiStyleMergeFilm */
    static final int MERGE_FILM = 2;
    /** 正在运行设置规则：规则写入设置时要恢复强制值，否则界面会收到错误的机型开关。 */
    static final int RULE = 4;
    /** 这一轮设置规则从头到尾都按原厂走；规则写入设置、由此再触发别的规则时仍然有效。 */
    static final int WHOLE_RUN = 8;

    private static final class State {
        int hidden;
        final ArrayDeque<Integer> saved = new ArrayDeque<>();
    }

    private static final ThreadLocal<State> STATE = new ThreadLocal<>();

    private StockRoute() {}

    static boolean hides(int flag) {
        State s = STATE.get();
        return s != null && (s.hidden & flag) != 0;
    }

    private static State state() {
        State s = STATE.get();
        if (s == null) {
            s = new State();
            STATE.set(s);
        }
        return s;
    }

    static void enter(int flags) {
        State s = state();
        s.saved.push(s.hidden);
        s.hidden |= flags;
    }

    /** 恢复强制值，直到对应的 leave()。 */
    static void suspend() {
        State s = state();
        s.saved.push(s.hidden);
        s.hidden &= WHOLE_RUN;
    }

    /** 完全离开原厂路径，直到对应的 leave()。 */
    static void outside() {
        State s = state();
        s.saved.push(s.hidden);
        s.hidden = 0;
    }

    static void leave() {
        State s = STATE.get();
        if (s == null || s.saved.isEmpty()) return;
        s.hidden = s.saved.pop();
    }

    /** 让 cls 中这些名字的方法运行在原厂路径里，返回命中的方法数。 */
    static int wrap(ClassLoader cl, String cls, final int flags, String... names) {
        int hits = 0;
        try {
            List<String> wanted = Arrays.asList(names);
            for (Method m : Class.forName(cls, false, cl).getDeclaredMethods()) {
                if (!wanted.contains(m.getName()) || m.isBridge()) continue;
                XposedBridge.hookMethod(m, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam p) {
                        enter(flags);
                    }
                    @Override
                    protected void afterHookedMethod(MethodHookParam p) {
                        leave();
                    }
                });
                hits++;
            }
        } catch (Throwable t) {
            Log.w("X300Fix", "film: stock route skipped for " + cls + ": " + t);
        }
        if (hits < names.length) Log.w("X300Fix", "film: stock route " + cls + " " + hits + "/" + names.length);
        return hits;
    }
}
