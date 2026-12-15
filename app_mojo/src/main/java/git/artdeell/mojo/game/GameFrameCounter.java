package git.artdeell.mojo.game;

/** Counts successful GLFW or SDL EGL buffer swaps, not physical display refreshes. */
public final class GameFrameCounter {
    static { System.loadLibrary("orbitfps"); }
    private static final java.util.concurrent.atomic.AtomicInteger textureFrames = new java.util.concurrent.atomic.AtomicInteger();
    private static volatile boolean textureEnabled;
    private GameFrameCounter() { }
    public static void setTextureEnabled(boolean enabled) { textureEnabled = enabled; textureFrames.set(0); }
    public static void textureFrameUpdated() { if (textureEnabled) textureFrames.incrementAndGet(); }
    public static int takeTextureFrames() { return textureFrames.getAndSet(0); }
    public static native void setEnabled(boolean enabled);
    public static native int takeFrames();
}
