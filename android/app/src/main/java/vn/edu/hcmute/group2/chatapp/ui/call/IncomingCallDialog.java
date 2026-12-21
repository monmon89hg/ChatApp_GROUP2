package vn.edu.hcmute.group2.chatapp.ui.call;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.DialogIncomingCallBinding;
import vn.edu.hcmute.group2.chatapp.domain.call.CallSession;
import vn.edu.hcmute.group2.chatapp.domain.call.CallStatus;
import android.view.Window;
import android.view.ViewGroup;
public final class IncomingCallDialog extends DialogFragment {

    private DialogIncomingCallBinding binding;
    private CallViewModel model;

    private static final String ARG_CALL_ID = "callId";
    private static final String ARG_CALLER_NAME = "callerName";

    public IncomingCallDialog() {
        super(R.layout.dialog_incoming_call);
    }

    public static IncomingCallDialog newInstance(
            String callId,
            String callerName
    ) {
        IncomingCallDialog dialog =
                new IncomingCallDialog();

        Bundle args = new Bundle();

        args.putString(ARG_CALL_ID, callId);
        args.putString(ARG_CALLER_NAME, callerName);

        dialog.setArguments(args);

        return dialog;
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState
    ) {
        super.onViewCreated(view, savedInstanceState);

        binding = DialogIncomingCallBinding.bind(view);

        model = new ViewModelProvider(requireActivity())
                .get(CallViewModel.class);

        setCancelable(false);

        String callId = requireArguments()
                .getString(ARG_CALL_ID);

        String callerName = requireArguments()
                .getString(ARG_CALLER_NAME);

        if (callerName == null || callerName.isEmpty()) {
            binding.callerName.setText(
                    R.string.call_unknown_user);
        } else {
            binding.callerName.setText(callerName);
        }

        binding.callStatus.setText(R.string.call_incoming);

        binding.acceptButton.setOnClickListener(v -> {
            if (!AgoraTokenClient.isConfigured()) {
                binding.callStatus.setText(R.string.call_not_configured);
                return;
            }
            model.acceptCall(callId);
        });

        binding.declineButton.setOnClickListener(v -> {
            model.declineCall(callId);
        });

        model.loading().observe(
                getViewLifecycleOwner(), loading -> {

                    boolean enabled = !Boolean.TRUE.equals(loading);

                    binding.acceptButton.setEnabled(enabled);
                    binding.declineButton.setEnabled(enabled);
                });

        model.incomingCalls().observe(
                getViewLifecycleOwner(), calls -> {

                    boolean stillRinging = false;

                    if (calls != null) {
                        for (CallSession session : calls) {
                            if (callId.equals(session.getCallId())
                                    && CallStatus.RINGING.name()
                                    .equals(session.getStatus())) {

                                stillRinging = true;
                                break;
                            }
                        }
                    }

                    if (!stillRinging) {
                        dismissAllowingStateLoss();
                    }
                });

        model.activeCall().observe(
                getViewLifecycleOwner(), session -> {

                    if (session != null
                            && callId.equals(session.getCallId())
                            && CallStatus.ACCEPTED.name()
                            .equals(session.getStatus())) {

                        dismissAllowingStateLoss();
                    }
                });

        model.error().observe(
                getViewLifecycleOwner(), error -> {

                    if (error != null) {
                        binding.callStatus.setText(
                                R.string.call_error);
                    }
                });
    }
    @Override
    public void onStart() {
        super.onStart();
        if (getDialog() != null) {
            Window window = getDialog().getWindow();
            if (window != null) {
                int width = (int) (
                        getResources()
                                .getDisplayMetrics()
                                .widthPixels * 0.90
                );
                window.setLayout(
                        width,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
            }
        }
    }
    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
