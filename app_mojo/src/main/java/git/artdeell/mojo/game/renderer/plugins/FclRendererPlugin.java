package git.artdeell.mojo.game.renderer.plugins;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import git.artdeell.mojo.R;
import git.artdeell.mojo.game.renderer.RenderSpec;
import git.artdeell.mojo.game.renderer.RendererNative;
import git.artdeell.mojo.Logger;
import git.artdeell.mojoexec.MojoExec;

/** Experimental adapter for installed FCL/Zalith APK renderer plugins. */
public final class FclRendererPlugin implements RenderSpec {
    public static final String PREFIX = "fcl-apk:";
    private static final String RUSTGL_PACKAGE = "np.com.gurkha.rustgl.plugin";

    private static String pluginTitle(String packageName, String gl, String fallback) {
        // Match both the official package and its renderer library; keep all other
        // installed plugins' own labels unchanged.
        return RUSTGL_PACKAGE.equals(packageName) && "librustgl.so".equals(gl)
                ? "Rust gl [experimental] (installed plugin)" : fallback;
    }
    private final String packageName, title, libraryDir, gl, egl;
    private final boolean pluginEgl, forceGles;
    private final int glesVersion;
    private final Map<String, String> environment;
    private final List<String> dependencies;

    private FclRendererPlugin(String pkg, String title, String dir, String gl, String egl,
                              boolean pluginEgl, boolean forceGles, int glesVersion, Map<String, String> env, List<String> deps) {
        this.packageName = pkg; this.title = title; this.libraryDir = dir;
        this.gl = gl; this.egl = egl; this.pluginEgl = pluginEgl; this.forceGles = forceGles; this.glesVersion = glesVersion;
        this.environment = env; this.dependencies = deps;
    }

    private static String metadataString(Context context, ApplicationInfo info, String key) {
        Object value = info.metaData.get(key);
        if (value instanceof String) return (String) value;
        if (value instanceof Integer) {
            try { return context.getPackageManager().getResourcesForApplication(info).getString((Integer) value); }
            catch (Exception e) { Log.w("FclRenderer", "Cannot resolve " + key + " in " + info.packageName, e); }
        }
        return null;
    }

