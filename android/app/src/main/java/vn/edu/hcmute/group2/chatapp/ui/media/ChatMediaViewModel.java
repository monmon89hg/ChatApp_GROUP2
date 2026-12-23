package vn.edu.hcmute.group2.chatapp.ui.media;

import android.app.Application;
import android.net.Uri;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import com.google.firebase.auth.FirebaseAuth;
import java.io.File;
import java.util.Objects;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.data.media.MediaFiles;
import vn.edu.hcmute.group2.chatapp.domain.ChatInput;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

/** Small selection checkpoint; Room owns accepted sends, never a Fragment or a picker URI. */
public final class ChatMediaViewModel extends AndroidViewModel {
    public enum Stage { EMPTY, PREPARING, READY, QUEUING, QUEUED, ERROR }
    public static final class State {
        public final Stage stage;
        public final String path;
        public final int error;
        State(Stage stage, String path, int error) { this.stage=stage; this.path=path; this.error=error; }
    }
    private final SavedStateHandle saved;
    private final ChatApplication app;
    private final FirebaseAuth.AuthStateListener sessionListener;
    private final MutableLiveData<State> state=new MutableLiveData<>(new State(Stage.EMPTY,null,0));
    private String uid,cid,mid,path;
    private MessageType type;
    private int generation;
    public ChatMediaViewModel(Application application, SavedStateHandle saved) {
        super(application); this.saved=saved; app=(ChatApplication)application;
        sessionListener=auth -> { if(uid!=null && !Objects.equals(uid,currentUid())) clear(); };
        if(app.auth()!=null) app.auth().addAuthStateListener(sessionListener);
    }
    public LiveData<State> state(){return state;}
    public MessageType selectedType(){return type;}
    public void pickerType(MessageType value){saved.set("mediaPickerType",value.name());}
    public MessageType pickerType(){String value=saved.get("mediaPickerType");try{return MessageType.valueOf(value);}catch(RuntimeException e){return MessageType.FILE;}}
    public void init(String conversationId){
        if(Objects.equals(cid,conversationId)&&Objects.equals(uid,currentUid())) return;
        discardCopy();
        generation++; uid=currentUid(); cid=conversationId; mid=null; path=null; type=null;
        String owner=saved.get("mediaOwner"), oldCid=saved.get("mediaCid"), oldPath=saved.get("mediaPath");
        if(uid!=null&&uid.equals(owner)&&cid.equals(oldCid)&&oldPath!=null&&new File(oldPath).isFile()) {
            try {type=MessageType.valueOf(saved.get("mediaType"));mid=saved.get("mediaMid");
                if(!ChatInput.isValidUuidV4(mid)) throw new IllegalArgumentException();
                path=oldPath;publish(Stage.READY,0);return;
            }catch(RuntimeException ignored){ }
        }
        clear();
    }
    private String currentUid(){return app.auth()==null||app.auth().getCurrentUser()==null?null:app.auth().getCurrentUser().getUid();}
    private void save(){saved.set("mediaOwner",uid);saved.set("mediaCid",cid);saved.set("mediaPath",path);
        saved.set("mediaMid",mid);saved.set("mediaType",type==null?null:type.name());}
    private void publish(Stage stage,int error){save();state.setValue(new State(stage,path,error));}
    boolean hd() { return Boolean.TRUE.equals(saved.get("imageHd")); }
    void setHd(boolean enabled) { saved.set("imageHd", enabled); }
    boolean trayOpen() { return Boolean.TRUE.equals(saved.get("trayOpen")); }
    void setTrayOpen(boolean open) { saved.set("trayOpen", open); }
    void preparePhoto(Uri source) {
        prepare(source, MessageType.IMAGE, null, !hd());
    }

    public void prepare(Uri source,MessageType selectedType){
        prepare(source, selectedType, null, false);
    }

    // Only the recorder creates these files. A picked document always goes through prepare(Uri,...).
    void prepareRecording(File recording) {
        prepare(Uri.fromFile(recording), MessageType.AUDIO, recording, false);
    }

    private void prepare(Uri source, MessageType selectedType, File recording, boolean optimize) {
        State current=state.getValue();
        if(current!=null&&(current.stage==Stage.PREPARING||current.stage==Stage.QUEUING)){
            if (recording != null) recording.delete();
            return;
        }
        if(uid==null||!uid.equals(currentUid())){
            if (recording != null) recording.delete();
            publish(Stage.ERROR,R.string.common_sign_in_required);
            return;
        }
        discardCopy();
        int token=++generation;final String actor=uid,conversation=cid;
        mid=ChatInput.newMessageId();path=null;type=selectedType;final String id=mid;
        publish(Stage.PREPARING,0);
        MediaFiles.prepare(getApplication(),source,selectedType,actor,conversation,id,optimize).addOnCompleteListener(done->{
            if (recording != null) recording.delete();
            if(token!=generation||!actor.equals(currentUid())||!conversation.equals(cid)){
                if (done.isSuccessful() && app.outbox() != null) {
                    app.outbox().discardSelection(actor, conversation, id, done.getResult());
                }
                return;
            }
            if(done.isSuccessful()){path=done.getResult();publish(Stage.READY,0);}
            else if (done.getException() instanceof MediaFiles.PhotoTooLarge) publish(Stage.ERROR, R.string.tray_too_large);
            else {
                Exception e = done.getException();
                int error = AccountUi.errorText(e);
                if (e != null && e.getCause() instanceof MediaFiles.TooLarge) error = R.string.tv4_too_large;
                else if (error == R.string.common_invalid_input) error = R.string.tv4_invalid;
                publish(Stage.ERROR, error);
            }
        });
    }
    public void enqueue(){
        if(state.getValue()==null||state.getValue().stage!=Stage.READY)return;
        if(uid==null||!uid.equals(currentUid())||app.outbox()==null){publish(Stage.ERROR,R.string.common_sign_in_required);return;}
        if (path == null || !new File(path).isFile()) {
            publish(Stage.ERROR, R.string.tv4_missing);
            return;
        }
        int token=generation;final String actor=uid;publish(Stage.QUEUING,0);
        app.outbox().enqueueMedia(uid,cid,mid,type,path).addOnCompleteListener(done->{
            if(token!=generation||!actor.equals(currentUid()))return;
            if(done.isSuccessful()){path=null;mid=null;type=null;publish(Stage.QUEUED,0);}
            else publish(Stage.READY,AccountUi.errorText(done.getException()));
        });
    }
    private void discardCopy() {
        if (path != null && app.outbox() != null) app.outbox().discardSelection(uid, cid, mid, path);
    }

    public void clear() {
        generation++;
        discardCopy();
        path = null;
        mid = null;
        type = null;
        publish(Stage.EMPTY, 0);
    }

    @Override protected void onCleared() {
        generation++;
        discardCopy();
        if (app.auth() != null) app.auth().removeAuthStateListener(sessionListener);
        super.onCleared();
    }
}
