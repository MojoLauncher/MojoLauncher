package git.artdeell.mojo.game.launch;

import android.app.Activity;
import android.content.Context;

import git.artdeell.mojo.instances.Instance;

public interface Bootstrapper {
    boolean bootstrap(Activity activity, Instance instance);
}
