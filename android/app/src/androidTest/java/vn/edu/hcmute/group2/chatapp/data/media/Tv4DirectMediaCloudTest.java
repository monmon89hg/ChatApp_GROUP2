package vn.edu.hcmute.group2.chatapp.data.media;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;
import static vn.edu.hcmute.group2.chatapp.data.media.Tv4MediaCloudDemoTest.*;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.BuildConfig;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.data.mapper.ChatMapper;
import vn.edu.hcmute.group2.chatapp.data.repository.FirestoreChatRepository;
import vn.edu.hcmute.group2.chatapp.domain.ChatInput;
import vn.edu.hcmute.group2.chatapp.domain.DirectConversationId;
import vn.edu.hcmute.group2.chatapp.domain.MediaInput;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.Attachment;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;
import vn.edu.hcmute.group2.chatapp.domain.model.Message;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

/** Opt-in dev writes: append only four checkpointed messages to the canonical fictional test pair.
 * Existing messages/profiles are never edited/deleted; a changed counter causes a safe stop.
 * No default Auth switching, MainActivity, camera, microphone or arbitrary conversation input. */
@RunWith(AndroidJUnit4.class)
public final class Tv4DirectMediaCloudTest {
    private static final String PROJECT="chatapp-group-2-dev", RESULT="tv4-direct-media-result.txt";
    private static final MessageType[] TYPES={MessageType.IMAGE,MessageType.VIDEO,MessageType.AUDIO,MessageType.FILE};
    private Context context;
    private FirebaseApp appA,appB;
    private FirebaseAuth authA,authB;
    private FirebaseFirestore dbA,dbB;
    private String cid,uidA,uidB,stage="GATE";
    private long baseSequence;
    private final Properties record=new Properties();

