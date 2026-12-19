package git.artdeell.mojo.game.platform.backend;

import android.app.Activity;
import android.view.MotionEvent;
import android.view.Surface;

import git.artdeell.mojo.game.GameView;
import git.artdeell.mojo.game.platform.Platform;

import git.mojo.sdl.SDL;
import git.mojo.sdl.SDLSubsystem;
import git.mojo.sdl.input.SDLControllerManager;
import git.mojo.sdl.input.SDLInputConnection;

/**
 * SDL3 Platform implementation
 */
public class SDLBackend implements PlatformBackend {

    public SDLBackend() {
        SDL.setGrabListener(SDLBackend::handleGrabStateChange);
        SDL.setCursorChangeCallback(cursor -> {
            if (cursor != null)
                Platform.setCursor(cursor.getBitmap(), cursor.getXhot(), cursor.getYhot());
            else Platform.setCursor(null, 0, 0);
        });
        SDL.setCursorWarpCallback((x, y) ->{
            Platform.setCursorPosition(x, y);
            // Avoid sending a huge delta after the cursor warps
            prevX = Platform.cursorX;
            prevY = Platform.cursorY;
        });
    }

    private static void handleGrabStateChange(boolean isGrabbing) {
        Platform.grabStateChanged(isGrabbing);
    }

    public static void initialize(Activity activity) {
        SDLSubsystem.initialize();
        SDLSubsystem.setupAllSubsystems(activity);
        SDLControllerManager.initializeDeviceListener();
    }

    @Override
    public void surfaceCreated(Surface surface) {
        if (SDL.getNativeSurface() != null) SDL.onNativeSurfaceDestroyed();
        SDL.setNativeSurface(surface);
        SDL.onNativeSurfaceCreated();
        this.surfaceUpdated(); // Update initial size
        SDL.onNativeSurfaceChanged();
    }

    @Override
    public void surfaceUpdated() {
        int w = GameView.getWindowWidth();
        int h = GameView.getWindowHeight();
        float r = GameView.getWindowRate();
        SDL.nativeSetScreenResolution(w, h, w, h, 1.0f, r);
        SDL.onNativeResize();
    }

    @Override
    public void surfaceDestroyed() {
        SDL.onNativeSurfaceDestroyed();
    }

    private double prevX;
    private double prevY;

    @Override
    public void sendMousePosition(double x, double y, boolean relative) {
        // In grabbing (relative) mode SDL expects relative cursor coordinates with center located at 0,0
        // We need to accumulate a delta between mouse positions to correctly handle such position changes
        double deltaX, deltaY;
        if(relative) {
            deltaX = x - prevX;
            deltaY = y - prevY;
        } else {
            deltaX = x;
            deltaY = y;
        }
        SDL.onNativeMouse(0, MotionEvent.ACTION_MOVE, (float) deltaX, (float) deltaY, relative);
        prevX = x;
        prevY = y;
    }


    @Override
    public void sendMouseButtonEvent(int button, int state, int mods) {
        SDL.onNativeMouseButton(button, state);
    }

    @Override
    public boolean sendKeyEvent(int key, int state, int mods, char codepoint) {
        if (state == 1) {
            if (codepoint != 0) SDLInputConnection.nativeCommitText(String.valueOf(codepoint), 0);
            return SDL.onNativeKeyDown(key);
        } else return SDL.onNativeKeyUp(key);
    }

    @Override
    public boolean sendKeyEvent(int key, int state, int mods) {
        if (state == 1) return SDL.onNativeKeyDown(key);
        else return SDL.onNativeKeyUp(key);
    }

    @Override
    public boolean sendKeyEvent(int key, boolean state, int mods) {
        if (state) return SDL.onNativeKeyDown(key);
        else return SDL.onNativeKeyUp(key);
    }

    @Override
    public void sendScrollEvent(double x, double y) {
        SDL.onNativeMouse(0, MotionEvent.ACTION_SCROLL, (float) x, (float) y, false);
    }

    @Override
    public void sendBulkUnicodeEvent(String text, int mods) {
        SDLInputConnection.nativeCommitText(text, 0);
    }

    @Override
    public String backendName() {
        return "SDL";
    }

    @Override
    public void setHovered(boolean hovered) {
        SDL.nativeFocusChanged(hovered);
    }

    @Override
    public void setVisible(boolean visible) {
        SDL.nativeVisibilityChanged(visible);
    }
}
