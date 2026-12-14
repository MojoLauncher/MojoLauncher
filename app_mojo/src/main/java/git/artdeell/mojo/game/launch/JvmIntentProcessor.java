package git.artdeell.mojo.game.launch;

import android.content.Intent;
import android.os.Bundle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import git.artdeell.mojo.R;
import git.artdeell.mojo.game.GameActivity;
import git.artdeell.mojo.multirt.MultiRTUtils;
import git.artdeell.mojo.multirt.Runtime;
import git.artdeell.mojo.utils.PresentableException;
import git.artdeell.mojo.utils.jre.JavaRunner;
import git.artdeell.mojo.utils.jre.VMLoadException;
import git.artdeell.mojo.utils.lifecycle.LifecycleAwareAlertDialog;

public class JvmIntentProcessor implements IntentProcessor {
    public static final String EXTRA_RUNTIME_ID = "J_RuntimeID";
    public static final String EXTRA_VM_ARGS = "J_VMArgs";
    public static final String EXTRA_LAUNCH_CLASS_PATH = "J_LaunchClassPath";
    public static final String EXTRA_MAIN_CLASS = "J_MainClass";
    public static final String EXTRA_APPLICATION_ARGS = "J_AppArgs";
    public static void prepareJvmLaunchParams(Bundle extras, Runtime runtime, List<String> vmArgs, List<String> launchClassPath, String mainClass, List<String> launchArgs) {
        extras.putString(EXTRA_RUNTIME_ID, runtime.name);
        extras.putStringArray(EXTRA_VM_ARGS, vmArgs.toArray(new String[0]));
        extras.putStringArray(EXTRA_LAUNCH_CLASS_PATH, launchClassPath.toArray(new String[0]));
        extras.putString(EXTRA_MAIN_CLASS, mainClass);
        extras.putStringArray(EXTRA_APPLICATION_ARGS, launchArgs.toArray(new String[0]));
    }

    private static ArrayList<String> extraArrayAsList(Intent intent, String extra) {
        String[] array = intent.getStringArrayExtra(extra);
        if(array == null) return null;
        return new ArrayList<>(Arrays.asList(array));
    }

    @Override
    public boolean handleLaunchIntent(GameActivity gameActivity, Intent intent) throws InterruptedException, PresentableException {
        String rtName = intent.getStringExtra(EXTRA_RUNTIME_ID);
        List<String> vmArgs = extraArrayAsList(intent, EXTRA_VM_ARGS);
        List<String> launchClassPath = extraArrayAsList(intent, EXTRA_LAUNCH_CLASS_PATH);
        List<String> appArgs = extraArrayAsList(intent, EXTRA_APPLICATION_ARGS);
        String mainClass = intent.getStringExtra(EXTRA_MAIN_CLASS);
        if(rtName == null || vmArgs == null || launchClassPath == null || mainClass == null || appArgs == null)
            return true;

        Runtime runtime = MultiRTUtils.read(rtName);
        if(runtime.isCorrupt())
            throw new PresentableException(R.string.err_runtime_corrupt);

        gameActivity.cleanUpIntent(intent);

        try {
            JavaRunner.nativeSetupExit(gameActivity);
            JavaRunner.startJvm(runtime, vmArgs, launchClassPath, mainClass, appArgs);
        }catch (VMLoadException e) {
            LifecycleAwareAlertDialog.DialogCreator dialogCreator = (dialog, builder) ->
                    builder.setMessage(e.toString(gameActivity)).setPositiveButton(android.R.string.ok, (d, w)->{});

            if(LifecycleAwareAlertDialog.haltOnDialog(gameActivity.getLifecycle(), gameActivity, dialogCreator)) {
                return false;
            }
        }
        return true;
    }
}
