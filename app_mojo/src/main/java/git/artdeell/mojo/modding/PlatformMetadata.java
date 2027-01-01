package git.artdeell.mojo.modding;

import me.andreasmelone.basicmodinfoparser.platform.Platform;

/**
 * Additional instance metadata for modding
 */
public class PlatformMetadata {
    public String modloaderVersion;
    public String gameVersion;
    public Platform platform;

    protected PlatformMetadata() {}

    public PlatformMetadata(String modloaderVersion, String gameVersion, Platform platform) {
        this.modloaderVersion = modloaderVersion;
        this.gameVersion = gameVersion;
        this.platform = platform;
    }

    public static String loaderName(Platform platform) {
        switch (platform) {
            case FABRIC: return "fabric";
            case QUILT: return "quilt";
            case NEOFORGE: return "neoforge";
            // There's of course a question how will the filter handle that
            case FORGE:
            case FORGE_LEGACY: return "forge";
            default: return null;
        }
    }
}
