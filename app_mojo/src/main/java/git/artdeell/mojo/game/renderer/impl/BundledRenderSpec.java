package git.artdeell.mojo.game.renderer.impl;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.util.Map;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Logger;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.game.renderer.RenderSpec;
import git.artdeell.mojo.game.renderer.RendererNative;
import git.artdeell.mojo.utils.JREUtils;
import git.artdeell.mojoexec.MojoExec;

/** Experimental upstream binaries bundled in the app, no external APK discovery. */
public abstract class BundledRenderSpec implements RenderSpec {
    protected abstract String nativeName();
    protected abstract boolean hasOwnEgl();
    protected boolean usePreparedEglForGl() { return false; }
    @Override public String library() { return new File(Tools.NATIVE_LIB_DIR, nativeName()).getAbsolutePath(); }
    @Override public boolean compatibleDevice(Context context) {
        return JREUtils.getDetectedVersion() >= 3 && new File(library()).isFile();
    }
    @Override public void setupEnvironment(Context context, Map<String, String> env) {
        env.put("LIBGL_ES", "3");
    }
    @Override public boolean setupRenderer() {
        String path = library();
        Logger.appendToLog("Renderer: " + name() + "; library=" + path + "; exists=" + new File(path).isFile());
        try {
            RendererNative.clearGlLibrary();
            if (!new File(path).isFile()) {
                Log.e("BundledRenderer", "Missing renderer file " + path);
                return false;
            }
            if (hasOwnEgl()) {
                // These libraries ship inside our APK; no external APK namespace is needed.
                boolean loaded = MojoExec.prepareEgl(path, false, true, 3);
                if (!loaded) {
                    Logger.appendToLog("Renderer: normal EGL load failed; trying compatibility namespace.");
                    loaded = MojoExec.prepareEgl(path, true, true, 3);
                }
                if (!loaded) return false;
                if (usePreparedEglForGl() && !RendererNative.usePreparedEglForGl()) {
                    Logger.appendToLog("Renderer: could not acquire the prepared EGL library for GL dispatch.");
                    return false;
                }
                if (usePreparedEglForGl()) Logger.appendToLog("Renderer: EGL and GL dispatch use the same prepared library: " + path);
                return true;
            }
            if (!MojoExec.prepareEgl("libEGL.so", false, true, 3)) {
                Logger.appendToLog("Renderer: could not load system EGL for " + name());
                return false;
            }
            if (!RendererNative.setGlLibrary(path)) {
                Logger.appendToLog("Renderer: failed to load GL library " + path + "; linker error: " + RendererNative.lastLoadError());
                return false;
            }
            return true;
        } catch (RuntimeException | LinkageError e) {
            Log.e("BundledRenderer", "Could not load " + name(), e);
            Logger.appendToLog("Renderer: " + name() + " failed: " + e);
            return false;
        }
    }
    public static final class RustGl extends BundledRenderSpec {
        @Override public String name() { return "Rust gl [experimental]"; }
        @Override public String tag() { return "orbit_rustgl"; }
        @Override public int displayName() { return R.string.renderer_rustgl; }
        @Override protected String nativeName() { return "librustgl.so"; }
        @Override protected boolean hasOwnEgl() { return true; }
        @Override protected boolean usePreparedEglForGl() { return true; }
        @Override public void setupEnvironment(Context context, Map<String, String> env) {
            super.setupEnvironment(context, env);
            env.put("RENDERER_BACKEND", "gles");
            env.put("RENDERER_SPOOF_GL", "1");
        }
    }
    public static final class MobileGlues extends BundledRenderSpec {
        @Override public String name() { return "MobileGlues (experimental)"; }
        @Override public String tag() { return "orbit_mobileglues"; }
        @Override public int displayName() { return R.string.renderer_mobileglues; }
        @Override protected String nativeName() { return "libmobileglues.so"; }
        @Override protected boolean hasOwnEgl() { return true; }
    }
}
