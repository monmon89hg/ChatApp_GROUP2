package vn.edu.hcmute.group2.chatapp.data.repository;

import androidx.annotation.Nullable;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import vn.edu.hcmute.group2.chatapp.data.mapper.ProfileMapper;
import vn.edu.hcmute.group2.chatapp.domain.AccountInput;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;
import vn.edu.hcmute.group2.chatapp.domain.repository.AccountRepository;

public final class FirestoreAccountRepository implements AccountRepository {
    private static final int SCHEMA_VERSION = 1;
    private static final int CONTACT_LIMIT = 30;
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;

    public FirestoreAccountRepository(FirebaseAuth auth, FirebaseFirestore db) {
        this.auth = auth;
        this.db = db;
    }

    @Override
    public Task<Void> ensureProfile(String defaultName, String locale) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        String uid = user.getUid();
        String phone = user.getPhoneNumber();
        if (!AccountInput.isE164(phone) || !("en".equals(locale) || "vi".equals(locale))) {
            return failure(ErrorCode.VALIDATION);
        }
        final String name;
        try {
            name = AccountInput.displayName(defaultName);
        } catch (IllegalArgumentException e) {
            return failure(ErrorCode.VALIDATION);
        }

        DocumentReference profile = userRef(uid);
        DocumentReference privateProfile = db.collection("userPrivate").document(uid);
        DocumentReference lookup = db.collection("phoneLookup").document(phone);
        return scoped(uid, db.<Void>runTransaction(transaction -> {
            DocumentSnapshot existingProfile = transaction.get(profile);
            DocumentSnapshot existingPrivate = transaction.get(privateProfile);
            DocumentSnapshot existingLookup = transaction.get(lookup);
            if (existingLookup.exists() && !uid.equals(existingLookup.getString("uid"))
                    || existingPrivate.exists() && !phone.equals(existingPrivate.getString("phoneE164"))) {
                throw new FirebaseFirestoreException("Conflicting account mapping",
                        FirebaseFirestoreException.Code.ALREADY_EXISTS);
            }
            if (!existingProfile.exists()) {
                Map<String, Object> data = newDocument();
                data.put("displayName", name);
                data.put("avatar", null);
                data.put("updatedAt", FieldValue.serverTimestamp());
                transaction.set(profile, data);
            }
            if (!existingPrivate.exists()) {
                Map<String, Object> data = newDocument();
                data.put("phoneE164", phone);
                data.put("locale", locale);
                data.put("updatedAt", FieldValue.serverTimestamp());
                transaction.set(privateProfile, data);
            }
            if (!existingLookup.exists()) {
                Map<String, Object> data = newDocument();
                data.put("uid", uid);
                transaction.set(lookup, data);
            }
            return null;
        }));
    }

    @Override
    public Task<UserProfile> getProfile(String uid) {
        String ownerUid = currentUid();
        if (ownerUid == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        if (!validId(uid)) {
            return failure(ErrorCode.VALIDATION);
        }
        return scoped(ownerUid, userRef(uid).get(Source.SERVER))
                .continueWith(task -> ProfileMapper.fromDocument(await(task)));
    }

    @Override
    public Task<UserProfile> findUserByPhone(String phoneE164) {
        String ownerUid = currentUid();
        if (ownerUid == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        if (!AccountInput.isE164(phoneE164)) {
            return failure(ErrorCode.VALIDATION);
        }
        return scoped(ownerUid, db.collection("phoneLookup").document(phoneE164).get(Source.SERVER))
                .onSuccessTask(result -> {
                    String peerUid = result.getString("uid");
                    return validId(peerUid) ? getProfile(peerUid) : failure(ErrorCode.NOT_FOUND);
                });
    }

    @Override
    public Task<Void> saveProfile(String displayName, @Nullable AvatarRef newAvatar) {
        String uid = currentUid();
        if (uid == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        final String name;
        try {
            name = AccountInput.displayName(displayName);
        } catch (IllegalArgumentException e) {
            return failure(ErrorCode.VALIDATION);
        }
        Map<String, Object> change = new HashMap<>();
        change.put("displayName", name);
        change.put("updatedAt", FieldValue.serverTimestamp());
        if (newAvatar != null) {
            String pathPrefix = "users/" + uid + "/";
            if (!"SUPABASE".equals(newAvatar.getProvider()) || !"avatars-private".equals(newAvatar.getBucket())
                    || !newAvatar.getObjectPath().startsWith(pathPrefix)
                    || !newAvatar.getObjectPath().substring(pathPrefix.length())
                        .matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")) {
                return failure(ErrorCode.VALIDATION);
            }
            change.put("avatar", ProfileMapper.writeAvatar(newAvatar));
        }
        // An online transaction avoids carrying an unsent profile write into the next session.
        DocumentReference profile = userRef(uid);
        return scoped(uid, db.<Void>runTransaction(transaction -> {
            if (!transaction.get(profile).exists()) {
                throw new FirebaseFirestoreException("Missing profile", FirebaseFirestoreException.Code.NOT_FOUND);
            }
            transaction.update(profile, change);
            return null;
        }));
    }

    @Override
    public Task<List<UserProfile>> listContacts() {
        String uid = currentUid();
        if (uid == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        return scoped(uid, userRef(uid).collection("contacts")
                .orderBy("addedAt", Query.Direction.DESCENDING).limit(CONTACT_LIMIT).get(Source.SERVER))
                .onSuccessTask(snapshot -> {
                    List<Task<DocumentSnapshot>> reads = new ArrayList<>();
                    for (DocumentSnapshot contact : snapshot.getDocuments()) {
                        reads.add(userRef(contact.getId()).get(Source.SERVER));
                    }
                    return scoped(uid, Tasks.<DocumentSnapshot>whenAllSuccess(reads)).continueWith(task -> {
                        List<UserProfile> contacts = new ArrayList<>();
                        for (DocumentSnapshot profile : await(task)) {
                            if (profile.exists()) {
                                contacts.add(ProfileMapper.fromDocument(profile));
                            }
                        }
                        return contacts;
                    });
                });
    }

    @Override
    public Task<Boolean> isContact(String peerUid) {
        String uid = currentUid();
        if (uid == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        if (!validId(peerUid) || uid.equals(peerUid)) {
            return failure(ErrorCode.VALIDATION);
        }
        return scoped(uid, contactRef(uid, peerUid).get(Source.SERVER))
                .onSuccessTask(snapshot -> Tasks.forResult(snapshot.exists()));
    }

    @Override
    public Task<Void> addContact(String peerUid) {
        String uid = currentUid();
        if (uid == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        if (!validId(peerUid) || uid.equals(peerUid)) {
            return failure(ErrorCode.VALIDATION);
        }
        DocumentReference contact = contactRef(uid, peerUid);
        return scoped(uid, db.<Void>runTransaction(transaction -> {
            if (!transaction.get(contact).exists()) {
                if (!transaction.get(userRef(peerUid)).exists()) {
                    throw new FirebaseFirestoreException("Missing contact profile",
                            FirebaseFirestoreException.Code.NOT_FOUND);
                }
                Map<String, Object> values = new HashMap<>();
                values.put("addedAt", FieldValue.serverTimestamp());
                values.put("schemaVersion", SCHEMA_VERSION);
                transaction.set(contact, values);
            }
            return null;
        }));
    }

    @Override
    public Task<Void> removeContact(String peerUid) {
        String uid = currentUid();
        if (uid == null) {
            return failure(ErrorCode.UNAUTHENTICATED);
        }
        if (!validId(peerUid) || uid.equals(peerUid)) {
            return failure(ErrorCode.VALIDATION);
        }
        DocumentReference contact = contactRef(uid, peerUid);
        return scoped(uid, db.<Void>runTransaction(transaction -> {
            if (transaction.get(contact).exists()) {
                transaction.delete(contact);
            }
            return null;
        }));
    }

    private DocumentReference userRef(String uid) {
        return db.collection("users").document(uid);
    }

    private DocumentReference contactRef(String uid, String peerUid) {
        return userRef(uid).collection("contacts").document(peerUid);
    }

    private static Map<String, Object> newDocument() {
        Map<String, Object> values = new HashMap<>();
        values.put("createdAt", FieldValue.serverTimestamp());
        values.put("schemaVersion", SCHEMA_VERSION);
        return values;
    }

    private <T> Task<T> scoped(String uid, Task<T> task) {
        return task.continueWith(result -> {
            if (!uid.equals(currentUid())) {
                throw new AppException(ErrorCode.UNAUTHENTICATED);
            }
            return await(result);
        });
    }

    private static <T> T await(Task<T> task) throws AppException {
        if (task.isSuccessful()) {
            return task.getResult();
        }
        Exception error = task.getException();
        if (error instanceof AppException) {
            throw (AppException) error;
        }
        ErrorCode code = ErrorCode.UNKNOWN;
        if (error instanceof FirebaseFirestoreException) {
            switch (((FirebaseFirestoreException) error).getCode()) {
                case UNAUTHENTICATED: code = ErrorCode.UNAUTHENTICATED; break;
                case PERMISSION_DENIED: code = ErrorCode.PERMISSION_DENIED; break;
                case NOT_FOUND: code = ErrorCode.NOT_FOUND; break;
                case INVALID_ARGUMENT: code = ErrorCode.VALIDATION; break;
                case ALREADY_EXISTS:
                case ABORTED: code = ErrorCode.CONFLICT; break;
                case DEADLINE_EXCEEDED:
                case UNAVAILABLE: code = ErrorCode.NETWORK; break;
                case RESOURCE_EXHAUSTED: code = ErrorCode.QUOTA; break;
                default: break;
            }
        }
        throw new AppException(code, error);
    }

    private String currentUid() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? null : user.getUid();
    }

    private static boolean validId(String input) {
        return input != null && !input.trim().isEmpty() && !input.contains("/")
                && !".".equals(input) && !"..".equals(input);
    }

    private static <T> Task<T> failure(ErrorCode code) {
        return Tasks.forException(new AppException(code));
    }
}
