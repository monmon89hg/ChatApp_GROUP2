package vn.edu.hcmute.group2.chatapp.ui;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import android.widget.EditText;
import android.widget.TextView;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import java.util.function.Consumer;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.domain.model.AppException;
import vn.edu.hcmute.group2.chatapp.domain.model.ErrorCode;

public final class AccountUi {
    public static void action(com.google.android.material.button.MaterialButton button,
                              @androidx.annotation.DrawableRes int icon,
                              @androidx.annotation.StringRes int label) {
        button.setIconResource(icon);
        button.setContentDescription(button.getContext().getString(label));
        button.setTooltipText(button.getContentDescription());
    }

    private AccountUi() {}

    public static String text(EditText view) {
        return view.getText() == null ? "" : view.getText().toString();
    }

    public static void watch(EditText view, Consumer<String> change) {
        view.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) { change.accept(text.toString()); }
        });
    }

    public static void notice(TextView view, @StringRes int message, boolean error) {
        view.setVisibility(message == 0 ? View.GONE : View.VISIBLE);
        if (message != 0) {
            view.setText(message);
            view.setTextColor(ContextCompat.getColor(view.getContext(),
                    error ? R.color.chat_error : R.color.chat_text_secondary));
        }
    }

    public static void hideKeyboard(View view) {
        WindowInsetsControllerCompat controller = ViewCompat.getWindowInsetsController(view);
        if (controller != null) controller.hide(WindowInsetsCompat.Type.ime());
    }

    public static String initials(String name) {
        int codePoint = name.trim().isEmpty() ? '?' : name.trim().codePointAt(0);
        return new String(Character.toChars(Character.toUpperCase(codePoint)));
    }

    @StringRes
    public static int errorText(Exception error) {
        ErrorCode code = error instanceof AppException
                ? ((AppException) error).getError().getCode() : ErrorCode.UNKNOWN;
        switch (code) {
            case UNAUTHENTICATED: return R.string.common_sign_in_required;
            case PERMISSION_DENIED: return R.string.common_permission_denied;
            case NOT_FOUND: return R.string.common_not_found;
            case VALIDATION: return R.string.common_invalid_input;
            case CONFLICT: return R.string.common_conflict;
            case NETWORK: return R.string.common_network_error;
            case QUOTA: return R.string.common_quota;
            default: return R.string.common_error;
        }
    }
}