    @Test public void directPairReceivesAllFourMediaTypesWithoutDuplicateRetries() throws Exception {
        Bundle args=InstrumentationRegistry.getArguments();
        assumeTrue("DIRECT_MEDIA_OPT_IN_REQUIRED","true".equals(args.getString("tv4DirectMediaCloud")));
        context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        try {
            assertTrue("DEV_ONLY",BuildConfig.DEBUG&&!BuildConfig.USE_LOCAL_EMULATORS);
            String phoneA=args.getString("phoneA"),phoneB=args.getString("phoneB");
            String codeA=args.getString("codeA"),codeB=args.getString("codeB");
            List<String> allowed=Arrays.asList(BuildConfig.CLOUD_TEST_PHONES.split(","));
            assertTrue("FICTIONAL_PHONE_PAIR",phoneA!=null&&phoneB!=null&&!phoneA.equals(phoneB)
                    &&allowed.contains(phoneA)&&allowed.contains(phoneB));
            assertTrue("TEST_CODES",codeA!=null&&codeB!=null&&codeA.matches("[0-9]{6}")&&codeB.matches("[0-9]{6}"));
            FirebaseAuth configured=((ChatApplication)context.getApplicationContext()).auth();
            assertTrue("DEV_PROJECT",configured!=null&&PROJECT.equals(configured.getApp().getOptions().getProjectId()));
            String defaultUid=configured.getCurrentUser()==null?null:configured.getCurrentUser().getUid();
            String session=UUID.randomUUID().toString();
            appA=FirebaseApp.initializeApp(context,configured.getApp().getOptions(),"tv4-direct-a-"+session);
            appB=FirebaseApp.initializeApp(context,configured.getApp().getOptions(),"tv4-direct-b-"+session);
            authA=FirebaseAuth.getInstance(appA);authB=FirebaseAuth.getInstance(appB);
            dbA=FirebaseFirestore.getInstance(appA);dbB=FirebaseFirestore.getInstance(appB);
            stage="SIGN_IN";
            FirebaseUser a=signIn(authA,phoneA,codeA),b=signIn(authB,phoneB,codeB);
            uidA=a.getUid();uidB=b.getUid();assertFalse("DISTINCT_USERS",uidA.equals(uidB));
            cid=DirectConversationId.of(uidA,uidB);
            assertTrue("SAFE_UIDS",MediaInput.validSegment(uidA)&&MediaInput.validSegment(uidB));
            stage="EXISTING_PROFILES";
            assertTrue("PROFILE_A",await(dbA.collection("users").document(uidA).get(Source.SERVER)).exists());
            assertTrue("PROFILE_B",await(dbB.collection("users").document(uidB).get(Source.SERVER)).exists());
            stage="CHECKPOINT";
            DocumentSnapshot before=readConversation();
            boolean resume="true".equals(args.getString("resumeTv4DirectMedia"));
            initialize(resume,before);
            FirestoreChatRepository chat=new FirestoreChatRepository(authA,dbA);
            stage="OPEN_DIRECT";checkpoint("RUNNING");
            assertEquals(cid,await(chat.openDirect(uidB)));
            DocumentSnapshot opened=readConversation();assertPair(opened);
            if(!record.containsKey("CREATED_AT_MS"))record.setProperty("CREATED_AT_MS",Long.toString(
                    opened.getTimestamp("createdAt").toDate().getTime()));
            assertPair(opened);assertRecordedCounter();
            record.setProperty("OPEN_RETRY","PASS");assertEquals(cid,await(chat.openDirect(uidB)));
            stage="FIXTURES";
            File fixtures=new File(new File(context.getFilesDir(),"tv4-direct-fixtures"),record.getProperty("RUN_ID"));
            Tv4SyntheticMediaFixtures.ensure(fixtures);
            AuditTransport auditA=new AuditTransport(cid,uidA,ids());
            AuditTransport auditB=new AuditTransport(cid,uidB,ids());
            SupabaseMediaStorage storageA=new SupabaseMediaStorage(context,authA,new MediaApi(auditA));
            SupabaseMediaStorage storageB=new SupabaseMediaStorage(context,authB,new MediaApi(auditB));
            for(int i=0;i<TYPES.length;i++) {
                MessageType type=TYPES[i];String mid=mid(type);
                stage="PREPARE_"+type;checkpoint("RUNNING");assertRecordedCounter();
                File original=new File(fixtures,Tv4SyntheticMediaFixtures.name(type));
                byte[] bytes=readFile(original);String hash=sha256(bytes),oldHash=record.getProperty("SHA256_"+type);
                assertTrue("STABLE_FIXTURE",oldHash==null||oldHash.equals(hash));record.setProperty("SHA256_"+type,hash);
                File prepared=prepareOrResume(original,type);
                Attachment expected=MediaFiles.inspect(prepared,type,uidA,cid,mid,prepared.getName());
                stage="UPLOAD_"+type;checkpoint("RUNNING");
                Attachment confirmed=await(storageA.upload(cid,mid,type,prepared.getCanonicalPath()));
                assertTrue("CONFIRMED_METADATA",MediaInput.attachmentsEqual(expected,confirmed));
                int puts=auditA.puts.get();
                Attachment uploadRetry=await(storageA.upload(cid,mid,type,prepared.getCanonicalPath()));
                assertTrue("NO_REUPLOAD",puts==auditA.puts.get()&&MediaInput.attachmentsEqual(confirmed,uploadRetry));
                stage="SEND_"+type;checkpoint("RUNNING");assertRecordedCounter();
                Message sent=await(chat.sendMedia(cid,mid,type,confirmed));assertEquals(baseSequence+i,sent.getSequence());
                Message retry=await(chat.sendMedia(cid,mid,type,confirmed));assertEquals(sent.getSequence(),retry.getSequence());
                stage="READ_B_"+type;
                DocumentSnapshot document=await(dbB.collection("conversations").document(cid).collection("messages")
                        .document(mid).get(Source.SERVER));
                Message received=ChatMapper.messageFromDocument(cid,document);
                assertEquals(type,received.getType());assertEquals(uidA,received.getSenderId());
                assertEquals(sent.getSequence(),received.getSequence());assertNull(received.getText());
                assertTrue("RECEIVED_ATTACHMENT",MediaInput.attachmentsEqual(confirmed,received.getAttachment()));
                assertArrayEquals(bytes,downloadSigned(await(storageB.download(cid,mid)),cid,mid,uidA,confirmed));
                record.setProperty("ROUNDTRIP_"+type,"PASS");record.setProperty("RETRY_"+type,"PASS");
                assertRecordedCounter();checkpoint("RUNNING");
            }
            stage="MALFORMED_TOKEN";
            MediaApi.Session malformed=new MediaApi.Session(){
                @Override public String uid(){return uidA;}
                @Override public String token(boolean refresh){return "not-a-firebase-token";}
                @Override public void check(){}
            };
            try {new MediaApi(auditA).download(malformed,cid,mid(MessageType.IMAGE));fail("TOKEN_ACCEPTED");}
            catch(AppException denied){assertEquals(ErrorCode.UNAUTHENTICATED,denied.getError().getCode());}
            record.setProperty("NEG_MALFORMED_TOKEN","PASS");
            stage="FINAL_STATE";assertRecordedCounter();assertEquals(4,recordedMessages().size());
            assertEquals(baseSequence+4,readConversation().getLong("nextSequence").longValue());
            assertTrue("DEFAULT_AUTH_UNCHANGED",Objects.equals(defaultUid,configured.getCurrentUser()==null
                    ?null:configured.getCurrentUser().getUid()));
            record.setProperty("DEFAULT_SESSION_UNCHANGED","PASS");
            record.setProperty("NEW_MESSAGE_COUNT","4");record.setProperty("FINAL_NEXT_SEQUENCE",Long.toString(baseSequence+4));
            record.setProperty("STORAGE_NO_BEARER","PASS");stage="COMPLETE";checkpoint("PASS");
        } catch(Exception|AssertionError failure) {
            String code=redactedCode(failure);
            if(!record.isEmpty()){record.setProperty("ERROR",code);try{checkpoint("FAIL");}catch(Exception ignored){}}
            throw new AssertionError("TV4_DIRECT_"+stage+"_"+code);
        } finally {closeLocalSession(authB,dbB,appB);closeLocalSession(authA,dbA,appA);}
    }
    private void initialize(boolean resume,DocumentSnapshot before) throws Exception {
        if(resume) {
            Properties old=new Properties();File file=new File(context.getFilesDir(),RESULT);
            assertTrue("CHECKPOINT_SIZE",file.isFile()&&file.length()<=16384);
            try(FileInputStream in=new FileInputStream(file)){old.load(in);}
            assertEquals("TV4_DIRECT_V1",old.getProperty("FORMAT"));assertEquals(PROJECT,old.getProperty("PROJECT"));
            assertEquals(cid,old.getProperty("CONVERSATION_ID"));
            assertEquals(sha256(uidA.getBytes(StandardCharsets.UTF_8)),old.getProperty("OWNER_SHA256"));
            assertEquals(sha256(uidB.getBytes(StandardCharsets.UTF_8)),old.getProperty("PEER_SHA256"));
            String run=old.getProperty("RUN_ID"),base=old.getProperty("BASE_SEQUENCE");
            assertTrue("RUN_ID",ChatInput.isValidUuidV4(run));assertTrue("BASE_SEQUENCE",base!=null&&base.matches("[1-9][0-9]{0,12}"));
            record.setProperty("RUN_ID",run);record.setProperty("BASE_SEQUENCE",base);
            Set<String> unique=new HashSet<>();
            for(MessageType type:TYPES){String value=old.getProperty("MID_"+type);
                assertTrue("MESSAGE_ID",ChatInput.isValidUuidV4(value)&&unique.add(value));record.setProperty("MID_"+type,value);
                String hash=old.getProperty("SHA256_"+type);assertTrue("HASH",hash==null||hash.matches("[0-9a-f]{64}"));
                if(hash!=null)record.setProperty("SHA256_"+type,hash);}
            String created=old.getProperty("CREATED_AT_MS");assertTrue("CREATED_AT",created==null||created.matches("[0-9]{1,16}"));
            if(created!=null)record.setProperty("CREATED_AT_MS",created);
        } else {
            if(before.exists())assertPair(before);
            long base=before.exists()?before.getLong("nextSequence"):1;
            assertTrue("VALID_BASE_SEQUENCE",base>=1&&base<9_000_000_000_000L);
            record.setProperty("BASE_SEQUENCE",Long.toString(base));record.setProperty("RUN_ID",UUID.randomUUID().toString());
            for(MessageType type:TYPES)record.setProperty("MID_"+type,UUID.randomUUID().toString());
            if(before.exists())record.setProperty("CREATED_AT_MS",Long.toString(before.getTimestamp("createdAt").toDate().getTime()));
        }
        record.setProperty("FORMAT","TV4_DIRECT_V1");record.setProperty("PROJECT",PROJECT);
        record.setProperty("CONVERSATION_ID",cid);record.setProperty("OWNER_SHA256",sha256(uidA.getBytes(StandardCharsets.UTF_8)));
        record.setProperty("PEER_SHA256",sha256(uidB.getBytes(StandardCharsets.UTF_8)));
        baseSequence=Long.parseLong(record.getProperty("BASE_SEQUENCE"));checkpoint("REQUESTED");
        if(!resume&&before.exists())assertEquals("UUID_COLLISION",0,recordedMessages().size());
    }
    private DocumentSnapshot readConversation() throws Exception {
        return await(dbA.collection("conversations").document(cid).get(Source.SERVER));
    }
    private void assertPair(DocumentSnapshot d) {
        assertTrue("CANONICAL_PAIR_ONLY",d.exists()&&cid.equals(d.getId())&&"DIRECT".equals(d.getString("type"))
                &&DirectConversationId.sortedMembers(uidA,uidB).equals(d.get("memberIds"))
                &&d.get("ownerId")==null&&d.get("title")==null&&d.getTimestamp("createdAt")!=null);
        String created=record.getProperty("CREATED_AT_MS");assertTrue("ORIGINAL_CREATED_AT",created==null
                ||created.equals(Long.toString(d.getTimestamp("createdAt").toDate().getTime())));
    }
    private QuerySnapshot recordedMessages() throws Exception {
        return await(dbA.collection("conversations").document(cid).collection("messages")
                .whereIn(FieldPath.documentId(),Arrays.asList(mid(TYPES[0]),mid(TYPES[1]),mid(TYPES[2]),mid(TYPES[3])))
                .get(Source.SERVER));
    }
    private void assertRecordedCounter() throws Exception {
        DocumentSnapshot d=readConversation();assertPair(d);QuerySnapshot messages=recordedMessages();
        for(DocumentSnapshot doc:messages.getDocuments()) {
            int index=-1;for(int i=0;i<TYPES.length;i++)if(mid(TYPES[i]).equals(doc.getId()))index=i;
            assertTrue("RECORDED_PREFIX",index>=0&&index<messages.size());
            Message m=ChatMapper.messageFromDocument(cid,doc);
            assertEquals(baseSequence+index,m.getSequence());assertEquals(uidA,m.getSenderId());assertEquals(TYPES[index],m.getType());
            assertTrue("VALID_RECORDED_MEDIA",MediaInput.validAttachment(cid,m.getId(),uidA,m.getType(),m.getAttachment()));
        }
        assertEquals("COUNTER_CHANGED_SAFE_STOP",baseSequence+messages.size(),d.getLong("nextSequence").longValue());
    }
    private String mid(MessageType type){return record.getProperty("MID_"+type);}
    private Set<String> ids(){Set<String> ids=new HashSet<>();for(MessageType type:TYPES)ids.add(mid(type));return ids;}
    private File prepareOrResume(File original,MessageType type) throws Exception {
        File directory=MediaFiles.directory(context,uidA,cid,mid(type));File prepared=null;
        File[] files=directory.listFiles();if(files!=null)for(File file:files){
            if(file.getName().startsWith("copy-")&&file.getName().endsWith(".part"))continue;
            assertNull("ONE_PREPARED_FILE",prepared);prepared=MediaFiles.ownedFile(context,file.getCanonicalPath(),uidA,cid,mid(type));}
        if(prepared==null)prepared=MediaFiles.ownedFile(context,await(MediaFiles.prepare(context,Uri.fromFile(original),type,
                uidA,cid,mid(type))),uidA,cid,mid(type));
        assertArrayEquals(readFile(original),readFile(prepared));return prepared;
    }
    private void checkpoint(String result) throws Exception {
        record.setProperty("RESULT",result);record.setProperty("STAGE",stage);
        File temp=new File(context.getFilesDir(),RESULT+".tmp");
        try(FileOutputStream out=new FileOutputStream(temp)){record.store(out,"TV4 DIRECT: stable IDs and redacted assertions only");out.getFD().sync();}
        assertTrue("CHECKPOINT_COMMIT",temp.renameTo(new File(context.getFilesDir(),RESULT)));
    }
}
