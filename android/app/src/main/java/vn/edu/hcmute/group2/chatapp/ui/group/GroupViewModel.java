package vn.edu.hcmute.group2.chatapp.ui.group;

import android.app.Application;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.data.repository.FirestoreGroupRepository;
import vn.edu.hcmute.group2.chatapp.domain.GroupInput;
import vn.edu.hcmute.group2.chatapp.domain.GroupTitleDraft;
import vn.edu.hcmute.group2.chatapp.domain.GroupCreationState;
import vn.edu.hcmute.group2.chatapp.domain.GroupCreationCoordinator;
import vn.edu.hcmute.group2.chatapp.domain.SearchNormalizer;
import vn.edu.hcmute.group2.chatapp.domain.model.*;
import vn.edu.hcmute.group2.chatapp.domain.repository.*;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

/** Owns the listener and in-flight operation across view recreation. */
public final class GroupViewModel extends AndroidViewModel {
    final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    final List<UserProfile> contacts = new ArrayList<>();
    final Map<String, UserProfile> profiles = new HashMap<>();
    final Map<String, String> names = new HashMap<>();
    final Set<String> selected = new LinkedHashSet<>();
    Conversation group;
    boolean busy, loading, accessLost, left;
    int error, notice;
    String createdId; // Explicit open event only; no navigation on partial creation.
    GroupCreationState creation;
    private GroupCreationCoordinator coordinator;
    private final SavedStateHandle saved;
    private final FirebaseAuth auth;
    private final AccountRepository accounts;
    private final GroupRepository groups;
    private final String actor;
    private final FirebaseAuth.AuthStateListener authListener;
    private Subscription subscription;
    private String id;
    private String query = "";
    private boolean initialized, cleared;
    private int generation;

    public GroupViewModel(Application application, SavedStateHandle saved) {
        super(application);
        this.saved = saved;
        ChatApplication app = (ChatApplication) application;
        auth = app.auth(); accounts = app.accounts();
        actor = currentUid();
        groups = auth == null ? null : new FirestoreGroupRepository(auth,
                FirebaseFirestore.getInstance(auth.getApp()));
        String savedActor = saved.get("groupActor");
        if (savedActor != null && !Objects.equals(savedActor, actor)) {
            saved.remove("groupTitle"); saved.remove("groupTitleServer"); saved.remove("groupTitleEdited");
            saved.remove("groupSelected"); clearCreation();
        }
        saved.set("groupActor", actor);
        ArrayList<String> restored = saved.get("groupSelected");
        if (restored != null) selected.addAll(restored);
        restoreCreation();
        authListener = firebaseAuth -> {
            if (!Objects.equals(actor, currentUid())) {
                generation++;
                if (subscription != null) { subscription.close(); subscription = null; }
                if (coordinator != null) coordinator.cancel();
                coordinator = null; creation = null; clearCreation();
                group = null; contacts.clear(); profiles.clear(); names.clear(); selected.clear();
                saved.remove("groupTitle"); saved.remove("groupTitleServer"); saved.remove("groupTitleEdited");
                saved.remove("groupSelected");
                busy = false; loading = false; createdId = null;
                accessLost = true; error = R.string.common_sign_in_required; emit();
            }
        };
        if (auth != null) auth.addAuthStateListener(authListener);
    }

