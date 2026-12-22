package io.github.z905888415_beep.x300camerapro;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static io.github.z905888415_beep.x300camerapro.Options.*;

public final class MainActivity extends Activity {
    /** 一项功能在界面上的全部文字。 */
    private static final class Feature {
        final int bit;
        final String title, source, amount, detail;

        Feature(int bit, String title, String source, String amount, String detail) {
            this.bit = bit;
            this.title = title;
            this.source = source;
            this.amount = amount;
            this.detail = detail;
        }
    }

    private static final String[] TAB_NAMES = {"总览", "专业", "滤镜", "水印"};
    private static final int[] TAB_GLYPHS = {R.drawable.glyph_overview, R.drawable.glyph_pro,
            R.drawable.glyph_filter, R.drawable.glyph_watermark};
    private static final String[] PAGE_TITLES = {"X300 相机增强", "专业与电影风格", "滤镜与人像风格", "相机水印"};

    private static final Feature[][] PAGES = {
        {},
        {
            new Feature(PRO_VIDEO, "专业录像 V4 与 LUT", "Ultra · 推荐", "V4",
                    "启用 V4 布局、新版白平衡，并修复 Log 模式下 LUT 切换（灰片 / Rec.709 / HLG）。本机只认自带的 Log LUT，导入的 .cube 会显示成 Rec.709。"),
            new Feature(HUMAN, "人文街拍 3.5 Pro", "Ultra · 推荐", "6 档画幅",
                    "扩展测光选项与 6 档画幅比例。"),
            new Feature(FILM_STYLE, "录像电影风格", "X500 融合版 · 可选", "24 FPS",
                    "电影感 / 电影色调、24fps 与电影边框水印。电影组 6 款由相机 App 上色，4K 也能用；冷白、负片等原厂滤镜仍只到 1080p 30fps，选它们会切到 1080p。"),
        },
        {
            new Feature(PHOTO_ULTRA, "旗舰与电影胶片滤镜", "Ultra + S60 · 推荐", "15 款",
                    "拍照 / 专业 / 人文补充暖光、冷影、晴天、新蔡司自然、人文银盐、经典电影、当代、柔灰、浓彩等。"),
            new Feature(PORTRAIT_S60, "S60 拍立得与人像", "S60 + Ultra · 推荐", "12 款",
                    "拍立得生动 / 冷胶 / 拾遗 / 暖阳，S60 人像 8 款（前后置），风光补新蔡司自然。"),
            new Feature(VIDEO_LUT, "录像与电影人像 LUT", "Ultra · 推荐", "22 款",
                    "补全 5207 / 5219、经典电影、中性白、清冷银盐、日光胶片等。驱动不认这些颜色，录像时改由相机 App 上色；HDR、Log 和 60 帧以上不生效。"),
            new Feature(PHOTO_CLASSIC, "经典城市风景滤镜", "本机隐藏 · 可选", "19 款",
                    "拍照 / 专业补充黑金城市、赛博朋克、镰仓、新宿、普罗旺斯等隐藏滤镜。"),
        },
        {
            new Feature(WM_PRO, "旗舰复古旅拍水印", "三机型 + X500 · 推荐", "12 款",
                    "蔡司上下边、蓝图边框、色调边框、双框定制、复古时间戳、地点虚化、签到、柔光环，新增坐标无框。"),
            new Feature(WM_COLLAB, "联名限定水印", "已解除过期限制 · 推荐", "7 款",
                    "罗小黑、光遇，上海迪士尼 2026 五款（米奇、朱迪、布鲁托、奇奇蒂蒂、唐老鸭）。"),
            new Feature(WM_CAMPUS, "高校限定水印", "V7 模板 · 可选", "13 款",
                    "毕业季、校徽、留言、华科、浙大校园系列。"),
        },
    };

    /** 按钮文字与写进水印的机型；空串为跟随手机。 */
    private static final String[][] MODELS = {
        {"跟随手机", ""}, {"X300 PRO", "vivo X300 Pro"}, {"X300 ULTRA", "vivo X300 Ultra"},
        {"X300S", "vivo X300s"}, {"X500", "vivo X500"}, {"X500 PRO", "vivo X500 Pro"},
    };

