package app.notinone;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.window.OnBackInvokedDispatcher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class RuleActivity extends Screen {
    private String pkg;
    private Rules saved;
    private Keywords allow;
    private Keywords disallow;
    private EditText sample;
    private TextView verdict;
    private Button save;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        showScreen(R.layout.editor);
        pkg = getIntent().getStringExtra(Intent.EXTRA_PACKAGE_NAME);
        if (pkg == null) {
            finish();
            return;
        }
        saved = app.rulesFor(pkg);
        this.<ImageView>findViewById(R.id.app_icon).setImageDrawable(appIcon(pkg));
        this.<TextView>findViewById(R.id.app_name).setText(appName(pkg));
        this.<TextView>findViewById(R.id.package_name).setText(pkg);
        allow = new Keywords(true, state);
        disallow = new Keywords(false, state);
        sample = findViewById(R.id.sample);
        verdict = findViewById(R.id.verdict);
        save = findViewById(R.id.save);
        save.setOnClickListener(v -> {
            Rules rules = draft();
            if (rules.isEmpty()) confirmDelete();
            else store(rules);
        });
        View delete = findViewById(R.id.delete);
        delete.setVisibility(saved.isEmpty() ? View.GONE : View.VISIBLE);
        delete.setOnClickListener(v -> confirmDelete());
        findViewById(R.id.back).setOnClickListener(v -> leave());
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::leave);
        }
        watch(sample, this::update);
        ScrollView scroll = findViewById(R.id.editor_scroll);
        scroll.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (sample.isFocused() && b < ob) scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        });
        update();
    }

    private Rules draft() {
        return new Rules(allow.text(), disallow.text());
    }

    private void update() {
        Rules rules = draft();
        boolean enabled = !rules.isEmpty() || !saved.isEmpty();
        save.setEnabled(enabled);
        save.setAlpha(enabled ? 1f : 0.45f);
        save.setText(rules.isEmpty() && !saved.isEmpty() ? R.string.delete : R.string.save);
        Rules.Decision result = rules.decide(Collections.singleton(sample.getText()));
        boolean blank = result == Rules.Decision.UNREADABLE;
        verdict.setText(switch (result) {
            case ALLOWED -> R.string.test_allowed;
            case NOT_ON_ALLOW_LIST -> R.string.test_no_allow;
            case DISALLOWED -> R.string.test_disallowed;
            case NO_BLOCK -> R.string.test_default;
            case UNREADABLE -> R.string.test_empty;
        });
        verdict.setTextColor(getColor(blank ? R.color.muted : result.dismiss() ? R.color.hide : R.color.keep));
        verdict.setCompoundDrawablesRelativeWithIntrinsicBounds(
                blank ? 0 : result.dismiss() ? R.drawable.ic_hide : R.drawable.ic_keep, 0, 0, 0);
    }

    private void store(Rules rules) {
        app.save(pkg, rules);
        finish();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this).setTitle(R.string.delete)
                .setMessage(getString(R.string.delete_confirm, appName(pkg)))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> store(Rules.EMPTY)).show();
    }

    // Android 13+ uses the platform OnBackInvokedDispatcher registered in onCreate.
    @SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() {
        leave();
    }

    private void leave() {
        Rules current = draft();
        if (saved.allow.equals(current.allow) && saved.disallow.equals(current.disallow)) {
            finish();
        } else {
            new AlertDialog.Builder(this).setTitle(R.string.unsaved)
                    .setNegativeButton(R.string.editing, null)
                    .setPositiveButton(R.string.discard, (dialog, which) -> finish()).show();
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        allow.saveState(state);
        disallow.saveState(state);
    }

    private final class Keywords {
        final String key;
        final int color;
        final int background;
        final ChipGroup chips;
        final EditText input;
        final ArrayList<String> words = new ArrayList<>();

        Keywords(boolean positive, Bundle state) {
            key = positive ? "allow" : "disallow";
            color = positive ? R.color.keep : R.color.hide;
            background = positive ? R.color.keep_soft : R.color.hide_soft;
            View group = findViewById(positive ? R.id.allow_group : R.id.disallow_group);
            chips = group.findViewById(R.id.keywords);
            input = group.findViewById(R.id.input);
            input.setId(positive ? R.id.allow_input : R.id.disallow_input);
            TextView title = group.findViewById(R.id.keyword_title);
            title.setText(positive ? R.string.allow : R.string.disallow);
            title.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    positive ? R.drawable.ic_keep : R.drawable.ic_hide, 0, 0, 0);
            group.<TextView>findViewById(R.id.keyword_hint)
                    .setText(positive ? R.string.allow_hint : R.string.disallow_hint);
            ImageButton add = group.findViewById(R.id.add_keyword);
            add.setContentDescription(getString(positive ? R.string.add_allow : R.string.add_disallow));
            add.setOnClickListener(v -> add());
            if (state != null && state.containsKey(key)) {
                words.addAll(state.getStringArrayList(key));
                input.setText(state.getString(key + "_pending"));
            } else {
                words.addAll(positive ? saved.allow : saved.disallow);
            }
            render();
            input.setOnEditorActionListener((field, action, event) -> {
                if (action != EditorInfo.IME_ACTION_NEXT
                        && (event == null || event.getKeyCode() != KeyEvent.KEYCODE_ENTER)) return false;
                if (event == null || event.getAction() == KeyEvent.ACTION_DOWN) {
                    if (field.length() > 0) add();
                    else (positive ? disallow.input : sample).requestFocus();
                }
                return true;
            });
            watch(input, RuleActivity.this::update);
        }

        void saveState(Bundle state) {
            state.putStringArrayList(key, new ArrayList<>(words));
            state.putString(key + "_pending", input.getText().toString());
        }

        String text() {
            return String.join("\n", words) + "\n" + input.getText();
        }

        void add() {
            List<String> updated = Rules.keywords(text());
            words.clear();
            words.addAll(updated);
            input.setText("");
            render();
            input.requestFocus();
        }

        void render() {
            chips.removeAllViews();
            for (String word : words) {
                Button chip = (Button) getLayoutInflater().inflate(R.layout.chip, chips, false);
                chip.setText(word);
                chip.setContentDescription(getString(R.string.remove_word, word));
                chip.setTextColor(getColor(color));
                chip.setCompoundDrawableTintList(getColorStateList(color));
                chip.setBackgroundTintList(getColorStateList(background));
                chip.setOnClickListener(v -> {
                    words.remove(word);
                    chips.removeView(v);
                    update();
                });
                chips.addView(chip);
            }
        }
    }
}
