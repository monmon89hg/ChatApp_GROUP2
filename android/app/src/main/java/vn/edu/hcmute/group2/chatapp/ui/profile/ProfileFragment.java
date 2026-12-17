package vn.edu.hcmute.group2.chatapp.ui.profile;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import vn.edu.hcmute.group2.chatapp.BuildConfig;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentProfileBinding;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;
import vn.edu.hcmute.group2.chatapp.ui.UserAvatarView;
import vn.edu.hcmute.group2.chatapp.ui.auth.SessionViewModel;
import vn.edu.hcmute.group2.chatapp.ui.language.LanguageManager;

public final class ProfileFragment extends Fragment {
    private FragmentProfileBinding binding;
    private ProfileViewModel model;

    public ProfileFragment() { super(R.layout.fragment_profile); }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentProfileBinding.bind(view);
        model = new ViewModelProvider(this).get(ProfileViewModel.class);
        binding.edit.setOnClickListener(v -> NavHostFragment.findNavController(this).navigate(R.id.profile_edit));
        binding.retry.setOnClickListener(v -> model.load());
        binding.language.setOnClickListener(v -> showLanguageDialog());
        binding.logout.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setMessage(R.string.profile_logout_question)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.session_logout, (dialog, which) -> new ViewModelProvider(requireActivity())
                        .get(SessionViewModel.class).signOut())
                .show());
        binding.retryPhoto.setOnClickListener(v -> {
            binding.avatar.retry();
            model.load();
        });
        binding.avatar.onState(state -> {
            if (binding == null) return;
            boolean failed = state == UserAvatarView.State.FAILED;
            int message = failed ? R.string.profile_avatar_download_failed
                    : state == UserAvatarView.State.LOADING ? R.string.profile_avatar_loading : 0;
            AccountUi.notice(binding.photoStatus, message, failed);
            binding.retryPhoto.setVisibility(failed ? View.VISIBLE : View.GONE);
        });
        binding.version.setText(getString(R.string.profile_version, BuildConfig.VERSION_NAME));
        model.profile.observe(getViewLifecycleOwner(), profile -> {
            binding.profileCard.setVisibility(View.VISIBLE);
            binding.avatar.bind(profile);
            binding.avatar.setVisibility(View.VISIBLE);
            binding.name.setText(profile.getDisplayName());
            binding.edit.setVisibility(View.VISIBLE);
            String phone = model.phone();
            binding.phoneLabel.setVisibility(phone == null ? View.GONE : View.VISIBLE);
            binding.phone.setVisibility(phone == null ? View.GONE : View.VISIBLE);
            binding.phone.setText(phone);
        });
        model.busy.observe(getViewLifecycleOwner(),
                busy -> binding.progress.setVisibility(busy ? View.VISIBLE : View.GONE));
        model.notice.observe(getViewLifecycleOwner(), message -> {
            AccountUi.notice(binding.status, message, true);
            binding.retry.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
        });
    }

    // TV5 - Language selection
    private void showLanguageDialog() {
        String[] languages = {
                getString(R.string.language_vietnamese),
                getString(R.string.language_english)
        };

        int selected = LanguageManager.isVietnamese() ? 0 : 1;

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.language_select)
                .setSingleChoiceItems(languages, selected, (dialog, which) -> {
                    String languageCode = which == 0
                            ? LanguageManager.VIETNAMESE
                            : LanguageManager.ENGLISH;

                    dialog.dismiss();
                    LanguageManager.setLanguage(languageCode);
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    @Override
    public void onResume() {
        super.onResume();
        model.load();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