    void init(String conversationId) {
        if (initialized) return;
        initialized = true; id = conversationId;
        if (!sameSession() || groups == null || accounts == null) {
            error = R.string.common_sign_in_required; emit(); return;
        }
        loadContacts();
        if (id != null) observe();
    }
    String title() { String title = saved.get("groupTitle"); return title == null ? "" : title; }
    void titleChanged(String title) {
        if (creation != null) return;
        saved.set("groupTitle", title);
        if (id != null) saved.set("groupTitleEdited", !Objects.equals(title, saved.get("groupTitleServer")));
    }
    boolean titleEdited() {
        return GroupTitleDraft.hasChanges(title(), saved.get("groupTitleServer"),
                Boolean.TRUE.equals(saved.get("groupTitleEdited")));
    }
    void select(String uid, boolean checked) {
        if (creation != null || busy || !sameSession()) return;
        try { GroupInput.requireUid(uid); } catch (IllegalArgumentException e) { return; }
        if (uid.equals(actor) || (checked && !selected.contains(uid)
                && selected.size() >= GroupInput.MAX_MEMBERS - 1)) return;
        if (checked) selected.add(uid); else selected.remove(uid);
        saved.set("groupSelected", new ArrayList<>(selected)); emit();
    }
    boolean owner() { return group != null && Objects.equals(actor, group.getOwnerId()); }
    String actor() { return actor; }
    String name(String uid) { return names.getOrDefault(uid, uid); }
    String query() { return query; }
    void setQuery(String nextQuery) {
        String clean = nextQuery == null ? "" : nextQuery;
        if (Objects.equals(query, clean)) return;
        query = clean;
        emit();
    }
    List<UserProfile> filteredContacts() {
        if (query.trim().isEmpty()) return contacts;
        List<UserProfile> matches = new ArrayList<>();
        for (UserProfile contact : contacts) {
            if (SearchNormalizer.matches(contact.getDisplayName(), query)) matches.add(contact);
        }
        return matches;
    }
    boolean canCreate() {
        return !busy && !accessLost && actor != null && creation == null
                && !selected.isEmpty() && selected.size() < GroupInput.MAX_MEMBERS
                && (title().trim().isEmpty() || GroupInput.validTitle(title()));
    }
    private String effectiveCreateTitle() {
        String raw = title();
        if (!raw.trim().isEmpty()) return raw;
        List<String> selectedNames = new ArrayList<>();
        for (String uid : selected) selectedNames.add(name(uid));
        return GroupTitleDraft.defaultTitle(selectedNames,
                getApplication().getString(R.string.group_default_name));
    }
    private Runnable failedAction;
    private boolean leavingGroup, contactsFailed;
    boolean canRetryAdds() { return remainingAdds > 0 && owner() && failedAction == null; }
    int remainingAdds;

    // Scope interrupted batches to the account and conversation. Never replay on open.
    private android.content.SharedPreferences batches() {
        return getApplication().getSharedPreferences("group-adds-" + actor, android.content.Context.MODE_PRIVATE);
    }

    private void rememberAdds(List<String> pending) {
        android.content.SharedPreferences.Editor editor = batches().edit();
        if (pending.isEmpty()) editor.remove(id);
        else editor.putStringSet(id, new LinkedHashSet<>(pending));
        editor.apply();
    }

    ArrayList<String> pendingAdds() {
        ArrayList<String> pending = new ArrayList<>(batches().getStringSet(id, java.util.Collections.emptySet()));
        if (group != null) pending.removeAll(group.getMemberIds());
        return pending;
    }

    private void refreshAdds() {
        if (busy || group == null) return;
        // A cached snapshot can precede a newer server membership. Only confirmed
        // operations may remove durable work. Re-evaluate visibility on every snapshot.
        remainingAdds = owner() ? pendingAdds().size() : 0;
    }

    boolean soleOwner() { return owner() && group.getMemberIds().size() == 1; }

