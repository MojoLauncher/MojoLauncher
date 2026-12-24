package git.artdeell.mojo.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/** A lightweight, touch-through launcher decoration. */
public class ChristmasSnowView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean running;
    private boolean lowEnd;
    private long startTime;

    public ChristmasSnowView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        paint.setColor(Color.WHITE);
    }

    public void setRunning(boolean enabled, boolean conserveResources) {
        lowEnd = conserveResources;
        if (running == enabled) {
            if (running) invalidate();
            return;
        }
        running = enabled;
        if (running) {
            startTime = SystemClock.uptimeMillis();
            setVisibility(VISIBLE);
            invalidate();
        } else {
            setVisibility(GONE);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!running || getWidth() == 0 || getHeight() == 0) return;
        float density = getResources().getDisplayMetrics().density;
        float seconds = (SystemClock.uptimeMillis() - startTime) / 1000f;
        int count = lowEnd ? 10 : 26;
        for (int i = 0; i < count; i++) {
            float x = ((i * 0.6180339f) % 1f) * getWidth();
            float fall = (seconds * (10 + (i % 5) * 3) * density + i * getHeight() / (float) count) % (getHeight() + 12 * density);
            x += (float) Math.sin(seconds * 0.7f + i) * 5 * density;
            paint.setAlpha(70 + (i % 4) * 18);
            canvas.drawCircle(x, fall - 6 * density, (1f + (i % 3) * 0.45f) * density, paint);
        }
        postInvalidateDelayed(lowEnd ? 100 : 50);
    }
}
