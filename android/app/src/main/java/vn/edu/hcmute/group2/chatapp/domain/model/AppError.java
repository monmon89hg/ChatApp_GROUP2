package vn.edu.hcmute.group2.chatapp.domain.model;

import androidx.annotation.Nullable;

public final class AppError {
    private final ErrorCode code;
    private final Throwable cause;

    public AppError(ErrorCode code, @Nullable Throwable cause) {
        this.code = code;
        this.cause = cause;
    }

    public ErrorCode getCode() { return code; }
    @Nullable public Throwable getCause() { return cause; }
}
