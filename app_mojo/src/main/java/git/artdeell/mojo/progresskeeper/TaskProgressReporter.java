package git.artdeell.mojo.progresskeeper;

public interface TaskProgressReporter {
    void setProgress(float progress, int resId);
    void setProgress(float progress, int resId, Object... va);
}
