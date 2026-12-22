package io.github.z905888415_beep.x300camerapro;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** 压缩体大数字 + 两行叠放单位，共用一条基线。 */
final class NumeralView extends View {
    private final Paint number = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint unit = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String unitTop, unitBottom;
    private final float digitHeight, gap;
    private String text = "0";

    NumeralView(Kit kit, float size, String unitTop, String unitBottom) {
        super(kit.context);
        this.unitTop = unitTop;
        this.unitBottom = unitBottom;
        number.setTypeface(kit.compressed);
        number.setTextSize(size);
        number.setColor(kit.color(R.color.text_1));
        Kit.squeeze(number, 0.38f);
        unit.setTypeface(kit.condensed);
        unit.setTextSize(Math.max(kit.dp(11), size * 0.135f));
        unit.setColor(kit.color(R.color.text_1));
        android.graphics.Rect box = new android.graphics.Rect();
        number.getTextBounds("0", 0, 1, box);
        digitHeight = box.height();
        gap = Math.max(kit.dp(6), size * 0.07f);
    }

    void set(int value) {
        String next = String.valueOf(value);
        if (next.equals(text)) return;
        text = next;
        requestLayout();
        invalidate();
    }

    void dim(int color) {
        number.setColor(color);
        unit.setColor(color);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        float units = Math.max(unit.measureText(unitTop), unit.measureText(unitBottom));
        setMeasuredDimension((int) Math.ceil(number.measureText(text) + gap + units),
                (int) Math.ceil(digitHeight));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float base = getHeight() - number.getTextSize() * 0.006f;
        canvas.drawText(text, 0, base, number);
        float x = number.measureText(text) + gap;
        // Chinese glyphs hang a little below the Latin baseline.
        float low = getHeight() - unit.getTextSize() * 0.1f;
        canvas.drawText(unitBottom, x, low, unit);
        canvas.drawText(unitTop, x, low - unit.getTextSize() * 1.14f, unit);
    }
}
