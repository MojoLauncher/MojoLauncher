package git.artdeell.mojo.game.renderer;

/** GL dispatch for bundled renderers using a separate system EGL library. */
public final class RendererNative {
    static { System.loadLibrary("mojort"); }
    public static native boolean setGlLibrary(String absolutePath);
    public static native boolean loadDependencyInNamespace(String absolutePath);
    public static native boolean setGlLibraryInNamespace(String absolutePath);
    public static native void clearGlLibrary();
    public static native String lastLoadError();
    private RendererNative() { }
}
