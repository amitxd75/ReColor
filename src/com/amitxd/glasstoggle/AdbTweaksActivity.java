package com.amitxd.glasstoggle;

import android.animation.LayoutTransition;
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
import com.amitxd.glasstoggle.adb.GlassRunner;
import com.amitxd.glasstoggle.adb.RootRunner;
import com.amitxd.glasstoggle.data.Prefs;
import com.amitxd.glasstoggle.data.Tweak;
import com.amitxd.glasstoggle.ui.UiTheme;

public final class AdbTweaksActivity extends Activity {
    private UiTheme ui;
    private TextView feedback;
    private TextView applyBtn;
    private TextView resetBtn;
    private LinearLayout logCard;
    private TextView logText;
    private final StringBuilder logBuf = new StringBuilder();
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
        LayoutTransition lt = new LayoutTransition();
        lt.setDuration(180);
        lt.enableTransitionType(LayoutTransition.CHANGING);
        col.setLayoutTransition(lt);
        ui.setupEdgeToEdge(scroll, col, 18);

        TextView back = ui.text("‹  Back", 15, ui.accent, ui.medium());
        back.setPadding(ui.dp(8), ui.dp(8), ui.dp(16), ui.dp(8));
        back.setOnClickListener(v -> finish());
        col.addView(back);

        TextView title = ui.text("ADB tweaks", 30, ui.textPrimary, Typeface.create("sans-serif", Typeface.NORMAL));
        title.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(4));
        title.setLetterSpacing(-0.025f);
        col.addView(title);

        TextView sub = ui.text("No root • Applied via local Wireless debugging", 13.5f, ui.textSecondary, Typeface.DEFAULT);
        sub.setPadding(ui.dp(8), 0, ui.dp(8), ui.dp(18));
        col.addView(sub);
        new Thread(() -> {
            boolean r = RootRunner.isRootAvailable();
            if (r) {
                runOnUiThread(() -> sub.setText("Root active • Runs directly via su (no ADB needed)"));
            }
        }).start();

        col.addView(buildActionRow());

        feedback = ui.text("", 12.5f, ui.textSecondary, Typeface.DEFAULT);
        feedback.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), 0);
        feedback.setVisibility(View.GONE);
        col.addView(feedback);

        TextView[] outLog = new TextView[1];
        logCard = ui.logCard(outLog, () -> logBuf.setLength(0));
        logText = outLog[0];
        col.addView(logCard);

        col.addView(ui.sectionHeader(
                "System properties & settings",
                "No root",
                ui.okColor,
                ui.okSoft,
                22));
        col.addView(buildTweaksCard());

        col.addView(ui.noteCard(
                "How ADB tweaks persist",
                "• debug.systemui.gaussblur_level defaults to empty (-1), falling back to persist.sys.oplus.anim_level (3 = low blur).\n"
                        + "• debug.* properties reset on reboot, so keep \"Auto-apply on reboot\" enabled on the home screen — or set persist.sys.oplus.anim_level = 1 or 2 in Root tweaks for reboot-persistent blur without ADB.\n"
                        + "• settings keys (material blur, window blur, wallpaper blur) stay saved across reboots.\n"
                        + "• Wireless debugging turns off automatically right after each run."));

        scroll.addView(col);
        root.addView(scroll);
        setContentView(root);
        ui.playEntrance(col);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private View buildActionRow() {
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        applyBtn = ui.pillButton("Apply", ui.accent, Color.WHITE);
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(0, ui.dp(48), 1f);
        abLp.setMarginEnd(ui.dp(10));
        applyBtn.setOnClickListener(v -> runAdb(true));
        actions.addView(applyBtn, abLp);

        resetBtn = ui.pillButton("Reset", ui.cardColor, ui.textPrimary);
        resetBtn.setOnClickListener(v -> runAdb(false));
        actions.addView(resetBtn, new LinearLayout.LayoutParams(0, ui.dp(48), 1f));
        return actions;
    }

    private LinearLayout buildTweaksCard() {
        LinearLayout card = ui.cosCard();
        for (int i = 0; i < Tweak.ALL.length; i++) {
            final Tweak t = Tweak.ALL[i];
            if (i > 0) card.addView(ui.cosDivider());
            card.addView(ui.toggleRow(t.title, t.settingLabel, t.description,
                    Prefs.getOpt(this, t.prefKey, t.defaultEnabled), 15, 14,
                    (btn, isChecked) -> Prefs.setOpt(this, t.prefKey, isChecked), null, null));
        }
        return card;
    }

    private void appendLog(String line) {
        if (logBuf.length() > 0) logBuf.append('\n');
        logBuf.append(line);
        logText.setText(logBuf.toString());
        if (logCard.getVisibility() != View.VISIBLE) {
            logCard.setVisibility(View.VISIBLE);
        }
    }

    private void setBusy(boolean b) {
        busy = b;
        applyBtn.setEnabled(!b);
        resetBtn.setEnabled(!b);
        float a = b ? 0.55f : 1f;
        applyBtn.setAlpha(a);
        resetBtn.setAlpha(a);
    }

    private void runAdb(boolean enable) {
        if (busy) return;
        logBuf.setLength(0);
        logText.setText("");
        setBusy(true);
        appendLog(enable ? "$ apply adb tweaks" : "$ reset adb tweaks");
        ui.showAnimated(feedback, "Starting…", ui.textSecondary);

        GlassRunner.applyAsync(this, enable, false,
                stepText -> runOnUiThread(() -> {
                    ui.showAnimated(feedback, stepText, ui.textSecondary);
                    appendLog("[STEP] " + stepText);
                }),
                outLine -> runOnUiThread(() -> appendLog(outLine)),
                (ok, msg) -> runOnUiThread(() -> {
                    setBusy(false);
                    appendLog((ok ? "[OK] " : "[ERR] ") + msg);
                    ui.showAnimated(feedback, msg, ok ? ui.okColor : ui.errColor);
                }));
    }
}
