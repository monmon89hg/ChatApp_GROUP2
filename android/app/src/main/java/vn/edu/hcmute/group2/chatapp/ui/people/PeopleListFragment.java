package vn.edu.hcmute.group2.chatapp.ui.people;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import java.util.ArrayList;
import java.util.List;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentPeopleListBinding;
import vn.edu.hcmute.group2.chatapp.domain.SearchNormalizer;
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
        adapter = new ContactsAdapter(uid -> {
            AccountUi.hideKeyboard(binding.filter);
            PeopleDetailFragment.open(this, uid);
        });
        binding.contacts.setAdapter(adapter);
        binding.findPeople.setOnClickListener(v -> {
            AccountUi.hideKeyboard(binding.filter);
            NavHostFragment.findNavController(this).navigate(R.id.people_search);
        });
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
        String query = SearchNormalizer.normalize(AccountUi.text(binding.filter));
        List<UserProfile> visible = new ArrayList<>();
        for (UserProfile profile : all) {
            if (SearchNormalizer.normalize(profile.getDisplayName()).contains(query)) {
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
        binding.pageHint.setVisibility(all.isEmpty() || state.error ? View.GONE : View.VISIBLE);
        binding.pageHint.setText(all.size() >= 30 ? getString(R.string.people_page_hint)
                : getString(R.string.people_results, visible.size(), all.size()));
        binding.emptyIcon.setVisibility(!state.busy && !state.error && visible.isEmpty()
                ? View.VISIBLE : View.GONE);
        binding.contacts.setVisibility(visible.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        binding.contacts.setAdapter(null);
        binding = null;
        adapter = null;
        super.onDestroyView();
    }
}
