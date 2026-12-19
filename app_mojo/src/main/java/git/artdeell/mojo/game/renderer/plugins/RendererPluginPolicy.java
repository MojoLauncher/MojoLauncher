package git.artdeell.mojo.game.renderer.plugins;

/** Pure validation for the legacy Zalith/FCL renderer descriptor. */
public final class RendererPluginPolicy {
    private RendererPluginPolicy() { }
    public static boolean libraryName(String name) {
        return name != null && name.matches("[A-Za-z0-9_+.-]+\\.so(?:\\.[0-9]+)*") && !name.contains("..");
    }
    public static String[] legacyRenderer(String renderer) {
        if (renderer == null) return null;
        String[] parts = renderer.split(":", -1);
        if (parts.length != 3 || parts[0].isEmpty() || !libraryName(parts[1])) return null;
        String egl = parts[2].startsWith("/") ? parts[2].substring(1) : parts[2];
        return libraryName(egl) ? parts : null;
    }
    public static boolean forceGles(String rendererId, boolean pluginEgl) {
        return !pluginEgl || (rendererId != null && rendererId.toLowerCase(java.util.Locale.ROOT).startsWith("opengles"));
    }
}
