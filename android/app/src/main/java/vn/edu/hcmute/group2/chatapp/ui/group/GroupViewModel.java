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
import java.util.Collections;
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
import vn.edu.hcmute.group2.chatapp.domain.model.*;
import vn.edu.hcmute.group2.chatapp.domain.repository.*;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

/** Owns the listener and in-flight operation across view recreation. */
public final class GroupViewModel extends AndroidViewModel {
    final MutableLiveData<Integer> changes = new MutableLiveData<>(0);
    final List<UserProfile> contacts = new ArrayList<>();
    final Map<String, String> names = new HashMap<>();
    final Set<String> selected = new LinkedHashSet<>();
    Conversation group;
    boolean busy, loading, accessLost, left;
    int error, notice;
    String createdId;
    private final SavedStateHandle saved;
    private final FirebaseAuth auth;
    private final AccountRepository accounts;
    private final GroupRepository groups;
    private final String actor;
    private final FirebaseAuth.AuthStateListener authListener;
    private Subscription subscription;
    private String id;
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
            saved.remove("groupTitle"); saved.remove("groupSelected");
        }
        saved.set("groupActor", actor);
        ArrayList<String> restored = saved.get("groupSelected");
        if (restored != null) selected.addAll(restored);
        authListener = firebaseAuth -> {
            if (!Objects.equals(actor, currentUid())) {
                generation++;
                if (subscription != null) { subscription.close(); subscription = null; }
                group = null; contacts.clear(); names.clear(); selected.clear();
                saved.remove("groupTitle"); saved.remove("groupSelected");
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
    void titleChanged(String title) { saved.set("groupTitle", title); }
    void select(String uid, boolean checked) {
        if (checked) selected.add(uid); else selected.remove(uid);
        saved.set("groupSelected", new ArrayList<>(selected));
        emit();
    }
    boolean owner() { return group != null && Objects.equals(actor, group.getOwnerId()); }
    String actor() { return actor; }
    String name(String uid) { return names.getOrDefault(uid, uid); }
    void retry() { if (!busy && sameSession()) { error = 0; loadContacts(); if (id != null) observe(); } }
    private void loadContacts() {
        if (loading) return;
        loading = true; emit(); final int token = generation;
        accounts.listContacts().addOnCompleteListener(done -> {
            if (!validCallback(token)) return;
            loading = false;
            if (done.isSuccessful()) {
                contacts.clear();
                for (UserProfile p : done.getResult()) {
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
                if (saved.get("groupTitle") == null) saved.set("groupTitle", data.getTitle());
                error = 0;
                for (String member : data.getMemberIds()) {
                    if (names.containsKey(member)) continue;
                    // UID fallback remains usable if profile lookup fails.
                    names.put(member, member);
                    accounts.getProfile(member).addOnSuccessListener(profile -> {
                        if (validCallback(token)) { names.put(member, profile.getDisplayName()); emit(); }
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
                    group = null; accessLost = true;
                    if (subscription != null) subscription.close();
                }
                emit();
            }
        });
    }
    void create() {
        if (!begin()) return;
        List<String> members = new ArrayList<>(); members.add(actor); members.addAll(selected);
        final int token = generation;
        groups.createGroup(title(), members).addOnCompleteListener(done -> {
            if (!validCallback(token)) return;
            busy = false;
            if (done.isSuccessful()) createdId = done.getResult();
            else error = AccountUi.errorText(done.getException());
            emit();
        });
    }
    void rename() { run(() -> groups.renameGroup(id, title()), false); }
    void add(String peer) { run(() -> groups.addMember(id, peer), false); }
    void remove(String peer) { run(() -> groups.removeMember(id, peer), false); }
    void transfer(String peer) { run(() -> groups.transferOwnership(id, peer), false); }
    void leave() { run(() -> groups.leaveGroup(id), true); }
    private interface Operation { Task<Void> start(); }
    private void run(Operation operation, boolean leaving) {
        if (!begin()) return;
        final int token = generation;
        operation.start().addOnCompleteListener(done -> {
            if (!validCallback(token)) return;
            busy = false;
            if (done.isSuccessful()) { left = leaving; notice = R.string.group_saved; }
            else error = AccountUi.errorText(done.getException());
            emit();
        });
    }
    private boolean begin() {
        if (busy || groups == null || !sameSession() || accessLost) return false;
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
        if (subscription != null) subscription.close();
        if (auth != null) auth.removeAuthStateListener(authListener);
        super.onCleared();
    }
}
