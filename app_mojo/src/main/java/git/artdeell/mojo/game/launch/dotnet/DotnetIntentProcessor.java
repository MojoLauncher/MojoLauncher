package git.artdeell.mojo.game.launch.dotnet;

import android.content.Intent;
import android.os.Bundle;

import git.artdeell.mojo.Logger;
import git.artdeell.mojo.game.GameActivity;
import git.artdeell.mojo.game.launch.IntentProcessor;
import git.artdeell.mojo.runtime.dotnet.DotnetStarter;
import git.artdeell.mojo.runtime.multirt.Runtime;

public class DotnetIntentProcessor implements IntentProcessor {
    public static final String EXTRA_RUNTIME_ROOT = "DN_Root";
    public static final String EXTRA_DN_ROOT = "DN_AppRoot";
    public static final String EXTRA_DN_ARGS = "DN_AppArgs";

    public static Bundle prepareLaunchIntent(Bundle extras, Runtime runtime, String applicationRoot, String... args) {
        extras.putString(EXTRA_RUNTIME_ROOT, runtime.root);
        extras.putString(EXTRA_DN_ROOT, applicationRoot);
        extras.putStringArray(EXTRA_DN_ARGS, args);
        return extras;
    }
    @Override
    public boolean handleLaunchIntent(GameActivity gameActivity, Intent intent) throws Exception {
        String runtime = intent.getStringExtra(EXTRA_RUNTIME_ROOT);
        String root = intent.getStringExtra(EXTRA_DN_ROOT);
        String args = intent.getStringExtra(EXTRA_DN_ARGS);
        if(runtime == null || root == null || args == null) return false;
        Logger.appendToLog("DotnetLauncher: runtime root at " + runtime);
        Logger.appendToLog("DotnetLauncher: working directory at " + root);
        Logger.appendToLog("DotnetLauncher: starting .NET application with args: " + args);
        DotnetStarter.startDotnet(runtime, root, args.split(" "));
        return true;
    }
}
