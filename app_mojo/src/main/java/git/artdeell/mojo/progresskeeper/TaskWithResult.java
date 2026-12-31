package git.artdeell.mojo.progresskeeper;

public interface TaskWithResult<T> extends TaskNode {
    T getResult();
}
