package app.brokenn.extension.jiohotstar.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * Slim slider used by the double tap skip dialog: a hairline rail, an accent fill and a vertical
 * bar handle with a soft glow. Drawn here rather than themed from a SeekBar so it looks the same on
 * every Android version and skin.
 */
public final class SkipSliderView extends View {
    public interface OnChange {
        void onChange(int value);
    }

    private static final int MIN = 1;
    private static final int MAX = 60;

    private final Paint railPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF scratch = new RectF();
    private final float density;

    private int value = 10;
    private OnChange listener;

    public SkipSliderView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        railPaint.setColor(0xFF26262F);
        fillPaint.setColor(0xFFFF5A79);
        handlePaint.setColor(0xFFFF5A79);
        glowPaint.setColor(0x55FF5A79);
        setClickable(true);
    }

    public int getValue() {
        return value;
    }

    public void setValue(int next) {
        int clamped = Math.max(MIN, Math.min(MAX, next));
        if (clamped == value) return;
        value = clamped;
        invalidate();
    }

    public void setOnChange(OnChange next) {
        listener = next;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int height = Math.round(32 * density);
        setMeasuredDimension(resolveSize(getSuggestedMinimumWidth(), widthSpec), height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float middle = getHeight() / 2f;
        float inset = 4 * density;
        float track = 1 * density;
        float handleWidth = 4 * density;
        float handleHeight = 24 * density;

        float left = inset;
        float right = getWidth() - inset;
        if (right <= left) return;

        float fraction = (value - MIN) / (float) (MAX - MIN);
        float position = left + fraction * (right - left);

        scratch.set(left, middle - track / 2f, right, middle + track / 2f);
        canvas.drawRoundRect(scratch, track, track, railPaint);

        scratch.set(left, middle - track / 2f, position, middle + track / 2f);
        canvas.drawRoundRect(scratch, track, track, fillPaint);

        scratch.set(position - handleWidth, middle - handleHeight / 2f,
            position + handleWidth, middle + handleHeight / 2f);
        canvas.drawRoundRect(scratch, handleWidth, handleWidth, glowPaint);

        scratch.set(position - handleWidth / 2f, middle - handleHeight / 2f,
            position + handleWidth / 2f, middle + handleHeight / 2f);
        canvas.drawRoundRect(scratch, handleWidth / 2f, handleWidth / 2f, handlePaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                applyTouch(event.getX());
                return true;
            case MotionEvent.ACTION_MOVE:
                applyTouch(event.getX());
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                performClick();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void applyTouch(float x) {
        float inset = 4 * density;
        float left = inset;
        float right = getWidth() - inset;
        if (right <= left) return;

        float fraction = (x - left) / (right - left);
        int next = Math.round(MIN + Math.max(0f, Math.min(1f, fraction)) * (MAX - MIN));
        if (next == value) return;

        value = next;
        invalidate();
        if (listener != null) listener.onChange(value);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
