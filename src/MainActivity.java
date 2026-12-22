package io.github.z905888415_beep.x300camerapro;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static io.github.z905888415_beep.x300camerapro.Options.*;

public final class MainActivity extends Activity {
    private static final int BG = 0xfff3f5f8;
    private static final int CARD = 0xffffffff;
    private static final int INK = 0xff101c2e;
    private static final int SUB = 0xff5a6b80;
    private static final int BLUE = 0xff1b5ee0;
    private static final int BLUE_TINT = 0xffeaf1ff;
    private static final int GREEN_BG = 0xffe6f6ec;
    private static final int GREEN_FG = 0xff147a3f;
    private static final int RED_BG = 0xfffdecec;
    private static final int RED_FG = 0xffb42323;
    private static final int TAG_ULTRA_BG = 0xffeff3ff;
    private static final int TAG_ULTRA_FG = 0xff2856b8;
    private static final int TAG_S60_BG = 0xfffff2e8;
    private static final int TAG_S60_FG = 0xffc2541a;
    private static final int TAG_MIX_BG = 0xfff1eefb;
    private static final int TAG_MIX_FG = 0xff5c3fa8;
    private static final int DIVIDER = 0xffedf0f5;

    private final Map<Integer, Switch> switches = new LinkedHashMap<>();
    private SharedPreferences prefs;
    private LinearLayout body;
    private TextView status;
    private String saved;
    private boolean busy;
    private boolean sharedReady;

    @SuppressWarnings("deprecation")
    private SharedPreferences openPrefs() {
        try {
            SharedPreferences sp = getSharedPreferences(PREF, MODE_WORLD_READABLE);
            sharedReady = true;
            return sp;
        } catch (SecurityException e) {
            sharedReady = false;
            return getSharedPreferences(PREF, MODE_PRIVATE);
        }
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable bg(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private LinearLayout.LayoutParams lp(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        return p;
    }

    private LinearLayout card(int top) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setBackground(bg(CARD, 18));
        v.setPadding(dp(16), dp(6), dp(16), dp(6));
        body.addView(v, lp(top));
        return v;
    }

    private TextView label(LinearLayout parent, String s, int sp, int color, boolean bold, int top) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(dp(2), 1f);
        parent.addView(t, lp(top));
        return t;
    }

