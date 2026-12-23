package vn.edu.hcmute.group2.chatapp.ui.group;

import android.content.Context;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.*;
import java.util.function.Consumer;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.domain.SearchNormalizer;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

final class MemberPicker {
    private final Map<String, UserProfile> selected = new LinkedHashMap<>();
    private final GroupContactAdapter adapter = new GroupContactAdapter(this::toggle);
    private final List<UserProfile> contacts;
    private final int capacity;
    private final EditText search;
    private final TextView count, empty;
    private final HorizontalScrollView scroll;
    private final ChipGroup chips;
    private final AlertDialog dialog;

    static void show(Fragment owner, List<UserProfile> contacts, int capacity, List<String> pending, Consumer<List<String>> submit) {
        new MemberPicker(owner, contacts, capacity, pending, submit);
    }

    private MemberPicker(Fragment owner, List<UserProfile> contacts, int capacity, List<String> pending, Consumer<List<String>> submit) {
        this.contacts = contacts;
        this.capacity = capacity;
        for (UserProfile person : contacts) {
            if (selected.size() < capacity && pending.contains(person.getUid()))
                selected.put(person.getUid(), person);
        }
        Context context = owner.requireContext();
        int pad = Math.round(16 * context.getResources().getDisplayMetrics().density);
        LinearLayout form = new LinearLayout(context);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(pad, 0, pad, 0);
        search = new EditText(context);
        search.setSingleLine();
        search.setHint(R.string.group_search_contacts);
        form.addView(search);
        count = new TextView(context);
        form.addView(count);
        scroll = new HorizontalScrollView(context);
        chips = new ChipGroup(context);
        chips.setSingleLine(true);
        scroll.addView(chips);
        form.addView(scroll);
        empty = new TextView(context);
        empty.setText(R.string.group_search_no_results);
        form.addView(empty);
        RecyclerView list = new RecyclerView(context);
        list.setLayoutManager(new LinearLayoutManager(context));
        adapter.setCapacity(capacity);
        list.setAdapter(adapter);
        form.addView(list, new LinearLayout.LayoutParams(-1, 16 * pad));
        dialog = new MaterialAlertDialogBuilder(context).setTitle(R.string.group_add_member)
                .setView(form).setNegativeButton(R.string.group_cancel, null)
                .setPositiveButton(R.string.group_add_member,
                        (d, i) -> submit.accept(new ArrayList<>(selected.keySet()))).create();
        LifecycleOwner lifecycle = owner.getViewLifecycleOwner();
        DefaultLifecycleObserver observer = new DefaultLifecycleObserver() {
            @Override public void onDestroy(LifecycleOwner source) { dialog.dismiss(); }
        };
        lifecycle.getLifecycle().addObserver(observer);
        dialog.setOnDismissListener(d -> lifecycle.getLifecycle().removeObserver(observer));
        dialog.show();
        AccountUi.watch(search, query -> filter());
        render();
    }

    private void toggle(UserProfile person, boolean checked) {
        if (checked) {
            if (selected.size() >= capacity) return;
            selected.put(person.getUid(), person);
        } else selected.remove(person.getUid());
        if (checked) search.setText("");
        render();
    }

    private void filter() {
        List<UserProfile> visible = new ArrayList<>();
        String q = search.getText().toString().trim();
        for (UserProfile p : contacts)
            if (q.isEmpty() || SearchNormalizer.matches(p.getDisplayName(), q)) visible.add(p);
        adapter.submit(visible, selected.keySet(), true);
        empty.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void render() {
        Context context = count.getContext();
        count.setText(context.getString(R.string.tv4_selected, selected.size(), capacity));
        Button add = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        add.setText(context.getString(R.string.tv4_add, selected.size()));
        add.setEnabled(!selected.isEmpty());
        chips.removeAllViews();
        scroll.setVisibility(selected.isEmpty() ? View.GONE : View.VISIBLE);
        for (UserProfile p : selected.values()) {
            Chip chip = new Chip(context);
            chip.setText(p.getDisplayName());
            chip.setCloseIconVisible(true);
            chip.setOnCloseIconClickListener(v -> toggle(p, false));
            chips.addView(chip);
        }
        scroll.post(() -> scroll.smoothScrollTo(chips.getWidth(), 0));
        filter();
    }
}
