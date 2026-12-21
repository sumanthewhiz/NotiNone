package app.notinone;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class ScreenTest {
    private static final String SHOP = "example.shop";

    private Intent editor() {
        return new Intent(RuntimeEnvironment.getApplication(), RuleActivity.class)
                .putExtra(Intent.EXTRA_PACKAGE_NAME, SHOP);
    }

    @Test public void dashboardRequiresAccessAndConnectionThenCanPause() {
        MainActivity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        main.findViewById(R.id.settings).performClick();
        Intent deepLink = shadowOf(main).getNextStartedActivity();
        ComponentName component = new ComponentName(main, NotificationFilter.class);
        assertEquals(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS, deepLink.getAction());
        assertEquals(component.flattenToString(),
                deepLink.getStringExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME));
        shadowOf(main.getSystemService(NotificationManager.class))
                .setNotificationListenerAccessGranted(component, true);
        NotificationFilter filter = Robolectric.buildService(NotificationFilter.class).create().get();
        filter.onListenerConnected();
        assertEquals(View.GONE, main.findViewById(R.id.settings).getVisibility());
        main.findViewById(R.id.filter_switch).performClick();
        assertTrue(main.app.paused());
        main.findViewById(R.id.filter_switch).performClick();
        assertFalse(main.app.paused());
    }

    @Test @Config(sdk = 26)
    public void listsLauncherAppsBeforeAccessAndUsesTheSystemListOnOreo() throws Exception {
        MainActivity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        main.findViewById(R.id.settings).performClick();
        assertEquals(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
                shadowOf(main).getNextStartedActivity().getAction());
        ResolveInfo shop = new ResolveInfo();
        shop.activityInfo = new ActivityInfo();
        shop.activityInfo.packageName = SHOP;
        shop.activityInfo.name = "StoreActivity";
        shop.activityInfo.applicationInfo = new ApplicationInfo();
        shop.activityInfo.applicationInfo.packageName = SHOP;
        shop.activityInfo.applicationInfo.nonLocalizedLabel = "Parcel Post";
        shadowOf(main.getPackageManager()).addResolveInfoForIntent(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), shop);
        main.findViewById(R.id.first_app).performClick();
        assertEquals(new ComponentName(main, PickerActivity.class),
                shadowOf(main).getNextStartedActivity().getComponent());
        selectShop();
    }

    @Test public void picksAnActiveSenderWithoutALauncherIcon() throws Exception {
        NotificationFilter filter = Robolectric.buildService(NotificationFilter.class).create().get();
        filter.onListenerConnected();
        shadowOf(filter).addActiveNotification(SHOP, 1, new Notification());
        shadowOf(filter).addActiveNotification(SHOP, 2, new Notification());
        selectShop();
    }

    private void selectShop() throws Exception {
        try (ActivityController<PickerActivity> controller =
                     Robolectric.buildActivity(PickerActivity.class).setup()) {
            PickerActivity picker = controller.get();
            picker.<EditText>findViewById(R.id.search).setText("Example.Sh");
            ListView list = picker.findViewById(R.id.apps);
            for (int i = 0; i < 200 && list.getCount() == 0; i++) {
                Thread.sleep(10);
                shadowOf(Looper.getMainLooper()).idle();
            }
            assertEquals(1, list.getCount());
            list.performItemClick(list.getChildAt(0), 0, 0);
            Intent next = shadowOf(picker).getNextStartedActivity();
            assertEquals(SHOP, next.getStringExtra(Intent.EXTRA_PACKAGE_NAME));
        }
    }

    @Test public void pendingKeywordsSurviveRotationAndPreviewMatchesTheListener() {
        ActivityController<RuleActivity> controller =
                Robolectric.buildActivity(RuleActivity.class, editor()).setup();
        RuleActivity screen = controller.get();
        assertFalse(screen.findViewById(R.id.save).isEnabled());
        screen.<EditText>findViewById(R.id.allow_input).setText("order, delivered, ORDER");
        View allow = screen.findViewById(R.id.allow_group);
        allow.findViewById(R.id.add_keyword).performClick();
        ChipGroup group = allow.findViewById(R.id.keywords);
        assertEquals(2, group.getChildCount());
        group.getChildAt(1).performClick();
        screen.<EditText>findViewById(R.id.disallow_input).setText("coupon");
        screen = controller.recreate().get();
        screen.<EditText>findViewById(R.id.sample).setText("Order coupon");
        assertEquals(screen.getString(R.string.test_disallowed),
                screen.<TextView>findViewById(R.id.verdict).getText().toString());
        screen.findViewById(R.id.save).performClick();

        NotificationFilter filter = Robolectric.buildService(NotificationFilter.class).create().get();
        filter.onListenerConnected();
        Notification post = new Notification.Builder(screen.app, "orders")
                .setContentTitle("Order coupon").build();
        shadowOf(filter).addActiveNotification(SHOP, 1, post);
        filter.onNotificationPosted(filter.getActiveNotifications()[0]);
        assertEquals(0, filter.getActiveNotifications().length);

        RuleActivity reopened = Robolectric.buildActivity(RuleActivity.class, editor()).setup().get();
        assertEquals(1, reopened.findViewById(R.id.allow_group)
                .<ChipGroup>findViewById(R.id.keywords).getChildCount());
        assertEquals(0, reopened.<EditText>findViewById(R.id.sample).length());
        reopened.findViewById(R.id.delete).performClick();
        assertFalse(reopened.app.rulesFor(SHOP).isEmpty());
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue(reopened.app.rulesFor(SHOP).isEmpty());
    }
}
