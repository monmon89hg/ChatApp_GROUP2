package vn.edu.hcmute.group2.chatapp.ui.profile;

import android.os.Bundle;
import android.view.View;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentProfileEditBinding;
import vn.edu.hcmute.group2.chatapp.domain.AccountInput;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;
import vn.edu.hcmute.group2.chatapp.ui.UserAvatarView;

public final class ProfileEditFragment extends Fragment {
    private FragmentProfileEditBinding binding;
    private ProfileViewModel model;
    private UserAvatarView.State photoState;
    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhoto = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null && model != null) {
                    model.chooseAvatar(uri);
                }
            });

    public ProfileEditFragment() { super(R.layout.fragment_profile_edit); }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentProfileEditBinding.bind(view);
        binding.avatarFrame.setClipToOutline(true);
        model = new ViewModelProvider(this).get(ProfileViewModel.class);
        binding.avatar.onState(state -> {
            photoState = state;
            if (binding != null) renderAvatarStatus();
        });
        if (model.draft() != null) {
            binding.name.setText(model.draft());
        }
        AccountUi.watch(binding.name, name -> {
            model.setDraft(name);
            updateControls();
        });
        binding.retry.setOnClickListener(v -> model.load());
        binding.save.setOnClickListener(v -> model.save(AccountUi.text(binding.name)));
        binding.pickAvatar.setOnClickListener(v -> pickPhoto.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build()));
        binding.cancelAvatar.setOnClickListener(v -> model.discardAvatar());
        model.profile.observe(getViewLifecycleOwner(), profile -> {
            binding.avatar.bind(profile);
            if (model.draft() == null) {
                binding.name.setText(profile.getDisplayName());
            }
            updateControls();
        });
        model.busy.observe(getViewLifecycleOwner(), busy -> {
            binding.progress.setVisibility(busy ? View.VISIBLE : View.GONE);
            renderAvatarStatus();
            updateControls();
        });
        model.notice.observe(getViewLifecycleOwner(), message -> {
            AccountUi.notice(binding.status, message, true);
            binding.retry.setVisibility(message != 0 && model.profile.getValue() == null
                    ? View.VISIBLE : View.GONE);
        });
        model.preview.observe(getViewLifecycleOwner(), preview -> {
            binding.avatar.setVisibility(preview == null ? View.VISIBLE : View.INVISIBLE);
            binding.preview.setImageBitmap(preview == null ? null : preview.bitmap);
            binding.preview.setVisibility(preview == null ? View.GONE : View.VISIBLE);
            binding.cancelAvatar.setVisibility(preview == null ? View.GONE : View.VISIBLE);
            updateControls();
            renderAvatarStatus();
        });
        model.avatarNotice.observe(getViewLifecycleOwner(), ignored -> renderAvatarStatus());
        model.savedSuccessfully.observe(getViewLifecycleOwner(), saved -> {
            if (saved) {
                NavHostFragment.findNavController(this).popBackStack();
            }
        });
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override public void handleOnBackPressed() { navigateBack(); }
                });
        if (model.profile.getValue() == null) {
            model.load();
        }
    }

    private void navigateBack() {
        if (model.isBusy()) {
            return;
        }
        if (!model.hasChanges(AccountUi.text(binding.name))) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage(R.string.profile_discard_question)
                .setNegativeButton(R.string.profile_keep_editing, null)
                .setPositiveButton(R.string.profile_discard,
                        (dialog, which) -> NavHostFragment.findNavController(this).popBackStack())
                .show();
    }

    private void updateControls() {
        boolean writable = model.profile.getValue() != null && !model.isBusy();
        String draft = AccountUi.text(binding.name);
        String trimmed = AccountInput.trimmedName(draft);
        binding.avatar.setText(AccountUi.initials(trimmed));
        binding.nameCount.setText(getString(R.string.profile_name_count,
                trimmed.codePointCount(0, trimmed.length()), AccountInput.NAME_LIMIT));
        if (model.profile.getValue() != null) {
            try {
                AccountInput.displayName(draft);
                binding.nameLayout.setError(null);
            } catch (IllegalArgumentException ex) {
                binding.nameLayout.setError(getString(R.string.profile_name_error));
            }
        }
        binding.name.setEnabled(writable);
        binding.pickAvatar.setEnabled(writable);
        binding.cancelAvatar.setEnabled(writable);
        binding.save.setEnabled(model.canSave(draft));
        AccountUi.action(binding.save, R.drawable.ic_account_check, !model.hasAvatarStorage() && model.preview.getValue() != null
                ? R.string.profile_save_name : R.string.common_save);
        binding.save.setText(binding.save.getContentDescription());
        AccountUi.action(binding.pickAvatar, R.drawable.ic_account_photo, model.hasAvatarStorage()
                ? R.string.profile_change_avatar : R.string.profile_preview);
    }

    private void renderAvatarStatus() {
        Integer error = model.avatarNotice.getValue();
        boolean hasError = error != null && error != 0;
        int message = hasError ? error : 0;
        if (!hasError && model.preview.getValue() != null) {
            message = !model.hasAvatarStorage() ? R.string.profile_avatar_unavailable
                    : model.isBusy() ? R.string.profile_avatar_uploading : R.string.profile_avatar_pending;
        } else if (!hasError && photoState == UserAvatarView.State.LOADING) {
            message = R.string.profile_avatar_loading;
        } else if (!hasError && photoState == UserAvatarView.State.FAILED) {
            message = R.string.profile_avatar_download_failed;
            hasError = true;
        }
        AccountUi.notice(binding.avatarStatus, message, hasError);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
