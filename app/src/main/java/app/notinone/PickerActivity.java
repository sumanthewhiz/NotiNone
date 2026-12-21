package app.notinone;

import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;
import android.util.LruCache;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class PickerActivity extends Screen {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final LruCache<String, Drawable> icons = new LruCache<>(32);
    private final List<Entry> all = new ArrayList<>();
    private final AppAdapter adapter = new AppAdapter();
    private EditText search;
    private boolean loaded;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        showScreen(R.layout.picker);
        search = findViewById(R.id.search);
        watch(search, this::filter);
        findViewById(R.id.clear).setOnClickListener(v -> search.setText(""));
        ListView list = findViewById(R.id.apps);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, row, index, id) -> {
            edit(adapter.getItem(index).pkg);
            finish();
        });
        NotificationFilter listener = app.listener();
        Set<String> packages = new HashSet<>(app.packages());
        worker.execute(() -> load(packages, listener));
    }

    private void load(Set<String> packages, NotificationFilter listener) {
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo info : getPackageManager().queryIntentActivities(launcher, 0)) {
            packages.add(info.activityInfo.packageName);
        }
        if (listener != null) {
            try {
                StatusBarNotification[] current = listener.getActiveNotifications();
                if (current != null) {
                    for (StatusBarNotification item : current) packages.add(item.getPackageName());
                }
            } catch (SecurityException ignored) {
                // The user may have just turned off access.
            }
        }
        packages.remove(getPackageName());
        List<Entry> entries = new ArrayList<>();
        for (String pkg : packages) {
            if (Thread.currentThread().isInterrupted()) return;
            entries.add(new Entry(pkg, appName(pkg)));
        }
        Collator byName = Collator.getInstance();
        entries.sort((a, b) -> byName.compare(a.name, b.name));
        runOnUiThread(() -> {
            if (isDestroyed() || isFinishing()) return;
            all.addAll(entries);
            loaded = true;
            findViewById(R.id.loading).setVisibility(View.GONE);
            filter();
        });
    }

    private void filter() {
        String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        findViewById(R.id.clear).setVisibility(search.length() == 0 ? View.GONE : View.VISIBLE);
        adapter.items.clear();
        for (Entry entry : all) {
            if (entry.searchText.contains(query)) adapter.items.add(entry);
        }
        adapter.notifyDataSetChanged();
        this.<ListView>findViewById(R.id.apps).setSelection(0);
        findViewById(R.id.no_results).setVisibility(
                loaded && adapter.items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }

    private static final class Entry {
        final String pkg;
        final String name;
        final String searchText;

        Entry(String pkg, String name) {
            this.pkg = pkg;
            this.name = name;
            searchText = (name + "\n" + pkg).toLowerCase(Locale.ROOT);
        }
    }

    private final class AppAdapter extends BaseAdapter {
        final List<Entry> items = new ArrayList<>();

        @Override public int getCount() { return items.size(); }
        @Override public Entry getItem(int position) { return items.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View row, ViewGroup parent) {
            if (row == null) row = getLayoutInflater().inflate(R.layout.picker_row, parent, false);
            Entry entry = getItem(position);
            row.<TextView>findViewById(R.id.app_name).setText(entry.name);
            row.<TextView>findViewById(R.id.package_name).setText(entry.pkg);
            row.findViewById(R.id.configured).setVisibility(
                    app.rulesFor(entry.pkg).isEmpty() ? View.GONE : View.VISIBLE);
            ImageView icon = row.findViewById(R.id.app_icon);
            icon.setTag(entry.pkg);
            Drawable cached = icons.get(entry.pkg);
            icon.setImageDrawable(cached);
            if (cached == null && !worker.isShutdown()) {
                worker.execute(() -> {
                    Drawable drawable = appIcon(entry.pkg);
                    runOnUiThread(() -> {
                        if (isDestroyed()) return;
                        icons.put(entry.pkg, drawable);
                        if (entry.pkg.equals(icon.getTag())) icon.setImageDrawable(drawable);
                    });
                });
            }
            return row;
        }
    }
}
