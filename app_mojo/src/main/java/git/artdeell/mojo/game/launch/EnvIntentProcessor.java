package git.artdeell.mojo.game.launch;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Map;

import git.artdeell.mojo.Logger;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.game.GameActivity;
import git.artdeell.mojo.game.renderer.GameRenderer;
import git.artdeell.mojo.game.renderer.RenderSpec;
import git.artdeell.mojo.game.renderer.RendererEnv;
import git.artdeell.mojo.game.renderer.impl.GLESRenderSpec;
import git.artdeell.mojo.prefs.LauncherPreferences;
import git.artdeell.mojo.utils.GpuUtils;
import git.artdeell.mojo.utils.JREUtils;
import git.artdeell.mojo.utils.PresentableException;
import git.artdeell.mojo.utils.lifecycle.LifecycleAwareAlertDialog;
import git.artdeell.mojoexec.MojoExec;

public class EnvIntentProcessor implements IntentProcessor {
    public static final String EXTRA_RENDERER = "E_RendererID";
    public static final String EXTRA_ENV_VARS = "E_ExtraEnvVars";
    public static final String EXTRA_PROCESS_CWD = "E_WorkDir";
    public static final String EXTRA_STARTUP_INFO = "E_StartupInfo";

    public static void configureLaunchEnv(Bundle extras, String rendererId, Map<String, String> envVarMap, String processCwd) {
        extras.putString(EXTRA_RENDERER, rendererId);
        extras.putParcelable(EXTRA_ENV_VARS, new StringStringMapWrapper(envVarMap));
        extras.putString(EXTRA_PROCESS_CWD, processCwd);
    }

    public static void configureUserInfo(Bundle extras, Map<String, String> userInfo) {
        extras.putParcelable(EXTRA_STARTUP_INFO, new StringStringMapWrapper(userInfo));
    }

    private static boolean showDialog(AppCompatActivity activity, int message) throws InterruptedException {
        LifecycleAwareAlertDialog.DialogCreator dialogCreator = ((alertDialog, dialogBuilder) ->
                dialogBuilder.setMessage(activity.getString(message))
                        .setCancelable(false)
                        .setPositiveButton(android.R.string.ok, (d, w)->{}));
        return LifecycleAwareAlertDialog.haltOnDialog(activity.getLifecycle(), activity, dialogCreator);
    }

    @Override
    public boolean handleLaunchIntent(GameActivity gameActivity, Intent intent) throws Exception {
        Tools.printLauncherInfo(gameActivity);

        StringStringMapWrapper extraStartupInfo = intent.getParcelableExtra(EXTRA_STARTUP_INFO);
        if(extraStartupInfo != null) {
            for(Map.Entry<String, String> entries : extraStartupInfo.map.entrySet())
                Logger.appendToLog("UserInfo: "+entries.getKey()+": "+entries.getValue());
        }

        MojoExec.setUseBigCoreAffinity(LauncherPreferences.PREF_BIG_CORE_AFFINITY);

        String renderer = intent.getStringExtra(EXTRA_RENDERER);
        if(renderer != null) {

            RenderSpec renderSpec = GameRenderer.getKnownRenderer(renderer);
            if(renderSpec == null)
                throw new PresentableException(R.string.global_error, R.string.err_renderer_unknown, renderer);

            if(!renderSpec.compatibleDevice(gameActivity))
                throw new PresentableException(R.string.global_error, R.string.err_renderer_incompat, renderer);

            if(renderSpec instanceof GLESRenderSpec.LTWRenderSpec && GpuUtils.getGlInfo().forcedMsaa) {
                if(showDialog(gameActivity, R.string.ltw_4x_msaa_warning_msg)) return false;
            }

            RendererEnv rendererEnv = new RendererEnv(renderSpec);

            if(!LauncherPreferences.PREF_ZINK_PREFER_SYSTEM_DRIVER)
                rendererEnv.overrideVulkanDriver();


            Logger.appendToLog("EnvConfig: Renderer: " + renderer +" (" + renderSpec.name() + ")");

            rendererEnv.setupEnvironment(gameActivity);

            if (!rendererEnv.setupRenderer())
                throw new PresentableException(R.string.gr_err_renderer_load_Failed);


        }

        StringStringMapWrapper extraEnvVars = intent.getParcelableExtra(EXTRA_ENV_VARS);
        JREUtils.setGameEnvironment(gameActivity, extraEnvVars != null ? extraEnvVars.map : null);

        String cwd = intent.getStringExtra(EXTRA_PROCESS_CWD);
        if(cwd != null) JREUtils.chdir(cwd);
        return true;
    }
}
