package git.artdeell.mojo.progresskeeper;

/**
 * Interface for TaskKeeper to interact with GUI for visualizing ongoing task progress.
 */
public interface TaskProgressSink {
    TaskProgressReporter taskStarted(TaskNode node);
    void taskStopped(TaskNode node);
}
