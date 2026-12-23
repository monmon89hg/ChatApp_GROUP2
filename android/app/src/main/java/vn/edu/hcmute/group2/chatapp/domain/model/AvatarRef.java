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

    public boolean belongsToUser(String uid) {
        if (uid == null || !uid.matches("[A-Za-z0-9_-]{1,128}")) return false;
        String prefix = "users/" + uid + "/";
        return "SUPABASE".equals(provider) && "avatars-private".equals(bucket)
                && objectPath.startsWith(prefix)
                && objectPath.substring(prefix.length())
                    .matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");
    }

    @Override public boolean equals(Object other) {
        if (!(other instanceof AvatarRef)) return false;
        AvatarRef ref = (AvatarRef) other;
        return provider.equals(ref.provider) && bucket.equals(ref.bucket) && objectPath.equals(ref.objectPath);
    }

    @Override public int hashCode() { return Objects.hash(provider, bucket, objectPath); }

    public String getProvider() { return provider; }
    public String getBucket() { return bucket; }
    public String getObjectPath() { return objectPath; }
}
