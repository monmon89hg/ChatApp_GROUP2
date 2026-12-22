package vn.edu.hcmute.group2.chatapp.ui.media;

import android.Manifest;
import android.content.ContentResolver;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.CancellationSignal;
import android.view.View;
import android.widget.PopupMenu;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.GridLayoutManager;
import com.google.android.gms.tasks.Tasks;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentChatBinding;
import vn.edu.hcmute.group2.chatapp.databinding.PhotoTrayBinding;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

/** An optional photo browser below the composer. The document picker needs no library grant. */
final class PhotoTray {
    private static final ExecutorService QUERY = Executors.newSingleThreadExecutor();
    private final Fragment owner;
    private final ActivityResultLauncher<String[]> permissions;
    private final Runnable browse;
    private FragmentChatBinding chat;
    private PhotoTrayBinding ui;
    private ChatMediaViewModel model;
    private PhotoGrid grid;
    private CancellationSignal query;
    private PhotoGrid.Albums albums;
    private OnBackPressedCallback back;
    private PopupMenu menu;
    private boolean expanded;
    private String album;

    PhotoTray(Fragment owner, Runnable browse) {
        this.owner = owner;
        this.browse = browse;
        permissions = owner.registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),
                ignored -> { if (open()) load(); });
    }

    void attach(FragmentChatBinding binding, ChatMediaViewModel model) {
        this.model = model;
        chat = binding;
        ui = binding.photoTray;
        grid = new PhotoGrid(this::select);
        chat.getRoot().addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (open() && bottom - top != oldBottom - oldTop) resize();
        });
        ui.photos.setLayoutManager(new GridLayoutManager(owner.requireContext(), 3));
        ui.photos.setAdapter(grid);
        ui.album.setOnClickListener(v -> showAlbums());
        ui.grip.setOnClickListener(v -> { expanded = !expanded; resize(); });
        ui.quality.setOnClickListener(v -> { model.setHd(!model.hd()); quality(); });
        quality();
        ui.browse.setOnClickListener(v -> browse.run());
        ui.device.setOnClickListener(v -> browse.run());
        ui.access.setOnClickListener(v -> requestAccess());
        chat.messageInput.setOnClickListener(v -> close());
        chat.messageInput.setOnFocusChangeListener((v, focused) -> { if (focused) close(); });
        back = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() { close(); }
        };
        owner.requireActivity().getOnBackPressedDispatcher().addCallback(owner.getViewLifecycleOwner(), back);
        owner.getViewLifecycleOwner().getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override public void onResume(LifecycleOwner source) {
                if (model.trayOpen() && !open()) show();
                else if (open()) load();
            }
        });
    }

    private boolean open() { return ui != null && ui.getRoot().getVisibility() == View.VISIBLE; }

    void toggle() { if (open()) close(); else show(); }

    private void show() {
        if (chat == null || !chat.galleryButton.isEnabled()) return;
        AccountUi.hideKeyboard(chat.messageInput);
        chat.messageInput.clearFocus();
        model.setTrayOpen(true);
        back.setEnabled(true);
        resize();
        ui.getRoot().setVisibility(View.VISIBLE);
        ui.getRoot().setTranslationY(22 * ui.getRoot().getResources().getDisplayMetrics().density);
        ui.getRoot().animate().translationY(0).setDuration(155).start();
        chat.galleryButton.setBackgroundTintList(tint(R.color.chat_bubble_sent));
        load();
    }

    private void resize() {
        int max = chat.getRoot().getHeight();
        if (max < 1) max = chat.getRoot().getResources().getDisplayMetrics().heightPixels;
        int height = Math.round(max * (expanded ? .73f : .45f));
        ui.getRoot().getLayoutParams().height = height;
        ui.getRoot().requestLayout();
        ui.grip.setContentDescription(owner.getString(expanded ? R.string.tray_collapse : R.string.tray_expand));
    }

    private ColorStateList tint(int color) {
        return ColorStateList.valueOf(ContextCompat.getColor(owner.requireContext(), color));
    }

    private void quality() {
        boolean hd = model.hd();
        ui.quality.setText(hd ? R.string.tray_hd_on : R.string.tray_hd_off);
        ui.quality.setTooltipText(owner.getString(hd ? R.string.tray_original : R.string.tray_optimize));
        ui.quality.setBackgroundTintList(tint(hd ? R.color.chat_bubble_sent : R.color.chat_bubble_received));
        ui.quality.setTextColor(tint(hd ? R.color.chat_primary : R.color.chat_text_primary));
    }

    private boolean granted(String permission) {
        return ContextCompat.checkSelfPermission(owner.requireContext(), permission) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean fullAccess() {
        return Build.VERSION.SDK_INT >= 33 ? granted(Manifest.permission.READ_MEDIA_IMAGES)
                : granted(Manifest.permission.READ_EXTERNAL_STORAGE);
    }

    private void requestAccess() {
        if (fullAccess()) { load(); return; }
        if (Build.VERSION.SDK_INT >= 34) {
            permissions.launch(new String[]{Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED});
        } else if (Build.VERSION.SDK_INT >= 33) {
            permissions.launch(new String[]{Manifest.permission.READ_MEDIA_IMAGES});
        } else {
            permissions.launch(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE});
        }
    }

    private void load() {
        if (query != null) query.cancel();
        if (menu != null) menu.dismiss();
        albums = null;
        grid.clear();
        ui.empty.setVisibility(View.GONE);
        ui.album.setEnabled(false);
        ui.trayLoading.setVisibility(View.VISIBLE);
        // Android 10+ also exposes photos created by this app without a library permission.
        if (Build.VERSION.SDK_INT < 29 && !fullAccess()) { display(null); return; }
        CancellationSignal signal = new CancellationSignal();
        query = signal;
        ContentResolver resolver = owner.requireContext().getApplicationContext().getContentResolver();
        Tasks.call(QUERY, () -> PhotoGrid.query(resolver, signal)).addOnCompleteListener(result -> {
            if (signal.isCanceled() || !open()) return;
            albums = result.isSuccessful() ? result.getResult() : null;
            display(album);
        });
    }

    private void display(String folder) {
        ui.trayLoading.setVisibility(View.GONE);
        album = albums != null && albums.folders.containsKey(folder) ? folder : null;
        ui.album.setText(album == null ? owner.getString(R.string.tray_all) : album);
        ui.album.setEnabled(true);
        boolean empty = albums == null || albums.all.isEmpty();
        ui.empty.setVisibility(empty ? View.VISIBLE : View.GONE);
        ui.photos.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            boolean allowed = fullAccess();
            ui.reason.setText(!allowed ? R.string.tray_permission
                    : albums == null ? R.string.tray_unavailable : R.string.tray_empty);
            ui.access.setVisibility(allowed && albums != null ? View.GONE : View.VISIBLE);
            ui.access.setText(allowed ? R.string.common_retry : R.string.tray_allow);
        } else {
            List<Uri> items = album == null ? albums.all : albums.folders.get(album);
            grid.show(items);
            ui.photos.scrollToPosition(0);
        }
    }

    private void showAlbums() {
        menu = new PopupMenu(owner.requireContext(), ui.album);
        menu.getMenu().add(R.string.tray_all).setOnMenuItemClickListener(item -> { display(null); return true; });
        if (albums != null) {
            for (String folder : albums.folders.keySet()) {
                menu.getMenu().add(folder).setOnMenuItemClickListener(item -> { display(folder); return true; });
            }
        }
        if (!fullAccess()) {
            menu.getMenu().add(R.string.tray_manage).setOnMenuItemClickListener(item -> { requestAccess(); return true; });
        }
        menu.setOnDismissListener(ignored -> menu = null);
        menu.show();
    }

    private void select(Uri source) {
        if (!open() || !chat.galleryButton.isEnabled()) return;
        close();
        model.preparePhoto(source);
    }

    void close() {
        if (model != null) model.setTrayOpen(false);
        if (!open()) return;
        if (menu != null) menu.dismiss();
        if (query != null) query.cancel();
        ui.getRoot().animate().cancel();
        ui.getRoot().setVisibility(View.GONE);
        chat.galleryButton.setBackgroundTintList(tint(android.R.color.transparent));
        back.setEnabled(false);
        albums = null;
        grid.clear();
        expanded = false;
    }

    void detach() {
        boolean restore = open();
        close();
        if (restore) model.setTrayOpen(true);
        ui.photos.setAdapter(null);
        back.remove();
        back = null;
        ui = null;
        chat = null;
        model = null;
        grid = null;
    }
}
