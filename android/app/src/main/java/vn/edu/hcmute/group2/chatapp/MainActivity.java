package vn.edu.hcmute.group2.chatapp;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.List;
import java.util.Objects;

import vn.edu.hcmute.group2.chatapp.databinding.ActivityMainBinding;
import vn.edu.hcmute.group2.chatapp.ui.auth.SessionViewModel;

import vn.edu.hcmute.group2.chatapp.domain.call.CallSession;
import vn.edu.hcmute.group2.chatapp.domain.call.CallStatus;
import vn.edu.hcmute.group2.chatapp.ui.call.CallViewModel;
import vn.edu.hcmute.group2.chatapp.ui.call.IncomingCallDialog;
import vn.edu.hcmute.group2.chatapp.ui.call.OutgoingCallDialog;
import vn.edu.hcmute.group2.chatapp.ui.call.ActiveCallDialog;
import android.widget.TextView;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;
import vn.edu.hcmute.group2.chatapp.domain.repository.AccountRepository;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;
import vn.edu.hcmute.group2.chatapp.ui.UserAvatarView;
import java.util.WeakHashMap;
import java.util.HashMap;
import java.util.Map;
public class MainActivity extends AppCompatActivity {
    private static final String STATE_GRAPH = "navigation.graph";
    private static final String STATE_GRAPH_UID = "navigation.uid";

    private ActivityMainBinding binding;
    private NavController navigation;
    private int graph;
    private String graphUid;
    private boolean discardPreviousSession;

    // TV5 - Call management
    private CallViewModel callModel;
    private String callListenerUid;
    private String outgoingDialogCallId;
    private final Map<String, String> callPeerNames =
            new HashMap<>();
    // Avoid duplicate reads for the same dialog view; recreated views can load again.
    private final Map<View, String> loadedCallPeers = new WeakHashMap<>();
    private static final String INCOMING_CALL_TAG =
            "incoming_call_dialog";

    private static final String OUTGOING_CALL_TAG =
            "outgoing_call_dialog";
    private static final String ACTIVE_CALL_TAG =
            "active_call_dialog";
    private final ActivityResultLauncher<String>
            localNetworkPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            granted -> {
                if (granted) {
                    observeSession();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // The fragment manager consumes the previous back stack inside super.onCreate.
        // A later setGraph() alone cannot prevent old fragments from being instantiated.
        discardPreviousSession = savedInstanceState != null && !canRestoreSession(savedInstanceState);
        if (discardPreviousSession) {
            savedInstanceState = null;
        }
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());

        binding = ActivityMainBinding.inflate(
                getLayoutInflater());

        setContentView(binding.getRoot());

        // TV5 - Shared CallViewModel
        callModel = new ViewModelProvider(this)
                .get(CallViewModel.class);

        WindowCompat.getInsetsController(
                        getWindow(), binding.getRoot())
                .setAppearanceLightNavigationBars(
                        getResources().getBoolean(
                                R.bool.chat_light_system_bars));

        ViewCompat.setOnApplyWindowInsetsListener(
                binding.getRoot(), (view, insets) -> {

                    Insets safe = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.displayCutout()
                                    | WindowInsetsCompat.Type.ime());

                    view.setPadding(
                            safe.left,
                            safe.top,
                            safe.right,
                            safe.bottom);

                    return WindowInsetsCompat.CONSUMED;
                });

