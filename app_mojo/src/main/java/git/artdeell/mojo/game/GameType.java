package git.artdeell.mojo.game;

import git.artdeell.mojo.game.launch.Bootstrapper;
import git.artdeell.mojo.game.launch.mc.MoJsonLaunchBuilder;
import git.artdeell.mojo.game.launch.vs.VintageLaunchBuilder;

// List of managed games we support
public enum GameType {
    MC(new MoJsonLaunchBuilder(),true, true),
    VINTAGE_STORY(new VintageLaunchBuilder(), false, false);

    public final Bootstrapper bootstrapper;
    public final boolean hasAccounts;
    public final boolean downloadMetadata;

    GameType(Bootstrapper bootstrapper, boolean hasAccounts, boolean downloadMetadata) {
        this.bootstrapper = bootstrapper;
        this.hasAccounts = hasAccounts;
        this.downloadMetadata = downloadMetadata;
    }
}
