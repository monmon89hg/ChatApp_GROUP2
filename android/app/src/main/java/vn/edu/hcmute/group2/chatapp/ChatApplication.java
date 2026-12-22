package vn.edu.hcmute.group2.chatapp;

import android.app.Application;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.util.concurrent.atomic.AtomicBoolean;
import androidx.annotation.Nullable;
import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import vn.edu.hcmute.group2.chatapp.data.avatar.SupabaseAvatarStorage;
import vn.edu.hcmute.group2.chatapp.data.media.SupabaseMediaStorage;
import vn.edu.hcmute.group2.chatapp.domain.repository.MediaStorage;
import vn.edu.hcmute.group2.chatapp.data.local.ChatDatabase;
import vn.edu.hcmute.group2.chatapp.data.local.OutboxManager;
import vn.edu.hcmute.group2.chatapp.data.repository.FirestoreAccountRepository;
import vn.edu.hcmute.group2.chatapp.data.repository.FirestoreChatRepository;
import vn.edu.hcmute.group2.chatapp.domain.repository.AccountRepository;
import vn.edu.hcmute.group2.chatapp.domain.repository.AvatarStorage;
import vn.edu.hcmute.group2.chatapp.domain.repository.ChatRepository;
import vn.edu.hcmute.group2.chatapp.data.repository.FirestoreCallRepository;
import vn.edu.hcmute.group2.chatapp.domain.repository.CallRepository;

public final class ChatApplication extends Application {
    private static final String DEMO_PROJECT = "demo-chatapp-group2";
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    public FirebaseFirestore firestore() { return firestore; }
    private AccountRepository accounts;
    private FirestoreChatRepository chatRepository;
    private OutboxManager outbox;
    private DirectChatNavigation directChat;
    private AvatarStorage avatarStorage;
    private MediaStorage mediaStorage;
    private CallRepository callRepository;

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
        if (BuildConfig.DEBUG && !BuildConfig.USE_LOCAL_EMULATORS) {
            auth.getFirebaseAuthSettings().setAppVerificationDisabledForTesting(true);
        }
        firestore = FirebaseFirestore.getInstance(app);
        if (BuildConfig.USE_LOCAL_EMULATORS) {
            auth.useEmulator("10.0.2.2", 19099);
            auth.getFirebaseAuthSettings().setAppVerificationDisabledForTesting(true);
            firestore.useEmulator("10.0.2.2", 18080);
        }
        // Only the team's Firebase project may issue credentials for this dev endpoint.
        if (!BuildConfig.USE_LOCAL_EMULATORS && "chatapp-group-2-dev".equals(app.getOptions().getProjectId())) {
            registerAvatarStorage(new SupabaseAvatarStorage(getContentResolver(), auth));
            mediaStorage = new SupabaseMediaStorage(this, auth);
        }
        accounts = new FirestoreAccountRepository(auth, firestore);
        chatRepository = new FirestoreChatRepository(auth, firestore);
        callRepository = new FirestoreCallRepository(auth, firestore);
        ChatDatabase db = ChatDatabase.create(this);
        outbox = new OutboxManager(db, chatRepository, mediaStorage, this);
        auth.addAuthStateListener(firebaseAuth -> {
            FirebaseUser user = firebaseAuth.getCurrentUser();
            outbox.onSessionChanged(user == null ? null : user.getUid());
        });
        FirebaseUser initial = auth.getCurrentUser();
        outbox.onSessionChanged(initial == null ? null : initial.getUid());
        registerOutboxNetworkWakeup();

        registerDirectChat(new DirectChatNavigation() {
            @Override
            public Task<String> openDirect(String peerUid) {
                return chatRepository.openDirect(peerUid);
            }

            @Override
            public void showConversation(MainActivity activity, String conversationId) {
                activity.openConversation(conversationId);
            }
        });
    }

    /** One process-lifetime callback; captures no Activity and makes no closed-app delivery promise. */
    private void registerOutboxNetworkWakeup() {
        ConnectivityManager manager = getSystemService(ConnectivityManager.class);
        if (manager == null) return;
        AtomicBoolean connected = new AtomicBoolean(false);
        try {
            manager.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
                @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities capabilities) {
                    boolean ready = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                            && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
                    if (ready && !connected.getAndSet(true)) outbox.onConnectivityRestored();
                    else if (!ready) connected.set(false);
                }
                @Override public void onLost(Network network) { connected.set(false); }
            });
        } catch (SecurityException ignored) {
            // Explicit Retry still works if the network-state permission is unavailable.
        }
    }

    @Nullable public FirebaseAuth auth() { return auth; }
    @Nullable public AccountRepository accounts() { return accounts; }
    @Nullable public ChatRepository chats() { return chatRepository; }
    @Nullable public FirestoreChatRepository chatRepository() { return chatRepository; }
    @Nullable public OutboxManager outbox() { return outbox; }
    @Nullable public DirectChatNavigation directChat() { return directChat; }
    @Nullable public AvatarStorage avatarStorage() { return avatarStorage; }
    @Nullable public MediaStorage mediaStorage() { return mediaStorage; }
    @Nullable public CallRepository calls() { return callRepository; }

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
