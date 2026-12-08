package vn.edu.hcmute.group2.chatapp.ui.people;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentPeopleListBinding;
import vn.edu.hcmute.group2.chatapp.domain.model.UserProfile;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class PeopleListFragment extends Fragment {
    private FragmentPeopleListBinding binding;
    private PeopleViewModel model;
    private ContactsAdapter adapter;

    public PeopleListFragment() { super(R.layout.fragment_people_list); }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentPeopleListBinding.bind(view);
        model = new ViewModelProvider(this).get(PeopleViewModel.class);
        adapter = new ContactsAdapter(uid -> PeopleDetailFragment.open(this, uid));
        binding.contacts.setAdapter(adapter);
        binding.findPeople.setOnClickListener(v -> NavHostFragment.findNavController(this).navigate(R.id.people_search));
        binding.retry.setOnClickListener(v -> model.list());
        AccountUi.watch(binding.filter, ignored -> render());
        model.contacts.observe(getViewLifecycleOwner(), ignored -> render());
        model.listState.observe(getViewLifecycleOwner(), ignored -> render());
    }

    @Override
    public void onResume() {
        super.onResume();
        model.list();
    }

    private void render() {
        PeopleViewModel.Result state = model.listState.getValue();
        List<UserProfile> all = model.contacts.getValue();
        if (state == null || all == null) {
            return;
        }
        String query = searchable(AccountUi.text(binding.filter));
        List<UserProfile> visible = new ArrayList<>();
        for (UserProfile profile : all) {
            if (searchable(profile.getDisplayName()).contains(query)) {
                visible.add(profile);
            }
        }
        adapter.submitList(visible);
        int notice = state.message;
        if (!state.busy && !state.error && !all.isEmpty() && visible.isEmpty()) {
            notice = R.string.people_empty_filter;
        }
        AccountUi.notice(binding.status, notice, state.error);
        binding.progress.setVisibility(state.busy ? View.VISIBLE : View.GONE);
        binding.retry.setVisibility(state.error ? View.VISIBLE : View.GONE);
        binding.pageHint.setVisibility(all.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private static String searchable(String input) {
        return Normalizer.normalize(input.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').trim();
    }

    @Override
    public void onDestroyView() {
        binding.contacts.setAdapter(null);
        binding = null;
        adapter = null;
        super.onDestroyView();
    }
}
