package git.artdeell.mojo.game;

/** Counts successful GLFW or SDL EGL buffer swaps, not physical display refreshes. */
public final class GameFrameCounter {
    static { System.loadLibrary("orbitfps"); }
    private GameFrameCounter() { }
    public static native void setEnabled(boolean enabled);
    public static native int takeFrames();
}
