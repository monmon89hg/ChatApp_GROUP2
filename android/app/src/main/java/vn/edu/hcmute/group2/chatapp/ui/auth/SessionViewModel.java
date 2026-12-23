package vn.edu.hcmute.group2.chatapp.ui.auth;

import android.app.Activity;
import android.app.Application;
import android.os.SystemClock;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import com.google.firebase.FirebaseException;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.PhoneAuthCredential;
import com.google.firebase.auth.PhoneAuthOptions;
import com.google.firebase.auth.PhoneAuthProvider;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;
import java.lang.ref.WeakReference;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import vn.edu.hcmute.group2.chatapp.BuildConfig;
import vn.edu.hcmute.group2.chatapp.ChatApplication;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.domain.AccountInput;
import vn.edu.hcmute.group2.chatapp.ui.AccountUi;

public final class SessionViewModel extends AndroidViewModel {
    public enum Phase { LOADING, SIGNED_OUT, SIGNED_IN, CONFIGURATION_REQUIRED, ERROR }
    private static final long RESEND_DELAY_SECONDS = 60;
    private static final String PHONE_KEY = "authPhoneInput";

    private final ChatApplication app;
    private final SavedStateHandle saved;
    private final FirebaseAuth auth;
    private final MutableLiveData<Session> session = new MutableLiveData<>(new Session(Phase.LOADING, null, 0));
    private final MutableLiveData<Otp> otp = new MutableLiveData<>();
    private final FirebaseAuth.AuthStateListener listener = this::authChanged;

    private boolean receivedAuthState;
    private String uid;
    private int sessionGeneration;
    private String testPhone;
    private String verificationId;
    private PhoneAuthProvider.ForceResendingToken resendToken;
    private int attempt;
    private boolean requesting;
    private boolean checkingPhone;
    private WeakReference<Activity> otpActivity = new WeakReference<>(null);
    private boolean verifying;
    private long requestStartedAt;

    long resendSeconds() {
        if (verificationId == null) return 0;
        long elapsed = SystemClock.elapsedRealtime() - requestStartedAt;
        return Math.max(0, RESEND_DELAY_SECONDS - TimeUnit.MILLISECONDS.toSeconds(elapsed));
    }

    public SessionViewModel(Application application, SavedStateHandle savedStateHandle) {
        super(application);
        app = (ChatApplication) application;
        saved = savedStateHandle;
        auth = app.auth();
        publishOtp(0);
        if (auth == null) {
            session.setValue(new Session(Phase.CONFIGURATION_REQUIRED, null, 0));
        } else {
            auth.setLanguageCode(locale());
            auth.addAuthStateListener(listener);
        }
    }

    public LiveData<Session> session() { return session; }
    public LiveData<Otp> otp() { return otp; }

    public String phoneInput() {
        String phone = saved.get(PHONE_KEY);
        return phone == null ? "" : phone;
    }

    public void setPhoneInput(String value) {
        saved.set(PHONE_KEY, value);
    }

    public void startOtp(Activity activity, String input) {
        if (auth == null || uid != null || requesting || verifying) {
            return;
        }
        final String phone;
        try {
            phone = AccountInput.phoneE164(input);
        } catch (IllegalArgumentException e) {
            publishOtp(R.string.auth_error_phone);
            return;
        }
        boolean resend = phone.equals(testPhone) && verificationId != null;
        if (resend && resendSeconds() > 0) {
            publishOtp(R.string.auth_error_wait);
            return;
        }
        if (!resend) {
            verificationId = null;
            resendToken = null;
        }
        testPhone = phone;
        requesting = true;
        attempt++;
        otpActivity = new WeakReference<>(activity);
        publishOtp(0);
        if (BuildConfig.USE_LOCAL_EMULATORS) {
            request(activity, resend ? resendToken : null);
            return;
        }
        checkingPhone = true;
        final int requestNumber = attempt;
        final PhoneAuthProvider.ForceResendingToken force = resend ? resendToken : null;
        FirebaseFirestore.getInstance(auth.getApp()).collection("testPhoneAllowlist")
                .document(phone).get(Source.SERVER).addOnCompleteListener(task -> {
                    if (!isCurrent(requestNumber)) return;
                    checkingPhone = false;
                    if (!task.isSuccessful()) {
                        requesting = false;
                        publishOtp(R.string.common_network_error);
                        return;
                    }
                    if (!Boolean.TRUE.equals(task.getResult().get("enabled"))) {
                        requesting = false;
                        publishOtp(R.string.auth_error_test_phone);
                        return;
                    }
                    Activity current = otpActivity.get();
                    if (current == null || current.isFinishing() || current.isDestroyed()) {
                        requesting = false;
                        publishOtp(R.string.common_error);
                        return;
                    }
                    request(current, force);
                });
    }

