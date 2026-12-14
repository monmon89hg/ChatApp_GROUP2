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
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;
import java.util.Objects;
import vn.edu.hcmute.group2.chatapp.databinding.ActivityMainBinding;
import vn.edu.hcmute.group2.chatapp.ui.auth.SessionViewModel;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private NavController navigation;
    private int graph;
    private String graphUid;
    private final ActivityResultLauncher<String> localNetworkPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    observeSession();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        WindowCompat.getInsetsController(getWindow(), binding.getRoot())
                .setAppearanceLightNavigationBars(getResources().getBoolean(R.bool.chat_light_system_bars));
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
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

        if (BuildConfig.USE_LOCAL_EMULATORS && Build.VERSION.SDK_INT >= 37
                && ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_LOCAL_NETWORK)
                != PackageManager.PERMISSION_GRANTED) {
            binding.sessionProgress.setVisibility(View.GONE);
            binding.sessionMessage.setText(R.string.session_local_permission);
            binding.sessionRetry.setText(R.string.session_allow_local_network);
            binding.sessionRetry.setVisibility(View.VISIBLE);
            binding.sessionRetry.setOnClickListener(v -> localNetworkPermission.launch(
                    Manifest.permission.ACCESS_LOCAL_NETWORK));
            return;
        }
        observeSession();
    }

    private void observeSession() {
        SessionViewModel model = new ViewModelProvider(this).get(SessionViewModel.class);
        binding.sessionRetry.setText(R.string.common_retry);
        binding.sessionRetry.setOnClickListener(v -> model.retrySession());
        binding.sessionLogout.setOnClickListener(v -> model.signOut());
        model.session().observe(this, this::render);
    }

    private void render(SessionViewModel.Session session) {
        boolean signedIn = session.phase == SessionViewModel.Phase.SIGNED_IN;
        boolean signedOut = session.phase == SessionViewModel.Phase.SIGNED_OUT;
        if (signedIn || signedOut) {
            int nextGraph = signedIn ? R.navigation.main_graph : R.navigation.auth_graph;
            if (graph != nextGraph || !Objects.equals(graphUid, session.uid)) {
                if (graph == nextGraph) {
                    navigation.setGraph(R.navigation.auth_graph);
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
        boolean loading = session.phase == SessionViewModel.Phase.LOADING;
        boolean error = session.phase == SessionViewModel.Phase.ERROR;
        binding.sessionProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.sessionRetry.setVisibility(error ? View.VISIBLE : View.GONE);
        binding.sessionLogout.setVisibility(error ? View.VISIBLE : View.GONE);
        binding.sessionMessage.setText(loading ? R.string.session_loading
                : error ? session.error : R.string.session_setup);
    }

    public void openConversation(String conversationId) {
        if (navigation == null || graph != R.navigation.main_graph || conversationId == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putString(vn.edu.hcmute.group2.chatapp.ui.chat.ChatFragment.ARG_CONVERSATION_ID, conversationId);
        navigation.navigate(R.id.chat_detail, args);
    }
}
