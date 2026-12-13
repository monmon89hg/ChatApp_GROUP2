
package vn.edu.hcmute.group2.chatapp.ui.language;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

public final class LanguageManager {

    public static final String VIETNAMESE = "vi";
    public static final String ENGLISH = "en";

    private LanguageManager() {
    }

    public static void setLanguage(String languageCode) {
        if (!VIETNAMESE.equals(languageCode)
                && !ENGLISH.equals(languageCode)) {
            return;
        }

        AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(languageCode)
        );
    }

    public static String getCurrentLanguage() {
        LocaleListCompat locales =
                AppCompatDelegate.getApplicationLocales();

        if (!locales.isEmpty() && locales.get(0) != null) {
            return locales.get(0).getLanguage();
        }

        return LocaleListCompat.getDefault()
                .get(0).getLanguage();
    }

    public static boolean isVietnamese() {
        return VIETNAMESE.equals(getCurrentLanguage());
    }
}
