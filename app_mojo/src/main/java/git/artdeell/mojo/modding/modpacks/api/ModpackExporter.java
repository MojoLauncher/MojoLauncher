package git.artdeell.mojo.modding.modpacks.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.modding.browser.ProfileCompatibility;
import git.artdeell.mojo.tasks.mojson.MoJsonExtras;

/** Exports only explicitly selected content, never worlds, accounts or launcher files. */
public final class ModpackExporter {
    private static final String[] DIRECTORIES = {"mods", "config", "resourcepacks", "shaderpacks"};
    private static final long MAX_BYTES = 1024L * 1024 * 1024;
    private long bytes;
    private int count;

    public static void export(Instance instance, ProfileCompatibility profile, OutputStream stream) throws IOException {
        if (instance == null || profile == null || profile.gameVersion == null || "unknown".equals(profile.loader))
            throw new IOException("The selected profile's Minecraft version or loader could not be determined.");
        JsonObject deps = new JsonObject();
        deps.addProperty("minecraft", profile.gameVersion);
        if (!"vanilla".equals(profile.loader)) {
            String loaderVersion = findLoaderVersion(profile.profileVersion, profile.loader);
            if (loaderVersion == null) throw new IOException("Could not determine the exact " + profile.loader + " loader version.");
            deps.addProperty(("fabric".equals(profile.loader) || "quilt".equals(profile.loader)) ? profile.loader + "-loader" : profile.loader, loaderVersion);
        }
        JsonObject index = new JsonObject();
        index.addProperty("formatVersion", 1); index.addProperty("game", "minecraft");
        index.addProperty("name", instance.name == null ? "Orbit modpack" : instance.name);
        index.addProperty("versionId", "1.0.0");
        index.addProperty("summary", "Exported locally by Orbit Launcher");
        index.add("files", new JsonArray()); index.add("dependencies", deps);
        File root = instance.getGameDirectory().getCanonicalFile();
        try (ZipOutputStream zip = new ZipOutputStream(stream)) {
            zip.putNextEntry(new ZipEntry("modrinth.index.json"));
            zip.write(Tools.GLOBAL_GSON.toJson(index).getBytes(StandardCharsets.UTF_8)); zip.closeEntry();
            ModpackExporter exporter = new ModpackExporter();
            for (String dir : DIRECTORIES) exporter.add(zip, root, new File(root, dir), dir);
        }
    }

    private void add(ZipOutputStream zip, File root, File file, String name) throws IOException {
        if (!file.exists()) return;
        File canonical = file.getCanonicalFile();
        if (!canonical.getPath().startsWith(root.getPath() + File.separator) || !canonical.equals(file.getAbsoluteFile()))
            throw new IOException("Refusing symlink or path outside the profile: " + name);
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children == null) throw new IOException("Cannot read " + name);
            for (File child : children) add(zip, root, child, name + "/" + child.getName());
            return;
        }
        if (!file.isFile() || ++count > 20000) throw new IOException("Invalid file or too many files in export");
        zip.putNextEntry(new ZipEntry("overrides/" + name));
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[16384]; int n;
            while ((n = in.read(buffer)) != -1) {
                bytes += n;
                if (bytes > MAX_BYTES) throw new IOException("Export exceeds 1 GiB");
                zip.write(buffer, 0, n);
            }
        }
        zip.closeEntry();
    }

    private static String findLoaderVersion(String selected, String loader) {
        String id;
        try { id = MoJsonExtras.normalizeVersionId(selected); } catch (RuntimeException e) { return null; }
        Set<String> seen = new HashSet<>();
        for (int depth = 0; depth < 12 && id != null && id.matches("[A-Za-z0-9_.+\\-]+") && seen.add(id); depth++) {
            File file = new File(new File(Tools.DIR_HOME_VERSION, id), id + ".json");
            try (FileReader reader = new FileReader(file)) {
                JsonObject obj = Tools.GLOBAL_GSON.fromJson(reader, JsonObject.class);
                if (obj == null) return null;
                JsonArray libs = obj.has("libraries") && obj.get("libraries").isJsonArray() ? obj.getAsJsonArray("libraries") : new JsonArray();
                String prefix = "fabric".equals(loader) ? "net.fabricmc:fabric-loader:" : "quilt".equals(loader) ? "org.quiltmc:quilt-loader:" : "forge".equals(loader) ? "net.minecraftforge:forge:" : "net.neoforged:neoforge:";
                for (JsonElement entry : libs) if (entry.isJsonObject() && entry.getAsJsonObject().has("name")) {
                    String value = entry.getAsJsonObject().get("name").getAsString();
                    if (value.startsWith(prefix)) {
                        String version = value.substring(prefix.length()).split(":")[0];
                        // Forge Maven coordinates include the Minecraft version as a prefix.
                        if ("forge".equals(loader) && version.indexOf('-') > 0) version = version.substring(version.indexOf('-') + 1);
                        return version.matches("[A-Za-z0-9_.+\\-]+") ? version : null;
                    }
                }
                id = obj.has("inheritsFrom") ? obj.get("inheritsFrom").getAsString() : null;
            } catch (Exception e) { return null; }
        }
        return null;
    }
}
