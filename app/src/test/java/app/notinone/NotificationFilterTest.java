package app.notinone;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Instrumentation;
import android.app.Notification;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class NotificationFilterTest {
    private static final String SHOP = "example.shop";
    private NotiNone app;
    private NotificationFilter listener;
    private int nextId;

    @Before public void connect() {
        app = (NotiNone) RuntimeEnvironment.getApplication();
        listener = Robolectric.buildService(NotificationFilter.class).create().get();
        listener.onListenerConnected();
    }

    private Notification message(String title, String text) {
        return new Notification.Builder(app, "orders")
                .setContentTitle(title).setContentText(text).build();
    }

    private boolean remains(String pkg, Notification notification) {
        String key = shadowOf(listener).addActiveNotification(pkg, ++nextId, notification);
        StatusBarNotification posted = listener.getActiveNotifications(new String[]{key})[0];
        listener.onNotificationPosted(posted);
        return listener.getActiveNotifications(new String[]{key}).length != 0;
    }

    @Test public void cancelsOnlyTheMatchingPostAndPicksUpChangesImmediately() {
        app.save(SHOP, new Rules("order", "promo"));
        assertTrue(remains("example.mail", message("Shop", "Promo")));
        assertTrue(remains(SHOP, message("Order", "Delivered")));
        assertFalse(remains(SHOP, message("Order", "PROMO today")));
        assertFalse(remains(SHOP, message("Shop", "New arrivals")));
        assertEquals(2, listener.getActiveNotifications().length);

        app.setPaused(true);
        assertTrue(remains(SHOP, message("Order", "Promo")));
        app.setPaused(false);
        app.save(SHOP, new Rules("", "stock"));
        assertTrue(remains(SHOP, message("Other", "Promo")));
        assertFalse(remains(SHOP, message("Back in stock", "Shoes")));
        app.save(SHOP, Rules.EMPTY);
        assertTrue(remains(SHOP, message("Back in stock", "Shoes")));
    }

    @Test public void matchesExpandedAndInboxTextAndDoesNotReplayOldMessages() {
        app.save(SHOP, new Rules("", "promo"));
        Notification big = message("Shop", "Read more");
        big.extras.putCharSequence(Notification.EXTRA_BIG_TEXT, "New promo");
        assertFalse(remains(SHOP, big));
        Notification inbox = message("Shop", "2 updates");
        inbox.extras.putCharSequenceArray(Notification.EXTRA_TEXT_LINES, new String[]{"Order", "Promo"});
        assertFalse(remains(SHOP, inbox));

        Bundle old = new Bundle();
        old.putCharSequence("text", "Promo");
        Bundle current = new Bundle();
        current.putCharSequence("text", "Delivery today");
        Notification chat = message("Shop", null);
        chat.extras.putParcelableArray(Notification.EXTRA_MESSAGES, new Bundle[]{old, current});
        assertTrue(remains(SHOP, chat));
        chat.extras.putParcelableArray(Notification.EXTRA_MESSAGES, new Bundle[]{current, old});
        assertFalse(remains(SHOP, chat));
    }

    @Test public void doesNotDismissSummariesOrProtectedNotifications() {
        app.save(SHOP, new Rules("order", ""));
        for (int flag : new int[]{Notification.FLAG_ONGOING_EVENT,
                Notification.FLAG_NO_CLEAR, Notification.FLAG_GROUP_SUMMARY}) {
            Notification n = message("Shop", "Three alerts");
            n.flags |= flag;
            assertTrue(remains(SHOP, n));
        }
        assertTrue(remains(SHOP, new Notification()));
    }

    @Test public void reconstructsBothListsAndPauseStateFromPrivateStorage() throws Exception {
        app.save(SHOP, new Rules("order,shipped", "promo"));
        app.save("example.mail", new Rules("", "digest"));
        app.setPaused(true);
        NotiNone restarted = (NotiNone) Instrumentation.newApplication(NotiNone.class, app.getBaseContext());
        restarted.onCreate();
        assertTrue(restarted.paused());
        assertEquals(app.rulesFor(SHOP).allow, restarted.rulesFor(SHOP).allow);
        assertEquals(app.rulesFor(SHOP).disallow, restarted.rulesFor(SHOP).disallow);
        assertEquals(app.rulesFor("example.mail").disallow, restarted.rulesFor("example.mail").disallow);
    }
}
