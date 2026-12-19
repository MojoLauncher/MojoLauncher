package git.artdeell.mojo.game.renderer.impl;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.util.Map;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.game.renderer.RenderSpec;
import git.artdeell.mojo.game.renderer.RendererNative;
import git.artdeell.mojo.utils.JREUtils;
import git.artdeell.mojoexec.MojoExec;

/** Experimental upstream binaries bundled in the app, no external APK discovery. */
public abstract class BundledRenderSpec implements RenderSpec {
    protected abstract String nativeName();
    protected abstract boolean hasOwnEgl();
    @Override public String library() { return new File(Tools.NATIVE_LIB_DIR, nativeName()).getAbsolutePath(); }
    @Override public boolean compatibleDevice(Context context) {
        return JREUtils.getDetectedVersion() >= 3 && new File(library()).isFile();
    }
    @Override public void setupEnvironment(Context context, Map<String, String> env) {
        env.put("LIBGL_ES", "3");
    }
    @Override public boolean setupRenderer() {
        try {
            RendererNative.clearGlLibrary();
            if (hasOwnEgl()) return MojoExec.prepareEgl(library(), true, true, 3);
            if (!MojoExec.prepareEgl("libEGL.so", false, true, 3)) return false;
            return RendererNative.setGlLibrary(library());
        } catch (RuntimeException | LinkageError e) {
            Log.e("BundledRenderer", "Could not load " + name(), e);
            return false;
        }
    }
    public static final class Proton extends BundledRenderSpec {
        @Override public String name() { return "Proton (PowerVR, experimental)"; }
        @Override public String tag() { return "orbit_proton"; }
        @Override public int displayName() { return R.string.renderer_proton; }
        @Override protected String nativeName() { return "libpowervr.so"; }
        @Override protected boolean hasOwnEgl() { return false; }
    }
    public static final class MobileGlues extends BundledRenderSpec {
        @Override public String name() { return "MobileGlues (experimental)"; }
        @Override public String tag() { return "orbit_mobileglues"; }
        @Override public int displayName() { return R.string.renderer_mobileglues; }
        @Override protected String nativeName() { return "libmobileglues.so"; }
        @Override protected boolean hasOwnEgl() { return true; }
    }
}
