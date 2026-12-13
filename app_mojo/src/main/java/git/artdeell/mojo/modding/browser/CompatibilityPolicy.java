package git.artdeell.mojo.modding.browser;

import java.util.List;

/** Conservative matching against Modrinth version metadata, not a guarantee of runtime compatibility. */
public final class CompatibilityPolicy {
    private CompatibilityPolicy() { }
    public static boolean matches(int type, String gameVersion, String loader, List<String> gameVersions, List<String> loaders) {
        if (gameVersion == null || gameVersion.isEmpty() || gameVersions == null || !gameVersions.contains(gameVersion)) return false;
        if (type != 0) return type == 1 || type == 2;
        return loader != null && !loader.equals("unknown") && !loader.equals("vanilla")
                && loaders != null && loaders.contains(loader);
    }
}
