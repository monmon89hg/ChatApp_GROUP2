package vn.edu.hcmute.group2.chatapp.ui.auth;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
    private long issuedAt;
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final Runnable countdown = this::updateResend;

    public AuthLoginFragment() {
        super(R.layout.fragment_auth_login);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentAuthLoginBinding.bind(view);
        model = new ViewModelProvider(requireActivity()).get(SessionViewModel.class);
        binding.phone.setText(model.phoneInput());
        AccountUi.watch(binding.phone, value -> {
            model.setPhoneInput(value);
            binding.phoneLayout.setError(null);
            if (binding.phone.isEnabled()) binding.status.setVisibility(View.GONE);
        });
        AccountUi.watch(binding.otpCode, value -> binding.otpCodeLayout.setError(null));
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
        AccountUi.hideKeyboard(binding.phone);
        model.startOtp(requireActivity(), AccountUi.text(binding.phone));
    }

    private void verifyCode() {
        AccountUi.hideKeyboard(binding.otpCode);
        model.verify(AccountUi.text(binding.otpCode));
    }

    private void render(SessionViewModel.Otp state) {
        int codeVisibility = state.codeRequested ? View.VISIBLE : View.GONE;
        binding.authTitle.setText(state.codeRequested ? R.string.auth_code_title : R.string.auth_title);
        binding.description.setText(state.codeRequested ? R.string.auth_code_hint : R.string.auth_description);
        binding.phoneHint.setVisibility(state.codeRequested ? View.GONE : View.VISIBLE);
        binding.otpCodeLayout.setVisibility(codeVisibility);
        if (state.codeRequested && issuedAt != state.issuedAt) {
            issuedAt = state.issuedAt;
            binding.otpCode.setText("");
        }
        binding.verifyCode.setVisibility(codeVisibility);
        binding.resendCode.setVisibility(codeVisibility);
        binding.changePhone.setVisibility(codeVisibility);
        binding.requestCode.setVisibility(state.codeRequested ? View.GONE : View.VISIBLE);
        binding.progress.setVisibility(state.busy ? View.VISIBLE : View.GONE);
        binding.phoneLayout.setEnabled(!state.codeRequested && !state.busy);
        binding.otpCodeLayout.setEnabled(!state.busy);
        binding.requestCode.setEnabled(!state.busy);
        binding.verifyCode.setEnabled(!state.busy);
        updateResend();
        binding.changePhone.setEnabled(!state.busy);
        binding.phoneLayout.setError(state.error == R.string.auth_error_phone ? getString(state.error) : null);
        binding.otpCodeLayout.setError(state.error == R.string.auth_error_code ? getString(state.error) : null);
        int notice = state.error == R.string.auth_error_phone || state.error == R.string.auth_error_code ? 0 : state.error;
        AccountUi.notice(binding.status, notice, true);
    }

    @Override
    public void onResume() {
        super.onResume();
        updateResend();
    }

    @Override
    public void onPause() {
        timer.removeCallbacks(countdown);
        super.onPause();
    }

    private void updateResend() {
        timer.removeCallbacks(countdown);
        if (binding == null || !isResumed()) return;
        SessionViewModel.Otp state = model.otp().getValue();
        if (state == null || !state.codeRequested) return;
        int seconds = (int) model.resendSeconds();
        binding.resendCode.setEnabled(!state.busy && seconds == 0);
        binding.resendCode.setText(seconds > 0
                ? getResources().getQuantityString(R.plurals.auth_resend_after, seconds, seconds)
                : getString(R.string.auth_resend));
        if (seconds > 0) timer.postDelayed(countdown, 1000);
    }

    @Override
    public void onDestroyView() {
        timer.removeCallbacks(countdown);
        binding = null;
        super.onDestroyView();
    }
}
