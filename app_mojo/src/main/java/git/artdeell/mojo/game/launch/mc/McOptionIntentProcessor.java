package git.artdeell.mojo.game.launch.mc;

import android.content.Intent;
import android.os.Bundle;

import git.artdeell.mojo.CallbackBridge;
import git.artdeell.mojo.game.GameActivity;
import git.artdeell.mojo.game.launch.IntentProcessor;
import git.artdeell.mojo.utils.MCOptionUtils;

public class McOptionIntentProcessor implements IntentProcessor {
    public static final String EXTRA_OPTIONS_DIR = "MC_OptionsDir";

    public static void addOptionsDir(Bundle extras, String dir) {
        extras.putString(EXTRA_OPTIONS_DIR, dir);
    }

    @Override
    public boolean handleLaunchIntent(GameActivity gameActivity, Intent intent) throws Exception {
        String optionsDir = intent.getStringExtra(EXTRA_OPTIONS_DIR);
        if(optionsDir == null) return true;

        MCOptionUtils.load(optionsDir);
        MCOptionUtils.set("fullscreen", "off");
        MCOptionUtils.set("overrideWidth", String.valueOf(CallbackBridge.windowWidth));
        MCOptionUtils.set("overrideHeight", String.valueOf(CallbackBridge.windowHeight));
        MCOptionUtils.save();
        MCOptionUtils.getMcScale();

        return true;
    }
}