    private TextView badge(String text, int bgColor, int fgColor) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(10.5f);
        t.setTextColor(fgColor);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(6), dp(2), dp(6), dp(2));
        t.setBackground(bg(bgColor, 6));
        return t;
    }

    private Button action(String s, int color, int fg, int radius, int textSize, View.OnClickListener click) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(s);
        b.setTextSize(textSize);
        b.setTextColor(fg);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinHeight(dp(44));
        b.setMinimumHeight(dp(44));
        b.setPadding(dp(8), dp(8), dp(8), dp(8));
        b.setBackground(bg(color, radius));
        b.setOnClickListener(click);
        return b;
    }

    private void sectionTitle(String title) {
        TextView t = label(body, title, 13, SUB, true, 16);
        t.setPadding(dp(4), 0, 0, 0);
    }

    private void option(LinearLayout card, int bit, String title, String tag, int tagBg, int tagFg, String detail) {
        if (card.getChildCount() > 0) {
            View line = new View(this);
            line.setBackgroundColor(DIVIDER);
            card.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
        }
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(11), 0, dp(11));
        card.addView(row, lp(0));

        LinearLayout desc = new LinearLayout(this);
        desc.setOrientation(LinearLayout.VERTICAL);
        desc.setPadding(0, 0, dp(10), 0);
        row.addView(desc, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        desc.addView(titleRow, lp(0));

        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(15);
        tv.setTextColor(INK);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        titleRow.addView(tv);

        if (tag != null && !tag.isEmpty()) {
            TextView b = badge(tag, tagBg, tagFg);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2);
            blp.leftMargin = dp(6);
            titleRow.addView(b, blp);
        }

        label(desc, detail, 12, SUB, false, 3);

        Switch sw = new Switch(this);
        sw.setContentDescription(title);
        sw.setMinHeight(dp(42));
        sw.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{BLUE, 0xff8b9ab0}));
        sw.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{0xffb7d0ff, 0xffdde3ec}));
        row.addView(sw);
        switches.put(bit, sw);
        sw.setOnCheckedChangeListener((button, on) -> refresh());
        row.setOnClickListener(v -> sw.toggle());
    }

    private int selection() {
        int result = 0;
        for (Map.Entry<Integer, Switch> e : switches.entrySet()) {
            if (e.getValue().isChecked()) result |= e.getKey();
        }
        return result & AVAILABLE;
    }

    private void select(int value) {
        for (Map.Entry<Integer, Switch> e : switches.entrySet()) {
            e.getValue().setChecked((value & e.getKey()) != 0);
        }
        refresh();
    }

    private void refresh() {
        if (status == null || busy) return;
        if (!sharedReady) {
            status.setText("LSPosed 共享配置未接管，请在 LSPosed 中启用模块并勾选「相机」后重开本应用");
            status.setTextColor(RED_FG);
            return;
        }
        int b = selection();
        String state = saved == null ? "待保存 · 尚未写入配置"
                : bits(saved) != b ? "已修改 · 待保存并重开相机"
                : "已保存 · 重开相机后生效";
        status.setTextColor(BLUE);
        status.setText(state + "   (" + Integer.bitCount(b) + " / " + switches.size() + " 项)");
    }

    private void message(String s) {
        status.setText(s);
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        prefs = openPrefs();
        saved = prefs.getString(KEY, null);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(20), dp(16), dp(34));
        scroll.addView(body);
        setContentView(scroll);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(header, lp(0));

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        header.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1));
        label(titleBox, "X300 相机增强 · v2.4", 24, INK, true, 0);
        label(titleBox, "PD2509 · 相机 16.3.2.62 · 三机型全量融合", 12, SUB, false, 2);

        TextView pill = new TextView(this);
        pill.setText(sharedReady ? "● 共享配置就绪" : "● 未接管");
        pill.setTextSize(11);
        pill.setTypeface(Typeface.DEFAULT_BOLD);
        pill.setTextColor(sharedReady ? GREEN_FG : RED_FG);
        pill.setBackground(bg(sharedReady ? GREEN_BG : RED_BG, 20));
        pill.setPadding(dp(10), dp(5), dp(10), dp(5));
        header.addView(pill);

        // Preset buttons (3 pills)
        LinearLayout presets = new LinearLayout(this);
        presets.setOrientation(LinearLayout.HORIZONTAL);
        body.addView(presets, lp(14));
        presets.addView(action("推荐配置", BLUE_TINT, BLUE, 12, 13, v -> select(RECOMMENDED)),
                new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams pMid = new LinearLayout.LayoutParams(0, -2, 1);
        pMid.leftMargin = dp(8);
        presets.addView(action("全部开启", CARD, INK, 12, 13, v -> select(AVAILABLE)), pMid);
        LinearLayout.LayoutParams pRight = new LinearLayout.LayoutParams(0, -2, 1);
        pRight.leftMargin = dp(8);
        presets.addView(action("全部关闭", CARD, SUB, 12, 13, v -> select(0)), pRight);

        // Section 1: Pro Mode & Film Style
        sectionTitle("专业模式与电影风格");
        LinearLayout modes = card(6);
        option(modes, PRO_VIDEO, "专业录像 V4 & LUT 修复", "Ultra", TAG_ULTRA_BG, TAG_ULTRA_FG,
                "启用 V4 布局、新版白平衡，并修复 Log 模式下 LUT 切换（无 LUT / Rec.709 / 自定义 .cube）");
        option(modes, HUMAN, "人文街拍 3.5 Pro 工具", "Ultra", TAG_ULTRA_BG, TAG_ULTRA_FG,
                "扩展测光选项与 6 档画幅比例");
        option(modes, FILM_STYLE, "录像电影风格 · Film Style", "融合版", TAG_MIX_BG, TAG_MIX_FG,
                "解锁 MultiStyleMergeFilm（电影感 / 电影色调、24fps、电影水印）；本机无原厂 bin 时使用内置 PNG 重采样 LUT");

        // Section 2: 3-ROM Filters & Styles
        sectionTitle("三机型滤镜与人像风格");
        LinearLayout looks = card(6);
        option(looks, PHOTO_ULTRA, "旗舰 & 电影胶片滤镜", "Ultra+S60", TAG_MIX_BG, TAG_MIX_FG,
                "拍照/专业/人文补充：暖光、冷影、晴天、新蔡司自然、人文银盐，以及经典电影/当代/柔灰/浓彩等 12 款");
        option(looks, PORTRAIT_S60, "S60 拍立得四色 & 人像/风光", "S60+Ultra", TAG_S60_BG, TAG_S60_FG,
                "人像模式补充拍立得 生动/冷胶/拾遗/暖阳 + S60 人像风格 8 款（前后置），风光补充新蔡司自然");
        option(looks, VIDEO_LUT, "录像 & 电影人像全量 LUT", "Ultra", TAG_ULTRA_BG, TAG_ULTRA_FG,
                "补全 5207/5219、经典电影、中性白、清冷银盐、日光胶片等全部 22 款本机视频色彩");
        option(looks, PHOTO_CLASSIC, "更多经典 / 城市 / 风景滤镜", "本机隐藏", TAG_ULTRA_BG, TAG_ULTRA_FG,
                "拍照/专业补充黑金城市、赛博朋克、镰仓、新宿、普罗旺斯等 19 款隐藏滤镜");

        // Section 3: Local V7 Watermarks
        sectionTitle("三机型本机 V7 水印");
        LinearLayout frames = card(6);
        option(frames, WM_PRO, "旗舰 / 复古 / 旅拍 / 柔光环水印", "11 款", TAG_MIX_BG, TAG_MIX_FG,
                "蔡司上下边、蓝图边框/内嵌、色调边框、双框定制、复古时间戳、地点虚化、签到及柔光环系列");
        option(frames, WM_COLLAB, "联名限定水印（已解除过期限制）", "7 款", TAG_S60_BG, TAG_S60_FG,
                "S60 罗小黑、光遇 + 上海迪士尼 2026 五款（米奇/朱迪/布鲁托/奇奇蒂蒂/唐老鸭）");
        option(frames, WM_CAMPUS, "高校限定水印（可选）", "13 款", TAG_ULTRA_BG, TAG_ULTRA_FG,
                "毕业季、校徽、留言、华科、浙大校园系列水印");

        // Status & Action bar
        status = label(body, "", 13, BLUE, true, 16);
        status.setPadding(dp(4), 0, dp(4), 0);

        body.addView(action("保存并重开相机", BLUE, 0xffffffff, 14, 15, v -> save(true)), lp(10));

        LinearLayout footerRow = new LinearLayout(this);
        footerRow.setOrientation(LinearLayout.HORIZONTAL);
        body.addView(footerRow, lp(8));
        footerRow.addView(action("仅保存", CARD, BLUE, 12, 14, v -> save(false)),
                new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams fRight = new LinearLayout.LayoutParams(0, -2, 1);
        fRight.leftMargin = dp(10);
        footerRow.addView(action("核对相机读取", CARD, BLUE, 12, 14, v -> check()), fRight);

        label(body, "仅保存无需 Root；重开和核对仅在点击时调用 su，读取当前相机进程的 X300Fix CONFIG 日志。", 11, SUB, false, 10);

        select(state != null && state.containsKey("draft") ? state.getInt("draft")
                : saved == null ? RECOMMENDED : bits(saved));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putInt("draft", selection());
        super.onSaveInstanceState(state);
    }

    private void save(boolean restart) {
        if (busy) return;
        if (!sharedReady) {
            message("LSPosed 共享配置未接管，请在 LSPosed 启用模块后重开本应用");
            return;
        }
        String next = pack(System.currentTimeMillis(), selection());
        try {
            if (!prefs.edit().putString(KEY, next).commit()) {
                message("保存失败，请检查模块安装状态。");
                return;
            }
        } catch (Exception e) {
            message("保存失败，请检查 LSPosed 共享配置。");
            return;
        }
        saved = next;
        if (!restart) {
            message("已保存。请强行停止原相机后重新打开。");
            return;
        }
        runCommand(true);
    }

    private void check() {
        if (busy) return;
        if (saved == null || bits(saved) != selection()) {
            message("请先保存当前配置。");
            return;
        }
        runCommand(false);
    }

    private void runCommand(final boolean restart) {
        busy = true;
        status.setText(restart ? "已保存，正在重开相机…" : "正在核对相机读取的配置…");
        final String expected = saved;
        new Thread(() -> {
            String cmd = restart
                    ? "am force-stop com.android.camera && ! pidof com.android.camera >/dev/null"
                    : "set -- $(pidof com.android.camera); [ $# -eq 1 ] || exit 4; "
                      + "logcat -b all -d --pid=$1 -s 'X300Fix:I' '*:S' | grep -F 'CONFIG ' | tail -n 1";
            boolean ok = false;
            String log = "";
            Process proc = null;
            try {
                proc = new ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start();
                if (proc.waitFor(10, TimeUnit.SECONDS)) {
                    ok = proc.exitValue() == 0;
                    if (ok && !restart) {
                        try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                if (line.contains("CONFIG ")) log = line;
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (proc != null && proc.isAlive()) proc.destroyForcibly();
            }
            final boolean success = ok;
            final String record = log;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                busy = false;
                if (!success) {
                    message(restart ? "配置已保存。请手动强行停止相机后重新打开。" : "未读到日志。请先打开相机，并检查 Root 授权。");
                    return;
                }
                if (restart) {
                    try {
                        Intent i = getPackageManager().getLaunchIntentForPackage(CAM);
                        if (i == null) i = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).setPackage(CAM);
                        status.setText("配置已保存，相机启动后可返回核对读取状态。");
                        startActivity(i);
                    } catch (Exception e) {
                        message("配置已保存，请手动打开原相机。");
                    }
                    return;
                }
                Matcher m = Pattern.compile("CONFIG (" + VALUE_PATTERN + ") source=LSPosed").matcher(record);
                if (!m.find()) {
                    message("没有当前相机的配置记录，请检查 LSPosed 作用域或重开相机。");
                    return;
                }
                String actual = m.group(1);
                boolean matched = actual.equals(expected);
                status.setTextColor(matched ? GREEN_FG : RED_FG);
                status.setText((matched ? "✓ 相机已成功读取当前配置" : "× 相机仍在使用旧配置，请重开")
                        + "\n相机：" + actual + "\n已存：" + expected);
            });
        }, "x300-user-action").start();
    }
}
