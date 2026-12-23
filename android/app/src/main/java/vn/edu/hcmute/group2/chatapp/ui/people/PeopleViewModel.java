package vn.edu.hcmute.group2.chatapp.ui.people;

import android.app.Application;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.DocumentChange;
import vn.edu.hcmute.group2.chatapp.data.repository.FriendRequests;
import androidx.annotation.StringRes;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseUser;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.domain.AccountInput;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;
import vn.edu.hcmute.group2.chatapp.domain.repository.AccountRepository;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class PeopleViewModel extends AndroidViewModel {
    final MutableLiveData<List<UserProfile>> contacts = new MutableLiveData<>(Collections.emptyList());
    final MutableLiveData<Result> listState = new MutableLiveData<>(Result.ready());
    final MutableLiveData<Result> searchState = new MutableLiveData<>(Result.ready());
    final MutableLiveData<Result> detailState = new MutableLiveData<>();
    final MutableLiveData<String> conversation = new MutableLiveData<>();
    private final ChatApplication app;
    private final AccountRepository repo;
    private final String owner;
    final FriendRequests requests;
    final MutableLiveData<List<String>> pending = new MutableLiveData<>();
    private ListenerRegistration inbox;
    private ListenerRegistration addressBook;
    private boolean reloadContacts;
    private String requestedPhone;
    private int searchGeneration;

    public PeopleViewModel(Application application) {
        super(application);
        app = (ChatApplication) application;
        repo = Objects.requireNonNull(app.accounts());
        owner = currentUid();
        requests = owner == null ? null : new FriendRequests(app.firestore(), owner);
    }

    void observeRequests() {
        if (!sameSession() || inbox != null) return;
        // Keep an open Contacts tab in sync when the other user unfriends us.
        addressBook = app.firestore().collection("users").document(owner).collection("contacts")
                .addSnapshotListener((snapshot, error) -> {
                    if (snapshot == null || !sameSession()) return;
                    for (DocumentChange change : snapshot.getDocumentChanges()) {
                        if (change.getType() == DocumentChange.Type.REMOVED) {
                            list();
                            break;
                        }
                    }
                });
        inbox = requests.watchInbox(ids -> {
            if (sameSession()) pending.setValue(ids);
        });
    }

    void stopRequests() {
        if (addressBook != null) addressBook.remove();
        addressBook = null;
        if (inbox != null) inbox.remove();
        inbox = null;
    }

    @Override protected void onCleared() {
        stopRequests();
        super.onCleared();
    }

    void list() {
        if (listState.getValue().busy) {
            reloadContacts = true;
            return;
        }
        reloadContacts = false;
        listState.setValue(Result.loading(null, false));
        repo.listContacts().addOnCompleteListener(task -> {
            if (!sameSession()) {
                return;
            }
            if (task.isSuccessful()) {
                contacts.setValue(task.getResult());
                listState.setValue(new Result(null, false, false,
                        task.getResult().isEmpty() ? R.string.people_empty : 0, false));
            } else {
                listState.setValue(Result.error(null, false, AccountUi.errorText(task.getException())));
            }
            if (reloadContacts) list();
        });
    }

    void searchInputChanged(String input) {
        if (requestedPhone == null) {
            if (searchState.getValue().error) searchState.setValue(Result.ready());
            return;
        }
        try {
            if (requestedPhone.equals(AccountInput.phoneE164(input))) {
                return;
            }
        } catch (IllegalArgumentException ignored) {
            // The previous result belonged to a different input.
        }
        searchGeneration++;
        requestedPhone = null;
        searchState.setValue(Result.ready());
    }

    void search(String input) {
        if (searchState.getValue().busy) {
            return;
        }
        try {
            requestedPhone = AccountInput.phoneE164(input);
        } catch (IllegalArgumentException e) {
            searchState.setValue(Result.error(null, false, R.string.auth_error_phone));
            return;
        }
        int generation = ++searchGeneration;
        searchState.setValue(Result.loading(null, false));
        repo.findUserByPhone(requestedPhone).onSuccessTask(profile -> {
            if (Objects.equals(owner, profile.getUid())) {
                return Tasks.forResult(new Result(null, false, false, R.string.people_self, false));
            }
            return repo.isContact(profile.getUid())
                    .onSuccessTask(added -> Tasks.forResult(new Result(profile, added, false, 0, false)));
        }).addOnCompleteListener(task -> {
            if (generation != searchGeneration || !sameSession()) {
                return;
            }
            if (task.isSuccessful()) {
                searchState.setValue(task.getResult());
            } else {
                Exception error = task.getException();
                boolean missing = error instanceof AppException
                        && ((AppException) error).getError().getCode() == ErrorCode.NOT_FOUND;
                searchState.setValue(missing
                        ? new Result(null, false, false, R.string.people_not_found, false)
                        : Result.error(null, false, AccountUi.errorText(error)));
            }
        });
    }

    void contactChanged(String peerUid, boolean added) {
        Result state = searchState.getValue();
        if (sameSession() && state.profile != null && state.profile.getUid().equals(peerUid)) {
            searchState.setValue(new Result(state.profile, added, false, 0, false));
        }
    }

    void unfriend(String peerUid) {
        Result state = detailState.getValue();
        if (!sameSession() || state == null || state.profile == null || state.busy
                || !state.added || !state.profile.getUid().equals(peerUid)) return;
        detailState.setValue(Result.loading(state.profile, true));
        requests.unfriend(peerUid).addOnCompleteListener(task -> {
            if (!sameSession()) return;
            detailState.setValue(task.isSuccessful()
                    ? new Result(state.profile, false, false, R.string.friend_removed, false)
                    : Result.error(state.profile, true, R.string.unfriend_failure));
        });
    }

    void openChat() {
        Result state = detailState.getValue();
        ChatApplication.DirectChatNavigation chat = app.directChat();
        if (state == null || state.profile == null || state.busy || chat == null || !sameSession()) return;
        detailState.setValue(Result.loading(state.profile, state.added));
        chat.openDirect(state.profile.getUid()).addOnCompleteListener(task -> {
            if (!sameSession()) return;
            if (task.isSuccessful()) {
                detailState.setValue(new Result(state.profile, state.added, false, 0, false));
                conversation.setValue(task.getResult());
            } else {
                detailState.setValue(Result.error(state.profile, state.added, AccountUi.errorText(task.getException())));
            }
        });
    }

    void loadDetail(String peerUid) {
        if (Objects.equals(owner, peerUid)) {
            detailState.setValue(new Result(null, false, false, R.string.people_self, false));
            return;
        }
        detailState.setValue(Result.loading(null, false));
        repo.getProfile(peerUid).onSuccessTask(profile -> repo.isContact(peerUid)
                .onSuccessTask(added -> Tasks.forResult(new Result(profile, added, false, 0, false))))
                .addOnCompleteListener(task -> {
                    if (!sameSession()) {
                        return;
                    }
                    detailState.setValue(task.isSuccessful() ? task.getResult()
                            : Result.error(null, false, AccountUi.errorText(task.getException())));
                });
    }

    boolean sameSession() { return owner != null && owner.equals(currentUid()); }

    private String currentUid() {
        FirebaseUser user = Objects.requireNonNull(app.auth()).getCurrentUser();
        return user == null ? null : user.getUid();
    }

    static final class Result {
        final UserProfile profile;
        final boolean added;
        final boolean busy;
        @StringRes final int message;
        final boolean error;

        Result(UserProfile profile, boolean added, boolean busy, @StringRes int message, boolean error) {
            this.profile = profile;
            this.added = added;
            this.busy = busy;
            this.message = message;
            this.error = error;
        }

        static Result ready() { return new Result(null, false, false, 0, false); }
        static Result loading(UserProfile profile, boolean added) { return new Result(profile, added, true, 0, false); }
        static Result error(UserProfile profile, boolean added, @StringRes int message) {
            return new Result(profile, added, false, message, true);
        }
    }
}
