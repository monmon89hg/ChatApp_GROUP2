package vn.edu.hcmute.group2.chatapp.data.mapper;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import java.util.HashMap;
import java.util.Map;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.AvatarRef;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;

public final class ProfileMapper {
    private ProfileMapper() {}

    public static UserProfile fromDocument(DocumentSnapshot document) throws AppException {
        if (!document.exists()) {
            throw new AppException(ErrorCode.NOT_FOUND);
        }
        String name = document.getString("displayName");
        Timestamp createdAt = document.getTimestamp("createdAt");
        Timestamp updatedAt = document.getTimestamp("updatedAt");
        if (name == null || createdAt == null || updatedAt == null) {
            throw new AppException(ErrorCode.UNKNOWN);
        }
        return new UserProfile(document.getId(), name, readAvatar(document.get("avatar")),
                createdAt.toDate().getTime(), updatedAt.toDate().getTime());
    }

    public static Map<String, Object> writeAvatar(AvatarRef avatar) {
        Map<String, Object> data = new HashMap<>();
        data.put("provider", avatar.getProvider());
        data.put("bucket", avatar.getBucket());
        data.put("objectPath", avatar.getObjectPath());
        return data;
    }

    private static AvatarRef readAvatar(Object raw) throws AppException {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) raw;
            Object provider = map.get("provider");
            Object bucket = map.get("bucket");
            Object path = map.get("objectPath");
            if (provider instanceof String && bucket instanceof String && path instanceof String) {
                return new AvatarRef((String) provider, (String) bucket, (String) path);
            }
        }
        throw new AppException(ErrorCode.UNKNOWN);
    }
}
