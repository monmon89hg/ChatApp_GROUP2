package vn.edu.hcmute.group2.chatapp.ui.media;

import android.content.Context;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import java.io.*;
import java.net.URI;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.domain.model.*;

/** Downloads a validated short-lived capability to account-scoped private cache, without a Bearer header. */
public final class MediaDownload {
    private static final ExecutorService IO=Executors.newFixedThreadPool(2);
    private static final ScheduledExecutorService DEADLINE=Executors.newSingleThreadScheduledExecutor();
    private MediaDownload(){}
    public static boolean validUrl(String value,String cid,String mid,String sender) {
        try {
            URI url=URI.create(value);
            String expected="/storage/v1/object/sign/chat-media/"+MediaInput.objectPath(cid,mid,sender);
            if(!"https".equals(url.getScheme())||!"noqbhunqqfjoqfoztitj.supabase.co".equals(url.getRawAuthority())
                    ||!expected.equals(url.getRawPath())||url.getRawFragment()!=null||url.getRawQuery()==null)return false;
            int tokens=0;for(String part:url.getRawQuery().split("&",-1))if(part.startsWith("token=")){
                if(part.length()==6)return false;tokens++;
            }return tokens==1;
        }catch(RuntimeException e){return false;}
    }
    public static Task<File> fetch(Context context,String url,String uid,String cid,String mid,
                                   String sender,MessageType type,Attachment attachment) {
        Context appContext=context.getApplicationContext();
        return Tasks.call(IO,()->{
            if(!MediaInput.validAttachment(cid,mid,sender,type,attachment)||!validUrl(url,cid,mid,sender))throw invalid();
            ChatApplication app=(ChatApplication)appContext;check(app,uid);
            File folder=new File(new File(new File(appContext.getCacheDir(),"media-viewer"),uid),mid);
            if(!folder.isDirectory()&&!folder.mkdirs())throw new AppException(ErrorCode.NETWORK);
            File temporary=File.createTempFile("download-",".part",folder);
            HttpsURLConnection connection=(HttpsURLConnection)URI.create(url).toURL().openConnection();
            ScheduledFuture<?> deadline=DEADLINE.schedule(connection::disconnect,60,TimeUnit.SECONDS);
            try {
                connection.setInstanceFollowRedirects(false);connection.setUseCaches(false);
                connection.setConnectTimeout(10_000);connection.setReadTimeout(20_000);
                int status=connection.getResponseCode();
                if(status==401||status==403)throw new AppException(ErrorCode.PERMISSION_DENIED);
                if(status==404)throw new AppException(ErrorCode.NOT_FOUND);
                if(status!=200)throw new AppException(ErrorCode.NETWORK);
                if(connection.getContentLengthLong()>attachment.getSizeBytes())throw invalid();
                long total=0;byte[] buffer=new byte[8192];
                try(InputStream in=connection.getInputStream();FileOutputStream out=new FileOutputStream(temporary)){
                    int n;while((n=in.read(buffer))!=-1){check(app,uid);total+=n;
                        if(total>attachment.getSizeBytes())throw invalid();out.write(buffer,0,n);
                    }out.getFD().sync();
                }
                check(app,uid);if(total!=attachment.getSizeBytes())throw invalid();
                // Unique cache name, never replace an already granted file URI.
                File target=new File(folder,java.util.UUID.randomUUID()+"-"+attachment.getFileName());
                if(!temporary.renameTo(target))throw new AppException(ErrorCode.NETWORK);
                return target;
            }catch(IOException e){throw new AppException(ErrorCode.NETWORK);}
            finally {deadline.cancel(false);connection.disconnect();if(temporary.exists())temporary.delete();}
        });
    }
    private static void check(ChatApplication app,String uid)throws AppException{
        if(uid==null||app.auth()==null||app.auth().getCurrentUser()==null||!uid.equals(app.auth().getCurrentUser().getUid()))
            throw new AppException(ErrorCode.UNAUTHENTICATED);
    }
    private static AppException invalid(){return new AppException(ErrorCode.VALIDATION);}
}
