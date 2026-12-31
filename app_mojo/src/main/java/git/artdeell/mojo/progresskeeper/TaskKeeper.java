package git.artdeell.mojo.progresskeeper;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.Future;

import git.artdeell.mojo.BuildConfig;
import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.Tools;

public class TaskKeeper {
    public static final boolean VALIDATION = BuildConfig.DEBUG;
    private static final List<ExecuteNode<?>> mInProgressNodes = new LinkedList<>();
    private static WeakReference<TaskProgressSink> mSink;

    /**
     * Create a signal TaskNode. Once sealed, and all dependencies are complete, mCallback will be called.
     * @param mCallback the callback to be called
     * @return the node
     */
    public static TaskNode createSignalNode(TaskCompletionCallback mCallback) {
        return new SignalNode(mCallback);
    }

    /**
     * Create an execution TaskNode. This node will asynchronously call an interface depending on the settings.
     * @param callable the interface to call
     * @param dependenciesRequired whether all dependencies must complete before this task can be called.
     *                             Note: all dependencies must be flagged as complete in order for this node
     *                             to be flagged as complete as well regardless of this setting.
     * @return the node
     * @param <T> the node's result type
     */
    public static <T> TaskWithResult<T> createExecutionNode(TaskCallable<T> callable, boolean dependenciesRequired) {
        return new ExecuteNode<>(dependenciesRequired, callable);
    }

    /**
     * Connect a progress sink to the keeper
     * @param sink the progress sink, null to disconnect
     */
    public static synchronized void connectSink(TaskProgressSink sink) {
        for(ExecuteNode<?> node : mInProgressNodes) {
            node.mProgressCache.setTarget(sink != null ? sink.taskStarted(node) : null);
        }
        mSink = new WeakReference<>(sink);
    }

    private static void onExecNodeStarted(ExecuteNode<?> node) {
        mInProgressNodes.add(node);
        TaskProgressSink sink = Tools.getWeakReference(mSink);
        if(sink != null) node.mProgressCache.setTarget(sink.taskStarted(node));
    }

    private static void onExecNodeFinished(ExecuteNode<?> node) {
        if(!mInProgressNodes.remove(node)) return;
        TaskProgressSink sink = Tools.getWeakReference(mSink);
        if(sink != null) sink.taskStopped(node);
    }

    abstract static class Node implements TaskNode {
        private final List<Node> mDependencies = new ArrayList<>();
        private final List<Node> mDependents = new ArrayList<>();
        private final boolean mRequireDepsComplete;
        protected boolean mIsComplete, mIsStarted, mFinalized, mSealed;
        private Exception mException;

        protected Node(boolean mRequireDepsComplete) {
            this.mRequireDepsComplete = mRequireDepsComplete;
        }

        private List<Node> takeDependents() {
            List<Node> copy = new ArrayList<>(mDependents);
            mDependents.clear();
            return copy;
        }

        private List<Node> fail(Exception failure) {
            if(mFinalized || mException != null) return null;
            mIsComplete = true;
            mIsStarted = true;
            mFinalized = true;
            mException = failure;

            for(Node dep : mDependencies)
                dep.mDependents.remove(this);
            mDependencies.clear();

            return takeDependents();
        }

        private void signal(List<Node> dependents, Exception failure) {
            for(Node dependent : dependents) {
                try {
                    if (failure != null) dependent.reportFailure(failure);
                    else dependent.onDependencySuccess(this);
                }catch (RuntimeException ignored) {}
            }
        }

        protected void onCompleted(Exception failure) {}

        private boolean dependsOn(Node target) {
            for(Node dependency : mDependencies)
                if(dependency == target || dependency.dependsOn(target)) return true;
            return false;
        }

        @Override
        public void addDependency(TaskNode taskNode) {
            if(!(taskNode instanceof Node))
                throw new IllegalArgumentException("TaskNode must be from TaskKeeper");

            Node node = (Node) taskNode;
            List<Node> notify = null;
            Exception failure = null;

            synchronized(TaskKeeper.class) {
                if(mFinalized || mException != null)
                    throw new IllegalStateException("Node already finalized");
                if(mRequireDepsComplete && (mSealed || mIsStarted || mIsComplete))
                    throw new IllegalStateException("Cannot add dependency after seal of fixed node");
                if(VALIDATION && (node == this || mDependencies.contains(node) || node.dependsOn(this)))
                    throw new IllegalArgumentException("Cannot add dependency: circular dependency");

                if(node.mFinalized) {
                    if(node.mException == null) return;
                    failure = node.mException;
                    notify = fail(failure);
                } else {
                    node.mDependents.add(this);
                    mDependencies.add(node);
                }
            }

            if(notify != null) {
                try {
                    onCompleted(failure);
                } finally {
                    signal(notify, failure);
                }
            }
        }

        protected abstract void start();

