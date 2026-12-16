package vn.edu.hcmute.group2.chatapp.domain.call;

public enum CallStatus {

    RINGING,
    ACCEPTED,
    DECLINED,
    CANCELLED,
    ENDED,
    MISSED,
    FAILED;

    public boolean isTerminal() {
        return this == DECLINED
                || this == CANCELLED
                || this == ENDED
                || this == MISSED
                || this == FAILED;
    }
}
