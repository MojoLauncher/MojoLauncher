package git.artdeell.mojo.game.renderer;

import android.content.Context;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import git.artdeell.mojo.Logger;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.prefs.LauncherPreferences;
import git.artdeell.mojo.vulkan.DriverManager;
import git.artdeell.mojo.vulkan.driver.Driver;
import git.artdeell.mojoexec.MojoExec;

public class RendererEnv {
    private final static String TAG = "RendererEnv";
    private final RenderSpec spec;
    private Map<String, String> environment = new HashMap<>();

    public RendererEnv(RenderSpec spec) {
        this.spec = spec;
    }

    /**
     * Setup current selected renderer environment. Call before using {@link RendererEnv#setupRenderer()}
     *
     * @param context application context
     * @throws ErrnoException if underlying Os#setenv call threw an exception
     */
    public void setupEnvironment(Context context) throws ErrnoException {
        if(environment == null) {
            Log.w(TAG, "Tried to call setupEnvironment in already initialized environment");
            return;
        }
        spec.setupEnvironment(context, environment);
        for(Map.Entry<String, String> e : environment.entrySet()) {
            Logger.appendToLog("Added renderer env: " + e.getKey() + '=' + e.getValue());
            Os.setenv(e.getKey(), e.getValue(), true);
        }
        environment.clear();
        environment = null;
    }

    public boolean setupRenderer() {
        GameRenderer.setRendererLibraryPath(Tools.NATIVE_LIB_DIR, spec.librarySearchPath());
        return spec.setupRenderer();
    }

    /**
     * Enable custom Vulkan driver (Turnip) usage
     */
    public void overrideVulkanDriver() {
        // In most cases we load Turnip so use Turnip environment variables
        if(LauncherPreferences.PREF_FREEDRENO_SYSMEM) environment.put("TU_DEBUG", "sysmem");
        if(LauncherPreferences.PREF_UBWC_WORKAROUND) environment.put("FD_DEV_FEATURES", "enable_tp_ubwc_flag_hint=1");

        Driver driver = DriverManager.getPreferredDriver();
        File root = DriverManager.getDriverRoot(driver);
        File config = new File(Tools.DIR_GAME_HOME, "qgl_config.txt");
        if(config.exists() && config.isFile()) MojoExec.setQglConfigPath(config.getAbsolutePath());
        MojoExec.configureCustomVulkanDriver(driver.getMainLibrary(), root == null ? null : root.getAbsolutePath());
    }
}