    /** 每页一块白色反转块：说明当前配置，并放保存动作。 */
    private final class SavePanel {
        final TextView changes = kit.label("", R.color.on_inverse_2);
        final TextView title = kit.title("", R.dimen.type_tile_title, R.color.on_inverse);
        final TextView detail = kit.prose("", R.color.on_inverse_2);
        final LinearLayout keys = kit.row();

        LinearLayout build() {
            LinearLayout tile = kit.wideTile(R.color.inverse);
            tile.addView(kit.caption(kit.label("当前配置", R.color.on_inverse_2), changes), Kit.fill(0));
            tile.addView(title, Kit.fill(kit.dp(10)));
            tile.addView(detail, Kit.fill(kit.dp(6)));
            keys.addView(kit.roundKey(R.drawable.glyph_restart, "保存并重开相机", true, v -> save(true)));
            keys.addView(new View(MainActivity.this), new LinearLayout.LayoutParams(0, 1, 1));
            keys.addView(kit.roundKey(R.drawable.glyph_save, "仅保存", false, v -> save(false)));
            tile.addView(keys, Kit.fill(kit.dp(12)));
            return tile;
        }
    }

    private final Map<Integer, ToggleView> switches = new LinkedHashMap<>();
    private final List<SavePanel> panels = new ArrayList<>();
    private final List<View> pages = new ArrayList<>();
    private final List<View> tabs = new ArrayList<>();
    private final List<TextView> plateHints = new ArrayList<>();
    private final List<NumeralView> plateNumbers = new ArrayList<>();
    private final List<TextView> modelChips = new ArrayList<>();
    private final StripView[] strips = new StripView[PAGES.length];
    private final TextView[] pageCounts = new TextView[PAGES.length];
    private final TextView[] pageStates = new TextView[PAGES.length];

    private Kit kit;
    private SharedPreferences prefs;
    private DialView dial;
    private NumeralView heroNumber;
    private TextView heroMode, checkResult, cameraValue, savedValue, modelValue, modelLength;
    private EditText modelField;
    private String saved, savedModel, cameraConfig;
    private boolean busy, ready;
    private boolean sharedReady;
    private int tab;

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

    // ---- 页面 ----

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        kit = new Kit(this);
        prefs = openPrefs();
        saved = prefs.getString(KEY, null);
        savedModel = cleanModel(prefs.getString(MODEL_KEY, ""));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(kit.color(R.color.canvas));
        FrameLayout stage = new FrameLayout(this);
        root.addView(stage);
        for (int i = 0; i < PAGES.length; i++) {
            LinearLayout body = kit.column();
            int side = kit.px(R.dimen.page_margin);
            body.setPadding(side, kit.dp(8), side, kit.px(R.dimen.scroll_tail));
            if (i == 0) buildOverview(body); else buildSection(body, i);
            ScrollView scroll = new ScrollView(this);
            scroll.setVerticalScrollBarEnabled(false);
            scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
            scroll.addView(body);
            stage.addView(scroll);
            pages.add(scroll);
        }
        View bar = buildTabBar();
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        int halo = kit.dp(6);
        p.leftMargin = p.rightMargin = kit.px(R.dimen.tab_bar_side) - halo;
        root.addView(bar, p);
        setContentView(root);
        layOutEdges(root, stage, bar, p, halo);

