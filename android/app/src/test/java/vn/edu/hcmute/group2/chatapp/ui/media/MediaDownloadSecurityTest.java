package vn.edu.hcmute.group2.chatapp.ui.media;

import org.junit.Test;
import static org.junit.Assert.*;

public final class MediaDownloadSecurityTest {
    private static final String MID="12345678-1234-4123-8123-123456789abc";
    private static final String CID="group_"+MID;
    private static final String PATH="/storage/v1/object/sign/chat-media/"+CID+"/"+MID+"/alice/"+MID;
    private static final String URL="https://noqbhunqqfjoqfoztitj.supabase.co"+PATH+"?token=demo";
    @Test public void exactSignedPathAccepted(){assertTrue(MediaDownload.validUrl(URL,CID,MID,"alice"));}
    @Test public void rejectsWrongOriginProtocolAndPort(){
        assertFalse(MediaDownload.validUrl(URL.replace("https:","http:"),CID,MID,"alice"));
        assertFalse(MediaDownload.validUrl(URL.replace("noqbhunqqfjoqfoztitj.supabase.co","evil.example"),CID,MID,"alice"));
        assertFalse(MediaDownload.validUrl(URL.replace(".co/",".co:443/"),CID,MID,"alice"));
    }
    @Test public void rejectsMissingDuplicateOrEmptyToken(){
        assertFalse(MediaDownload.validUrl(URL.substring(0,URL.indexOf('?')),CID,MID,"alice"));
        assertFalse(MediaDownload.validUrl(URL+"&token=other",CID,MID,"alice"));
        assertFalse(MediaDownload.validUrl(URL.replace("token=demo","token="),CID,MID,"alice"));
    }
    @Test public void rejectsAnotherSenderMessageOrBucket(){
        assertFalse(MediaDownload.validUrl(URL,CID,MID,"bob"));
        assertFalse(MediaDownload.validUrl(URL.replace("chat-media","public"),CID,MID,"alice"));
        assertFalse(MediaDownload.validUrl(URL.replace("/alice/","/alice/../"),CID,MID,"alice"));
    }
    @Test public void rejectsFragmentUserinfoAndEncodedPath(){
        assertFalse(MediaDownload.validUrl(URL+"#fragment",CID,MID,"alice"));
        assertFalse(MediaDownload.validUrl(URL.replace("https://","https://user@"),CID,MID,"alice"));
        assertFalse(MediaDownload.validUrl(URL.replace("/alice/","/%61lice/"),CID,MID,"alice"));
    }
    @Test public void rejectsMalformedValues(){assertFalse(MediaDownload.validUrl(null,CID,MID,"alice"));
        assertFalse(MediaDownload.validUrl("not a URL",CID,MID,"alice"));
        assertFalse(MediaDownload.validUrl(URL,CID,"bad","alice"));}
}
