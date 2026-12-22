package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.View;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;

/** Cosmetic choices are isolated by account and stored only on this device. */
final class ChatPreferences {
    private final SharedPreferences data;
    private static final int[] LIGHT = {0, 0xffffe4e9, 0xffdff6ef, 0xffede7ff, 0xffe0efff};
    private static final int[] DARK = {0, 0xff39212e, 0xff163931, 0xff302741, 0xff182f48};

    ChatPreferences(Context context) {
        ChatApplication app = (ChatApplication) context.getApplicationContext();
        FirebaseAuth auth = app.auth();
        String uid = auth == null || auth.getCurrentUser() == null ? "" : auth.getCurrentUser().getUid();
        data = context.getSharedPreferences("rooms_" + uid, Context.MODE_PRIVATE);
    }

    boolean pinned(String id) { return data.getBoolean("pin:" + id, false); }
    void toggle(String id) { data.edit().putBoolean("pin:" + id, !pinned(id)).apply(); }

    void apply(View view, String id) {
        int index = data.getInt("wall:" + id, 0);
        int mode = view.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        if (index <= 0 || index >= LIGHT.length) view.setBackgroundResource(R.color.chat_background);
        else view.setBackgroundColor((mode == Configuration.UI_MODE_NIGHT_YES ? DARK : LIGHT)[index]);
    }

    AlertDialog choose(View view, String id) {
        Context c = view.getContext();
        String[] names = {c.getString(R.string.social_default), c.getString(R.string.social_peach),
                c.getString(R.string.social_mint), c.getString(R.string.social_purple),
                c.getString(R.string.social_blue)};
        return new MaterialAlertDialogBuilder(c).setTitle(R.string.social_wall)
                .setSingleChoiceItems(names, data.getInt("wall:" + id, 0), (dialog, which) -> {
                    data.edit().putInt("wall:" + id, which).apply();
                    apply(view, id);
                    dialog.dismiss();
                }).show();
    }
}
