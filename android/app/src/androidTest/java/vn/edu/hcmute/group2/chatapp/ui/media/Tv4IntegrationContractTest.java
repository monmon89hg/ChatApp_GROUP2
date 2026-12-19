package vn.edu.hcmute.group2.chatapp.ui.media;

import static org.junit.Assert.*;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.pm.ServiceInfo;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import vn.edu.hcmute.group2.chatapp.BuildConfig;
import vn.edu.hcmute.group2.chatapp.ChatApplication;

/** Read-only integration guards: no Auth switching, cloud writes, camera or microphone. */
@RunWith(AndroidJUnit4.class)
public final class Tv4IntegrationContractTest {
    @Test public void applicationRetainsMediaOutboxAndTv5CallRepository() {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        ChatApplication app=(ChatApplication)context.getApplicationContext();
        assertNotNull(app.auth());
        assertNotNull(app.accounts());
        assertNotNull(app.chats());
        assertNotNull(app.outbox());
        assertNotNull(app.calls());
        if(!BuildConfig.USE_LOCAL_EMULATORS)assertNotNull(app.mediaStorage());
    }
    @Test public void mergedManifestRetainsPrivateViewerPermissionsAndLocaleService() throws Exception {
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        PackageManager pm=context.getPackageManager();
        ActivityInfo viewer=pm.getActivityInfo(new ComponentName(context,MediaViewerActivity.class),0);
        assertFalse(viewer.exported);
        ProviderInfo provider=pm.resolveContentProvider(context.getPackageName()+".media-files",0);
        assertNotNull(provider);assertFalse(provider.exported);assertTrue(provider.grantUriPermissions);
        ServiceInfo locale=pm.getServiceInfo(new ComponentName(context,
                "androidx.appcompat.app.AppLocalesMetadataHolderService"),PackageManager.MATCH_DISABLED_COMPONENTS);
        assertFalse(locale.exported);assertFalse(locale.enabled);
        PackageInfo info=pm.getPackageInfo(context.getPackageName(),PackageManager.GET_PERMISSIONS);
        List<String> permissions=Arrays.asList(info.requestedPermissions);
        for(String permission:new String[]{"android.permission.INTERNET","android.permission.ACCESS_NETWORK_STATE",
                "android.permission.ACCESS_WIFI_STATE","android.permission.RECORD_AUDIO",
                "android.permission.CAMERA","android.permission.MODIFY_AUDIO_SETTINGS"})
            assertTrue(permission,permissions.contains(permission));
    }
}
