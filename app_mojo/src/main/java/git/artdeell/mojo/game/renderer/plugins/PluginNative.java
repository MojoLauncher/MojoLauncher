package git.artdeell.mojo.game.renderer.plugins;

/** Native libraries execute in the game process. Only load plugins the user trusts. */
public final class PluginNative {
    static { System.loadLibrary("mojort"); }
    public static native boolean loadDependency(String absolutePath);
    public static native boolean setGlLibrary(String absolutePath);
    public static native void clearGlLibrary();
    private PluginNative() { }
}
