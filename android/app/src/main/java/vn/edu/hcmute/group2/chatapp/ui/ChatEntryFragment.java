package vn.edu.hcmute.group2.chatapp.ui;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.databinding.FragmentChatEntryBinding;

/** Entry point TV3 can replace with the real conversation list. */
public final class ChatEntryFragment extends Fragment {
    public ChatEntryFragment() {
        super(R.layout.fragment_chat_entry);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        FragmentChatEntryBinding.bind(view).findPeople.setOnClickListener(
                v -> NavHostFragment.findNavController(this).navigate(R.id.people_search));
    }
}
