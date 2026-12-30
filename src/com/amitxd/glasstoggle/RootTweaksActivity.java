package com.amitxd.glasstoggle;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.amitxd.glasstoggle.adb.RootRunner;
import com.amitxd.glasstoggle.data.Prefs;
import com.amitxd.glasstoggle.data.Tweak;
import com.amitxd.glasstoggle.ui.UiTheme;

public final class RootTweaksActivity extends Activity {
    private UiTheme ui;
    private TextView statusLabel;
    private TextView feedback;
    private TextView applyBtn;
    private TextView resetBtn;
    private final TextView[] animPills = new TextView[3];
    private boolean busy = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = new UiTheme(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(ui.bgColor);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFillViewport(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(ui.dp(16), ui.dp(24), ui.dp(16), ui.dp(32));
        col.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ui.setupEdgeToEdge(scroll, col, 18);

        TextView back = ui.text("‹  Back", 15, ui.accent, ui.medium());
        back.setPadding(ui.dp(8), ui.dp(8), ui.dp(16), ui.dp(8));
        back.setOnClickListener(v -> finish());
        col.addView(back);

        TextView title = ui.text("Root tweaks", 30, ui.textPrimary, Typeface.create("sans-serif", Typeface.NORMAL));
        title.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(4));
        title.setLetterSpacing(-0.025f);
        col.addView(title);

        statusLabel = ui.text("Checking root…", 13.5f, ui.textSecondary, Typeface.DEFAULT);
        statusLabel.setPadding(ui.dp(8), 0, ui.dp(8), ui.dp(18));
        col.addView(statusLabel);

        col.addView(buildActionRow());

        feedback = ui.text("", 12.5f, ui.textSecondary, Typeface.DEFAULT);
        feedback.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), 0);
        feedback.setVisibility(View.GONE);
        col.addView(feedback);

        col.addView(ui.sectionLabel("Launcher & animations", 22));
        col.addView(buildLauncherCard());

        col.addView(ui.sectionLabel("SystemUI effects", 22));
        col.addView(buildSystemUiCard());

        scroll.addView(col);
        root.addView(scroll);
        setContentView(root);
        detectRoot();
    }

    @Override
    protected void onResume() {
        super.onResume();
        detectRoot();
    }

    private View buildActionRow() {
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        applyBtn = ui.pillButton("Apply", ui.accent, Color.WHITE);
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(0, ui.dp(48), 1f);
        abLp.setMarginEnd(ui.dp(10));
        applyBtn.setOnClickListener(v -> runRoot(true));
        actions.addView(applyBtn, abLp);

        resetBtn = ui.pillButton("Reset", ui.cardColor, ui.textPrimary);
        resetBtn.setOnClickListener(v -> runRoot(false));
        actions.addView(resetBtn, new LinearLayout.LayoutParams(0, ui.dp(48), 1f));
        return actions;
    }

    private LinearLayout buildLauncherCard() {
        LinearLayout card = ui.cosCard();

        LinearLayout levelRow = new LinearLayout(this);
        levelRow.setOrientation(LinearLayout.VERTICAL);
        levelRow.setPadding(ui.dp(20), ui.dp(16), ui.dp(20), ui.dp(16));
        levelRow.addView(ui.text("Animation level", 15, ui.textPrimary, ui.medium()));
        TextView levelKey = ui.text("persist.sys.oplus.anim_level", 11.5f, ui.monoColor, Typeface.MONOSPACE);
        levelKey.setPadding(0, ui.dp(2), 0, ui.dp(4));
        levelRow.addView(levelKey);
        TextView levelDesc = ui.text("1 flagship • 2 balanced • 3 smooth stock", 12.5f, ui.textSecondary, Typeface.DEFAULT);
        levelDesc.setPadding(0, 0, 0, ui.dp(10));
        levelRow.addView(levelDesc);

        LinearLayout pills = new LinearLayout(this);
        pills.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 3; i++) {
            final int lvl = i + 1;
            TextView pill = ui.pillButton(String.valueOf(lvl), ui.subtleFill, ui.textPrimary);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, ui.dp(38), 1f);
            if (i < 2) plp.setMarginEnd(ui.dp(8));
            pill.setOnClickListener(v -> {
                Prefs.setAnimLevel(this, lvl);
                refreshAnimPills();
            });
            animPills[i] = pill;
            pills.addView(pill, plp);
        }
        levelRow.addView(pills);
        card.addView(levelRow);

        for (Tweak t : Tweak.ROOT_LAUNCHER) {
            card.addView(ui.cosDivider());
            card.addView(ui.toggleRow(t.title, t.settingLabel, t.description,
                    Prefs.getOpt(this, t.prefKey, t.defaultEnabled), 15, 14,
                    (btn, isChecked) -> Prefs.setOpt(this, t.prefKey, isChecked), null, null));
        }

        refreshAnimPills();
        return card;
    }

    private LinearLayout buildSystemUiCard() {
        LinearLayout card = ui.cosCard();
        for (int i = 0; i < Tweak.ROOT_SYSTEMUI.length; i++) {
            final Tweak t = Tweak.ROOT_SYSTEMUI[i];
            if (i > 0) card.addView(ui.cosDivider());
            card.addView(ui.toggleRow(t.title, t.settingLabel, t.description,
                    Prefs.getOpt(this, t.prefKey, t.defaultEnabled), 15, 14,
                    (btn, isChecked) -> Prefs.setOpt(this, t.prefKey, isChecked), null, null));
        }
        return card;
    }

    private void refreshAnimPills() {
        int cur = Prefs.getAnimLevel(this);
        for (int i = 0; i < 3; i++) {
            boolean sel = (i + 1) == cur;
            animPills[i].setTextColor(sel ? ui.accent : ui.textPrimary);
            animPills[i].setBackground(ui.pillBackground(sel ? ui.accentSoft : ui.subtleFill));
        }
    }

    private void detectRoot() {
        new Thread(() -> {
            boolean ok = RootRunner.isRootAvailable();
            runOnUiThread(() -> {
                statusLabel.setText(ok
                        ? "Root active • AppFeatureProvider"
                        : "Grant root to ReColor in KernelSU Manager");
                statusLabel.setTextColor(ok ? ui.okColor : ui.warnColor);
                float a = ok ? 1f : 0.72f;
                applyBtn.setAlpha(a);
                resetBtn.setAlpha(a);
            });
        }).start();
    }

    private void runRoot(boolean enable) {
        if (busy) return;
        busy = true;
        ui.showAnimated(feedback, "Checking root…", ui.textSecondary);
        new Thread(() -> {
            if (!RootRunner.isRootAvailable()) {
                runOnUiThread(() -> {
                    busy = false;
                    statusLabel.setText("Grant root to ReColor in KernelSU Manager");
                    statusLabel.setTextColor(ui.warnColor);
                    ui.showAnimated(feedback, "Allow ReColor in KernelSU Manager, then try again.", ui.warnColor);
                });
                return;
            }
            RootRunner.applyAsync(this, enable,
                    stepText -> runOnUiThread(() -> ui.showAnimated(feedback, stepText, ui.textSecondary)),
                    (ok, msg) -> runOnUiThread(() -> {
                        busy = false;
                        statusLabel.setText("Root active • AppFeatureProvider");
                        statusLabel.setTextColor(ui.okColor);
                        applyBtn.setAlpha(1f);
                        resetBtn.setAlpha(1f);
                        ui.showAnimated(feedback, msg, ok ? ui.okColor : ui.errColor);
                    }));
        }).start();
    }
}
