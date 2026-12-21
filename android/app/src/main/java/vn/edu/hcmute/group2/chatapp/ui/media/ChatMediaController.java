package vn.edu.hcmute.group2.chatapp.ui.media;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.google.android.gms.tasks.Tasks;
import android.media.MediaRecorder;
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
    private final ActivityResultLauncher<String> microphone;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private FragmentChatBinding binding;
    private ChatMediaViewModel model;
    private MediaRecorder recorder;
    private File recorded;
    private String recordUid;
    private boolean recording,opening;
    private int generation;
    private Bitmap preview;
    private int previewGeneration;
    private final Runnable recordingLimit=()->finishRecording(false);
    public ChatMediaController(Fragment owner){
        this.owner=owner;
        picker=owner.registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{
            if(uri==null||model==null)return;
            try{owner.requireContext().getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
            catch(SecurityException ignored){ }
            model.prepare(uri,model.pickerType());
        });
        microphone=owner.registerForActivityResult(new ActivityResultContracts.RequestPermission(),granted->{
            if(binding==null)return;if(granted)startRecording();else notice(R.string.common_permission_denied);
        });
    }
    public void attach(FragmentChatBinding binding,String cid){
        this.binding=binding;generation++;
        model=new ViewModelProvider(NavHostFragment.findNavController(owner).getBackStackEntry(R.id.chat_detail))
                .get(ChatMediaViewModel.class);model.init(cid);
        binding.attachButton.setOnClickListener(v->choose());
        binding.recordButton.setOnClickListener(v->{if(recording)finishRecording(false);else requestRecording();});
        binding.mediaSendButton.setOnClickListener(v->model.enqueue());
        binding.mediaCancelButton.setOnClickListener(v->{if(recording)finishRecording(true);else model.clear();});
        model.state().observe(owner.getViewLifecycleOwner(),this::render);
    }
    private void choose(){
        if(recording||model==null)return;
        ChatMediaViewModel.State state=model.state().getValue();
        if(state!=null&&(state.stage==ChatMediaViewModel.Stage.PREPARING||state.stage==ChatMediaViewModel.Stage.QUEUING))return;
        new MaterialAlertDialogBuilder(owner.requireContext()).setTitle(R.string.media_attach)
                .setItems(new String[]{owner.getString(R.string.media_image),owner.getString(R.string.media_video),owner.getString(R.string.media_file)},(dialog,which)->{
                    if(binding==null)return;
                    MessageType type=which==0?MessageType.IMAGE:which==1?MessageType.VIDEO:MessageType.FILE;
                    model.pickerType(type);
                    picker.launch(type==MessageType.IMAGE?new String[]{"image/jpeg","image/png","image/webp"}:
                            type==MessageType.VIDEO?new String[]{"video/mp4"}:new String[]{"application/pdf","text/plain","application/zip","application/x-zip-compressed"});
                }).setNegativeButton(R.string.media_cancel,null).show();
    }
    private String uid(){ChatApplication app=(ChatApplication)owner.requireActivity().getApplication();
        return app.auth()==null||app.auth().getCurrentUser()==null?null:app.auth().getCurrentUser().getUid();}
    private void requestRecording(){
        if(model==null||uid()==null){notice(R.string.common_sign_in_required);return;}
        ChatMediaViewModel.State state=model.state().getValue();
        if(state!=null&&state.stage!=ChatMediaViewModel.Stage.EMPTY){notice(R.string.media_finish_selection);return;}
        if(ContextCompat.checkSelfPermission(owner.requireContext(),Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)startRecording();
        else microphone.launch(Manifest.permission.RECORD_AUDIO);
    }
    @SuppressWarnings("deprecation") private void startRecording(){
        if(binding==null||recording||uid()==null)return;
        try{
            File dir=new File(owner.requireContext().getCacheDir(),"media-recordings");if(!dir.isDirectory()&&!dir.mkdirs())throw new java.io.IOException();
            recorded=File.createTempFile("record-",".m4a",dir);recordUid=uid();recorder=new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setAudioEncodingBitRate(128000);recorder.setAudioSamplingRate(44100);
            recorder.setOutputFile(recorded.getAbsolutePath());recorder.setMaxDuration((int)MediaInput.AUDIO_MAX_DURATION_MS);
            recorder.setMaxFileSize(MediaInput.AUDIO_LIMIT_BYTES);
            recorder.setOnInfoListener((mp,what,extra)->{if(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED||what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED)finishRecording(false);});
            recorder.setOnErrorListener((mp,what,extra)->finishRecording(true));recorder.prepare();recorder.start();recording=true;
            renderRecordButton(true);binding.mediaPreview.setVisibility(View.VISIBLE);
            binding.mediaPreviewText.setText(R.string.media_recording);binding.mediaSendButton.setEnabled(false);
            binding.mediaCancelButton.setEnabled(true);binding.attachButton.setEnabled(false);
            handler.postDelayed(recordingLimit,MediaInput.AUDIO_MAX_DURATION_MS);
        }catch(Exception e){releaseRecorder();recording=false;notice(R.string.media_record_error);render(model.state().getValue());}
    }
    private void finishRecording(boolean cancel){
        if(!recording)return;recording=false;handler.removeCallbacks(recordingLimit);
        File source=recorded;boolean valid=!cancel&&recordUid!=null&&owner.isAdded()&&recordUid.equals(uid());
        try{if(recorder!=null)recorder.stop();}catch(RuntimeException e){valid=false;}finally{releaseRecorder();recorded=null;}
        if(binding!=null){renderRecordButton(false);binding.attachButton.setEnabled(true);}
        if(valid&&source!=null&&source.length()>0&&model!=null)model.prepare(Uri.fromFile(source),MessageType.AUDIO);
        else {if(model!=null)model.clear();if(binding!=null)notice(R.string.media_record_cancelled);}
    }
    private void renderRecordButton(boolean active){
        if(binding!=null)RecordingButtonUi.render(binding.recordButton,active);
    }
    private void releaseRecorder(){if(recorder!=null){recorder.release();recorder=null;}}
    private void clearPreview(){previewGeneration++;if(binding!=null){binding.mediaThumbnail.setImageDrawable(null);binding.mediaThumbnail.setVisibility(View.GONE);}if(preview!=null){preview.recycle();preview=null;}}
    private void render(ChatMediaViewModel.State state){
        if(binding==null||state==null)return;
        if(recording){if(recordUid!=null&&!recordUid.equals(uid()))finishRecording(true);return;}
        boolean busy=state.stage==ChatMediaViewModel.Stage.PREPARING||state.stage==ChatMediaViewModel.Stage.QUEUING;
        binding.attachButton.setEnabled(!busy);binding.recordButton.setEnabled(!busy);renderRecordButton(false);
        binding.mediaPreview.setVisibility(state.stage==ChatMediaViewModel.Stage.EMPTY||state.stage==ChatMediaViewModel.Stage.QUEUED?View.GONE:View.VISIBLE);
        binding.mediaSendButton.setEnabled(state.stage==ChatMediaViewModel.Stage.READY);
        binding.mediaCancelButton.setEnabled(state.stage!=ChatMediaViewModel.Stage.QUEUING);
        clearPreview();
        if(state.stage==ChatMediaViewModel.Stage.PREPARING)binding.mediaPreviewText.setText(R.string.media_preparing);
        else if(state.stage==ChatMediaViewModel.Stage.QUEUING)binding.mediaPreviewText.setText(R.string.media_queueing);
        else if(state.path!=null){File file=new File(state.path);binding.mediaPreviewText.setText(owner.getString(R.string.media_preview,
                file.getName(),String.format(Locale.getDefault(),"%.1f",file.length()/1024.0)));
            if(model.selectedType()==MessageType.IMAGE){
                final int token=previewGeneration;
                final String actor=uid();
                Tasks.call(IMAGE_IO,()->MediaImages.decode(file,262144)).addOnCompleteListener(done->{
                    if(binding==null||token!=previewGeneration||!owner.isAdded()||!java.util.Objects.equals(actor,uid())){
                        if(done.isSuccessful())done.getResult().recycle();return;}
                    if(done.isSuccessful()){preview=done.getResult();binding.mediaThumbnail.setImageBitmap(preview);
                        binding.mediaThumbnail.setVisibility(View.VISIBLE);}
                });
            }
        }else if(state.stage==ChatMediaViewModel.Stage.ERROR)binding.mediaPreviewText.setText(state.error);
        if(state.error!=0)notice(state.error);
        if(state.stage==ChatMediaViewModel.Stage.QUEUED){notice(R.string.media_queued);model.clear();}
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
            try{Uri uri=FileProvider.getUriForFile(owner.requireContext(),owner.requireContext().getPackageName()+".media-files",done.getResult());
                Intent intent=new Intent(owner.requireContext(),MediaViewerActivity.class).setData(uri)
                        .putExtra("mediaUid",actor).putExtra("mediaType",message.getType().name())
                        .putExtra("mediaName",message.getAttachment().getFileName()).putExtra("mediaMime",message.getAttachment().getMimeType());
                owner.startActivity(intent);
            }catch(RuntimeException e){notice(R.string.media_open_error);}
        });
    }
    private void notice(int resource){if(binding!=null&&resource!=0)Snackbar.make(binding.getRoot(),resource,Snackbar.LENGTH_LONG).show();}
    public void stop(){finishRecording(true);handler.removeCallbacks(recordingLimit);}
    public void detach(){stop();generation++;clearPreview();binding=null;opening=false;}
}
