package io.github.z905888415_beep.x300camerapro;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** 分段条：每格对应一项功能，已开为青色，未开为暗格。 */
final class StripView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int on, off, height, gap;
    private boolean[] cells;

    StripView(Kit kit, int count) {
        super(kit.context);
        cells = new boolean[count];
        on = kit.color(R.color.signal_cyan);
        off = kit.color(R.color.mute);
        height = kit.px(R.dimen.strip_height);
        gap = kit.px(R.dimen.strip_gap);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void set(boolean[] next) {
        cells = next;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cell = (getWidth() - gap * (cells.length - 1f)) / cells.length;
        for (int i = 0; i < cells.length; i++) {
            float x = i * (cell + gap);
            paint.setColor(cells[i] ? on : off);
            canvas.drawRoundRect(x, 0, x + cell, height, height / 2f, height / 2f, paint);
        }
    }
}
