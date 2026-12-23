package vn.edu.hcmute.group2.chatapp.domain;

import java.util.List;

/** Serial, bounded orchestration. Callbacks and resume/cancel must run on the same thread. */
public final class GroupCreationCoordinator {
    public interface Result<T> {
        void success(T value);
        void failure(Exception error);
    }
    public interface Backend {
        void create(String id, String title, List<String> initialMembers, Result<String> result);
        void add(String id, String peer, Result<Void> result);
    }
    public interface Listener {
        /** Persist this checkpoint synchronously before any following repository call. */
        void changed(GroupCreationState state, boolean running);
        void failed(Exception error);
    }
    private final Backend backend;
    private final Listener listener;
    private GroupCreationState state;
    private boolean running;
    private int generation, operation;

    public GroupCreationCoordinator(GroupCreationState state, Backend backend, Listener listener) {
        this.state = state; this.backend = backend; this.listener = listener;
    }
    public GroupCreationState getState() { return state; }
    public boolean isRunning() { return running; }
    public void resume() {
        if (running || state.isComplete()) return;
        running = true; generation++;
        listener.changed(state, true); // Includes the stable ID, before the first create request.
        next(generation);
    }
    /** Invalidate all outstanding callbacks on real auth change or ViewModel disposal. */
    public void cancel() { generation++; operation++; running = false; }
    private boolean active(int token, int request) {
        return running && token == generation && request == operation;
    }
    private void next(int token) {
        if (!running || token != generation) return;
        if (state.isComplete()) {
            running = false; listener.changed(state, false); return;
        }
        final int request = ++operation;
        if (!state.isCreated()) {
            try {
                backend.create(state.getId(), state.getTitle(), state.getInitialMembers(), new Result<String>() {
                    @Override public void success(String id) {
                        if (!active(token, request)) return;
                        try { state = state.created(id); }
                        catch (IllegalArgumentException e) { fail(token, request, e); return; }
                        operation++; listener.changed(state, true); next(token);
                    }
                    @Override public void failure(Exception error) { fail(token, request, error); }
                });
            } catch (Exception e) { fail(token, request, e); }
        } else {
            final String peer = state.getPending().get(0);
            try {
                backend.add(state.getId(), peer, new Result<Void>() {
                    @Override public void success(Void ignored) {
                        if (!active(token, request)) return;
                        state = state.added(peer);
                        operation++; listener.changed(state, true); next(token);
                    }
                    @Override public void failure(Exception error) { fail(token, request, error); }
                });
            } catch (Exception e) { fail(token, request, e); }
        }
    }
    private void fail(int token, int request, Exception error) {
        if (!active(token, request)) return;
        operation++; running = false;
        listener.changed(state, false); listener.failed(error);
    }
}