    private static FclRendererPlugin parse(Context ctx, ApplicationInfo info) {
        Bundle meta = info.metaData;
        if (meta == null || info.nativeLibraryDir == null || (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0) return null;
        if (meta.containsKey("fclPlugin_V2")) {
            FclRendererPlugin v2 = parseV2(ctx, info);
            if (v2 != null) return v2;
        }
        if (!meta.getBoolean("fclPlugin", false) && !meta.getBoolean("zalithRendererPlugin", false)) return null;
        String renderer = metadataString(ctx, info, "renderer"), description = metadataString(ctx, info, "des"), envString = metadataString(ctx, info, "pojavEnv");
        if (renderer == null || info.nativeLibraryDir == null) return null;
        if (description == null || description.isEmpty()) description = info.packageName;
        if (envString == null) envString = "";
        String[] parts = RendererPluginPolicy.legacyRenderer(renderer);
        if (parts == null) return null;
        String egl = parts[2];
        boolean pluginEgl = egl.startsWith("/") || egl.equals(parts[1]);
        if (egl.startsWith("/")) egl = egl.substring(1);
        if (!RendererPluginPolicy.libraryName(egl)) return null;
        File directory = new File(info.nativeLibraryDir);
        if (!new File(directory, parts[1]).isFile() || (pluginEgl && !new File(directory, egl).isFile())) return null;
        Map<String, String> env = new LinkedHashMap<>();
        String rendererId = parts[0];
        List<String> dependencies = new ArrayList<>();
        for (String entry : envString.split(":")) {
            int eq = entry.indexOf('=');
            if (eq <= 0) continue;
            String key = entry.substring(0, eq), value = entry.substring(eq + 1);
            if (!key.matches("[A-Za-z_][A-Za-z0-9_]*") || value.indexOf('\0') >= 0) return null;
            if ("POJAV_RENDERER".equals(key)) { rendererId = value; continue; }
            if ("DLOPEN".equals(key)) {
                for (String dep : value.split(",")) {
                    if (!RendererPluginPolicy.libraryName(dep) || !new File(directory, dep).isFile()) return null;
                    dependencies.add(dep);
                }
            } else if ("MESA_LIBRARY".equals(key) || "LIB_MESA_NAME".equals(key)) {
                if (!RendererPluginPolicy.libraryName(value) || !new File(directory, value).isFile()) return null;
                env.put(key, new File(directory, value).getAbsolutePath());
            } else if (!key.equals("LD_PRELOAD") && !key.equals("LD_LIBRARY_PATH")) {
                env.put(key, value);
            }
        }
        if (rendererId != null && !rendererId.isEmpty()) env.put("POJAV_RENDERER", rendererId);
        String label;
        try { label = ctx.getPackageManager().getApplicationLabel(info).toString(); }
        catch (RuntimeException e) { label = info.packageName; }
        return new FclRendererPlugin(info.packageName, pluginTitle(info.packageName, parts[1], description + " (" + label + ")"), directory.getAbsolutePath(), parts[1], egl, pluginEgl, RendererPluginPolicy.forceGles(rendererId, pluginEgl), glesVersion(env), env, dependencies);
    }

    private static int glesVersion(Map<String, String> env) {
        return "2".equals(env.get("LIBGL_ES")) ? 2 : 3;
    }

    private static String string(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString() ? element.getAsString() : null;
    }
    private static String pluginFile(String value) {
        if (value != null && value.startsWith("**|")) value = value.substring(3);
        else return null;
        return RendererPluginPolicy.libraryName(value) ? value : null;
    }
    private static String envValue(String value, File dir) {
        if (value != null && value.startsWith("**|")) {
            String name = pluginFile(value);
            return name != null && new File(dir, name).isFile() ? new File(dir, name).getAbsolutePath() : null;
        }
        return value;
    }

    /** Parse the public Zalith renderer-v2 descriptor and use its declared defaults. */
    private static FclRendererPlugin parseV2(Context context, ApplicationInfo info) {
        try {
            String json = metadataString(context, info, "fclPlugin_V2");
            if (json == null || json.length() > 65536) return null;
            JsonObject config = new JsonParser().parse(json).getAsJsonObject();
            File dir = new File(info.nativeLibraryDir);
            String gl = pluginFile(string(config, "rendererGLPath"));
            String eglPath = string(config, "rendererEGLPath");
            String eglPlugin = pluginFile(eglPath);
            boolean pluginEgl = eglPlugin != null;
            String egl = pluginEgl ? eglPlugin : eglPath;
            if (gl == null || !RendererPluginPolicy.libraryName(egl) || !new File(dir, gl).isFile() || (pluginEgl && !new File(dir, egl).isFile())) return null;
            List<String> deps = new ArrayList<>();
            JsonArray libraries = config.has("dlopenLibPaths") && config.get("dlopenLibPaths").isJsonArray() ? config.getAsJsonArray("dlopenLibPaths") : new JsonArray();
            if (libraries.size() > 64) return null;
            for (JsonElement item : libraries) {
                if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()) return null;
                String name = pluginFile(item.getAsString());
                if (name == null || !new File(dir, name).isFile()) return null;
                deps.add(name);
            }
            Map<String, String> env = new LinkedHashMap<>();
            JsonArray entries = config.has("env") && config.get("env").isJsonArray() ? config.getAsJsonArray("env") : new JsonArray();
            if (entries.size() > 128) return null;
            for (JsonElement item : entries) {
                if (!item.isJsonObject()) return null;
                JsonObject entry = item.getAsJsonObject();
                String type = string(entry, "type"), key = string(entry, "key"), value = null;
                if (key == null || !key.matches("[A-Za-z_][A-Za-z0-9_]*")) return null;
                if ("NormalEnv".equals(type)) value = string(entry, "value");
                else if ("ToggleableEnv".equals(type)) {
                    if (!entry.has("toggle") || entry.get("toggle").getAsBoolean()) value = string(entry, "value");
                } else if ("SelectableEnv".equals(type)) {
                    if ((!entry.has("check") || entry.get("check").isJsonNull() || entry.get("check").getAsBoolean()) && entry.has("items") && entry.get("items").isJsonObject()) value = string(entry.getAsJsonObject("items"), "defaultValue");
                } else if ("CustomizableEnv".equals(type)) value = string(entry, "defaultValue");
                else return null;
                if (value != null && !key.equals("POJAV_RENDERER") && !key.equals("LD_PRELOAD") && !key.equals("LD_LIBRARY_PATH")) {
                    value = envValue(value, dir);
                    if (value == null || value.indexOf('\0') >= 0) return null;
                    env.put(key, value);
                }
            }
            String rendererId = string(config, "rendererId");
            if (rendererId != null && !rendererId.isEmpty()) env.put("POJAV_RENDERER", rendererId);
            String title = string(config, "displayName");
            if (title == null || title.isEmpty()) title = info.packageName;
            String label = context.getPackageManager().getApplicationLabel(info).toString();
            return new FclRendererPlugin(info.packageName, pluginTitle(info.packageName, gl, title + " (" + label + ")"), dir.getAbsolutePath(), gl, egl, pluginEgl, RendererPluginPolicy.forceGles(rendererId, pluginEgl), glesVersion(env), env, deps);
        } catch (RuntimeException e) {
            Log.w("FclRenderer", "Invalid V2 descriptor from " + info.packageName, e);
            return null;
        }
    }

