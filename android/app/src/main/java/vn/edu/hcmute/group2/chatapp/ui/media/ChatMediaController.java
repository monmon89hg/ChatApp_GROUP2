package vn.edu.hcmute.group2.chatapp.ui.media;

import android.Manifest;
import android.content.Intent;
import vn.edu.hcmute.group2.chatapp.databinding.SheetAttachmentsBinding;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.google.android.gms.tasks.Tasks;
import android.media.MediaRecorder;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import java.io.File;
import java.util.Locale;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentChatBinding;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.domain.MessageMerger;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.domain.model.SendState;
import vn.edu.hcmute.group2.chatapp.domain.repository.MediaStorage;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

/** Registered with the Fragment before creation; no Firebase writes, tokens or long-lived URLs here. */
public final class ChatMediaController {
    private static final ExecutorService IMAGE_IO = Executors.newSingleThreadExecutor();
    private final Fragment owner;
    private final ActivityResultLauncher<String[]> picker;
    private final PhotoTray tray;
    private final ActivityResultLauncher<String> microphone;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private FragmentChatBinding binding;
    private ChatMediaViewModel model;
    private MediaRecorder recorder;
    private InlineMedia inline;
    public InlineMedia inline() { return inline; }
    boolean allowInline() {
        if (recording || binding == null) return false;
        stopPlayback();
        return true;
    }

