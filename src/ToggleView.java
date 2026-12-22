package io.github.z905888415_beep.x300camerapro;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.CompoundButton;

/** 平面开关：关为暗格色，开为白色。 */
final class ToggleView extends CompoundButton {
    private static final ArgbEvaluator MIX = new ArgbEvaluator();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int trackOff, trackOn, thumbOff, thumbOn, width, height;
    private ValueAnimator slide;
    private float at;

    ToggleView(Kit kit) {
        super(kit.context);
        trackOff = kit.color(R.color.mute);
        trackOn = kit.color(R.color.inverse);
        thumbOff = kit.color(R.color.text_1);
        thumbOn = kit.color(R.color.on_inverse);
        width = kit.px(R.dimen.toggle_width);
        height = kit.px(R.dimen.toggle_height);
        setBackground(null);
        setClickable(true);
        setFocusable(true);
    }

    @Override
    public void setChecked(boolean on) {
        boolean changed = on != isChecked();
        super.setChecked(on);
        if (!changed) return;
        if (slide != null) slide.cancel();
        float to = on ? 1 : 0;
        if (!isAttachedToWindow() || !isShown()) {
            at = to;
            invalidate();
            return;
        }
        slide = ValueAnimator.ofFloat(at, to).setDuration(160);
        slide.addUpdateListener(a -> {
            at = (Float) a.getAnimatedValue();
            invalidate();
        });
        slide.start();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float r = height / 2f;
        paint.setColor((Integer) MIX.evaluate(at, trackOff, trackOn));
        canvas.drawRoundRect(0, 0, width, height, r, r, paint);
        paint.setColor((Integer) MIX.evaluate(at, thumbOff, thumbOn));
        canvas.drawCircle(r + at * (width - height), r, r * 0.78f, paint);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return android.widget.Switch.class.getName();
    }
}