        @Override
        public void seal() {
            boolean startNow = false;
            synchronized (TaskKeeper.class) {
                if(mFinalized || mException != null || mSealed || mIsStarted || mIsComplete)
                    throw new IllegalStateException("Attempted to seal an already completed/sealed node");
                mSealed = true;

                if(!mRequireDepsComplete || mDependencies.isEmpty()) {
                    mIsStarted = true;
                    startNow = true;
                }
            }

            if(startNow) start();
        }

        protected void reportFailure(Exception e) {
            List<Node> targets;
            synchronized (TaskKeeper.class) {
                targets = fail(e);
            }
            if(targets == null) return;
            try {
                onCompleted(e);
            } finally {
                signal(targets, e);
            }
        }

        protected void reportSuccess() {
            List<Node> targets = null;
            synchronized (TaskKeeper.class) {
                if(mFinalized || mIsComplete) return;
                mIsComplete = true;
                if(mDependencies.isEmpty()) {
                    mFinalized = true;
                    targets = takeDependents();
                }
            }

            try {
                onCompleted(null);
            } finally {
                if(targets != null) signal(targets, null);
            }
        }

        private void onDependencySuccess(Node node) {
            boolean start = false;
            List<Node> notify = null;

            synchronized(TaskKeeper.class) {
                if(mFinalized) return;
                mDependencies.remove(node);
                if(mDependencies.isEmpty()) {
                    if(mIsComplete) {
                        mFinalized = true;
                        notify = takeDependents();
                    } else if(mRequireDepsComplete && mSealed && !mIsStarted) {
                        mIsStarted = true;
                        start = true;
                    }
                }
            }

            if(start) start();
            if(notify != null) signal(notify, null);
        }
    }

    private static class SignalNode extends Node {
        private final TaskCompletionCallback mCallback;
        protected SignalNode(TaskCompletionCallback mCallback) {
            super(true);
            this.mCallback = mCallback;
        }

        @Override
        protected void start() {
            reportSuccess();
        }

        @Override
        protected void onCompleted(Exception failure) {
            mCallback.onTaskComplete(failure);
        }
    }

    private static class ExecuteNode<T> extends Node implements TaskWithResult<T>, Runnable {
        private final TaskCallable<T> mCallable;
        private Future<?> mFuture;
        private T mResult = null;
        private ProgressCache mProgressCache = new ProgressCache();

        private ExecuteNode(boolean mRequireDepsComplete, TaskCallable<T> mCallable) {
            super(mRequireDepsComplete);
            this.mCallable = mCallable;
        }

        @Override
        public T getResult() {
            return mResult;
        }

        @Override
        protected void start() {
            synchronized (TaskKeeper.class) {
                if(mIsComplete || mFinalized) return;
                mFuture = MojoApplication.sExecutorService.submit(this);
                onExecNodeStarted(this);
            }
        }

        @Override
        public void run() {
            T result = null;
            Exception exc = null;
            ProgressCache progressCache;
            synchronized (TaskKeeper.class) {
                if(mFinalized || mIsComplete) return;
                progressCache = mProgressCache;
            }

            try {
                result = mCallable.call(progressCache);
            } catch (Exception e) {
                exc = e;
            } catch (Throwable e) {
                exc = new RuntimeException(e);
            }
            synchronized (TaskKeeper.class) {
                if(!mIsComplete && !mFinalized && exc == null) mResult = result;
                mFuture = null;
            }
            if(exc == null) reportSuccess();
            else reportFailure(exc);
        }

        @Override
        protected void onCompleted(Exception failure) {
            synchronized (TaskKeeper.class) {
                if(failure != null) {
                    mResult = null;
                    if (mFuture != null) mFuture.cancel(true);
                    mFuture = null;
                }
                if(mProgressCache != null) mProgressCache.setTarget(null);
                mProgressCache = null;
                onExecNodeFinished(this);
            }
        }
    }

    static class ProgressCache implements TaskProgressReporter {
        private WeakReference<TaskProgressReporter> mReportTarget;
        private float mProgress;
        private int mProgressResId;
        private Object[] mProgressVa;

        public void setTarget(TaskProgressReporter reporter) {
            if(reporter == null) {
                mReportTarget = null;
                return;
            }
            if(mProgressVa == null)
                reporter.setProgress(mProgress, mProgressResId);
            else
                reporter.setProgress(mProgress, mProgressResId, mProgressVa);
            mReportTarget = new WeakReference<>(reporter);
        }

        @Override
        public void setProgress(float progress, int resId) {
            mProgress = progress;
            mProgressResId = resId;
            mProgressVa = null;
            TaskProgressReporter target = Tools.getWeakReference(mReportTarget);
            if(target != null) target.setProgress(progress, resId);
        }

        @Override
        public void setProgress(float progress, int resId, Object... va) {
            mProgress = progress;
            mProgressResId = resId;
            mProgressVa = va;
            TaskProgressReporter target = Tools.getWeakReference(mReportTarget);
            if(target != null) target.setProgress(progress, resId, va);
        }
    }

}
