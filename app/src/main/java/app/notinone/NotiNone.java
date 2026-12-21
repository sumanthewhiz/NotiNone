package app.notinone;

import android.app.Application;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class NotiNone extends Application {
    private static final String ALLOW = "allow:";
    private static final String DISALLOW = "disallow:";
    private static final String PAUSED = "paused";

    // Activities and listener callbacks share the main thread and this in-memory index.
    private final Map<String, Rules> rules = new HashMap<>();
    private SharedPreferences preferences;
    private boolean paused;
    private NotificationFilter listener;
    Runnable connectionChanged;

    @Override public void onCreate() {
        super.onCreate();
        preferences = getSharedPreferences("filters", MODE_PRIVATE);
        paused = preferences.getBoolean(PAUSED, false);
        for (String key : preferences.getAll().keySet()) {
            if (!key.startsWith(ALLOW)) continue;
            String pkg = key.substring(ALLOW.length());
            Rules saved = new Rules(preferences.getString(key, ""),
                    preferences.getString(DISALLOW + pkg, ""));
            if (!saved.isEmpty()) rules.put(pkg, saved);
        }
    }

    Set<String> packages() {
        return Collections.unmodifiableSet(rules.keySet());
    }

    Rules rulesFor(String pkg) {
        return rules.getOrDefault(pkg, Rules.EMPTY);
    }

    void save(String pkg, Rules updated) {
        SharedPreferences.Editor editor = preferences.edit();
        if (updated.isEmpty()) {
            rules.remove(pkg);
            editor.remove(ALLOW + pkg).remove(DISALLOW + pkg);
        } else {
            rules.put(pkg, updated);
            editor.putString(ALLOW + pkg, String.join("\n", updated.allow));
            editor.putString(DISALLOW + pkg, String.join("\n", updated.disallow));
        }
        editor.apply();
    }

    boolean paused() {
        return paused;
    }

    void setPaused(boolean paused) {
        this.paused = paused;
        preferences.edit().putBoolean(PAUSED, paused).apply();
    }

    NotificationFilter listener() {
        return listener;
    }

    void setListener(NotificationFilter listener) {
        this.listener = listener;
        if (connectionChanged != null) connectionChanged.run();
    }
}
