package git.artdeell.mojo.game.launch;

import android.content.Intent;

import git.artdeell.mojo.game.GameActivity;

public interface IntentProcessor {
    boolean handleLaunchIntent(GameActivity gameActivity, Intent intent) throws Exception;
}
