package git.artdeell.mojo.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import git.artdeell.mojo.input.cursor.CursorSettings;
import git.artdeell.mojo.prefs.LauncherPreferences;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import git.artdeell.mojo.game.platform.Platform;
import git.artdeell.mojo.game.platform.cursor.PlatformCursor;
import git.artdeell.mojo.game.platform.cursor.PlatformCursorImplementor;

import git.artdeell.mojo.R;

/**
 * A view that draws the platform cursor on the screen
 */
public class GameCursorView extends View implements PlatformCursorImplementor {
    private final Paint customCursorPaint = new Paint();
    private final Drawable cursorDrawable;
    private boolean noDraw = false;
    private boolean systemMouse = false;
    private Bitmap customImage;
    private String customShape;
    private float mouseScale = 1f;

    public GameCursorView(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public GameCursorView(Context context) {
        this(context, null);
    }

    public GameCursorView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public GameCursorView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        cursorDrawable = ContextCompat.getDrawable(context, R.drawable.ic_mouse_pointer);
        assert cursorDrawable != null;
        cursorDrawable.setBounds(0, 0, 36, 54);
        customShape = LauncherPreferences.DEFAULT_PREF.getString("cursor_manual_shape", "default");
        customImage = CursorSettings.load(context, customShape);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (noDraw || systemMouse) return;
        // Scale coordinates back to the full unresized screen size
        int dx = (int) (Platform.cursorX * ((GameView)getParent()).cursorRatioX);
        int dy = (int) (Platform.cursorY * ((GameView)getParent()).cursorRatioY);
        canvas.translate(dx, dy);
        PlatformCursor cursor = Platform.getCursor();
        canvas.scale(mouseScale, mouseScale);
        if (customImage != null) {
            canvas.drawBitmap(customImage, -CursorSettings.hotspot(customShape, "x") * customImage.getWidth(),
                    -CursorSettings.hotspot(customShape, "y") * customImage.getHeight(), customCursorPaint);
        } else if (cursor == null) {
            cursorDrawable.draw(canvas);
        } else {
            canvas.drawBitmap(cursor.bitmap, -cursor.hotX, -cursor.hotY, customCursorPaint);
        }
    }

    @Override
    public void onCursorPosition() {
        if (!noDraw) post(this::invalidate);
    }

    @Override
    public void onCursorChanged() {
        post(this::invalidate);
    }

    @Override
    public void onGrabState(boolean isGrabbing) {
        noDraw = isGrabbing;
        invalidate();
    }

    public void setSystemMouseMode(boolean enabled) { systemMouse = enabled; invalidate(); }

    public void setCursorScale(float scale) {
        this.mouseScale = scale;
    }
}
