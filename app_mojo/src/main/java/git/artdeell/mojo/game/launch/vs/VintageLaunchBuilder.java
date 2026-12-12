package git.artdeell.mojo.game.launch.vs;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import java.io.File;
import java.io.IOException;
import java.util.Map;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.game.GameActivity;
import git.artdeell.mojo.game.launch.Bootstrapper;
import git.artdeell.mojo.game.launch.EnvIntentProcessor;
import git.artdeell.mojo.game.launch.dotnet.DotnetIntentProcessor;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.runtime.multirt.MultiRTUtils;
import git.artdeell.mojo.runtime.multirt.Runtime;
import git.artdeell.mojo.utils.SymlinkUtils;
import git.artdeell.mojo.utils.lifecycle.ContextAwareDoneListener;

public class VintageLaunchBuilder implements Bootstrapper {

    private static File findCertsDir() {
        File certsDir = new File("/apex/com.android.conscrypt/cacerts/");
        if(certsDir.exists()) return certsDir;
        certsDir = new File("/system/etc/security/cacerts");
        if(certsDir.exists()) return certsDir;
        return null;
    }

    public static Intent prepareLaunchIntent(Context context, Instance instance) {
        // TODO: check if vintage instance
        // TODO: check how paths work in this case. VintageStory might be located deeper
        // TODO: Proper .NET runtime management
        // TODO: Check for gl4es renderer, it's incompatible with VintageStory
        // TODO: Recommend Qualcomm users to enable ANGLE
        String appRoot = instance.getGameDirectory().getAbsolutePath();
        Runtime runtime = MultiRTUtils.TEMP_GetDotnet();
        Bundle bundle = new Bundle();
        DotnetIntentProcessor.prepareLaunchIntent(bundle, runtime, appRoot, "Vintagestory.dll");
        File certsDir = findCertsDir();
        if(certsDir == null) throw new IllegalArgumentException("Cannot find certificates directory!");
        Map<String, String> environment = Map.of(
                "HOME", appRoot,
                "FONTCONFIG_PATH", appRoot, // TODO: correct path to fontconfig
                "SSL_CERTS_DIR", certsDir.getAbsolutePath()
        );
        EnvIntentProcessor.configureLaunchEnv(bundle, instance.getLaunchRenderer(), environment, appRoot);

        // We might instead symlink libs from libpacks here. Need testing in any case
        SymlinkUtils symlinkUtil = new SymlinkUtils(instance.getGameDirectory(), new File(Tools.NATIVE_LIB_DIR));
        try {
            symlinkUtil.symlinkLibrary("libopenal.so", "libopenal.so.1");
            symlinkUtil.symlinkLibrary("libcairo.so", "libcairo.so.2");
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to symlink required libraries!");
        }

        Intent intent = new Intent(context, GameActivity.class);
        intent.putExtras(bundle);
        return intent;
    }

    @Override
    public boolean bootstrap(Activity context, Instance instance) {
        Intent i = prepareLaunchIntent(context, instance);
        ContextAwareDoneListener c = new ContextAwareDoneListener(context);
        c.onDownloadDone(i);
        return true;
    }
}
