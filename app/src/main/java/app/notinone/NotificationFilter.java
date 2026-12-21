package app.notinone;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class NotificationFilter extends NotificationListenerService {
    static boolean hasAccess(Context context) {
        ComponentName name = new ComponentName(context, NotificationFilter.class);
        if (Build.VERSION.SDK_INT >= 27) {
            return context.getSystemService(NotificationManager.class)
                    .isNotificationListenerAccessGranted(name);
        }
        String listeners = Settings.Secure.getString(context.getContentResolver(),
                "enabled_notification_listeners");
        if (listeners != null) {
            for (String entry : listeners.split(":")) {
                if (name.equals(ComponentName.unflattenFromString(entry))) return true;
            }
        }
        return false;
    }

    @Override public void onListenerConnected() {
        ((NotiNone) getApplication()).setListener(this);
    }

    @Override public void onListenerDisconnected() {
        NotiNone app = (NotiNone) getApplication();
        if (app.listener() != this) return;
        app.setListener(null);
        if (hasAccess(this)) {
            try {
                requestRebind(new ComponentName(this, NotificationFilter.class));
            } catch (SecurityException ignored) {
                // Access can be revoked while Android disconnects the listener.
            }
        }
    }

    @Override public void onNotificationPosted(StatusBarNotification posted) {
        NotiNone app = (NotiNone) getApplication();
        if (posted == null || app.paused() || app.listener() != this) return;
        Rules rules = app.rulesFor(posted.getPackageName());
        if (rules.isEmpty() || !posted.isClearable() || posted.isOngoing()) return;
        Notification n = posted.getNotification();
        // Cancelling a summary can also remove children that passed their own rules.
        if ((n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        boolean dismiss;
        try {
            dismiss = rules.decide(content(n)).dismiss();
        } catch (RuntimeException unreadableExtras) {
            // A sender's malformed parcel must not crash the listener or cause a dismissal.
            return;
        }
        if (dismiss) {
            try {
                cancelNotification(posted.getKey());
            } catch (SecurityException ignored) {
                // Android may have withdrawn access since delivery.
            }
        }
    }

    static List<CharSequence> content(Notification n) {
        Bundle extras = n.extras;
        if (extras == null) return Collections.emptyList();
        List<CharSequence> parts = new ArrayList<>(10);
        parts.add(extras.getCharSequence(Notification.EXTRA_TITLE));
        parts.add(extras.getCharSequence(Notification.EXTRA_TITLE_BIG));
        parts.add(extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE));
        parts.add(extras.getCharSequence(Notification.EXTRA_TEXT));
        parts.add(extras.getCharSequence(Notification.EXTRA_BIG_TEXT));
        parts.add(extras.getCharSequence(Notification.EXTRA_SUB_TEXT));
        parts.add(extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT));
        CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if (lines != null) Collections.addAll(parts, lines);

        // A chat update usually repeats its history. Only the last message is new.
        Parcelable[] messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES);
        if (messages != null && messages.length != 0
                && messages[messages.length - 1] instanceof Bundle last) {
            parts.add(last.getCharSequence("text"));
            parts.add(last.getCharSequence("sender"));
        }
        return parts;
    }
}
