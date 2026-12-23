package vn.edu.hcmute.group2.chatapp.ui.call;

import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.DialogOutgoingCallBinding;
import vn.edu.hcmute.group2.chatapp.domain.call.CallStatus;

public final class OutgoingCallDialog extends DialogFragment {
    private static final String ARG_CALL_ID = "callId";
    private static final String ARG_PEER_NAME = "peerName";
    private DialogOutgoingCallBinding binding;
    private CallViewModel model;
    private final RingingCallUi sound = new RingingCallUi();
    private boolean terminal, accepted, busy, started, ringing, matchingSession, dismissed;

    public OutgoingCallDialog() {
        super(R.layout.dialog_outgoing_call);
    }

    public static OutgoingCallDialog newInstance(String callId, String peerName) {
        OutgoingCallDialog dialog = new OutgoingCallDialog();
        Bundle args = new Bundle();
        args.putString(ARG_CALL_ID, callId);
        args.putString(ARG_PEER_NAME, peerName);
        dialog.setArguments(args);
        return dialog;
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = DialogOutgoingCallBinding.bind(view);
        model = new ViewModelProvider(requireActivity()).get(CallViewModel.class);
        setCancelable(false);
        terminal = accepted = busy = started = ringing = matchingSession = dismissed = false;
        String callId = requireArguments().getString(ARG_CALL_ID);
        String peerName = requireArguments().getString(ARG_PEER_NAME);
        if (peerName == null || peerName.isEmpty()) {
            binding.callerName.setText(R.string.call_unknown_user);
        } else {
            binding.callerName.setText(peerName);
        }
        binding.callerAvatar.setText(RingingCallUi.initials(binding.callerName.getText()));
        RingingCallUi.installInsets(binding.getRoot());
        refresh();

        binding.cancelCallButton.setOnClickListener(v -> {
            sound.stop();
            if (terminal) dismiss();
            else if (accepted) model.endCall(callId);
            else if (matchingSession) model.cancelCall(callId);
        });

        model.activeCall().observe(getViewLifecycleOwner(), session -> {
            if (dismissed) return;
            if (session == null || !callId.equals(session.getCallId())) {
                boolean hadSession = matchingSession;
                matchingSession = ringing = false;
                refresh();
                if (hadSession && !terminal) dismissAllowingStateLoss();
                return;
            }
            matchingSession = true;
            CallStatus status;
            try {
                status = CallStatus.valueOf(session.getStatus());
            } catch (Exception e) {
                ringing = false;
                binding.callStatus.setText(R.string.call_error);
                refresh();
                return;
            }
            terminal = status.isTerminal();
            accepted = status == CallStatus.ACCEPTED;
            ringing = status == CallStatus.RINGING;
            binding.callType.setText("VIDEO".equals(session.getType())
                    ? R.string.call_ui_ring_video : R.string.call_ui_ring_voice);
            binding.callType.setVisibility(View.VISIBLE);
            switch (status) {
                case RINGING:
                    binding.callStatus.setText(R.string.call_waiting_peer);
                    break;
                case ACCEPTED:
                    binding.callStatus.setText(R.string.call_accepted);
                    break;
                case DECLINED:
                    binding.callStatus.setText(R.string.call_declined);
                    break;
                case CANCELLED:
                    binding.callStatus.setText(R.string.call_cancelled);
                    break;
                case ENDED:
                    binding.callStatus.setText(R.string.call_ended);
                    break;
                case MISSED:
                    binding.callStatus.setText(R.string.call_missed);
                    break;
                case FAILED:
                    binding.callStatus.setText(R.string.call_error);
                    break;
            }
            refresh();
        });

        model.loading().observe(getViewLifecycleOwner(), loading -> {
            busy = Boolean.TRUE.equals(loading);
            refresh();
        });

        model.error().observe(getViewLifecycleOwner(), error -> {
            if (error != null && binding != null) binding.callStatus.setText(R.string.call_error);
        });
    }

    private void refresh() {
        if (binding == null) return;
        binding.cancelCallButton.setEnabled(!dismissed && !busy && (terminal || matchingSession));
        binding.callProgress.setVisibility(ringing && !dismissed ? View.VISIBLE : View.GONE);
        binding.cancelCallButton.setIconResource(terminal ? R.drawable.call_ui_ring_done : R.drawable.call_ui_end);
        binding.cancelCallButton.setContentDescription(getString(terminal ? android.R.string.ok
                : accepted ? R.string.call_end : R.string.call_cancel));
        androidx.appcompat.widget.TooltipCompat.setTooltipText(binding.cancelCallButton, binding.cancelCallButton.getContentDescription());
        binding.cancelCallButton.setBackgroundTintList(ColorStateList.valueOf(
                terminal ? 0xFF167D83 : 0xFFDC344B));
        if (started && !dismissed && ringing && !busy) sound.startOutgoing();
        else sound.stop();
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
        dismissed = true;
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