    private MediaPlayer player;
    private File recorded;
    private String recordUid;
    private boolean recording,opening;
    private int generation;
    private Bitmap preview;
    private int previewGeneration;
    private final Runnable recordingLimit=()->finishRecording(false);
    public ChatMediaController(Fragment owner){
        this.owner=owner;
        tray = new PhotoTray(owner, () -> pick(MessageType.IMAGE));
        picker=owner.registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{
            if (uri == null || model == null || binding == null || !inline.sessionValid()) return;
            tray.close();
            if (model.pickerType() == MessageType.IMAGE) model.preparePhoto(uri);
            else model.prepare(uri, model.pickerType());
        });
        microphone=owner.registerForActivityResult(new ActivityResultContracts.RequestPermission(),granted->{
            if(binding==null)return;if(granted)startRecording();else notice(R.string.common_permission_denied);
        });
    }
    public void attach(FragmentChatBinding binding,String cid){
        this.binding=binding;generation++;
        inline = new InlineMedia((ChatApplication) owner.requireActivity().getApplication(), cid, this);
        binding.mediaThumbnail.setClipToOutline(true);
        hasDraft = false;
        binding.showTools.setOnClickListener(v -> compactComposer(false));
        binding.galleryButton.setOnClickListener(v -> tray.toggle());
        model=new ViewModelProvider(NavHostFragment.findNavController(owner).getBackStackEntry(R.id.chat_detail))
                .get(ChatMediaViewModel.class);model.init(cid);
        tray.attach(binding, model);
        binding.attachButton.setOnClickListener(v -> { tray.close(); choose(); });
        binding.recordButton.setOnClickListener(v -> { tray.close(); if(recording)finishRecording(false);else requestRecording(); });
        binding.audioPreviewButton.setOnClickListener(v -> togglePlayback());
        binding.mediaSendButton.setOnClickListener(v->{stopPlayback();model.enqueue();});
        binding.mediaCancelButton.setOnClickListener(v->{if(recording)finishRecording(true);else model.clear();});
        model.state().observe(owner.getViewLifecycleOwner(),this::render);
    }
    private BottomSheetDialog sheet;
    private boolean hasDraft;

    public void draftChanged(boolean present) {
        if (present == hasDraft) return;
        hasDraft = present;
        compactComposer(present);
    }

    private void compactComposer(boolean compact) {
        // Keep stop, preview and cancel controls reachable during recording and upload.
        if (compact && binding.mediaPreview.getVisibility() == View.VISIBLE) return;
        if (compact == (binding.showTools.getVisibility() == View.VISIBLE)) return;
        if (binding.composer.isLaidOut()) {
            android.transition.TransitionManager.beginDelayedTransition(binding.composer,
                    new android.transition.TransitionSet().addTransition(new android.transition.ChangeBounds())
                            .addTransition(new android.transition.Fade()).setDuration(150));
        }
        binding.showTools.setVisibility(compact ? View.VISIBLE : View.GONE);
        int tools = compact ? View.GONE : View.VISIBLE;
        binding.attachButton.setVisibility(tools);
        binding.galleryButton.setVisibility(tools);
        binding.recordButton.setVisibility(tools);
    }

    private void choose(){
        if(recording||model==null)return;
        ChatMediaViewModel.State state=model.state().getValue();
        if(state!=null&&(state.stage==ChatMediaViewModel.Stage.PREPARING||state.stage==ChatMediaViewModel.Stage.QUEUING))return;
        if (sheet != null) return;
        BottomSheetDialog dialog =
                new BottomSheetDialog(owner.requireContext());
        sheet = dialog;
        SheetAttachmentsBinding choices =
                SheetAttachmentsBinding.inflate(dialog.getLayoutInflater());
        dialog.setContentView(choices.getRoot());
        dialog.setTitle(R.string.media_attach);
        dialog.setOnDismissListener(ignored -> { if (sheet == dialog) sheet = null; });
        choices.pickImage.setOnClickListener(v -> { dialog.dismiss(); tray.toggle(); });
        choices.pickVideo.setOnClickListener(v -> { dialog.dismiss(); pick(MessageType.VIDEO); });
        choices.pickFile.setOnClickListener(v -> { dialog.dismiss(); pick(MessageType.FILE); });
        dialog.show();
    }
    private void pick(MessageType type) {
        if (binding == null || recording || model == null) return;
        model.pickerType(type);
        picker.launch(type == MessageType.IMAGE ? new String[]{"image/jpeg","image/png","image/webp"}
                : type == MessageType.VIDEO ? new String[]{"video/mp4"}
                : new String[]{"application/pdf","text/plain","application/zip","application/x-zip-compressed"});
    }
    private String uid(){ChatApplication app=(ChatApplication)owner.requireActivity().getApplication();
        return app.auth()==null||app.auth().getCurrentUser()==null?null:app.auth().getCurrentUser().getUid();}
    private void requestRecording(){
        if(model==null||uid()==null){notice(R.string.common_sign_in_required);return;}
        ChatMediaViewModel.State state=model.state().getValue();
        if (state != null && state.stage == ChatMediaViewModel.Stage.READY
                && model.selectedType() == MessageType.AUDIO) {
            stopPlayback();
            new MaterialAlertDialogBuilder(owner.requireContext())
                    .setMessage(R.string.media_replace_audio)
                    .setNegativeButton(R.string.media_cancel, null)
                    .setPositiveButton(R.string.media_rerecord, (dialog, which) -> {
                        if (binding == null || model.state().getValue() != state) return;
                        model.clear();
                        requestRecording();
                    }).show();
            return;
        }
        if (state != null && state.stage == ChatMediaViewModel.Stage.ERROR) {
            model.clear();
        } else if(state!=null&&state.stage!=ChatMediaViewModel.Stage.EMPTY){notice(R.string.media_finish_selection);return;}
        if(ContextCompat.checkSelfPermission(owner.requireContext(),Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)startRecording();
        else microphone.launch(Manifest.permission.RECORD_AUDIO);
    }
    @SuppressWarnings("deprecation") private void startRecording(){
        if(binding==null||recording||uid()==null)return;
        if (model.state().getValue().stage != ChatMediaViewModel.Stage.EMPTY) return;
        inline.stop();
        try{
            File dir=new File(owner.requireContext().getCacheDir(),"media-recordings");if(!dir.isDirectory()&&!dir.mkdirs())throw new java.io.IOException();
            recorded=File.createTempFile("record-",".m4a",dir);recordUid=uid();recorder=new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setAudioEncodingBitRate(128000);recorder.setAudioSamplingRate(44100);
            recorder.setOutputFile(recorded.getAbsolutePath());recorder.setMaxDuration((int)MediaInput.AUDIO_MAX_DURATION_MS);
            recorder.setMaxFileSize(MediaInput.AUDIO_LIMIT_BYTES);
            recorder.setOnInfoListener((mp,what,extra)->{if(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED||what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED)finishRecording(false);});
            recorder.setOnErrorListener((mp,what,extra)->finishRecording(true));recorder.prepare();recorder.start();recording=true;
            compactComposer(false);
            AccountUi.action(binding.recordButton, R.drawable.ic_stop, R.string.media_stop);binding.mediaPreview.setVisibility(View.VISIBLE);
            binding.galleryButton.setEnabled(false);
            binding.mediaSendButton.setVisibility(View.GONE);
            binding.recordTimer.setBase(android.os.SystemClock.elapsedRealtime());
            binding.recordTimer.setVisibility(View.VISIBLE);
            binding.recordTimer.start();
            binding.mediaPreviewText.setText(R.string.media_recording);binding.mediaSendButton.setEnabled(false);
            binding.mediaCancelButton.setEnabled(true);binding.attachButton.setEnabled(false);
            handler.postDelayed(recordingLimit,MediaInput.AUDIO_MAX_DURATION_MS);
        }catch(Exception e){
            releaseRecorder();
            if(recorded!=null)recorded.delete();
            recorded=null;
            recording=false;
            notice(R.string.media_record_error);
            render(model.state().getValue());
        }
    }
    private void finishRecording(boolean cancel){
        if(!recording)return;recording=false;handler.removeCallbacks(recordingLimit);
        File source=recorded;boolean valid=!cancel&&recordUid!=null&&owner.isAdded()&&recordUid.equals(uid());
        try{if(recorder!=null)recorder.stop();}catch(RuntimeException e){valid=false;}finally{releaseRecorder();recorded=null;}
        if(binding!=null){
            binding.recordTimer.stop();
            binding.recordTimer.setVisibility(View.GONE);
        }
        if(valid&&source!=null&&source.length()>0&&model!=null)model.prepareRecording(source);
        else {
            if(source!=null)source.delete();
            if(model!=null)model.clear();
            if(binding!=null)notice(cancel ? R.string.media_record_cancelled : R.string.media_record_error);
        }
    }
    private void releaseRecorder(){if(recorder!=null){recorder.release();recorder=null;}}
    private void clearPreview(){previewGeneration++;if(binding!=null){binding.mediaThumbnail.setImageDrawable(null);binding.mediaThumbnail.setVisibility(View.GONE);}if(preview!=null){preview.recycle();preview=null;}}
    private void render(ChatMediaViewModel.State state){
        if(binding==null||state==null)return;
        if(recording){if(recordUid!=null&&!recordUid.equals(uid()))finishRecording(true);return;}
        stopPlayback();
        if (state.stage != ChatMediaViewModel.Stage.EMPTY) compactComposer(false);
        boolean audio = state.stage == ChatMediaViewModel.Stage.READY && model.selectedType() == MessageType.AUDIO;
        binding.audioPreviewButton.setVisibility(audio ? View.VISIBLE : View.GONE);
        binding.recordTimer.stop();
        binding.recordTimer.setVisibility(View.GONE);
        boolean busy=state.stage==ChatMediaViewModel.Stage.PREPARING||state.stage==ChatMediaViewModel.Stage.QUEUING;
        binding.attachButton.setEnabled(!busy && state.stage != ChatMediaViewModel.Stage.READY);
        binding.galleryButton.setEnabled(!busy && state.stage != ChatMediaViewModel.Stage.READY);
        binding.mediaSendButton.setVisibility(View.VISIBLE);
        binding.recordButton.setEnabled(!busy && (audio || state.stage != ChatMediaViewModel.Stage.READY));
        AccountUi.action(binding.recordButton, audio ? R.drawable.ic_retry : R.drawable.ic_mic,
                audio ? R.string.media_rerecord : R.string.media_record);
        binding.mediaPreview.setVisibility(state.stage==ChatMediaViewModel.Stage.EMPTY||state.stage==ChatMediaViewModel.Stage.QUEUED?View.GONE:View.VISIBLE);
        binding.mediaSendButton.setEnabled(state.stage==ChatMediaViewModel.Stage.READY);
        binding.mediaCancelButton.setEnabled(state.stage!=ChatMediaViewModel.Stage.QUEUING);
        clearPreview();
        if(state.stage==ChatMediaViewModel.Stage.PREPARING)binding.mediaPreviewText.setText(R.string.media_preparing);
        else if(state.stage==ChatMediaViewModel.Stage.QUEUING)binding.mediaPreviewText.setText(R.string.media_queueing);
        else if(state.path!=null){
            File file = new File(state.path);
            String size = String.format(Locale.getDefault(),"%.1f",file.length()/1024.0);
            binding.mediaPreviewText.setText(audio ? owner.getString(R.string.media_audio_ready, size)
                    : owner.getString(R.string.media_preview, file.getName(), size));
            boolean video = model.selectedType() == MessageType.VIDEO;
            if(model.selectedType()==MessageType.IMAGE || video){
                binding.mediaThumbnail.setContentDescription(owner.getString(
                        video ? R.string.media_video : R.string.media_image));
                final int token=previewGeneration;
                final String actor=uid();
                Tasks.call(IMAGE_IO,()->video ? MediaImages.videoPoster(file) : MediaImages.decode(file,65536)).addOnCompleteListener(done->{
                    if(binding==null||token!=previewGeneration||!owner.isAdded()||!java.util.Objects.equals(actor,uid())){
                        if(done.isSuccessful() && done.getResult()!=null)done.getResult().recycle();return;}
                    if(done.isSuccessful() && done.getResult()!=null){preview=done.getResult();binding.mediaThumbnail.setImageBitmap(preview);
                        binding.mediaThumbnail.setVisibility(View.VISIBLE);}
                });
            }
        }else if(state.stage==ChatMediaViewModel.Stage.ERROR)binding.mediaPreviewText.setText(state.error);
        if(state.error!=0)notice(state.error);
        if(state.stage==ChatMediaViewModel.Stage.QUEUED){model.clear();}
    }
    public void open(MessageMerger.DisplayMessage message){
        if(binding==null||opening||message.getType()==MessageType.TEXT||message.getAttachment()==null||message.getSendState()!=SendState.SENT)return;
        ChatApplication app=(ChatApplication)owner.requireActivity().getApplication();MediaStorage storage=app.mediaStorage();
        final String actor=uid();if(storage==null||actor==null){notice(R.string.media_unavailable);return;}
        int token=generation;opening=true;notice(R.string.media_loading);
        storage.download(message.getConversationId(),message.getId()).continueWithTask(done->{
            if(!done.isSuccessful())throw done.getException();
            return MediaDownload.fetch(app,done.getResult(),actor,message.getConversationId(),message.getId(),
                    message.getSenderId(),message.getType(),message.getAttachment());
        }).addOnCompleteListener(done->{
            opening=false;if(binding==null||token!=generation||!actor.equals(uid()))return;
            if(!done.isSuccessful()){notice(AccountUi.errorText(done.getException()));return;}
            showFile(message, done.getResult());
        });
    }

    void showFile(MessageMerger.DisplayMessage message, File file) {
        if (binding == null || message.getAttachment() == null || uid() == null || !inline.sessionValid()) return;
        inline.stop();
        stopPlayback();
        try {
            Uri uri = FileProvider.getUriForFile(owner.requireContext(),
                    owner.requireContext().getPackageName() + ".media-files", file);
            Intent intent = new Intent(owner.requireContext(), MediaViewerActivity.class).setData(uri)
                    .putExtra("mediaUid", uid()).putExtra("mediaType", message.getType().name())
                    .putExtra("mediaName", message.getAttachment().getFileName())
                    .putExtra("mediaMime", message.getAttachment().getMimeType());
            owner.startActivity(intent);
        } catch (RuntimeException e) {
            notice(R.string.media_open_error);
        }
    }
    private void notice(int resource){if(binding!=null&&resource!=0)Snackbar.make(binding.getRoot(),resource,Snackbar.LENGTH_LONG).show();}
    private void togglePlayback() {
        if (player != null) {
            stopPlayback();
            return;
        }
        ChatMediaViewModel.State state = model.state().getValue();
        if (state == null || state.stage != ChatMediaViewModel.Stage.READY
                || model.selectedType() != MessageType.AUDIO || state.path == null || uid() == null) return;
        String actor = uid();
        inline.stop();
        try {
            player = new MediaPlayer();
            player.setDataSource(state.path);
            player.setOnPreparedListener(mp -> {
                if (mp != player) return;
                if (binding == null || !actor.equals(uid()) || state != model.state().getValue()) {
                    stopPlayback();
                    return;
                }
                mp.start();
            });
            player.setOnCompletionListener(mp -> { if (mp == player) stopPlayback(); });
            player.setOnErrorListener((mp, what, extra) -> {
                if (mp == player) {
                    stopPlayback();
                    notice(R.string.media_open_error);
                }
                return true;
            });
            player.prepareAsync();
            AccountUi.action(binding.audioPreviewButton, R.drawable.ic_stop, R.string.media_stop);
        } catch (java.io.IOException | RuntimeException e) {
            stopPlayback();
            notice(R.string.media_open_error);
        }
    }

    private void stopPlayback() {
        if (player != null) {
            player.release();
            player = null;
        }
        if (binding != null) AccountUi.action(binding.audioPreviewButton, R.drawable.ic_play, R.string.media_listen);
    }

    public void stop(){
        if (inline != null) inline.stop();
        stopPlayback();
        // Finish to a private draft on rotation. Leaving the chat or backgrounding cancels capture.
        boolean rotating = owner.getActivity() != null && owner.getActivity().isChangingConfigurations();
        finishRecording(!rotating);
        handler.removeCallbacks(recordingLimit);
    }
    public void detach() {
        tray.detach();
        if (sheet != null) { sheet.dismiss(); sheet = null; }
        stop();
        if (inline != null) inline.close();
        inline = null;
        generation++;
        clearPreview();
        binding = null;
        opening = false;
    }
}