        boolean draft = state != null && state.containsKey("draft");
        modelField.setText(draft ? state.getString("model", "") : savedModel);
        select(draft ? state.getInt("draft") : saved == null ? RECOMMENDED : bits(saved));
        ready = true;
        open(state == null ? 0 : state.getInt("tab"));
        refresh();
    }

    /** 画布铺到状态栏和手势条下面；键盘弹出时收起标签栏，让输入框留在可见区域。 */
    @SuppressWarnings("deprecation")
    private void layOutEdges(View root, View stage, View bar, FrameLayout.LayoutParams barParams, int halo) {
        root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop(), bottom = insets.getSystemWindowInsetBottom();
            boolean typing = bottom > kit.dp(120);
            stage.setPadding(0, top, 0, typing ? bottom : 0);
            bar.setVisibility(typing ? View.GONE : View.VISIBLE);
            barParams.bottomMargin = Math.max(kit.px(R.dimen.tab_bar_bottom), bottom + kit.dp(8)) - halo;
            bar.setLayoutParams(barParams);
            return insets.consumeSystemWindowInsets();
        });
    }

    private LinearLayout header(LinearLayout body, String kicker, String title, View... trailing) {
        LinearLayout head = kit.row();
        head.setGravity(Gravity.BOTTOM);
        int inset = kit.px(R.dimen.header_inset);
        head.setPadding(inset, 0, inset, 0);
        LinearLayout names = kit.column();
        names.addView(kit.label(kicker, R.color.text_2), Kit.fill(0));
        names.addView(kit.title(title, R.dimen.type_screen_title, R.color.text_1), Kit.fill(kit.dp(5)));
        head.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout end = kit.column();
        end.setGravity(Gravity.END);
        end.setPadding(kit.dp(8), 0, 0, kit.dp(4));
        for (int i = 0; i < trailing.length; i++) {
            LinearLayout.LayoutParams p = Kit.wrap(0);
            p.topMargin = i == 0 ? 0 : kit.dp(5);
            if (trailing[i] instanceof TextView) ((TextView) trailing[i]).setGravity(Gravity.END);
            end.addView(trailing[i], p);
        }
        head.addView(end);
        body.addView(head, Kit.fill(0));
        return head;
    }

    private void addTile(LinearLayout body, View tile) {
        body.addView(tile, Kit.fill(kit.px(R.dimen.tile_gap)));
    }

    private void addSavePanel(LinearLayout body) {
        SavePanel panel = new SavePanel();
        panels.add(panel);
        addTile(body, panel.build());
    }

    private void buildOverview(LinearLayout body) {
        String kicker = "PD2509 · 相机 16.3.2.62";
        if (sharedReady) {
            header(body, kicker, PAGE_TITLES[0], kit.label("配置就绪", R.color.text_1),
                    kit.label("V" + versionName(), R.color.text_2));
        } else {
            header(body, kicker, PAGE_TITLES[0], kit.alertCapsule("未接管"));
        }
        addTile(body, buildHero());
        addSavePanel(body);

        LinearLayout presets = kit.row();
        presets.addView(preset("推荐配置", RECOMMENDED), Kit.share(0, kit.px(R.dimen.plate_height)));
        presets.addView(preset("全部开启", AVAILABLE),
                Kit.share(kit.px(R.dimen.tile_gap), kit.px(R.dimen.plate_height)));
        presets.addView(preset("全部关闭", 0),
                Kit.share(kit.px(R.dimen.tile_gap), kit.px(R.dimen.plate_height)));
        addTile(body, presets);

        LinearLayout check = kit.wideTile(R.color.tile);
        checkResult = kit.label("未核对", R.color.text_1);
        check.addView(kit.caption(kit.label("相机读取核对", R.color.text_2), checkResult), Kit.fill(0));
        cameraValue = kit.value("—");
        savedValue = kit.value("—");
        check.addView(kit.leader(kit.label("相机", R.color.text_2), cameraValue), Kit.fill(kit.dp(6)));
        check.addView(kit.leader(kit.label("已存", R.color.text_2), savedValue), Kit.fill(0));
        check.addView(kit.chip("核对相机读取", v -> check()), Kit.fill(kit.dp(8)));
        check.addView(kit.prose("仅保存无需 Root。重开和核对只在点击时调用 su，读取相机的 X300Fix 日志。",
                R.color.text_2), Kit.fill(kit.dp(12)));
        addTile(body, check);
    }

    private View buildHero() {
        boolean compact = getResources().getConfiguration().screenWidthDp < 385;
        int number = kit.px(compact ? R.dimen.type_hero_compact : R.dimen.type_hero);
        int inset = kit.px(R.dimen.caption_inset);

        FrameLayout hero = new FrameLayout(this);
        hero.setBackground(kit.plate(R.color.tile, R.dimen.radius_wide));
        hero.setClipChildren(false);
        hero.setMinimumHeight(kit.px(compact ? R.dimen.hero_height_compact : R.dimen.hero_height));

        LinearLayout captions = kit.column();
        captions.addView(kit.label("三机型融合", R.color.text_1));
        captions.addView(kit.label("共 " + Integer.bitCount(AVAILABLE) + " 项", R.color.text_2), Kit.fill(kit.dp(6)));
        heroMode = kit.label("", R.color.text_2);
        captions.addView(heroMode, Kit.fill(kit.dp(6)));
        FrameLayout.LayoutParams c = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        c.leftMargin = c.topMargin = inset;
        hero.addView(captions, c);

        dial = new DialView(kit, kit.px(compact ? R.dimen.object_size_compact : R.dimen.object_size),
                Integer.bitCount(AVAILABLE));
        FrameLayout.LayoutParams d = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        d.rightMargin = d.topMargin = kit.px(R.dimen.object_inset);
        hero.addView(dial, d);

        heroNumber = new NumeralView(kit, number, "功能", "已启用");
        FrameLayout.LayoutParams n = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        n.leftMargin = n.bottomMargin = kit.px(R.dimen.tile_padding_wide);
        hero.addView(heroNumber, n);
        return hero;
    }

    private View preset(String name, int value) {
        LinearLayout plate = kit.column();
        plate.setBackground(kit.plate(R.color.tile, R.dimen.radius_tile));
        plate.setPadding(kit.dp(13), kit.dp(14), kit.dp(8), kit.dp(14));
        plate.addView(kit.smallLabel(name, R.color.text_2));
        plate.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1));
        NumeralView number = new NumeralView(kit, kit.px(R.dimen.type_plate), "功能", "开启");
        number.set(Integer.bitCount(value));
        plate.addView(number, Kit.wrap(0));
        plate.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1));
        TextView hint = kit.smallLabel("", R.color.text_3);
        hint.setTag(value);
        plate.addView(hint);
        plateNumbers.add(number);
        plateHints.add(hint);
        plate.setContentDescription(name + "，" + Integer.bitCount(value) + " 项");
        kit.pressable(plate, v -> {
            // 全部关闭要做到相机里没有任何改动，所以水印机型也一起还原。
            if (value == 0) modelField.setText("");
            select(value);
        });
        return plate;
    }

    private void buildSection(LinearLayout body, int page) {
        pageCounts[page] = kit.label("", R.color.text_1);
        pageStates[page] = kit.label("", R.color.text_2);
        header(body, "X300 相机增强 · " + TAB_NAMES[page], PAGE_TITLES[page], pageCounts[page], pageStates[page]);
        strips[page] = new StripView(kit, PAGES[page].length);
        addTile(body, strips[page]);
        if (page == 3) addTile(body, buildModelTile());
        for (Feature f : PAGES[page]) addTile(body, buildFeature(f));
        addSavePanel(body);
    }

    private View buildFeature(Feature f) {
        LinearLayout tile = kit.wideTile(R.color.tile);
        tile.setPadding(tile.getPaddingLeft(), tile.getPaddingTop(), tile.getPaddingRight(), kit.dp(8));
        ToggleView toggle = new ToggleView(kit);
        toggle.setContentDescription(f.title);
        LinearLayout head = kit.row();
        head.addView(kit.title(f.title, R.dimen.type_row_title, R.color.text_1),
                new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(toggle, Kit.wrap(kit.dp(10)));
        tile.addView(head, Kit.fill(0));
        tile.addView(kit.prose(f.detail, R.color.text_2), Kit.fill(kit.dp(8)));
        tile.addView(kit.leader(kit.label(f.source.toUpperCase(java.util.Locale.ROOT), R.color.text_2),
                kit.value(f.amount)), Kit.fill(kit.dp(6)));
        switches.put(f.bit, toggle);
        toggle.setOnCheckedChangeListener((button, on) -> refresh());
        kit.pressable(tile, v -> toggle.toggle());
        return tile;
    }

    private View buildModelTile() {
        LinearLayout tile = kit.wideTile(R.color.tile);
        modelLength = kit.label("", R.color.text_2);
        tile.addView(kit.caption(kit.label("水印机型", R.color.text_1), modelLength), Kit.fill(0));

        modelField = new EditText(this);
        modelField.setTypeface(kit.title("", R.dimen.type_field, R.color.text_1).getTypeface());
        modelField.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.type_field));
        modelField.setTextColor(kit.color(R.color.text_1));
        modelField.setHintTextColor(kit.color(R.color.text_3));
        modelField.setHint("跟随手机 · " + phoneModel());
        modelField.setContentDescription("水印机型");
        modelField.setSingleLine(true);
        modelField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        modelField.setImeOptions(EditorInfo.IME_ACTION_DONE);
        modelField.setFilters(new InputFilter[]{new InputFilter.LengthFilter(MODEL_MAX)});
        modelField.setPadding(kit.dp(14), 0, kit.dp(14), 0);
        modelField.setMinHeight(kit.px(R.dimen.field_height));
        modelField.setBackground(fieldPlate(false));
        modelField.setOnFocusChangeListener((v, on) -> v.setBackground(fieldPlate(on)));
        modelField.setOnEditorActionListener((v, action, event) -> {
            doneTyping();
            return false;
        });
        modelField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                refresh();
            }
        });
        // 让焦点先落在这里，打开页面时不会自动弹键盘。
        tile.setFocusableInTouchMode(true);
        tile.addView(modelField, Kit.fill(kit.dp(10)));

        LinearLayout line = null;
        for (int i = 0; i < MODELS.length; i++) {
            final String model = MODELS[i][1];
            if (i % 3 == 0) {
                line = kit.row();
                tile.addView(line, Kit.fill(kit.dp(8)));
            }
            TextView chip = kit.chip(MODELS[i][0], v -> {
                modelField.setText(model);
                doneTyping();
            });
            modelChips.add(chip);
            line.addView(chip, Kit.share(i % 3 == 0 ? 0 : kit.dp(8), kit.px(R.dimen.chip_height)));
        }
        modelValue = kit.value("");
        tile.addView(kit.leader(kit.label("水印显示", R.color.text_2), modelValue), Kit.fill(kit.dp(8)));
        tile.addView(kit.prose("照片水印的品牌标是图片，固定为 vivo，只能改后面的机型；电影边框按输入原样显示。不改 EXIF 和系统机型。", R.color.text_2),
                Kit.fill(kit.dp(4)));
        return tile;
    }

    private GradientDrawable fieldPlate(boolean focused) {
        GradientDrawable d = kit.plate(R.color.raised, R.dimen.radius_field);
        if (focused) d.setStroke(kit.px(R.dimen.field_outline), kit.color(R.color.inverse));
        return d;
    }

    private void doneTyping() {
        modelField.clearFocus();
        ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(modelField.getWindowToken(), 0);
    }

    private View buildTabBar() {
        LinearLayout bar = kit.row();
        bar.setBackground(kit.plate(R.color.tile, R.dimen.radius_full));
        bar.setPadding(kit.dp(6), kit.dp(6), kit.dp(6), kit.dp(6));
        for (int i = 0; i < TAB_NAMES.length; i++) {
            final int index = i;
            LinearLayout item = kit.column();
            item.setGravity(Gravity.CENTER);
            item.addView(kit.glyph(TAB_GLYPHS[i], R.color.text_1, kit.px(R.dimen.tab_glyph)));
            TextView name = kit.title(TAB_NAMES[i], R.dimen.type_tab, R.color.text_1);
            LinearLayout.LayoutParams p = Kit.wrap(0);
            p.topMargin = kit.dp(3);
            item.addView(name, p);
            item.setContentDescription(TAB_NAMES[i]);
            kit.pressable(item, v -> open(index));
            bar.addView(item, new LinearLayout.LayoutParams(0, -1, 1));
            tabs.add(item);
        }
        // 外圈一道画布色，内容滑到下面时标签栏仍与同色面板分得开。
        FrameLayout halo = new FrameLayout(this);
        halo.setBackground(kit.plate(R.color.canvas, R.dimen.radius_full));
        int pad = kit.dp(6);
        halo.setPadding(pad, pad, pad, pad);
        halo.addView(bar, new FrameLayout.LayoutParams(-1, kit.px(R.dimen.tab_bar_height)));
        return halo;
    }

    private void open(int index) {
        if (index != tab && modelField.hasFocus()) doneTyping();
        tab = index;
        for (int i = 0; i < pages.size(); i++) {
            pages.get(i).setVisibility(i == index ? View.VISIBLE : View.GONE);
            tabs.get(i).setBackground(i == index ? kit.plate(R.color.raised, R.dimen.radius_full) : null);
            tabs.get(i).setSelected(i == index);
        }
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName.replaceAll("-.*", "");
        } catch (Exception e) {
            return "";
        }
    }

    /** 相机默认写进水印的机型名，与相机读同一个系统属性。 */
    private static String phoneModel() {
        try {
            Object name = Class.forName("android.os.SystemProperties").getMethod("get", String.class)
                    .invoke(null, "ro.vivo.market.name");
            if (name instanceof String && !((String) name).isEmpty()) return (String) name;
        } catch (Exception ignored) {
        }
        return Build.MODEL;
    }

    // ---- 状态 ----

    private int selection() {
        int result = 0;
        for (Map.Entry<Integer, ToggleView> e : switches.entrySet()) {
            if (e.getValue().isChecked()) result |= e.getKey();
        }
        return result & AVAILABLE;
    }

    private String model() {
        return cleanModel(modelField.getText().toString());
    }

    private void select(int value) {
        boolean was = ready;
        ready = false;
        for (Map.Entry<Integer, ToggleView> e : switches.entrySet()) {
            e.getValue().setChecked((value & e.getKey()) != 0);
        }
        ready = was;
        refresh();
    }

    private int changes(int b, String model) {
        return Integer.bitCount(b ^ (saved == null ? 0 : bits(saved))) + (model.equals(savedModel) ? 0 : 1);
    }

    private void refresh() {
        if (!ready) return;
        int b = selection();
        String model = model();
        int count = Integer.bitCount(b);
        int changed = changes(b, model);

        heroNumber.set(count);
        dial.set(count);
        heroMode.setText(b == RECOMMENDED ? "推荐配置" : b == AVAILABLE ? "全部开启" : b == 0 ? "全部关闭" : "自定义");
        for (int i = 0; i < plateHints.size(); i++) {
            boolean on = (Integer) plateHints.get(i).getTag() == b;
            plateHints.get(i).setText(on ? "使用中" : "点按使用");
            plateHints.get(i).setTextColor(kit.color(on ? R.color.text_1 : R.color.text_3));
            plateNumbers.get(i).dim(kit.color(on ? R.color.text_1 : R.color.text_2));
        }
        for (int p = 1; p < PAGES.length; p++) {
            boolean[] cells = new boolean[PAGES[p].length];
            int on = 0;
            for (int i = 0; i < cells.length; i++) {
                cells[i] = (b & PAGES[p][i].bit) != 0;
                if (cells[i]) on++;
            }
            strips[p].set(cells);
            pageCounts[p].setText(on + " / " + cells.length + " 已开");
            pageStates[p].setText(!sharedReady ? "未接管" : saved == null || changed > 0 ? "待保存" : "已保存");
        }
        for (int i = 0; i < MODELS.length; i++) kit.chipSelected(modelChips.get(i), MODELS[i][1].equals(model));
        modelLength.setText(modelField.length() + " / " + MODEL_MAX);
        modelValue.setText(model.isEmpty() ? phoneModel() : ModelNameFix.shown(model));
        savedValue.setText(saved == null ? "—" : saved);
        cameraValue.setText(cameraConfig == null ? "—" : cameraConfig);

        if (busy) return;
        if (!sharedReady) {
            show("未接管", "请在 LSPosed 中启用模块并勾选「相机」，然后重开本应用。");
        } else if (saved == null) {
            show("待保存", "尚未写入配置，保存并重开相机后生效。");
        } else if (changed > 0) {
            show("待保存", "配置已修改，保存并重开相机后生效。");
        } else {
            show("已保存", "重开相机后生效。");
        }
        String note = saved == null ? count + " / " + switches.size() + " 项"
                : changed > 0 ? changed + " 处改动" : count + " / " + switches.size() + " 项";
        for (SavePanel panel : panels) panel.changes.setText(note);
    }

    private void show(String title, String detail) {
        for (SavePanel panel : panels) {
            panel.title.setText(title);
            panel.detail.setText(detail);
            panel.keys.setAlpha(busy ? 0.5f : 1f);
        }
    }

    private void message(String title, String detail) {
        show(title, detail);
        Toast.makeText(this, detail, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putInt("draft", selection());
        state.putString("model", modelField.getText().toString());
        state.putInt("tab", tab);
        super.onSaveInstanceState(state);
    }

    // ---- 动作 ----

    private void save(boolean restart) {
        if (busy) return;
        if (!sharedReady) {
            message("未接管", "LSPosed 共享配置未接管，请在 LSPosed 启用模块后重开本应用。");
            return;
        }
        String next = pack(System.currentTimeMillis(), selection());
        String model = model();
        try {
            if (!prefs.edit().putString(KEY, next).putString(MODEL_KEY, model).commit()) {
                message("保存失败", "请检查模块安装状态。");
                return;
            }
        } catch (Exception e) {
            message("保存失败", "请检查 LSPosed 共享配置。");
            return;
        }
        saved = next;
        savedModel = model;
        cameraConfig = null;
        checkResult.setText("未核对");
        refresh();
        if (!restart) {
            message("已保存", "请强行停止原相机后重新打开。");
            return;
        }
        runCommand(true);
    }

    private void check() {
        if (busy) return;
        if (saved == null || changes(selection(), model()) > 0) {
            message("待保存", "请先保存当前配置，再核对相机读取。");
            return;
        }
        runCommand(false);
    }

    /**
     * 部分系统把全局日志级别设为只留错误，模块的 CONFIG 记录会被丢掉，所以先单独放开 X300Fix 这一个标签。
     * 退出码 4 = 相机没在运行；5 = 刚放开日志，这次相机启动时的记录已经丢了；6 = 日志正常但没有记录。
     */
    private static final String RESTART = "[ -n \"$(getprop log.tag.X300Fix)\" ] || setprop log.tag.X300Fix I; "
            + "am force-stop com.android.camera && ! pidof com.android.camera >/dev/null";
    private static final String CHECK = "set -- $(pidof com.android.camera); [ $# -eq 1 ] || exit 4; "
            + "r=$(logcat -b all -d --pid=$1 -s 'X300Fix:I' '*:S' | grep -F 'CONFIG ' | tail -n 1); "
            + "if [ -n \"$r\" ]; then echo \"$r\"; exit 0; fi; "
            + "[ -n \"$(getprop log.tag.X300Fix)\" ] && exit 6; setprop log.tag.X300Fix I; exit 5";

    private void runCommand(final boolean restart) {
        busy = true;
        if (restart) show("正在重开", "已保存，正在重开相机…");
        else show("正在核对", "正在核对相机读取的配置…");
        final String expected = saved;
        new Thread(() -> {
            int code = -1;
            String log = "";
            Process proc = null;
            try {
                proc = new ProcessBuilder("su", "-c", restart ? RESTART : CHECK).redirectErrorStream(true).start();
                if (proc.waitFor(10, TimeUnit.SECONDS)) {
                    code = proc.exitValue();
                    if (code == 0 && !restart) {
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
            final int result = code;
            final String record = log;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                busy = false;
                if (restart) finishRestart(result == 0); else finishCheck(result, record, expected);
            });
        }, "x300-user-action").start();
    }

    private void finishRestart(boolean stopped) {
        if (!stopped) {
            message("已保存", "请手动强行停止相机后重新打开。");
            return;
        }
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage(CAM);
            if (i == null) i = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).setPackage(CAM);
            show("已保存", "相机启动后，可返回总览核对读取状态。");
            startActivity(i);
        } catch (Exception e) {
            message("已保存", "请手动打开原相机。");
        }
    }

    private void finishCheck(int code, String record, String expected) {
        checkResult.setText("未读到");
        if (code == 5) {
            message("需要重开", "系统屏蔽了模块日志，现已放开。请重开相机后再核对一次。");
            return;
        }
        if (code != 0 && code != 6) {
            message("未读到日志", "请先打开相机，并检查 Root 授权。");
            return;
        }
        Matcher m = Pattern.compile("CONFIG (" + VALUE_PATTERN + ") source=LSPosed").matcher(record);
        if (!m.find()) {
            message("没有记录", "当前相机没有配置记录，请检查 LSPosed 作用域或重开相机。");
            return;
        }
        cameraConfig = m.group(1);
        boolean matched = cameraConfig.equals(expected);
        cameraValue.setText(cameraConfig);
        checkResult.setText(matched ? "✓ 一致" : "× 不一致");
        if (matched) show("已生效", "✓ 相机已成功读取当前配置。");
        else show("仍是旧配置", "× 相机仍在使用旧配置，请重开相机。");
    }
}
