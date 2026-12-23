package vn.edu.hcmute.group2.chatapp.ui.people;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentPeopleSearchBinding;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class PeopleSearchFragment extends Fragment {
    private FragmentPeopleSearchBinding binding;
    private PeopleViewModel model;

    public PeopleSearchFragment() { super(R.layout.fragment_people_search); }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding = FragmentPeopleSearchBinding.bind(view);
        model = new ViewModelProvider(this).get(PeopleViewModel.class);
        binding.search.setOnClickListener(v -> search());
        binding.phone.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                search();
                return true;
            }
            return false;
        });
        getParentFragmentManager().setFragmentResultListener(PeopleDetailFragment.CONTACT_CHANGED,
                getViewLifecycleOwner(), (key, data) -> model.contactChanged(
                        data.getString("peerUid"), data.getBoolean("added")));
        model.searchState.observe(getViewLifecycleOwner(), this::render);
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        AccountUi.watch(binding.phone, model::searchInputChanged);
    }

    private void search() {
        AccountUi.hideKeyboard(binding.phone);
        model.search(AccountUi.text(binding.phone));
    }

    private void render(PeopleViewModel.Result state) {
        binding.progress.setVisibility(state.busy ? View.VISIBLE : View.GONE);
        binding.search.setEnabled(!state.busy);
        boolean invalidPhone = state.message == R.string.auth_error_phone;
        binding.phoneLayout.setError(invalidPhone ? getString(state.message) : null);
        int notice = invalidPhone ? 0 : state.message;
        if (state.added && notice == 0) {
            notice = R.string.people_added;
        }
        AccountUi.notice(binding.status, notice, state.error);
        int resultVisibility = state.profile == null ? View.GONE : View.VISIBLE;
        binding.resultCard.setVisibility(resultVisibility);
        if (state.profile != null) {
            String name = state.profile.getDisplayName();
            binding.resultName.setText(name);
            binding.avatar.bind(state.profile);
            binding.details.setOnClickListener(v -> PeopleDetailFragment.open(this, state.profile.getUid()));
        }
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }
}