        setSupportActionBar(binding.toolbar);
        NavHostFragment host = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host);
        navigation = Objects.requireNonNull(host).getNavController();
        NavigationUI.setupWithNavController(binding.bottomNav, navigation);
        navigation.addOnDestinationChangedListener((controller, destination, arguments) -> {
            int id = destination.getId();
            boolean login = id == R.id.auth_login;
            boolean root = id == R.id.chat_list || id == R.id.people_list || id == R.id.profile;
            binding.toolbar.setVisibility(login ? View.GONE : View.VISIBLE);
            binding.bottomNav.setVisibility(root ? View.VISIBLE : View.GONE);
            // Keep AppCompat from restoring the application label over the destination after rotation.
            Objects.requireNonNull(getSupportActionBar()).setTitle(destination.getLabel());
            binding.toolbar.setNavigationIcon(root || login ? null
                    : AppCompatResources.getDrawable(this, R.drawable.ic_back));
            binding.toolbar.setNavigationContentDescription(root || login ? null : getString(R.string.common_back));
        });
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        // FragmentActivity restores child views in onStart, before the session observer
        // becomes active. Give NavHost its original graph now to restore the back stack.
        if (savedInstanceState != null) {
            graph = savedInstanceState.getInt(STATE_GRAPH);
            graphUid = savedInstanceState.getString(STATE_GRAPH_UID);
            if (graph != 0) {
                navigation.setGraph(graph);
            }
        }

        // TV5 - Observe call states
        observeCalls();

        if (BuildConfig.USE_LOCAL_EMULATORS
                && Build.VERSION.SDK_INT >= 37
                && ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_LOCAL_NETWORK)
                != PackageManager.PERMISSION_GRANTED) {

            binding.sessionProgress.setVisibility(View.GONE);

            binding.sessionMessage.setText(
                    R.string.session_local_permission);

            binding.sessionRetry.setText(
                    R.string.session_allow_local_network);

            binding.sessionRetry.setVisibility(View.VISIBLE);

            binding.sessionRetry.setOnClickListener(
                    v -> localNetworkPermission.launch(
                            Manifest.permission.ACCESS_LOCAL_NETWORK));

            return;
        }

        observeSession();
    }

    private boolean canRestoreSession(Bundle state) {
        int savedGraph = state.getInt(STATE_GRAPH);
        FirebaseAuth auth = ((ChatApplication) getApplication()).auth();
        if (auth == null) return false;
        FirebaseUser current = auth.getCurrentUser();
        if (current == null) {
            return savedGraph == R.navigation.auth_graph && state.getString(STATE_GRAPH_UID) == null;
        }
        return savedGraph == R.navigation.main_graph
                && current.getUid().equals(state.getString(STATE_GRAPH_UID));
    }

    @Override
    protected void onRestoreInstanceState(Bundle state) {
        // Android also supplies the original window hierarchy after onStart.
        super.onRestoreInstanceState(discardPreviousSession ? new Bundle() : state);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(STATE_GRAPH, graph);
        outState.putString(STATE_GRAPH_UID, graphUid);
        super.onSaveInstanceState(outState);
    }

    private void observeSession() {

        SessionViewModel model =
                new ViewModelProvider(this)
                        .get(SessionViewModel.class);

        binding.sessionRetry.setText(R.string.common_retry);

        binding.sessionRetry.setOnClickListener(
                v -> model.retrySession());

        binding.sessionLogout.setOnClickListener(
                v -> model.signOut());

        model.session().observe(this, this::render);
    }

    private void render(SessionViewModel.Session session) {

        boolean signedIn =
                session.phase == SessionViewModel.Phase.SIGNED_IN;

        boolean signedOut =
                session.phase == SessionViewModel.Phase.SIGNED_OUT;

        // TV5 - Manage call listener by signed-in account
        if (signedIn && session.uid != null) {

            if (!Objects.equals(callListenerUid, session.uid)) {
                callPeerNames.clear();
                loadedCallPeers.clear();
                callListenerUid = session.uid;

                callModel.startIncomingListener();
            }

        } else if (callListenerUid != null) {

            callListenerUid = null;
            outgoingDialogCallId = null;
            callPeerNames.clear();
            loadedCallPeers.clear();
            callModel.resetSession();

            dismissCallDialog(INCOMING_CALL_TAG);
            dismissCallDialog(OUTGOING_CALL_TAG);
            dismissCallDialog(ACTIVE_CALL_TAG);
        }

        if (signedIn || signedOut) {

            int nextGraph = signedIn
                    ? R.navigation.main_graph
                    : R.navigation.auth_graph;

            if (graph != nextGraph
                    || !Objects.equals(graphUid, session.uid)) {

                if (graph == nextGraph) {
                    navigation.setGraph(
                            R.navigation.auth_graph);
                }

                navigation.setGraph(nextGraph);

                graph = nextGraph;
                graphUid = session.uid;
            }

            binding.sessionPanel.setVisibility(View.GONE);
            binding.shell.setVisibility(View.VISIBLE);

            return;
        }

        binding.shell.setVisibility(View.GONE);
        binding.sessionPanel.setVisibility(View.VISIBLE);

        boolean loading =
                session.phase == SessionViewModel.Phase.LOADING;

        boolean error =
                session.phase == SessionViewModel.Phase.ERROR;

        binding.sessionProgress.setVisibility(
                loading ? View.VISIBLE : View.GONE);

        binding.sessionRetry.setVisibility(
                error ? View.VISIBLE : View.GONE);

        binding.sessionLogout.setVisibility(
                error ? View.VISIBLE : View.GONE);

        binding.sessionMessage.setText(
                loading
                        ? R.string.session_loading
                        : error
                        ? session.error
                        : R.string.session_setup);
    }

    // TV5 - Observe incoming and outgoing calls
    private void observeCalls() {

        callModel.incomingCalls().observe(
                this, calls -> showIncomingCall(calls));

        callModel.activeCall().observe(
                this, this::renderCallDialogs);

        callModel.error().observe(
                this, error -> {

                    if (error != null && callListenerUid != null) {

                        android.widget.Toast.makeText(
                                this,
                                R.string.call_error,
                                android.widget.Toast.LENGTH_SHORT
                        ).show();
                    }
                });
    }

    // TV5 - Show incoming call dialog
    private void showIncomingCall(List<CallSession> calls) {

        if (callListenerUid == null
                || getSupportFragmentManager().isStateSaved()) {

            return;
        }

        if (calls == null || calls.isEmpty()) {

            dismissCallDialog(INCOMING_CALL_TAG);
            return;
        }

        CallSession active = callModel.activeCall().getValue();

        if (active != null) {

            String status = active.getStatus();

            if (CallStatus.RINGING.name().equals(status)
                    || CallStatus.ACCEPTED.name().equals(status)) {

                return;
            }
        }

        if (Boolean.TRUE.equals(
                callModel.loading().getValue())) {

            return;
        }

        if (getSupportFragmentManager().findFragmentByTag(INCOMING_CALL_TAG) != null) {
            for (CallSession session : calls) {
                refreshVisibleCallPeer(session, INCOMING_CALL_TAG);
            }
            return;
        }

        for (CallSession session : calls) {

            if (session == null
                    || session.getCallId() == null
                    || !callListenerUid.equals(
                    session.getCalleeUid())
                    || !CallStatus.RINGING.name().equals(
                    session.getStatus())) {

                continue;
            }
            IncomingCallDialog dialog =
                    IncomingCallDialog.newInstance(
                            session.getCallId(),
                            getCachedCallPeerName(session)
                    );
            dialog.showNow(
                    getSupportFragmentManager(),
                    INCOMING_CALL_TAG
            );
            loadCallPeerName(
                    session,
                    dialog,
                    INCOMING_CALL_TAG
            );
            break;
        }
    }

    // TV5 - Show outgoing call dialog
    private void showOutgoingCall(CallSession session) {

        if (callListenerUid == null
                || session == null
                || session.getCallId() == null
                || getSupportFragmentManager().isStateSaved()) {

            return;
        }

        if (!callListenerUid.equals(
                session.getCallerUid())) {

            return;
        }

        if (!CallStatus.RINGING.name().equals(
                session.getStatus())
                && !CallStatus.ACCEPTED.name().equals(
                session.getStatus())) {

            return;
        }

        if (getSupportFragmentManager().findFragmentByTag(OUTGOING_CALL_TAG) != null) {
            refreshVisibleCallPeer(session, OUTGOING_CALL_TAG);
            return;
        }
        if (Objects.equals(outgoingDialogCallId, session.getCallId())) return;

        outgoingDialogCallId = session.getCallId();

        OutgoingCallDialog dialog =
                OutgoingCallDialog.newInstance(
                        session.getCallId(),
                        getCachedCallPeerName(session)
                );
        dialog.showNow(
                getSupportFragmentManager(),
                OUTGOING_CALL_TAG
        );
        loadCallPeerName(
                session,
                dialog,
                OUTGOING_CALL_TAG
        );
    }

    // TV5 - Dismiss call dialog safely
    private void renderCallDialogs(CallSession session) {
        if (callListenerUid == null
                || getSupportFragmentManager().isStateSaved()) {
            return;
        }
        if (session == null) {
            dismissCallDialog(ACTIVE_CALL_TAG);
            dismissCallDialog(OUTGOING_CALL_TAG);
            return;
        }
        boolean isParticipant =
                callListenerUid.equals(session.getCallerUid())
                        || callListenerUid.equals(session.getCalleeUid());
        if (!isParticipant) {
            return;
        }
        if (CallStatus.ACCEPTED.name().equals(
                session.getStatus())) {
            dismissCallDialog(INCOMING_CALL_TAG);
            dismissCallDialog(OUTGOING_CALL_TAG);
            if (getSupportFragmentManager()
                    .findFragmentByTag(ACTIVE_CALL_TAG) == null) {


                ActiveCallDialog dialog =
                        ActiveCallDialog.newInstance(
                                session.getCallId(),
                                getCachedCallPeerName(session)
                        );
                dialog.showNow(
                        getSupportFragmentManager(),
                        ACTIVE_CALL_TAG
                );
                loadCallPeerName(
                        session,
                        dialog,
                        ACTIVE_CALL_TAG
                );
            } else {
                refreshVisibleCallPeer(session, ACTIVE_CALL_TAG);
            }
            return;
        }
        if (CallStatus.RINGING.name().equals(
                session.getStatus())) {

            showOutgoingCall(session);
            return;
        }
        dismissCallDialog(ACTIVE_CALL_TAG);
        dismissCallDialog(OUTGOING_CALL_TAG);
        dismissCallDialog(INCOMING_CALL_TAG);
        outgoingDialogCallId = null;
    }

    private void loadCallPeerName(
            CallSession session,
            DialogFragment dialog,
            String tag
    ) {
        if (session == null || callListenerUid == null || dialog == null) return;
        String currentUid = callListenerUid;
        if (!currentUid.equals(session.getCallerUid())
                && !currentUid.equals(session.getCalleeUid())) return;
        if (dialog.getArguments() == null || !Objects.equals(session.getCallId(),
                dialog.getArguments().getString("callId"))) return;

        String peerUid = currentUid.equals(session.getCallerUid())
                ? session.getCalleeUid() : session.getCallerUid();
        if (peerUid == null || peerUid.isEmpty()) return;

        ChatApplication app = (ChatApplication) getApplication();
        FirebaseAuth auth = app.auth();
        AccountRepository accounts = app.accounts();
        View target = dialog.getView();
        if (accounts == null || auth == null || auth.getCurrentUser() == null
                || !currentUid.equals(auth.getCurrentUser().getUid()) || target == null) return;

        // Keep reads in the same authenticated repository used by Contacts/Profile.
        String key = currentUid + ":" + peerUid;
        if (key.equals(loadedCallPeers.get(target))) return;
        loadedCallPeers.put(target, key);

        accounts.getProfile(peerUid).addOnCompleteListener(this, result -> {
            if (!Objects.equals(currentUid, callListenerUid)
                    || auth.getCurrentUser() == null
                    || !currentUid.equals(auth.getCurrentUser().getUid())) {
                loadedCallPeers.remove(target);
                return;
            }
            if (!result.isSuccessful() || result.getResult() == null) {
                loadedCallPeers.remove(target);
                android.util.Log.w("CallPeerName", "Could not load peer profile");
                return;
            }
            UserProfile profile = result.getResult();
            if (!peerUid.equals(profile.getUid())) {
                loadedCallPeers.remove(target);
                return;
            }
            String name = profile.getDisplayName();
            if (name == null || name.trim().isEmpty()) {
                name = getCachedCallPeerName(session);
            } else {
                callPeerNames.put(peerUid, name);
            }

            if (getSupportFragmentManager().findFragmentByTag(tag) != dialog
                    || dialog.getView() != target) {
                loadedCallPeers.remove(target);
                return;
            }
            TextView nameView = target.findViewById(R.id.peerName);
            if (nameView == null) nameView = target.findViewById(R.id.callerName);
            if (nameView != null) nameView.setText(name);

            UserAvatarView avatar = target.findViewById(R.id.voiceCallIcon);
            if (avatar == null) avatar = target.findViewById(R.id.callerAvatar);
            if (avatar != null) avatar.bind(profile, AccountUi.initials(name));
        });
    }

    private void refreshVisibleCallPeer(CallSession session, String tag) {
        Fragment fragment = getSupportFragmentManager().findFragmentByTag(tag);
        if (fragment instanceof DialogFragment) {
            loadCallPeerName(session, (DialogFragment) fragment, tag);
        }
    }

    private String getCachedCallPeerName(CallSession session) {
        String peerUid = Objects.equals(
                callListenerUid, session.getCallerUid())
                ? session.getCalleeUid()
                : session.getCallerUid();

        String name = callPeerNames.get(peerUid);
        return name == null
                ? getString(R.string.call_unknown_user)
                : name;
    }
    private void dismissCallDialog(String tag) {

        Fragment fragment = getSupportFragmentManager()
                .findFragmentByTag(tag);

        if (fragment instanceof DialogFragment) {

            ((DialogFragment) fragment)
                    .dismissAllowingStateLoss();
        }
    }
    @Override
    protected void onStop() {
        loadedCallPeers.clear();
        presence.stop();
        super.onStop();
    }

    @Override
    protected void onResumeFragments() {
        super.onResumeFragments();
        if (callModel != null && callListenerUid != null) {
            CallSession active = callModel.activeCall().getValue();
            List<CallSession> incoming = callModel.incomingCalls().getValue();
            renderCallDialogs(active);
            showIncomingCall(incoming);
            refreshVisibleCallPeer(active, ACTIVE_CALL_TAG);
            refreshVisibleCallPeer(active, OUTGOING_CALL_TAG);
            if (incoming != null) {
                for (CallSession session : incoming) {
                    refreshVisibleCallPeer(session, INCOMING_CALL_TAG);
                }
            }
        }
    }
    public void openConversation(String conversationId) {
        if (navigation == null
                || graph != R.navigation.main_graph
                || conversationId == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putString(
                vn.edu.hcmute.group2.chatapp.ui.chat.ChatFragment
                        .ARG_CONVERSATION_ID,
                conversationId);
        navigation.navigate(R.id.chat_detail, args);
    }

    private vn.edu.hcmute.group2.chatapp.data.repository.Presence presence;

    @Override protected void onStart() {
        super.onStart();
        presence = new vn.edu.hcmute.group2.chatapp.data.repository.Presence((ChatApplication) getApplication());
        presence.start();
    }

}
