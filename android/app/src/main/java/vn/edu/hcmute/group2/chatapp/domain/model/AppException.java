package vn.edu.hcmute.group2.chatapp.domain.model;

public final class AppException extends Exception {
    private final AppError error;

    public AppException(ErrorCode code) {
        this(code, null);
    }

    public AppException(ErrorCode code, Throwable cause) {
        super(code.name(), cause);
        error = new AppError(code, cause);
    }

    public AppError getError() { return error; }
}
