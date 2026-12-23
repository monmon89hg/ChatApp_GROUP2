package vn.edu.hcmute.group2.chatapp.domain.repository;

import vn.edu.hcmute.group2.chatapp.domain.model.AppError;

public interface DataObserver<T> {
    void onData(T data);
    void onError(AppError error);
}
