package vn.edu.hcmute.group2.chatapp.domain.model;

import java.util.Objects;

public final class AvatarRef {
    private final String provider;
    private final String bucket;
    private final String objectPath;

    public AvatarRef(String provider, String bucket, String objectPath) {
        this.provider = Objects.requireNonNull(provider);
        this.bucket = Objects.requireNonNull(bucket);
        this.objectPath = Objects.requireNonNull(objectPath);
    }

    public String getProvider() { return provider; }
    public String getBucket() { return bucket; }
    public String getObjectPath() { return objectPath; }
}
