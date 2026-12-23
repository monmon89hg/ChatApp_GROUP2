package vn.edu.hcmute.group2.chatapp.ui.media;

import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.util.LruCache;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.data.media.MediaFiles;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.domain.MessageMerger.DisplayMessage;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.domain.repository.MediaStorage;

/** A screen-scoped cache. Only the outbox owns local selections, including failed sends. */
final class InlineMediaLoader {
    private static final ExecutorService IO = Executors.newFixedThreadPool(2);
    private final ChatApplication app;
    private final String uid;
    private final String conversation;
    private final Map<String, Task<Preview>> running = new HashMap<>();
    private volatile boolean closed;

    static final class Preview {
        final File file;
        final Bitmap poster;
        final long duration;
        private Task<float[]> envelope;

        Task<float[]> samples() {
            if (envelope == null) {
                envelope = Tasks.call(VoiceEnvelope.WORKER, () -> VoiceEnvelope.read(file, duration));
            }
            return envelope;
        }
        final boolean pending;
        final int sizeKiB;

        Preview(File file, Bitmap poster, long duration, boolean pending) {
            this.file = file;
            this.poster = poster;
            this.duration = duration;
            this.pending = pending;
            // Compute once on the IO thread. A cache file can disappear while its row is visible.
            long bytes = poster == null ? 0 : poster.getAllocationByteCount();
            if (!pending && file != null) bytes += file.length();
            sizeKiB = Math.max(4096, (int) (bytes / 1024));
        }

        void discard() {
            if (!pending && file != null) IO.execute(file::delete);
        }
    }

    private final LruCache<String, Preview> cache = new LruCache<String, Preview>(48 * 1024) {
        @Override protected int sizeOf(String key, Preview entry) {
            return entry.sizeKiB;
        }

        @Override protected void entryRemoved(boolean evicted, String key, Preview old, Preview next) {
            old.discard();
        }
    };

    InlineMediaLoader(ChatApplication app, String conversation) {
        this.app = app;
        this.conversation = conversation;
        this.uid = currentUid();
    }

    private String currentUid() {
        if (app.auth() == null) return null;
        com.google.firebase.auth.FirebaseUser user = app.auth().getCurrentUser();
        return user == null ? null : user.getUid();
    }

    boolean valid() {
        return !closed && uid != null && uid.equals(currentUid());
    }

    private String key(DisplayMessage msg) {
        return msg.getSenderId() + "/" + msg.getId() + "/" + msg.getType()
                + (msg.isPending() ? "/local" : "/server");
    }

    Task<Preview> load(DisplayMessage msg, boolean full) {
        if (!valid() || !conversation.equals(msg.getConversationId())
                || !MediaInput.validIds(conversation, msg.getId(), msg.getSenderId())
                || (msg.isPending() && !uid.equals(msg.getSenderId()))
                || (!msg.isPending() && !MediaInput.validAttachment(conversation, msg.getId(),
                        msg.getSenderId(), msg.getType(), msg.getAttachment()))) {
            return Tasks.forException(new IOException());
        }
        String key = key(msg);
        Preview hit = cache.get(key);
        if (hit != null && hit.file != null && hit.file.isFile()) return Tasks.forResult(hit);
        if (!full && !msg.isPending()) {
            if (app.chatRepository() == null) return Tasks.forException(new IOException());
            // Optional small side document. Old messages still open on explicit tap.
            String previewKey = key + "/preview";
            Preview thumbnail = cache.get(previewKey);
            if (thumbnail != null) return Tasks.forResult(thumbnail);
            if (running.containsKey(previewKey)) return running.get(previewKey);
            Long duration = msg.getAttachment().getDurationMs();
            Task<Preview> lightweight = app.chatRepository().mediaPreview(uid, conversation,
                    msg.getId(), msg.getType()).continueWith(IO, task -> {
                MediaPreview decoded = null;
                if (task.isSuccessful()) {
                    try { decoded = MediaPreview.decode(task.getResult(), msg.getType()); }
                    catch (IOException ignored) { /* display a placeholder */ }
                }
                Preview entry = new Preview(null, decoded == null ? null : decoded.frame,
                        duration == null ? 0 : duration, false);
                entry.envelope = Tasks.forResult(decoded != null && decoded.peaks != null
                        ? decoded.peaks : new float[44]);
                return entry;
            });
            running.put(previewKey, lightweight);
            lightweight.addOnCompleteListener(done -> {
                running.remove(previewKey);
                if (valid() && done.isSuccessful() && (done.getResult().poster != null
                        || msg.getType() == MessageType.AUDIO)) cache.put(previewKey, done.getResult());
            });
            return lightweight;
        }
        if (running.containsKey(key)) return running.get(key);
        Task<File> source;
        if (msg.isPending()) {
            source = Tasks.call(IO, () -> MediaFiles.ownedFile(app, msg.getLocalFilePath(),
                    uid, conversation, msg.getId()));
        } else {
            MediaStorage storage = app.mediaStorage();
            if (storage == null) return Tasks.forException(new IOException());
            source = storage.download(conversation, msg.getId()).onSuccessTask(url -> {
                if (!valid()) return Tasks.forException(new IOException());
                return MediaDownload.fetch(app, url, uid, conversation, msg.getId(),
                        msg.getSenderId(), msg.getType(), msg.getAttachment());
            });
        }
        Task<Preview> result = source.onSuccessTask(IO, file -> {
            try {
                if (!valid()) throw new IOException();
                Bitmap bitmap = null;
                Long duration = msg.getAttachment() == null ? null : msg.getAttachment().getDurationMs();
                if (msg.getType() == MessageType.IMAGE) {
                    bitmap = MediaImages.decode(file, 400_000);
                } else {
                    if (duration == null) duration = duration(file);
                    if (msg.getType() == MessageType.VIDEO) {
                        try {
                            bitmap = MediaImages.videoPoster(file);
                        } catch (IOException | RuntimeException ignored) {
                            // A missing keyframe should not disable playback.
                        }
                    }
                }
                return Tasks.forResult(new Preview(file, bitmap,
                        duration == null ? 0 : duration, msg.isPending()));
            } catch (IOException | RuntimeException e) {
                if (!msg.isPending()) file.delete();
                throw e;
            }
        });
        running.put(key, result);
        result.addOnCompleteListener(task -> {
            running.remove(key);
            if (!task.isSuccessful()) return;
            if (valid()) cache.put(key, task.getResult());
            else task.getResult().discard();
        });
        return result;
    }

    private static long duration(File file) throws IOException {
        MediaMetadataRetriever metadata = new MediaMetadataRetriever();
        try {
            metadata.setDataSource(file.getAbsolutePath());
            return Long.parseLong(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
        } finally {
            metadata.release();
        }
    }

    void close() {
        closed = true;
        cache.evictAll();
    }
}
