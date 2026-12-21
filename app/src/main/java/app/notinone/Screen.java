package app.notinone;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.TextView;

abstract class Screen extends Activity {
    NotiNone app;

    void showScreen(int layout) {
        app = (NotiNone) getApplication();
        FrameLayout frame = new FrameLayout(this);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            frame.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }
        int width = getResources().getConfiguration().screenWidthDp > 640
                ? dp(640) : FrameLayout.LayoutParams.MATCH_PARENT;
        frame.addView(getLayoutInflater().inflate(layout, frame, false),
                new FrameLayout.LayoutParams(width, FrameLayout.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER_HORIZONTAL));
        setContentView(frame);
        View back = findViewById(R.id.back);
        if (back != null) back.setOnClickListener(v -> finish());
    }

    int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    String appName(String pkg) {
        PackageManager pm = getPackageManager();
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    Drawable appIcon(String pkg) {
        PackageManager pm = getPackageManager();
        try {
            return pm.getApplicationIcon(pkg);
        } catch (PackageManager.NameNotFoundException e) {
            return pm.getDefaultActivityIcon();
        }
    }

    void edit(String pkg) {
        startActivity(new Intent(this, RuleActivity.class).putExtra(Intent.EXTRA_PACKAGE_NAME, pkg));
    }

    static void watch(TextView field, Runnable update) {
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { update.run(); }
        });
    }
}
