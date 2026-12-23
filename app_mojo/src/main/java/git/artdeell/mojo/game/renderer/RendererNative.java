package git.artdeell.mojo.game.renderer;

/** GL dispatch for renderers with an explicit GL provider. */
public final class RendererNative {
    static { System.loadLibrary("mojort"); }
    public static native boolean setGlLibrary(String absolutePath);
    public static native boolean loadDependencyInNamespace(String absolutePath);
    public static native boolean setGlLibraryInNamespace(String absolutePath);
    public static native boolean usePreparedEglForGl();
    public static native void clearGlLibrary();
    public static native String lastLoadError();
    private RendererNative() { }
}
