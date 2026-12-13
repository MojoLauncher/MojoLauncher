package git.artdeell.mojo.input.handleview;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;
import androidx.vectordrawable.graphics.drawable.VectorDrawableCompat;

import git.artdeell.mojo.R;

/** Existing game-menu handle, made draggable without adding a second settings button. */
public class DrawerPullButton extends View {
    private final VectorDrawableCompat icon;
    private final SharedPreferences preferences;
    private final int touchSlop;
    private float downX, downY, startX, startY;
    private boolean dragging, restored;

    public DrawerPullButton(Context context) { this(context, null); }
    public DrawerPullButton(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        icon = VectorDrawableCompat.create(getResources(), R.drawable.ic_sharp_settings_24, null);
        preferences = PreferenceManager.getDefaultSharedPreferences(context);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setBackgroundResource(R.drawable.orbit_floating_button);
        setContentDescription(context.getString(R.string.floating_settings));
        setClickable(true);
    }

    public void updateSize() {
        int percent = Math.max(60, Math.min(160, preferences.getInt("game_menu_size", 100)));
        int pixels = Math.round(48 * getResources().getDisplayMetrics().density * percent / 100f);
        android.view.ViewGroup.LayoutParams params = getLayoutParams();
        if (params != null && (params.width != pixels || params.height != pixels)) {
            params.width = pixels; params.height = pixels; restored = false; setLayoutParams(params);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (icon == null) return;
        int inset = Math.round(Math.min(getWidth(), getHeight()) * 0.21f);
        icon.setBounds(inset, inset, getWidth() - inset, getHeight() - inset);
        icon.draw(canvas);
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (!(getParent() instanceof View)) return;
        View parent = (View) getParent();
        float maxX = Math.max(0, parent.getWidth() - getWidth());
        float maxY = Math.max(0, parent.getHeight() - getHeight());
        if (!restored) {
            float x = preferences.getFloat("game_menu_position_x", 1f);
            float y = preferences.getFloat("game_menu_position_y", 0.05f);
            setX(Math.max(0, Math.min(1, x)) * maxX);
            setY(Math.max(0, Math.min(1, y)) * maxY);
            restored = true;
        } else {
            setX(Math.max(0, Math.min(maxX, getX())));
            setY(Math.max(0, Math.min(maxY, getY())));
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!(getParent() instanceof View)) return super.onTouchEvent(event);
        View parent = (View) getParent();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getRawX(); downY = event.getRawY(); startX = getX(); startY = getY(); dragging = false;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getRawX() - downX, dy = event.getRawY() - downY;
                if (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop) dragging = true;
                if (dragging) {
                    setX(Math.max(0, Math.min(parent.getWidth() - getWidth(), startX + dx)));
                    setY(Math.max(0, Math.min(parent.getHeight() - getHeight(), startY + dy)));
                }
                return true;
            case MotionEvent.ACTION_UP:
                getParent().requestDisallowInterceptTouchEvent(false);
                if (!dragging) performClick();
                else {
                    int maxX = Math.max(1, parent.getWidth() - getWidth()), maxY = Math.max(1, parent.getHeight() - getHeight());
                    preferences.edit().putFloat("game_menu_position_x", getX() / maxX).putFloat("game_menu_position_y", getY() / maxY).apply();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default: return true;
        }
    }

    @Override public boolean performClick() { super.performClick(); return true; }
}
