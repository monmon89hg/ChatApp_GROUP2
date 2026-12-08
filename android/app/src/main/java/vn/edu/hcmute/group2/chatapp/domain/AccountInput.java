package vn.edu.hcmute.group2.chatapp.domain;

public final class AccountInput {
    public static final int NAME_LIMIT = 50;
    public static final int OTP_LENGTH = 6;
    public static final int AVATAR_LIMIT_BYTES = 2 * 1024 * 1024;

    private AccountInput() {}

    /** Accepts a Vietnamese local number or an explicitly prefixed E.164 number. */
    public static String phoneE164(String input) {
        String number = input.trim().replaceAll("[ ()-]", "");
        if (number.matches("0[1-9][0-9]{8}")) {
            return "+84" + number.substring(1);
        }
        if (isE164(number)) {
            return number;
        }
        throw new IllegalArgumentException("Invalid phone number");
    }

    public static boolean isE164(String number) {
        return number != null && number.matches("\\+[1-9][0-9]{7,14}");
    }

    public static boolean isOtp(String code) {
        return code.matches("[0-9]{" + OTP_LENGTH + "}");
    }

    public static String displayName(String input) {
        String name = input.trim();
        if (name.isEmpty() || name.codePoints().allMatch(Character::isWhitespace)
                || name.codePointCount(0, name.length()) > NAME_LIMIT) {
            throw new IllegalArgumentException("Invalid display name");
        }
        return name;
    }
}
