package vn.edu.hcmute.group2.chatapp.domain.model;

import androidx.annotation.Nullable;
import java.util.Objects;

public final class Attachment {
    private final String provider;
    private final String bucket;
    private final String objectPath;
    private final String fileName;
    private final String mimeType;
    private final long sizeBytes;
    @Nullable private final Long durationMs;
    @Nullable private final Long width;
    @Nullable private final Long height;

    public Attachment(
            String provider,
            String bucket,
            String objectPath,
            String fileName,
            String mimeType,
            long sizeBytes,
            @Nullable Long durationMs,
            @Nullable Long width,
            @Nullable Long height) {
        this.provider = Objects.requireNonNull(provider, "provider");
        this.bucket = Objects.requireNonNull(bucket, "bucket");
        this.objectPath = Objects.requireNonNull(objectPath, "objectPath");
        this.fileName = Objects.requireNonNull(fileName, "fileName");
        this.mimeType = Objects.requireNonNull(mimeType, "mimeType");
        this.sizeBytes = sizeBytes;
        this.durationMs = durationMs;
        this.width = width;
        this.height = height;
    }

    public String getProvider() { return provider; }
    public String getBucket() { return bucket; }
    public String getObjectPath() { return objectPath; }
    public String getFileName() { return fileName; }
    public String getMimeType() { return mimeType; }
    public long getSizeBytes() { return sizeBytes; }
    @Nullable public Long getDurationMs() { return durationMs; }
    @Nullable public Long getWidth() { return width; }
    @Nullable public Long getHeight() { return height; }
}
