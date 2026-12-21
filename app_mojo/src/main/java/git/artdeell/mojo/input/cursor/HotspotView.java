package git.artdeell.mojo.input.cursor;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Tap the image to choose the click point. */
public final class HotspotView extends View {
    private final Bitmap bitmap;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private float left, top, width, height;
    private float x, y;
    public HotspotView(Context context, Bitmap bitmap, float x, float y) {
        super(context);
        this.bitmap = bitmap; this.x = x; this.y = y;
        setMinimumHeight((int) (240 * getResources().getDisplayMetrics().density));
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float scale = Math.min((getWidth() - 32f) / bitmap.getWidth(), (getHeight() - 32f) / bitmap.getHeight());
        if (scale <= 0) return;
        width = bitmap.getWidth() * scale; height = bitmap.getHeight() * scale;
        left = (getWidth() - width) / 2; top = (getHeight() - height) / 2;
        canvas.drawColor(Color.DKGRAY);
        canvas.save(); canvas.translate(left, top); canvas.scale(scale, scale);
        canvas.drawBitmap(bitmap, 0, 0, paint); canvas.restore();
        paint.setColor(Color.RED); paint.setStrokeWidth(3f);
        float cx = left + x * width, cy = top + y * height;
        canvas.drawLine(cx - 12, cy, cx + 12, cy, paint);
        canvas.drawLine(cx, cy - 12, cx, cy + 12, paint);
        paint.setColor(Color.WHITE);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (width <= 0 || height <= 0) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN || e.getActionMasked() == MotionEvent.ACTION_MOVE || e.getActionMasked() == MotionEvent.ACTION_UP) {
            x = Math.max(0f, Math.min(1f, (e.getX() - left) / width));
            y = Math.max(0f, Math.min(1f, (e.getY() - top) / height));
            invalidate();
            if (e.getActionMasked() == MotionEvent.ACTION_UP) performClick();
            return true;
        }
        return false;
    }
    @Override public boolean performClick() { super.performClick(); return true; }
    public float getHotX() { return x; }
    public float getHotY() { return y; }
}