    public static List<FclRendererPlugin> discover(Context ctx) {
        List<FclRendererPlugin> plugins = new ArrayList<>();
        try {
            for (ApplicationInfo info : ctx.getPackageManager().getInstalledApplications(PackageManager.GET_META_DATA)) {
                try {
                    FclRendererPlugin plugin = parse(ctx, info);
                    if (plugin != null) plugins.add(plugin);
                } catch (RuntimeException e) { Log.w("FclRenderer", "Skipping invalid plugin " + info.packageName, e); }
            }
        } catch (RuntimeException e) { Log.w("FclRenderer", "Could not discover plugins", e); }
        Collections.sort(plugins, (a, b) -> a.title.compareToIgnoreCase(b.title));
        return plugins;
    }

    public static FclRendererPlugin find(Context ctx, String id) {
        if (id == null || !id.startsWith(PREFIX)) return null;
        try {
            ApplicationInfo info = ctx.getPackageManager().getApplicationInfo(id.substring(PREFIX.length()), PackageManager.GET_META_DATA);
            return parse(ctx, info);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) { return null; }
    }

    public String label() { return title; }
    @Override public boolean compatibleDevice(Context context) { return true; }
    @Override public String name() { return title; }
    @Override public int displayName() { return R.string.fcl_plugin_renderer; }
    @Override public String tag() { return PREFIX + packageName; }
    @Override public String library() { return new File(libraryDir, gl).getAbsolutePath(); }
    @Override public String librarySearchPath() { return libraryDir; }
    @Override public void setupEnvironment(Context context, Map<String, String> env) { env.putAll(environment); }
    @Override public boolean setupRenderer() {
        try {
            Logger.appendToLog("Renderer plugin: " + packageName + "; EGL=" + egl + "; GL=" + gl);
            for (String dep : dependencies) {
                if (!RendererNative.loadDependencyInNamespace(new File(libraryDir, dep).getAbsolutePath())) {
                    Logger.appendToLog("Renderer plugin dependency failed: " + dep + "; check logcat for linker details.");
                    return false;
                }
            }
            // Many plugins, including official MobileGlues, export GL and EGL
            // from the same library. Loading that library first in another
            // namespace creates two incompatible copies of its GL state.
            File pluginEgl = new File(libraryDir, egl);
            String eglPath = this.pluginEgl ? pluginEgl.getAbsolutePath() : egl;
            RendererNative.clearGlLibrary();
            boolean loaded = MojoExec.prepareEgl(eglPath, this.pluginEgl, forceGles, forceGles ? glesVersion : 0);
            if (!loaded) { Log.e("FclRenderer", "Cannot load EGL " + eglPath); Logger.appendToLog("Renderer plugin EGL failed: " + eglPath); return false; }
            if ((!this.pluginEgl || !gl.equals(egl)) && !((this.pluginEgl || !dependencies.isEmpty()) ? RendererNative.setGlLibraryInNamespace(library()) : RendererNative.setGlLibrary(library()))) {
                Log.e("FclRenderer", "Cannot load separate GL library " + library());
                Logger.appendToLog("Renderer plugin GL load failed: " + library());
                return false;
            }
            Log.i("FclRenderer", "Loaded " + packageName + " EGL=" + eglPath + " GL=" + library());
            return true;
        } catch (RuntimeException | LinkageError e) {
            Log.e("FclRenderer", "Failed to load plugin " + packageName, e);
            return false;
        }
    }
}
