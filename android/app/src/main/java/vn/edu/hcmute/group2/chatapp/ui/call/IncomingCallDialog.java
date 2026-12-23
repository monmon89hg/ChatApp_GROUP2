package vn.edu.hcmute.group2.chatapp.ui.call;

import android.content.DialogInterface;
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

public final class IncomingCallDialog extends DialogFragment {
    private static final String ARG_CALL_ID = "callId";
    private static final String ARG_CALLER_NAME = "callerName";

    private DialogIncomingCallBinding binding;
    private CallViewModel model;
    private final RingingCallUi sound = new RingingCallUi();
    private boolean started, ringing, busy, finished;

    public IncomingCallDialog() {
        super(R.layout.dialog_incoming_call);
    }

    public static IncomingCallDialog newInstance(String callId, String callerName) {
        IncomingCallDialog dialog = new IncomingCallDialog();
        Bundle args = new Bundle();
        args.putString(ARG_CALL_ID, callId);
        args.putString(ARG_CALLER_NAME, callerName);
        dialog.setArguments(args);
        return dialog;
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = DialogIncomingCallBinding.bind(view);
        model = new ViewModelProvider(requireActivity()).get(CallViewModel.class);
        setCancelable(false);
        started = ringing = busy = finished = false;

        String callId = requireArguments().getString(ARG_CALL_ID);
        String callerName = requireArguments().getString(ARG_CALLER_NAME);
        if (callerName == null || callerName.isEmpty()) {
            binding.callerName.setText(R.string.call_unknown_user);
        } else {
            binding.callerName.setText(callerName);
        }
        binding.callerAvatar.setText(RingingCallUi.initials(binding.callerName.getText()));
        binding.callStatus.setText(R.string.call_incoming);
        RingingCallUi.installInsets(binding.getRoot());
        refresh();

        binding.acceptButton.setOnClickListener(v -> {
            if (finished || !ringing || busy) return;
            if (!AgoraTokenClient.isConfigured()) {
                binding.callStatus.setText(R.string.call_not_configured);
                return;
            }
            sound.stop();
            model.acceptCall(callId);
        });

        binding.declineButton.setOnClickListener(v -> {
            if (finished || !ringing || busy) return;
            sound.stop();
            model.declineCall(callId);
        });

        model.loading().observe(getViewLifecycleOwner(), loading -> {
            busy = Boolean.TRUE.equals(loading);
            refresh();
        });

        model.incomingCalls().observe(getViewLifecycleOwner(), calls -> {
            if (finished) return;
            CallSession match = null;
            if (calls != null) {
                for (CallSession session : calls) {
                    if (callId.equals(session.getCallId()) && CallStatus.RINGING.name().equals(session.getStatus())) {
                        match = session;
                        break;
                    }
                }
            }
            if (match == null) {
                finishDialog();
                return;
            }
            ringing = true;
            binding.callType.setText("VIDEO".equals(match.getType())
                    ? R.string.call_ui_ring_video : R.string.call_ui_ring_voice);
            binding.callType.setVisibility(View.VISIBLE);
            refresh();
        });

        model.activeCall().observe(getViewLifecycleOwner(), session -> {
            if (session != null && callId.equals(session.getCallId())
                    && CallStatus.ACCEPTED.name().equals(session.getStatus())) finishDialog();
        });

        model.error().observe(getViewLifecycleOwner(), error -> {
            if (error != null && binding != null) binding.callStatus.setText(R.string.call_error);
        });
    }

    private void refresh() {
        if (binding == null) return;
        boolean enabled = !finished && ringing && !busy;
        binding.acceptButton.setEnabled(enabled);
        binding.declineButton.setEnabled(enabled);
        if (started && enabled && isAdded()) sound.startIncoming(requireContext());
        else sound.stop();
    }

    private void finishDialog() {
        finished = true;
        ringing = false;
        sound.stop();
        refresh();
        dismissAllowingStateLoss();
    }

    @Override public void onStart() {
        super.onStart();
        if (binding == null) return;
        RingingCallUi.fullScreen(getDialog(), binding.getRoot());
        started = true;
        refresh();
    }

    @Override public void onStop() {
        started = false;
        sound.stop();
        super.onStop();
    }

    @Override public void onDismiss(@NonNull DialogInterface dialog) {
        finished = true;
        sound.stop();
        super.onDismiss(dialog);
    }

    @Override public void onDestroyView() {
        started = false;
        sound.stop();
        binding = null;
        super.onDestroyView();
    }
}
