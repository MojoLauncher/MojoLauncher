package git.artdeell.mojo.progresskeeper;

public interface TaskCallable<T> {
    T call(TaskProgressReporter sink);
}