    public void attach(Activity activity) {
        otpActivity = new WeakReference<>(activity);
        if (auth != null && uid == null && requesting && !checkingPhone && !verifying && testPhone != null) {
            // Firebase replaces the stopped Activity's callbacks while its request remains active.
            request(activity, null);
        }
    }

    public void verify(String digits) {
        if (requesting || verifying || verificationId == null || uid != null) {
            return;
        }
        String code = digits.trim();
        if (!AccountInput.isOtp(code)) {
            publishOtp(R.string.auth_error_code);
            return;
        }
        signIn(PhoneAuthProvider.getCredential(verificationId, code));
    }

    public void changePhone() {
        if (!verifying) {
            resetOtp();
            publishOtp(0);
        }
    }

    public void retrySession() {
        if (uid != null && auth != null && auth.getCurrentUser() != null) {
            bootstrap();
        }
    }

    public void signOut() {
        if (auth != null) {
            vn.edu.hcmute.group2.chatapp.data.repository.Presence.publish(app, false);
            vn.edu.hcmute.group2.chatapp.data.push.ChatPush.disable(app);
            auth.signOut();
            authChanged(auth);
        }
    }

    private void request(Activity activity, @Nullable PhoneAuthProvider.ForceResendingToken force) {
        final int requestNumber = attempt;
        PhoneAuthOptions.Builder options = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(testPhone)
                // Demo codes are entered by hand from the test project or Emulator.
                .setTimeout(0L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(new PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                    @Override
                    public void onVerificationCompleted(@NonNull PhoneAuthCredential credential) {
                        if (isCurrent(requestNumber)) {
                            signIn(credential);
                        }
                    }

                    @Override
                    public void onVerificationFailed(@NonNull FirebaseException e) {
                        if (isCurrent(requestNumber) && !verifying) {
                            requesting = false;
                            publishOtp(errorFor(e));
                        }
                    }

                    @Override
                    public void onCodeSent(@NonNull String id,
                                           @NonNull PhoneAuthProvider.ForceResendingToken token) {
                        if (isCurrent(requestNumber)) {
                            verificationId = id;
                            requestStartedAt = SystemClock.elapsedRealtime();
                            resendToken = token;
                            requesting = false;
                            publishOtp(0);
                        }
                    }

                    @Override
                    public void onCodeAutoRetrievalTimeOut(@NonNull String id) {
                        if (isCurrent(requestNumber) && requesting) {
                            verificationId = id;
                            requestStartedAt = SystemClock.elapsedRealtime();
                            requesting = false;
                            publishOtp(0);
                        }
                    }
                });
        if (force != null) {
            options.setForceResendingToken(force);
        }
        PhoneAuthProvider.verifyPhoneNumber(options.build());
    }

    private void signIn(PhoneAuthCredential credential) {
        if (verifying) {
            return;
        }
        requesting = false;
        checkingPhone = false;
        verifying = true;
        int requestNumber = attempt;
        publishOtp(0);
        auth.signInWithCredential(credential).addOnCompleteListener(task -> {
            if (!isCurrent(requestNumber) || task.isSuccessful()) {
                return;
            }
            verifying = false;
            publishOtp(errorFor(task.getException()));
        });
    }