    void retry() {
        if (busy || !sameSession()) return;
        if (creation != null && !creation.isComplete()) { create(); return; }
        if (canRetryAdds()) {
            addMembers(pendingAdds());
            return;
        }
        if (failedAction != null) {
            Runnable retry = failedAction;
            failedAction = null;
            retry.run();
            return;
        }
        error = 0; loadContacts(); if (id != null) observe();
    }
    private void loadContacts() {
        if (loading) return;
        loading = true; emit(); final int token = generation;
        accounts.listContacts().addOnCompleteListener(done -> {
            if (!validCallback(token)) return;
            loading = false;
            contactsFailed = !done.isSuccessful();
            if (done.isSuccessful()) {
                contacts.clear();
                for (UserProfile p : done.getResult()) {
                    profiles.put(p.getUid(), p);
                    names.put(p.getUid(), p.getDisplayName());
                    if (!p.getUid().equals(actor)) contacts.add(p);
                }
            } else error = AccountUi.errorText(done.getException());
            emit();
        });
    }
    private void observe() {
        if (subscription != null) subscription.close();
        final int token = generation;
        subscription = groups.observeGroup(id, new DataObserver<Conversation>() {
            @Override public void onData(Conversation data) {
                if (!validCallback(token)) return;
                group = data;
                refreshAdds();
                boolean edited = Boolean.TRUE.equals(saved.get("groupTitleEdited"));
                saved.set("groupTitle", GroupTitleDraft.afterSnapshot(title(), data.getTitle(), edited));
                saved.set("groupTitleServer", data.getTitle());
                saved.set("groupTitleEdited", GroupTitleDraft.hasChanges(title(), data.getTitle(), edited));
                if (failedAction == null && remainingAdds == 0 && !contactsFailed) error = 0;
                for (String member : data.getMemberIds()) {
                    if (names.containsKey(member)) continue;
                    // UID fallback remains usable if profile lookup fails.
                    names.put(member, member);
                    accounts.getProfile(member).addOnSuccessListener(profile -> {
                        if (validCallback(token)) { profiles.put(member, profile); names.put(member, profile.getDisplayName()); emit(); }
                    });
                }
                emit();
            }
            @Override public void onError(AppError failure) {
                if (!validCallback(token)) return;
                error = AccountUi.errorText(new AppException(failure.getCode(), failure.getCause()));
                if (failure.getCode() == ErrorCode.PERMISSION_DENIED
                        || failure.getCode() == ErrorCode.UNAUTHENTICATED
                        || failure.getCode() == ErrorCode.NOT_FOUND) {
                    if (leavingGroup) left = true;
                    group = null; accessLost = true;
                    if (subscription != null) subscription.close();
                }
                emit();
            }
        });
    }
    void create() {
        if (busy || groups == null || !sameSession() || (creation != null && creation.isComplete())) return;
        error = 0; notice = 0;
        if (creation == null) {
            List<String> members = new ArrayList<>(); members.add(actor); members.addAll(selected);
            try { creation = GroupCreationState.start(GroupInput.newId(), actor, effectiveCreateTitle(), members); }
            catch (IllegalArgumentException e) { error = R.string.common_invalid_input; emit(); return; }
        }
        if (coordinator == null) configureCoordinator();
        coordinator.resume();
    }
    void openCreated() {
        if (!busy && sameSession() && creation != null && creation.isCreated()) {
            createdId = creation.getId(); emit();
        }
    }
    private void configureCoordinator() {
        final int token = generation;
        coordinator = new GroupCreationCoordinator(creation, new GroupCreationCoordinator.Backend() {
            @Override public void create(String stableId, String title, List<String> members,
                    GroupCreationCoordinator.Result<String> result) {
                if (!validCallback(token)) return;
                groups.createGroup(stableId, title, members).addOnCompleteListener(done -> {
                    if (!validCallback(token)) return;
                    if (done.isSuccessful()) result.success(done.getResult());
                    else result.failure(done.getException());
                });
            }
            @Override public void add(String stableId, String peer,
                    GroupCreationCoordinator.Result<Void> result) {
                if (!validCallback(token)) return;
                groups.addMember(stableId, peer).addOnCompleteListener(done -> {
                    if (!validCallback(token)) return;
                    if (done.isSuccessful()) result.success(null);
                    else result.failure(done.getException());
                });
            }
        }, new GroupCreationCoordinator.Listener() {
            @Override public void changed(GroupCreationState state, boolean running) {
                if (!validCallback(token)) return;
                creation = state; busy = running;
                persistCreation();
                if (!running && state.isComplete() && createdId == null) createdId = state.getId();
                emit();
            }
            @Override public void failed(Exception failure) {
                if (!validCallback(token)) return;
                error = AccountUi.errorText(failure); emit();
            }
        });
    }
    private void persistCreation() {
        saved.set("groupCreationId", creation.getId());
        saved.set("groupCreationOwner", creation.getOwner());
        saved.set("groupCreationTitle", creation.getTitle());
        saved.set("groupCreationMembers", new ArrayList<>(creation.getMembers()));
        saved.set("groupCreationCreated", creation.isCreated());
        saved.set("groupCreationPending", new ArrayList<>(creation.getPending()));
    }
    private void restoreCreation() {
        String stableId = saved.get("groupCreationId");
        if (stableId == null) return;
        try {
            String owner = saved.get("groupCreationOwner");
            if (!Objects.equals(owner, actor)) throw new IllegalArgumentException("Changed session");
            creation = GroupCreationState.restore(stableId, owner, saved.get("groupCreationTitle"),
                    saved.get("groupCreationMembers"), Boolean.TRUE.equals(saved.get("groupCreationCreated")),
                    saved.get("groupCreationPending"));
            saved.set("groupTitle", creation.getTitle());
            // Interrupted work stays pending until explicit retry, using the same ID.
        } catch (IllegalArgumentException e) {
            clearCreation(); error = R.string.common_invalid_input;
        }
    }
    private void clearCreation() {
        for (String key : new String[] {"groupCreationId", "groupCreationOwner", "groupCreationTitle",
                "groupCreationMembers", "groupCreationCreated", "groupCreationPending"}) saved.remove(key);
    }
    void rename() {
        if (!owner() || !titleEdited() || !GroupInput.validTitle(title()) || !begin()) return;
        final int token = generation;
        final String raw = title();
        final String submitted = GroupInput.title(raw);
        groups.renameGroup(id, submitted).addOnCompleteListener(done -> {
            if (!validCallback(token)) return;
            busy = false;
            if (done.isSuccessful()) {
                if (Objects.equals(title(), raw)) saved.set("groupTitle", submitted);
                saved.set("groupTitleServer", submitted);
                saved.set("groupTitleEdited", !Objects.equals(title(), submitted));
                notice = R.string.group_saved;
            } else {
                error = AccountUi.errorText(done.getException());
                failedAction = this::rename;
            }
            emit();
        });
    }

