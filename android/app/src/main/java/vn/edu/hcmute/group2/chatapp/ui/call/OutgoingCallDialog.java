package vn.edu.hcmute.group2.chatapp.ui.call;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.DialogOutgoingCallBinding;
import vn.edu.hcmute.group2.chatapp.domain.call.CallStatus;
import android.view.Window;
import android.view.ViewGroup;
public final class OutgoingCallDialog extends DialogFragment {

    private DialogOutgoingCallBinding binding;
    private CallViewModel model;

    private static final String ARG_CALL_ID = "callId";
    private static final String ARG_PEER_NAME = "peerName";

    private boolean terminal = false;
    private boolean accepted = false;
    private boolean busy = false;

    public OutgoingCallDialog() {
        super(R.layout.dialog_outgoing_call);
    }

    public static OutgoingCallDialog newInstance(
            String callId,
            String peerName
    ) {
        OutgoingCallDialog dialog =
                new OutgoingCallDialog();

        Bundle args = new Bundle();

        args.putString(ARG_CALL_ID, callId);
        args.putString(ARG_PEER_NAME, peerName);

        dialog.setArguments(args);

        return dialog;
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState
    ) {
        super.onViewCreated(view, savedInstanceState);

        binding = DialogOutgoingCallBinding.bind(view);

        model = new ViewModelProvider(requireActivity())
                .get(CallViewModel.class);

        setCancelable(false);

        String callId = requireArguments()
                .getString(ARG_CALL_ID);

        String peerName = requireArguments()
                .getString(ARG_PEER_NAME);

        if (peerName == null || peerName.isEmpty()) {
            binding.callerName.setText(
                    R.string.call_unknown_user);
        } else {
            binding.callerName.setText(peerName);
        }

        binding.cancelCallButton.setEnabled(false);

        binding.cancelCallButton.setOnClickListener(v -> {

            if (terminal) {
                dismiss();
            } else if (accepted) {
                model.endCall(callId);
            } else {
                model.cancelCall(callId);
            }
        });

        model.activeCall().observe(
                getViewLifecycleOwner(), session -> {

                    if (session == null
                            || !callId.equals(session.getCallId())) {
                        return;
                    }

                    CallStatus status;

                    try {
                        status = CallStatus.valueOf(
                                session.getStatus());
                    } catch (Exception e) {
                        binding.callStatus.setText(
                                R.string.call_error);
                        return;
                    }

                    terminal = status.isTerminal();
                    accepted = status == CallStatus.ACCEPTED;

                    switch (status) {

                        case RINGING:
                            binding.callStatus.setText(
                                    R.string.call_waiting_peer);
                            binding.callProgress.setVisibility(
                                    View.VISIBLE);
                            break;

                        case ACCEPTED:
                            binding.callStatus.setText(
                                    R.string.call_accepted);
                            binding.callProgress.setVisibility(
                                    View.GONE);
                            binding.cancelCallButton.setIconResource(R.drawable.ic_hangup);
                            binding.cancelCallButton.setContentDescription(getString(R.string.call_end));
                            binding.cancelCallButton.setTooltipText(getString(R.string.call_end));
                            break;

                        case DECLINED:
                            binding.callStatus.setText(
                                    R.string.call_declined);
                            break;

                        case CANCELLED:
                            binding.callStatus.setText(
                                    R.string.call_cancelled);
                            break;

                        case ENDED:
                            binding.callStatus.setText(
                                    R.string.call_ended);
                            break;

                        case MISSED:
                            binding.callStatus.setText(
                                    R.string.call_missed);
                            break;

                        case FAILED:
                            binding.callStatus.setText(
                                    R.string.call_error);
                            break;
                    }

                    if (terminal) {
                        binding.callProgress.setVisibility(
                                View.GONE);
                        binding.cancelCallButton.setIconResource(R.drawable.ic_close);
                            binding.cancelCallButton.setContentDescription(getString(android.R.string.ok));
                            binding.cancelCallButton.setTooltipText(getString(android.R.string.ok));
                    }

                    binding.cancelCallButton.setEnabled(!busy);
                });

        model.loading().observe(
                getViewLifecycleOwner(), loading -> {

                    busy = Boolean.TRUE.equals(loading);

                    binding.cancelCallButton.setEnabled(
                            !busy && model.activeCall().getValue() != null);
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
