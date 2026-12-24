package git.artdeell.mojo.modding.browser;

import android.content.Context;
import git.artdeell.mojo.R;

/** Optional API key, kept app-private and sent only to the CurseForge API host. */
public final class CurseForgeSettings {
    private CurseForgeSettings() { }
    public static String key(Context context) {
        String stored = context.getSharedPreferences("orbit_curseforge", Context.MODE_PRIVATE).getString("api_key", "").trim();
        if (!stored.isEmpty()) return stored;
        String builtIn = context.getString(R.string.curseforge_api_key).trim();
        return "DUMMY".equals(builtIn) ? "" : builtIn;
    }
    public static void setKey(Context context, String key) {
        context.getSharedPreferences("orbit_curseforge", Context.MODE_PRIVATE).edit().putString("api_key", key.trim()).apply();
    }
}
