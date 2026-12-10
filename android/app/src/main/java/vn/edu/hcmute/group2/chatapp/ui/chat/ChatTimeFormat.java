package vn.edu.hcmute.group2.chatapp.ui.chat;

import android.content.Context;
import android.text.format.DateFormat;
import java.util.Calendar;
import java.util.Date;
import vn.edu.hcmute.group2.chatapp.R;
import vn.edu.hcmute.group2.chatapp.domain.model.MessageType;

public final class ChatTimeFormat {
    private ChatTimeFormat() {}

    public static String formatConversationTime(Context context, long epochMs) {
        if (epochMs <= 0L) {
            return "";
        }
        if (isSameDay(epochMs, System.currentTimeMillis())) {
            return DateFormat.getTimeFormat(context).format(new Date(epochMs));
        }
        if (isYesterday(epochMs, System.currentTimeMillis())) {
            return context.getString(R.string.chat_date_yesterday);
        }
        return DateFormat.getMediumDateFormat(context).format(new Date(epochMs));
    }

    public static String formatMessageTime(Context context, long epochMs) {
        if (epochMs <= 0L) {
            return "";
        }
        return DateFormat.getTimeFormat(context).format(new Date(epochMs));
    }

    public static String formatSearchTimestamp(Context context, long epochMs) {
        if (epochMs <= 0L) {
            return "";
        }
        String time = DateFormat.getTimeFormat(context).format(new Date(epochMs));
        if (isSameDay(epochMs, System.currentTimeMillis())) {
            return context.getString(R.string.chat_date_today) + ", " + time;
        }
        if (isYesterday(epochMs, System.currentTimeMillis())) {
            return context.getString(R.string.chat_date_yesterday) + ", " + time;
        }
        String date = DateFormat.getMediumDateFormat(context).format(new Date(epochMs));
        return date + ", " + time;
    }

    public static String formatDateHeader(Context context, long epochMs) {
        if (epochMs <= 0L) {
            return "";
        }
        if (isSameDay(epochMs, System.currentTimeMillis())) {
            return context.getString(R.string.chat_date_today);
        }
        if (isYesterday(epochMs, System.currentTimeMillis())) {
            return context.getString(R.string.chat_date_yesterday);
        }
        return DateFormat.getMediumDateFormat(context).format(new Date(epochMs));
    }

    public static long dayKey(long epochMs) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(epochMs);
        return cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR);
    }

    public static String mediaLabel(Context context, MessageType type) {
        switch (type) {
            case IMAGE: return context.getString(R.string.chat_preview_image);
            case VIDEO: return context.getString(R.string.chat_preview_video);
            case AUDIO: return context.getString(R.string.chat_preview_audio);
            case FILE: return context.getString(R.string.chat_preview_file);
            default: return "";
        }
    }

    private static boolean isSameDay(long aMs, long bMs) {
        Calendar a = Calendar.getInstance();
        a.setTimeInMillis(aMs);
        Calendar b = Calendar.getInstance();
        b.setTimeInMillis(bMs);
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private static boolean isYesterday(long targetMs, long nowMs) {
        Calendar yesterday = Calendar.getInstance();
        yesterday.setTimeInMillis(nowMs);
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        Calendar target = Calendar.getInstance();
        target.setTimeInMillis(targetMs);
        return target.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR)
                && target.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR);
    }
}
