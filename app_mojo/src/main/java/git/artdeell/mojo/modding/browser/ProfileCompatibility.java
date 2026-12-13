package git.artdeell.mojo.modding.browser;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.FileReader;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.tasks.mojson.MoJsonExtras;
import git.artdeell.mojo.prefs.LauncherPreferences;

/** Resolve profile version and loader from local version metadata, following inheritance. */
public final class ProfileCompatibility {
    public final String profileId, profileVersion, gameVersion, loader, directory;
    private ProfileCompatibility(String id, String selected, String version, String loader, String directory) {
        this.profileId = id; this.profileVersion = selected; this.gameVersion = version; this.loader = loader; this.directory = directory;
    }
    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : null;
    }
    public static ProfileCompatibility resolve(Instance instance) {
        if (instance == null || instance.versionId == null) return null;
        String selected = instance.versionId;
        String id = LauncherPreferences.DEFAULT_PREF.getString(LauncherPreferences.PREF_KEY_CURRENT_INSTANCE, "");
        String current;
        try { current = MoJsonExtras.normalizeVersionId(selected); } catch (RuntimeException e) { current = selected; }
        String normalized = current;
        String version = null;
        Set<String> found = new HashSet<>(), seen = new HashSet<>();
        for (int depth = 0; depth < 12 && current != null && current.matches("[A-Za-z0-9_.+\\-]+") && seen.add(current); depth++) {
            if (current.matches("[0-9]+\\.[0-9]+(?:\\.[0-9]+)?(?:-pre[0-9]+|-rc[0-9]+)?") || MoJsonExtras.getListedVersion(current) != null) version = current;
            File json = new File(new File(Tools.DIR_HOME_VERSION, current), current + ".json");
            if (!json.isFile()) break;
            try (FileReader reader = new FileReader(json)) {
                JsonObject obj = Tools.GLOBAL_GSON.fromJson(reader, JsonObject.class);
                if (obj == null) break;
                String main = string(obj, "mainClass");
                if (main != null) detectLoader(main, found);
                JsonArray libs = obj.has("libraries") && obj.get("libraries").isJsonArray() ? obj.getAsJsonArray("libraries") : null;
                if (libs != null) for (JsonElement element : libs) {
                    if (element.isJsonObject()) {
                        String name = string(element.getAsJsonObject(), "name");
                        if (name != null) detectLoader(name, found);
                    }
                }
                String parent = string(obj, "inheritsFrom");
                if (parent == null || parent.equals(current)) break;
                current = parent;
            } catch (Exception e) { break; }
        }
        // A plain vanilla ID is safe to identify even before its JSON is downloaded.
        String loader = found.size() == 1 ? found.iterator().next() : found.isEmpty() && version != null && version.equals(normalized) ? "vanilla" : "unknown";
        try { return new ProfileCompatibility(id, selected, version, loader, instance.getGameDirectory().getCanonicalPath()); }
        catch (Exception e) { return null; }
    }
    private static void detectLoader(String value, Set<String> found) {
        String lower = value.toLowerCase(Locale.ROOT);
        if (lower.startsWith("net.fabricmc:fabric-loader:") || lower.startsWith("net.fabricmc.loader.")) found.add("fabric");
        if (lower.startsWith("org.quiltmc:quilt-loader:") || lower.startsWith("org.quiltmc.loader.")) found.add("quilt");
        if (lower.startsWith("net.minecraftforge:forge:") || lower.startsWith("net.minecraftforge:fmlloader:")) found.add("forge");
        if (lower.startsWith("net.neoforged:neoforge:") || lower.startsWith("net.neoforged:fmlloader:")) found.add("neoforge");
    }
    public boolean sameProfile(ProfileCompatibility other) {
        return other != null && profileId.equals(other.profileId) && directory.equals(other.directory) && profileVersion.equals(other.profileVersion)
                && java.util.Objects.equals(gameVersion, other.gameVersion) && loader.equals(other.loader);
    }
}
