package git.artdeell.mojo.game;

/** Avoid re-allocating an unchanged game surface. Zero previous dimensions mean a new surface. */
public final class SurfaceResizePolicy {
    private SurfaceResizePolicy() { }

    public static boolean needsResize(int oldWidth, int oldHeight, int newWidth, int newHeight) {
        return newWidth > 0 && newHeight > 0 && (oldWidth != newWidth || oldHeight != newHeight);
    }
}
