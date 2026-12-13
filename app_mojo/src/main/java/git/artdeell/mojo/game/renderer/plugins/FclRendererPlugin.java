package git.artdeell.mojo.game.renderer.plugins;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import git.artdeell.mojo.R;
import git.artdeell.mojo.game.renderer.RenderSpec;
import git.artdeell.mojoexec.MojoExec;

/** Experimental adapter for installed FCL/Zalith APK renderer plugins. */
public final class FclRendererPlugin implements RenderSpec {
    public static final String PREFIX = "fcl-apk:";
    private final String packageName, title, libraryDir, gl, egl;
    private final Map<String, String> environment;
    private final List<String> dependencies;

    private FclRendererPlugin(String pkg, String title, String dir, String gl, String egl,
                              Map<String, String> env, List<String> deps) {
        this.packageName = pkg; this.title = title; this.libraryDir = dir;
        this.gl = gl; this.egl = egl; this.environment = env; this.dependencies = deps;
    }

    private static boolean libraryName(String name) {
        return name != null && name.matches("[A-Za-z0-9_+.-]+\\.so(?:\\.[0-9]+)*") && !name.contains("..");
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
        if (meta == null || (!meta.getBoolean("fclPlugin", false) && !meta.getBoolean("zalithRendererPlugin", false))) return null;
        String renderer = metadataString(ctx, info, "renderer"), description = metadataString(ctx, info, "des"), envString = metadataString(ctx, info, "pojavEnv");
        if (renderer == null || info.nativeLibraryDir == null) return null;
        if (description == null || description.isEmpty()) description = info.packageName;
        if (envString == null) envString = "";
        String[] parts = renderer.split(":", -1);
        if (parts.length != 3 || !libraryName(parts[1])) return null;
        String egl = parts[2];
        if (egl.startsWith("/")) egl = egl.substring(1);
        if (!libraryName(egl)) return null;
        File directory = new File(info.nativeLibraryDir);
        if (!new File(directory, parts[1]).isFile()) return null;
        Map<String, String> env = new LinkedHashMap<>();
        List<String> dependencies = new ArrayList<>();
        for (String entry : envString.split(":")) {
            int eq = entry.indexOf('=');
            if (eq <= 0) continue;
            String key = entry.substring(0, eq), value = entry.substring(eq + 1);
            if (!key.matches("[A-Za-z_][A-Za-z0-9_]*") || value.indexOf('\0') >= 0) return null;
            if ("POJAV_RENDERER".equals(key)) continue;
            if ("DLOPEN".equals(key)) {
                for (String dep : value.split(",")) {
                    if (!libraryName(dep) || !new File(directory, dep).isFile()) return null;
                    dependencies.add(dep);
                }
            } else if ("MESA_LIBRARY".equals(key) || "LIB_MESA_NAME".equals(key)) {
                if (!libraryName(value) || !new File(directory, value).isFile()) return null;
                env.put(key, new File(directory, value).getAbsolutePath());
            } else if (!key.equals("LD_PRELOAD") && !key.equals("LD_LIBRARY_PATH")) {
                env.put(key, value);
            }
        }
        String label;
        try { label = ctx.getPackageManager().getApplicationLabel(info).toString(); }
        catch (RuntimeException e) { label = info.packageName; }
        return new FclRendererPlugin(info.packageName, description + " (" + label + ")", directory.getAbsolutePath(), parts[1], egl, env, dependencies);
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
            for (String dep : dependencies) {
                if (!PluginNative.loadDependency(new File(libraryDir, dep).getAbsolutePath())) return false;
            }
            // Many plugins, including official MobileGlues, export GL and EGL
            // from the same library. Loading that library first in another
            // namespace creates two incompatible copies of its GL state.
            File pluginEgl = new File(libraryDir, egl);
            String eglPath = pluginEgl.isFile() ? pluginEgl.getAbsolutePath() : egl;
            PluginNative.clearGlLibrary();
            boolean loaded = MojoExec.prepareEgl(eglPath, pluginEgl.isFile(), !pluginEgl.isFile(), pluginEgl.isFile() ? 0 : 3);
            if (!loaded) { Log.e("FclRenderer", "Cannot load EGL " + eglPath); return false; }
            if (!gl.equals(egl) && !PluginNative.setGlLibrary(library())) {
                Log.e("FclRenderer", "Cannot load separate GL library " + library());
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
