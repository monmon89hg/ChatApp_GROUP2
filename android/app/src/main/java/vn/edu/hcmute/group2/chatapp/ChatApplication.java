package vn.edu.hcmute.group2.chatapp;

import android.app.Application;
import androidx.annotation.Nullable;
import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import vn.edu.hcmute.group2.chatapp.data.repository.FirestoreAccountRepository;
import vn.edu.hcmute.group2.chatapp.domain.repository.AccountRepository;
import vn.edu.hcmute.group2.chatapp.domain.repository.AvatarStorage;

public final class ChatApplication extends Application {
    private static final String DEMO_PROJECT = "demo-chatapp-group2";
    private FirebaseAuth auth;
    private AccountRepository accounts;
    private DirectChatNavigation directChat;
    private AvatarStorage avatarStorage;

    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseApp app;
        if (BuildConfig.USE_LOCAL_EMULATORS) {
            FirebaseOptions options = new FirebaseOptions.Builder()
                    .setProjectId(DEMO_PROJECT)
                    .setApplicationId("1:1234567890:android:0000000000000000")
                    .setApiKey("demo-chatapp-group2")
                    .build();
            app = FirebaseApp.initializeApp(this, options, DEMO_PROJECT);
        } else {
            app = FirebaseApp.initializeApp(this);
        }
        if (app == null) {
            return;
        }
        auth = FirebaseAuth.getInstance(app);
        if (BuildConfig.DEBUG && !BuildConfig.CLOUD_TEST_PHONES.isEmpty()) {
            auth.getFirebaseAuthSettings().setAppVerificationDisabledForTesting(true);
        }
        FirebaseFirestore firestore = FirebaseFirestore.getInstance(app);
        if (BuildConfig.USE_LOCAL_EMULATORS) {
            auth.useEmulator("10.0.2.2", 19099);
            auth.getFirebaseAuthSettings().setAppVerificationDisabledForTesting(true);
            firestore.useEmulator("10.0.2.2", 18080);
        }
        accounts = new FirestoreAccountRepository(auth, firestore);
    }

    @Nullable public FirebaseAuth auth() { return auth; }
    @Nullable public AccountRepository accounts() { return accounts; }
    @Nullable public DirectChatNavigation directChat() { return directChat; }
    @Nullable public AvatarStorage avatarStorage() { return avatarStorage; }

    public void registerDirectChat(DirectChatNavigation navigation) {
        directChat = navigation;
    }

    public void registerAvatarStorage(AvatarStorage storage) {
        avatarStorage = storage;
    }

    public interface DirectChatNavigation {
        Task<String> openDirect(String peerUid);
        void showConversation(MainActivity activity, String conversationId);
    }
}
