package git.artdeell.mojo.progresskeeper;

public interface TaskNode {
    /**
     * Add a dependency to this TaskNode
     * @param taskNode the node to be added as the dependency
     */
    void addDependency(TaskNode taskNode);

    /**
     * Seal this node. Once invoked, the node is allowed to be started
     * (either by all dependencies being completed or immediately)
     */
    void seal();
}
