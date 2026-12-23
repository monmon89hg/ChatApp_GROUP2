package vn.edu.hcmute.group2.chatapp.data.local;

import static org.junit.Assert.*;
import android.content.Context;
import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.domain.model.*;
import vn.edu.hcmute.group2.chatapp.domain.repository.*;

/** Deterministic fault injection, NOT real Wi-Fi/cloud failure. Own in-memory DB and fake adapters. */
@RunWith(AndroidJUnit4.class)
public final class OutboxNetworkRecoveryTest {
    @Test public void interruptedUploadKeepsFileAndIdAndConnectivityRetrySendsOnce() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        ChatDatabase db=Room.inMemoryDatabaseBuilder(context,ChatDatabase.class).allowMainThreadQueries().build();
        PendingMessageDao dao=db.pendingMessageDao();String cid="group_"+UUID.randomUUID(),mid=UUID.randomUUID().toString();
        File source=File.createTempFile("tv4-retry-",".txt",context.getCacheDir());
        byte[] bytes="TV4 synthetic network recovery fixture. No personal data.\n".getBytes(StandardCharsets.UTF_8);
        Files.write(source.toPath(),bytes);
        Attachment confirmed=new Attachment("SUPABASE","chat-media",MediaInput.objectPath(cid,mid,"alice"),
                "retry.txt","text/plain",bytes.length,null,null,null);
        AtomicInteger uploads=new AtomicInteger(),sends=new AtomicInteger(),partialBytes=new AtomicInteger();
        AtomicBoolean metadataPersisted=new AtomicBoolean();List<String> attempts=new ArrayList<>();
        MediaStorage storage=new MediaStorage(){
            @Override public Task<Attachment> upload(String conversation,String message,MessageType type,String path){
                synchronized(attempts){attempts.add(conversation+"/"+message+"/"+path);}
                if(uploads.incrementAndGet()==1){
                    try(FileInputStream in=new FileInputStream(path)){partialBytes.set(in.read(new byte[bytes.length/2]));}
                    catch(java.io.IOException failure){return Tasks.forException(failure);}
                    return Tasks.forException(new AppException(ErrorCode.NETWORK));
                }
                return Tasks.forResult(confirmed);
            }
            @Override public Task<String> download(String conversation,String message){return Tasks.forException(new UnsupportedOperationException());}
        };
        String other = "group_" + UUID.randomUUID();
        String second = UUID.randomUUID().toString();
        String third = UUID.randomUUID().toString();
        List<String> delivered = new java.util.concurrent.CopyOnWriteArrayList<>();
        ChatRepository repo=new ChatRepository(){
            @Override public Task<String> openDirect(String peer){return Tasks.forException(new UnsupportedOperationException());}
            @Override public Subscription observeConversations(DataObserver<List<Conversation>> observer){return ()->{};}
            @Override public Subscription observeMessages(String conversation,DataObserver<List<Message>> observer){return ()->{};}
            @Override public Task<MessagePage> loadOlder(String conversation,MessageCursor cursor){return Tasks.forException(new UnsupportedOperationException());}
            @Override public Task<Message> sendText(String conversation,String message,String text){
                delivered.add(conversation);
                return Tasks.forResult(new Message(message,conversation,"alice",MessageType.TEXT,text,null,2,System.currentTimeMillis()));
            }
            @Override public Task<Message> sendMedia(String conversation,String message,MessageType type,Attachment attachment){
                PendingMessageEntity row=dao.getById("alice",conversation,message);
                metadataPersisted.set(row!=null&&"SENDING".equals(row.state)&&row.attachmentJson!=null);
                sends.incrementAndGet();
                return Tasks.forResult(new Message(message,conversation,"alice",type,null,attachment,1,System.currentTimeMillis()));
            }
        };
        OutboxManager manager=new OutboxManager(db,repo,storage);
        try {
            dao.insert(new PendingMessageEntity("alice",cid,mid,"FILE",null,null,source.getCanonicalPath(),"QUEUED",1,0,null));
            dao.insert(new PendingMessageEntity("bob",cid,mid,"FILE",null,null,source.getCanonicalPath(),"QUEUED",1,0,null));
            dao.insert(new PendingMessageEntity("alice",cid,second,"TEXT","later",null,null,"QUEUED",2,0,null));
            dao.insert(new PendingMessageEntity("alice",other,third,"TEXT","independent",null,null,"QUEUED",3,0,null));
            manager.onSessionChanged("alice");
            long deadline=System.currentTimeMillis()+10_000;PendingMessageEntity row;
            do{row=dao.getById("alice",cid,mid);if(row!=null&&"NETWORK".equals(row.lastErrorCode)&&"QUEUED".equals(row.state))break;Thread.sleep(20);}
            while(System.currentTimeMillis()<deadline);
            assertNotNull(row);assertEquals("QUEUED",row.state);assertEquals("NETWORK",row.lastErrorCode);
            barrier(manager);
            assertEquals(java.util.Collections.singletonList(other), delivered);
            assertNull(dao.getById("alice",other,third));
            assertEquals("QUEUED",dao.getById("alice",cid,second).state);
            assertEquals(1,row.attemptCount);assertNull(row.attachmentJson);assertEquals(0,sends.get());
            assertTrue(partialBytes.get()>0&&partialBytes.get()<bytes.length);
            assertArrayEquals(bytes,Files.readAllBytes(source.toPath()));
            manager.onConnectivityRestored();
            deadline=System.currentTimeMillis()+10_000;
            while(dao.getById("alice",cid,mid)!=null&&System.currentTimeMillis()<deadline)Thread.sleep(20);
            assertNull("ACK removes only this own test row",dao.getById("alice",cid,mid));
            barrier(manager);
            assertEquals(java.util.Arrays.asList(other,cid), delivered);
            assertEquals(2,uploads.get());assertEquals(1,sends.get());assertTrue(metadataPersisted.get());
            synchronized(attempts){assertEquals(2,attempts.size());assertEquals(attempts.get(0),attempts.get(1));}
            assertEquals("QUEUED",dao.getById("bob",cid,mid).state);
            manager.onConnectivityRestored();barrier(manager);assertEquals(1,sends.get());
            assertArrayEquals(bytes,Files.readAllBytes(source.toPath()));
        } finally {manager.onSessionChanged(null);barrier(manager);shutdown(manager);db.close();}
    }
    private static ExecutorService executor(OutboxManager manager,String name) throws Exception {
        java.lang.reflect.Field field=OutboxManager.class.getDeclaredField(name);field.setAccessible(true);
        return (ExecutorService)field.get(manager);
    }
    private static void barrier(OutboxManager manager) throws Exception {executor(manager,"workerExecutor").submit(()->{}).get(10,TimeUnit.SECONDS);}
    private static void shutdown(OutboxManager manager) throws Exception {
        executor(manager,"workerExecutor").shutdown();executor(manager,"ioExecutor").shutdown();
    }
}
