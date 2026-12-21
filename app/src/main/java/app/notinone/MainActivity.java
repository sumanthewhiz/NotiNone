package app.notinone;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class MainActivity extends Screen {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        showScreen(R.layout.main);
        findViewById(R.id.status_card).setClipToOutline(true);
        View.OnClickListener add = v -> startActivity(new Intent(this, PickerActivity.class));
        findViewById(R.id.first_app).setOnClickListener(add);
        findViewById(R.id.add_app).setOnClickListener(add);
        findViewById(R.id.settings).setOnClickListener(v -> openSettings());
        findViewById(R.id.help).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.help).setMessage(R.string.help_text)
                .setNeutralButton(R.string.access, (dialog, which) -> openSettings())
                .setPositiveButton(android.R.string.ok, null).show());
        Switch toggle = findViewById(R.id.filter_switch);
        toggle.setOnClickListener(v -> {
            app.setPaused(!toggle.isChecked());
            showStatus();
        });
    }

    @Override protected void onResume() {
        super.onResume();
        app.connectionChanged = this::showStatus;
        showStatus();
        showApps();
    }

    @Override protected void onPause() {
        app.connectionChanged = null;
        super.onPause();
    }

    private void showStatus() {
        boolean access = NotificationFilter.hasAccess(this);
        boolean connected = access && app.listener() != null;
        boolean empty = app.packages().isEmpty();
        boolean active = connected && !app.paused();

        int label = connected ? R.string.connected_label
                : access ? R.string.offline_label : R.string.setup_label;
        int title = !access ? R.string.setup_title : !connected ? R.string.waiting_title
                : !active ? R.string.paused_title : empty ? R.string.ready_title : R.string.active_title;
        int body = !access ? R.string.setup_body : !connected ? R.string.waiting_body
                : !active ? R.string.paused_body : empty ? R.string.ready_body : R.string.active_body;
        this.<TextView>findViewById(R.id.status_label).setText(label);
        this.<TextView>findViewById(R.id.status_title).setText(title);
        this.<TextView>findViewById(R.id.status_body).setText(body);
        findViewById(R.id.status_dot).setBackgroundTintList(getColorStateList(
                active ? R.color.mint : R.color.amber));
        findViewById(R.id.settings).setVisibility(connected ? View.GONE : View.VISIBLE);
        Switch toggle = findViewById(R.id.filter_switch);
        toggle.setVisibility(connected ? View.VISIBLE : View.GONE);
        toggle.setChecked(active);
    }

    private void openSettings() {
        if (Build.VERSION.SDK_INT >= 30) {
            Intent detail = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                            new ComponentName(this, NotificationFilter.class).flattenToString());
            if (open(detail)) return;
        }
        if (!open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))) {
            Toast.makeText(this, R.string.settings_missing, Toast.LENGTH_LONG).show();
        }
    }

    private boolean open(Intent intent) {
        try {
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            return false;
        }
    }

    private void showApps() {
        LinearLayout list = findViewById(R.id.rule_list);
        list.removeAllViews();
        List<String> packages = new ArrayList<>(app.packages());
        findViewById(R.id.empty).setVisibility(packages.isEmpty() ? View.VISIBLE : View.GONE);
        findViewById(R.id.add_app).setVisibility(packages.isEmpty() ? View.GONE : View.VISIBLE);
        Map<String, String> names = new HashMap<>();
        for (String pkg : packages) names.put(pkg, appName(pkg));
        Collator collator = Collator.getInstance();
        packages.sort((a, b) -> collator.compare(names.get(a), names.get(b)));
        for (String pkg : packages) {
            Rules rules = app.rulesFor(pkg);
            View row = getLayoutInflater().inflate(R.layout.rule_row, list, false);
            row.setClipToOutline(true);
            row.<ImageView>findViewById(R.id.app_icon).setImageDrawable(appIcon(pkg));
            row.<TextView>findViewById(R.id.app_name).setText(names.get(pkg));
            count(row.findViewById(R.id.allow_count), R.string.count_allow, rules.allow.size());
            count(row.findViewById(R.id.disallow_count), R.string.count_disallow, rules.disallow.size());
            row.setOnClickListener(v -> edit(pkg));
            list.addView(row);
        }
    }

    private void count(TextView badge, int text, int size) {
        if (size == 0) badge.setVisibility(View.GONE);
        else badge.setText(getString(text, size));
    }
}
