package vn.edu.hcmute.group2.chatapp.ui.auth;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentAuthLoginBinding;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class AuthLoginFragment extends Fragment {
    private FragmentAuthLoginBinding binding;
    private SessionViewModel model;

    public AuthLoginFragment() {
        super(R.layout.fragment_auth_login);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentAuthLoginBinding.bind(view);
        model = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);
        binding.phone.setText(model.phoneInput());
        AccountUi.watch(binding.phone, model::setPhoneInput);
        binding.requestCode.setOnClickListener(v -> requestCode());
        binding.resendCode.setOnClickListener(v -> requestCode());
        binding.verifyCode.setOnClickListener(v -> verifyCode());
        binding.changePhone.setOnClickListener(v -> {
            binding.otpCode.setText("");
            model.changePhone();
            binding.phone.requestFocus();
        });
        binding.phone.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_GO) {
                requestCode();
                return true;
            }
            return false;
        });
        binding.otpCode.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE) {
                verifyCode();
                return true;
            }
            return false;
        });
        model.otp().observe(getViewLifecycleOwner(), this::render);
    }

    @Override
    public void onStart() {
        super.onStart();
        model.attach(requireActivity());
    }

    private void requestCode() {
        model.startOtp(requireActivity(), AccountUi.text(binding.phone));
    }

    private void verifyCode() {
        model.verify(AccountUi.text(binding.otpCode));
    }

    private void render(SessionViewModel.Otp state) {
        int codeVisibility = state.codeRequested ? View.VISIBLE : View.GONE;
        binding.otpCodeLayout.setVisibility(codeVisibility);
        binding.codeHint.setVisibility(codeVisibility);
        binding.verifyCode.setVisibility(codeVisibility);
        binding.resendCode.setVisibility(codeVisibility);
        binding.changePhone.setVisibility(codeVisibility);
        binding.requestCode.setVisibility(state.codeRequested ? View.GONE : View.VISIBLE);
        binding.progress.setVisibility(state.busy ? View.VISIBLE : View.GONE);
        binding.phone.setEnabled(!state.codeRequested && !state.busy);
        binding.otpCode.setEnabled(!state.busy);
        binding.requestCode.setEnabled(!state.busy);
        binding.verifyCode.setEnabled(!state.busy);
        binding.resendCode.setEnabled(!state.busy);
        binding.changePhone.setEnabled(!state.busy);
        binding.phoneLayout.setError(state.error == R.string.auth_error_phone ? getString(state.error) : null);
        binding.otpCodeLayout.setError(state.error == R.string.auth_error_code ? getString(state.error) : null);
        int notice = state.error == R.string.auth_error_phone || state.error == R.string.auth_error_code ? 0 : state.error;
        AccountUi.notice(binding.status, notice, true);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
