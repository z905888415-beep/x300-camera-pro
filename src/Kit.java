package io.github.z905888415_beep.x300camerapro;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.StateListAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Matte Sculpt 组件库。所有数值取自 res/values/tokens.xml，这里只负责拼装。 */
final class Kit {
    private static final int[] PRESSED = {android.R.attr.state_pressed};

    final Context context;
    private final Resources res;
    /** 大数字；系统没有压缩体，用窄体最重字重再横向收窄。 */
    final Typeface compressed = Typeface.create(Typeface.create("sans-serif-condensed", Typeface.NORMAL), 900, false);
    final Typeface condensed = Typeface.create(Typeface.create("sans-serif-condensed", Typeface.NORMAL), 800, false);
    private final Typeface heavy = Typeface.create(Typeface.DEFAULT, 800, false);
    private final Typeface prose = Typeface.create(Typeface.DEFAULT, 500, false);
    private final Typeface mono = Typeface.create(Typeface.MONOSPACE, 500, false);
    private final Typeface monoStrong = Typeface.create(Typeface.MONOSPACE, 700, false);

    Kit(Context context) {
        this.context = context;
        this.res = context.getResources();
    }

    int color(int id) {
        return context.getColor(id);
    }

    int px(int dimen) {
        return res.getDimensionPixelSize(dimen);
    }

    int dp(float n) {
        return Math.round(n * res.getDisplayMetrics().density);
    }

    /** 把字形横向收窄到每个数字 em 倍字号宽，字体换了也保持同样的瘦高比例。 */
    static void squeeze(Paint paint, float em) {
        paint.setTextScaleX(1f);
        float digit = paint.measureText("0");
        if (digit > 0) paint.setTextScaleX(Math.min(1f, em * paint.getTextSize() / digit));
    }

    // ---- 容器 ----

    GradientDrawable plate(int colorId, int radiusId) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color(colorId));
        d.setCornerRadius(px(radiusId));
        return d;
    }

    LinearLayout column() {
        LinearLayout v = new LinearLayout(context);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    LinearLayout row() {
        LinearLayout v = new LinearLayout(context);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    LinearLayout wideTile(int colorId) {
        LinearLayout v = column();
        v.setBackground(plate(colorId, R.dimen.radius_wide));
        int side = px(R.dimen.tile_padding_wide), top = px(R.dimen.tile_padding);
        v.setPadding(side, top, side, top);
        return v;
    }

    static LinearLayout.LayoutParams fill(int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = top;
        return p;
    }

    static LinearLayout.LayoutParams wrap(int left) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.leftMargin = left;
        return p;
    }

    static LinearLayout.LayoutParams share(int left, int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, height, 1);
        p.leftMargin = left;
        return p;
    }

    // ---- 文字 ----

    private TextView text(String s, int sizeId, int colorId, Typeface face) {
        TextView t = new TextView(context);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(sizeId));
        t.setTextColor(color(colorId));
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    TextView label(String s, int colorId) {
        TextView t = text(s, R.dimen.type_label, colorId, mono);
        t.setLetterSpacing(0.06f);
        t.setMaxLines(1);
        return t;
    }

    TextView smallLabel(String s, int colorId) {
        TextView t = label(s, colorId);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.type_label_small));
        return t;
    }

    TextView title(String s, int sizeId, int colorId) {
        TextView t = text(s, sizeId, colorId, heavy);
        t.setMaxLines(1);
        return t;
    }

    TextView prose(String s, int colorId) {
        TextView t = text(s, R.dimen.type_prose, colorId, prose);
        t.setLineSpacing(0, 1.18f);
        return t;
    }

    TextView value(String s) {
        TextView t = text(s, R.dimen.type_row_value, R.color.text_1, condensed);
        squeeze(t.getPaint(), 0.45f);
        t.setMaxLines(1);
        return t;
    }

    // ---- 行与控件 ----

    /** 标签 — 细线 — 值。 */
    LinearLayout leader(TextView label, View value) {
        LinearLayout row = row();
        row.setMinimumHeight(px(R.dimen.leader_row));
        row.addView(label);
        View line = new View(context);
        line.setBackgroundColor(color(R.color.divider));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, px(R.dimen.hairline), 1);
        p.leftMargin = p.rightMargin = px(R.dimen.leader_gap);
        row.addView(line, p);
        row.addView(value);
        return row;
    }

    /** 左右各一条标签的抬头行。 */
    LinearLayout caption(TextView left, TextView right) {
        LinearLayout row = row();
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        right.setGravity(Gravity.END);
        row.addView(right);
        return row;
    }

    TextView chip(String s, View.OnClickListener click) {
        TextView t = label(s, R.color.text_1);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(px(R.dimen.chip_height));
        t.setPadding(dp(6), 0, dp(6), 0);
        t.setBackground(plate(R.color.raised, R.dimen.radius_full));
        pressable(t, click);
        return t;
    }

    void chipSelected(TextView chip, boolean on) {
        chip.setBackground(plate(on ? R.color.inverse : R.color.raised, R.dimen.radius_full));
        chip.setTextColor(color(on ? R.color.on_inverse : R.color.text_1));
        chip.setSelected(on);
    }

    ImageView glyph(int drawable, int colorId, int size) {
        ImageView v = new ImageView(context);
        v.setImageResource(drawable);
        v.setImageTintList(ColorStateList.valueOf(color(colorId)));
        v.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        return v;
    }

    /** 白色反转块上的圆键：主键墨底白图，次键浅灰底墨图，右侧跟一条标签。 */
    LinearLayout roundKey(int drawable, String name, boolean primary, View.OnClickListener click) {
        FrameLayout key = new FrameLayout(context);
        key.setBackground(plate(primary ? R.color.on_inverse : R.color.on_inverse_raised, R.dimen.radius_full));
        key.addView(glyph(drawable, primary ? R.color.inverse : R.color.on_inverse, dp(18)),
                new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        LinearLayout row = row();
        row.setMinimumHeight(px(R.dimen.touch_min));
        row.addView(key, new LinearLayout.LayoutParams(px(R.dimen.round_key), px(R.dimen.round_key)));
        TextView t = label(name, R.color.on_inverse);
        t.setTypeface(monoStrong);
        row.addView(t, wrap(dp(9)));
        row.setContentDescription(name);
        pressable(row, click);
        return row;
    }

    LinearLayout alertCapsule(String s) {
        LinearLayout row = row();
        row.setBackground(plate(R.color.signal_amber, R.dimen.radius_full));
        row.setMinimumHeight(px(R.dimen.capsule_height));
        row.setPadding(dp(10), 0, dp(10), 0);
        row.addView(glyph(R.drawable.glyph_alert, R.color.on_inverse, dp(11)));
        TextView t = label(s, R.color.on_inverse);
        t.setTypeface(monoStrong);
        row.addView(t, wrap(dp(5)));
        return row;
    }

    /** 可点元素按下时缩到 0.97，不变色。 */
    void pressable(View v, View.OnClickListener click) {
        StateListAnimator a = new StateListAnimator();
        a.addState(PRESSED, scale(v, 0.97f, 80));
        a.addState(new int[0], scale(v, 1f, 160));
        v.setStateListAnimator(a);
        v.setOnClickListener(click);
    }

    private static ObjectAnimator scale(View v, float to, int ms) {
        return ObjectAnimator.ofPropertyValuesHolder(v,
                PropertyValuesHolder.ofFloat(View.SCALE_X, to),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, to)).setDuration(ms);
    }
}