    private boolean isCurrent(int requestNumber) {
        return requestNumber == attempt && uid == null;
    }

    private void authChanged(FirebaseAuth currentAuth) {
        FirebaseUser user = currentAuth.getCurrentUser();
        String nextUid = user == null ? null : user.getUid();
        if (receivedAuthState && Objects.equals(uid, nextUid)) {
            return;
        }
        boolean signingOut = uid != null && nextUid == null;
        receivedAuthState = true;
        uid = nextUid;
        sessionGeneration++;
        resetOtp();
        if (uid == null) {
            if (signingOut) {
                saved.remove(PHONE_KEY);
            }
            session.setValue(new Session(Phase.SIGNED_OUT, null, 0));
        } else {
            bootstrap();
        }
        publishOtp(0);
    }

    private void bootstrap() {
        int generation = ++sessionGeneration;
        session.setValue(new Session(Phase.LOADING, uid, 0));
        app.accounts().ensureProfile(app.getString(R.string.profile_default_name), locale())
                .addOnCompleteListener(task -> {
                    if (generation != sessionGeneration || uid == null) {
                        return;
                    }
                    session.setValue(task.isSuccessful()
                            ? new Session(Phase.SIGNED_IN, uid, 0)
                            : new Session(Phase.ERROR, uid, AccountUi.errorText(task.getException())));
                });
    }

    private String locale() {
        return "en".equals(app.getResources().getConfiguration().getLocales().get(0).getLanguage())
                ? "en" : "vi";
    }

    private void resetOtp() {
        attempt++;
        testPhone = null;
        verificationId = null;
        resendToken = null;
        requesting = false;
        checkingPhone = false;
        verifying = false;
    }

    private void publishOtp(@StringRes int error) {
        otp.setValue(new Otp(verificationId != null, requesting || verifying, error, requestStartedAt));
    }

    @StringRes
    private static int errorFor(Exception error) {
        if (error instanceof FirebaseNetworkException) {
            return R.string.common_network_error;
        }
        if (error instanceof FirebaseTooManyRequestsException) {
            return R.string.common_quota;
        }
        if (error instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) error).getErrorCode();
            switch (code) {
                case "ERROR_INVALID_VERIFICATION_CODE": return R.string.auth_error_code;
                case "ERROR_SESSION_EXPIRED":
                case "ERROR_INVALID_VERIFICATION_ID": return R.string.auth_error_expired;
                case "ERROR_INVALID_PHONE_NUMBER": return R.string.auth_error_phone;
                case "ERROR_OPERATION_NOT_ALLOWED":
                case "ERROR_APP_NOT_AUTHORIZED":
                case "ERROR_INVALID_APP_CREDENTIAL":
                case "ERROR_MISSING_CLIENT_IDENTIFIER": return R.string.auth_error_provider;
                default: break;
            }
        }
        return R.string.auth_error_verification;
    }

    @Override
    protected void onCleared() {
        sessionGeneration++;
        resetOtp();
        if (auth != null) {
            auth.removeAuthStateListener(listener);
        }
    }

    public static final class Session {
        public final Phase phase;
        public final String uid;
        @StringRes public final int error;

        Session(Phase phase, @Nullable String uid, @StringRes int error) {
            this.phase = phase;
            this.uid = uid;
            this.error = error;
        }
    }

    public static final class Otp {
        public final boolean codeRequested;
        public final boolean busy;
        @StringRes public final int error;

        final long issuedAt;

        Otp(boolean codeRequested, boolean busy, @StringRes int error, long issuedAt) {
            this.issuedAt = issuedAt;
            this.codeRequested = codeRequested;
            this.busy = busy;
            this.error = error;
        }
    }
}
