package git.artdeell.mojo.input.handleview;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.preference.PreferenceManager;

/** Drag the FPS overlay; positions are stored as fractions so they survive screen-size changes. */
public class DraggableFpsCounter extends AppCompatTextView {
    private final SharedPreferences prefs;
    private float downX, downY, startX, startY;
    private final int slop;
    private boolean restored, dragging;
    public DraggableFpsCounter(Context context, AttributeSet attrs) {
        super(context, attrs); prefs = PreferenceManager.getDefaultSharedPreferences(context);
        slop = ViewConfiguration.get(context).getScaledTouchSlop(); setClickable(true);
    }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (!(getParent() instanceof View)) return;
        View parent = (View)getParent(); float maxX = Math.max(0, parent.getWidth() - getWidth()), maxY = Math.max(0, parent.getHeight() - getHeight());
        if (!restored) {
            setX(Math.max(0, Math.min(1, prefs.getFloat("fps_position_x", 0f))) * maxX);
            setY(Math.max(0, Math.min(1, prefs.getFloat("fps_position_y", 0f))) * maxY); restored = true;
        } else { setX(Math.max(0, Math.min(maxX, getX()))); setY(Math.max(0, Math.min(maxY, getY()))); }
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!(getParent() instanceof View)) return super.onTouchEvent(e);
        View p = (View)getParent();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: downX=e.getRawX(); downY=e.getRawY(); startX=getX(); startY=getY(); dragging=false; getParent().requestDisallowInterceptTouchEvent(true); return true;
            case MotionEvent.ACTION_MOVE:
                float dx=e.getRawX()-downX, dy=e.getRawY()-downY;
                if (Math.abs(dx)>slop || Math.abs(dy)>slop) dragging=true;
                if (dragging) { setX(Math.max(0, Math.min(Math.max(0,p.getWidth()-getWidth()), startX+dx))); setY(Math.max(0, Math.min(Math.max(0,p.getHeight()-getHeight()), startY+dy))); } return true;
            case MotionEvent.ACTION_UP:
                getParent().requestDisallowInterceptTouchEvent(false);
                if (dragging) prefs.edit().putFloat("fps_position_x", getX()/Math.max(1,p.getWidth()-getWidth())).putFloat("fps_position_y", getY()/Math.max(1,p.getHeight()-getHeight())).apply();
                else performClick(); return true;
            case MotionEvent.ACTION_CANCEL: getParent().requestDisallowInterceptTouchEvent(false); return true;
            default: return true;
        }
    }
    @Override public boolean performClick() { super.performClick(); return true; }
}
