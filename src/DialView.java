package io.github.z905888415_beep.x300camerapro;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * 全屏唯一有立体感的东西：哑光红旋钮。指针指向已启用的功能数，外圈是印在面板上的刻度。
 * 光从左上来，影子落在右下；没有高光点，没有描边。
 */
final class DialView extends View {
    private static final int STEPS = 5;           // 每项功能占 5 格，10 项共 51 根刻度
    private static final float SWEEP = 270f;

    private final Kit kit;
    private final int max;
    private final float size, reach;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private Bitmap knob;
    private ValueAnimator turn;
    private float value;

    DialView(Kit kit, float size, int max) {
        super(kit.context);
        this.kit = kit;
        this.size = size;
        this.max = max;
        this.reach = size / 2 + kit.dp(22);
    }

    void set(int next) {
        setContentDescription("已启用 " + next + " 项，共 " + max + " 项");
        if (turn != null) turn.cancel();
        if (!isShown()) {
            value = next;
            invalidate();
            return;
        }
        turn = ValueAnimator.ofFloat(value, next).setDuration(320);
        turn.setInterpolator(new DecelerateInterpolator(1.8f));
        turn.addUpdateListener(a -> {
            value = (Float) a.getAnimatedValue();
            invalidate();
        });
        turn.start();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int side = (int) Math.ceil(reach * 2);
        setMeasuredDimension(side, side);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float c = getWidth() / 2f;
        canvas.save();
        canvas.translate(c, c);

        // 先画旋钮再画刻度，影子才不会把右下角的刻度压暗。
        if (knob == null) knob = model();
        canvas.drawBitmap(knob, -knob.getWidth() / 2f, -knob.getHeight() / 2f, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        int last = max * STEPS;
        for (int i = 0; i <= last; i++) {
            boolean major = i % STEPS == 0;
            paint.setStrokeWidth(kit.dp(major ? 2.2f : 1.6f));
            paint.setColor(kit.color(value > 0 && i <= value * STEPS + 0.01f ? R.color.text_1 : R.color.scale_off));
            canvas.save();
            canvas.rotate(-SWEEP / 2 + SWEEP * i / last);
            float from = -(size / 2 + kit.dp(10));
            canvas.drawLine(0, from, 0, from - kit.dp(major ? 9.5f : 5f), paint);
            canvas.restore();
        }

        canvas.rotate(-SWEEP / 2 + SWEEP * value / max);
        paint.setStrokeWidth(size * 0.042f);
        paint.setColor(kit.color(R.color.clay_groove));
        canvas.drawLine(kit.dp(0.6f), -size * 0.345f + kit.dp(0.8f), kit.dp(0.6f), -size * 0.24f + kit.dp(0.8f), paint);
        paint.setColor(kit.color(R.color.clay_pointer));
        canvas.drawLine(0, -size * 0.345f, 0, -size * 0.24f, paint);
        canvas.restore();
    }

    private int alpha(int colorId, int percent) {
        return kit.color(colorId) & 0xffffff | (255 * percent / 100) << 24;
    }

    /** 旋钮本体只算一次：接触阴影、带齿裙边、遮蔽、穹顶、压槽。 */
    private Bitmap model() {
        int side = Math.round(size * 1.6f);
        Bitmap out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.translate(side / 2f, side / 2f);
        float r = size / 2;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        p.setColor(0x8c000000);
        p.setMaskFilter(new BlurMaskFilter(size * 0.1f, BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(size * 0.08f, size * 0.12f, r * 0.98f, p);
        p.setMaskFilter(new BlurMaskFilter(kit.dp(4), BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(size * 0.02f, size * 0.03f, r * 0.99f, p);
        p.setMaskFilter(null);

        float d = r * 0.71f;
        p.setColor(0xffffffff);
        p.setShader(new LinearGradient(-d, -d, d, d, new int[]{kit.color(R.color.clay_skirt_light),
                kit.color(R.color.clay_skirt), kit.color(R.color.clay_shade)}, null, Shader.TileMode.CLAMP));
        c.drawCircle(0, 0, r, p);
        p.setShader(null);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.BUTT);
        int flutes = 44;
        for (int i = 0; i < flutes; i++) {
            c.save();
            c.rotate(360f * i / flutes);
            p.setStrokeWidth(kit.dp(1.6f));
            p.setColor(alpha(R.color.clay_crease, 50));
            c.drawLine(0, -r * 0.995f, 0, -r * 0.8f, p);
            p.setStrokeWidth(kit.dp(1f));
            p.setColor(alpha(R.color.clay_lip, 20));
            c.drawLine(kit.dp(1.5f), -r * 0.99f, kit.dp(1.5f), -r * 0.8f, p);
            c.restore();
        }
        p.setStyle(Paint.Style.FILL);

        float cap = r * 0.8f;
        p.setColor(alpha(R.color.clay_crease, 60));
        p.setMaskFilter(new BlurMaskFilter(kit.dp(2.5f), BlurMaskFilter.Blur.NORMAL));
        c.drawCircle(kit.dp(1.2f), kit.dp(1.8f), cap + kit.dp(1), p);
        p.setMaskFilter(null);

        p.setColor(0xffffffff);
        p.setShader(new RadialGradient(-cap * 0.36f, -cap * 0.46f, cap * 1.72f, new int[]{
                kit.color(R.color.clay_cap_1), kit.color(R.color.clay_cap_2), kit.color(R.color.signal_red),
                kit.color(R.color.clay_cap_4), kit.color(R.color.clay_cap_5)},
                new float[]{0f, 0.25f, 0.5f, 0.8f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(0, 0, cap, p);
        p.setShader(null);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(kit.dp(1.6f));
        p.setColor(alpha(R.color.clay_lip, 45));
        c.drawCircle(kit.dp(0.7f), kit.dp(1.2f), r * 0.4f, p);
        p.setColor(kit.color(R.color.clay_groove));
        c.drawCircle(0, 0, r * 0.4f, p);
        return out;
    }
}
