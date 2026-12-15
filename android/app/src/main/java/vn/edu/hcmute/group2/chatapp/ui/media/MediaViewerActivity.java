package vn.edu.hcmute.group2.chatapp.ui.media;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.gms.tasks.Tasks;
import java.io.InputStream;
import java.util.concurrent.Executors;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** Non-exported, account-bound viewer. Video never auto-plays; one audio player is released on pause. */
public final class MediaViewerActivity extends AppCompatActivity {
    private static final java.util.concurrent.ExecutorService IMAGE_IO=Executors.newFixedThreadPool(2);
    private Uri uri;private MessageType type;private String uid,mime;
    private TextView status;private ImageView image;private VideoView video;private MaterialButton play;
    private MediaPlayer player;private Bitmap bitmap;private boolean resumed;private int videoPosition;
    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        try{uri=getIntent().getData();type=MessageType.valueOf(getIntent().getStringExtra("mediaType"));
            uid=getIntent().getStringExtra("mediaUid");mime=getIntent().getStringExtra("mediaMime");
            if(uri==null||!"content".equals(uri.getScheme())||!(getPackageName()+".media-files").equals(uri.getAuthority()))throw new IllegalArgumentException();
        }catch(RuntimeException e){finish();return;}
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(24,24,24,24);
        TextView title=new TextView(this);title.setText(getIntent().getStringExtra("mediaName"));title.setTextSize(20);
        root.addView(title);status=new TextView(this);root.addView(status);
        MaterialButton close=new MaterialButton(this);close.setText(R.string.media_close);close.setOnClickListener(v->finish());root.addView(close);
        if(type==MessageType.IMAGE){
            image=new ImageView(this);image.setAdjustViewBounds(true);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setContentDescription(getString(R.string.media_image));root.addView(image,new LinearLayout.LayoutParams(-1,0,1));
            Tasks.call(IMAGE_IO,()->{
                BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
                try(InputStream input=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(input,null,bounds);}
                if(bounds.outWidth<=0||bounds.outHeight<=0)throw new IllegalArgumentException();
                BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=1;
                while((long)(bounds.outWidth/options.inSampleSize)*(bounds.outHeight/options.inSampleSize)>1_000_000)options.inSampleSize*=2;
                try(InputStream input=getContentResolver().openInputStream(uri)){Bitmap result=BitmapFactory.decodeStream(input,null,options);
                    if(result==null)throw new IllegalArgumentException();return result;}
            }).addOnCompleteListener(done->{
                if(isFinishing()||isDestroyed()||!sameUser()){if(done.isSuccessful())done.getResult().recycle();return;}
                if(done.isSuccessful()){bitmap=done.getResult();image.setImageBitmap(bitmap);}else status.setText(R.string.media_open_error);
            });
        }else if(type==MessageType.VIDEO){
            video=new VideoView(this);root.addView(video,new LinearLayout.LayoutParams(-1,0,1));
            MediaController controller=new MediaController(this);controller.setAnchorView(video);video.setMediaController(controller);
            video.setOnPreparedListener(mp->{video.seekTo(videoPosition);status.setText(R.string.media_manual_play);});
            video.setOnErrorListener((mp,what,extra)->{status.setText(R.string.media_open_error);return true;});
        }else if(type==MessageType.AUDIO){
            play=new MaterialButton(this);play.setText(R.string.media_play);play.setEnabled(false);root.addView(play);
            play.setOnClickListener(v->{if(player==null)return;if(player.isPlaying()){player.pause();play.setText(R.string.media_play);}
                else{player.start();play.setText(R.string.media_pause);}});
        }else if(type==MessageType.FILE){
            MaterialButton open=new MaterialButton(this);open.setText(R.string.media_external_open);root.addView(open);
            open.setOnClickListener(v->{
                Intent intent=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try{startActivity(intent);}catch(ActivityNotFoundException|SecurityException e){status.setText(R.string.media_no_viewer);}
            });
        }else{finish();return;}
        if(saved!=null)videoPosition=saved.getInt("videoPosition",0);setContentView(root);
    }
    private boolean sameUser(){ChatApplication app=(ChatApplication)getApplication();return uid!=null&&app.auth()!=null
            &&app.auth().getCurrentUser()!=null&&uid.equals(app.auth().getCurrentUser().getUid());}
    @Override protected void onResume(){super.onResume();resumed=true;if(!sameUser()){finish();return;}
        if(video!=null)video.setVideoURI(uri);
        if(type==MessageType.AUDIO&&player==null){
            player=new MediaPlayer();MediaPlayer own=player;
            try{own.setDataSource(this,uri);own.setOnPreparedListener(mp->{if(resumed&&player==mp){play.setEnabled(true);status.setText(R.string.media_manual_play);}});
                own.setOnCompletionListener(mp->play.setText(R.string.media_play));
                own.setOnErrorListener((mp,what,extra)->{status.setText(R.string.media_open_error);return true;});own.prepareAsync();
            }catch(Exception e){own.release();player=null;status.setText(R.string.media_open_error);}
        }
    }
    @Override protected void onPause(){resumed=false;if(player!=null){player.release();player=null;if(play!=null)play.setEnabled(false);}
        if(video!=null){videoPosition=video.getCurrentPosition();video.stopPlayback();}super.onPause();}
    @Override protected void onSaveInstanceState(Bundle out){if(video!=null)videoPosition=video.getCurrentPosition();out.putInt("videoPosition",videoPosition);super.onSaveInstanceState(out);}
    @Override protected void onDestroy(){if(bitmap!=null){image.setImageDrawable(null);bitmap.recycle();bitmap=null;}super.onDestroy();}
}