    void addMembers(List<String> peers) {
        if (!owner() || peers.isEmpty() || !begin()) return;
        remainingAdds = 0;
        addNext(new ArrayList<>(new LinkedHashSet<>(peers)), generation);
    }

    private void addNext(List<String> pending, int token) {
        if (!validCallback(token)) return;
        pending.removeAll(group.getMemberIds());
        rememberAdds(pending);
        if (pending.isEmpty()) {
            busy = false;
            notice = R.string.group_saved;
            emit();
            return;
        }
        groups.addMember(id, pending.get(0)).addOnCompleteListener(done -> {
            if (!validCallback(token)) return;
            if (done.isSuccessful()) {
                pending.remove(0);
                addNext(pending, token);
            } else {
                busy = false;
                remainingAdds = pending.size();
                error = AccountUi.errorText(done.getException());
                // The persisted batch is retried only on explicit confirmation.
                emit();
            }
        });
    }

    void closeGroup() { if (soleOwner()) run(() -> groups.closeEmptyGroup(id), true); }
    void remove(String peer) { run(() -> groups.removeMember(id, peer), false); }
    void transfer(String peer) { run(() -> groups.transferOwnership(id, peer), false); }
    void leave() { run(() -> groups.leaveGroup(id), true); }
    private interface Operation { Task<Void> start(); }
    private void run(Operation operation, boolean leaving) {
        if (!begin()) return;
        final int token = generation;
        leavingGroup = leaving;
        operation.start().addOnCompleteListener(done -> {
            if (!validCallback(token)) return;
            busy = false;
            leavingGroup = false;
            if (done.isSuccessful()) {
                if (leaving || !owner()) {
                    rememberAdds(java.util.Collections.emptyList());
                    remainingAdds = 0;
                }
                left = leaving;
                notice = R.string.group_saved;
            }
            else {
                error = AccountUi.errorText(done.getException());
                failedAction = () -> run(operation, leaving);
            }
            emit();
        });
    }
    private boolean begin() {
        if (busy || groups == null || !sameSession() || accessLost) return false;
        failedAction = null;
        busy = true; error = 0; notice = 0; emit(); return true;
    }
    private String currentUid() {
        FirebaseUser user = auth == null ? null : auth.getCurrentUser();
        return user == null ? null : user.getUid();
    }
    private boolean sameSession() { return actor != null && actor.equals(currentUid()) && !accessLost; }
    private boolean validCallback(int token) { return !cleared && token == generation && sameSession(); }
    private void emit() { changes.setValue(changes.getValue() == null ? 1 : changes.getValue() + 1); }
    @Override protected void onCleared() {
        cleared = true; generation++;
        if (coordinator != null) coordinator.cancel();
        if (subscription != null) subscription.close();
        if (auth != null) auth.removeAuthStateListener(authListener);
        super.onCleared();
    }
}
