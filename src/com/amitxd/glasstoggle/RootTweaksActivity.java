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
import com.amitxd.glasstoggle.adb.RootRunner;
import com.amitxd.glasstoggle.data.Prefs;
import com.amitxd.glasstoggle.data.Tweak;
import com.amitxd.glasstoggle.ui.UiTheme;
import java.util.LinkedHashSet;
import java.util.Set;

public final class RootTweaksActivity extends Activity {
    private UiTheme ui;
    private TextView statusLabel;
    private TextView feedback;
    private TextView applyBtn;
    private TextView resetBtn;
    private TextView checkBtn;
    private LinearLayout logCard;
    private TextView logText;
    private final StringBuilder logBuf = new StringBuilder();
    private final TextView[] animPills = new TextView[3];
    private final Set<String> dirtyKeys = new LinkedHashSet<>();
    private int appliedAnimLevel = -1;
    private boolean animLevelDirty = false;
    private boolean persistPinDirty = false;
    private TextView launcherBadge;
    private TextView sysuiBadge;
    private TextView wallpaperBadge;
    private boolean busy = false;
    private boolean rootAvailable = false;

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

        TextView[] outLog = new TextView[1];
        logCard = ui.logCard(outLog, () -> logBuf.setLength(0));
        logText = outLog[0];
        col.addView(logCard);

        col.addView(ui.sectionHeader(
                "System properties",
                "Persists",
                ui.okColor,
                ui.okSoft,
                22));
        col.addView(buildSystemPropsCard());

        boolean pinOn = Prefs.isPersistPinEnabled(this);
        LinearLayout launcherHeader = ui.sectionHeader(
                "AppFeatureProvider · Launcher",
                pinOn ? "Persists" : "Resets on reboot",
                pinOn ? ui.okColor : ui.warnColor,
                pinOn ? ui.okSoft : ui.warnSoft,
                22);
        launcherBadge = (TextView) launcherHeader.getChildAt(1);
        col.addView(launcherHeader);
        col.addView(buildTweaksCard(Tweak.ROOT_LAUNCHER));

        LinearLayout sysuiHeader = ui.sectionHeader(
                "AppFeatureProvider · SystemUI",
                pinOn ? "Persists" : "Resets on reboot",
                pinOn ? ui.okColor : ui.warnColor,
                pinOn ? ui.okSoft : ui.warnSoft,
                22);
        sysuiBadge = (TextView) sysuiHeader.getChildAt(1);
        col.addView(sysuiHeader);
        col.addView(buildTweaksCard(Tweak.ROOT_SYSTEMUI));

        LinearLayout wallpaperHeader = ui.sectionHeader(
                "AppFeatureProvider · Wallpapers",
                pinOn ? "Persists" : "Resets on reboot",
                pinOn ? ui.okColor : ui.warnColor,
                pinOn ? ui.okSoft : ui.warnSoft,
                22);
        wallpaperBadge = (TextView) wallpaperHeader.getChildAt(1);
        col.addView(wallpaperHeader);
        col.addView(buildTweaksCard(Tweak.ROOT_WALLPAPERS));

        col.addView(ui.noteCard(
                "Notes",
                "• Persist pinned is opt-in (off by default) for safety.\n"
                        + "• When ON, Apply pins enabled AppFeatureProvider flags in config_feature.db via SQLite triggers so they survive reboots without root.\n"
                        + "• debug.systemui.gaussblur_level is left to ADB tweaks / BootReceiver to avoid breaking QS animations.\n"
                        + "• Reset drops persistence triggers first, then removes all flags and restores anim_level = 3."));

        scroll.addView(col);
        root.addView(scroll);
        setContentView(root);
        detectRoot();
        ui.playEntrance(col);
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!busy) detectRoot();
    }

    private View buildActionRow() {
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        applyBtn = ui.pillButton("Apply", ui.accent, Color.WHITE);
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(0, ui.dp(48), 1.15f);
        abLp.setMarginEnd(ui.dp(8));
        applyBtn.setOnClickListener(v -> runRoot(true));
        actions.addView(applyBtn, abLp);

        resetBtn = ui.pillButton("Reset", ui.cardColor, ui.textPrimary);
        LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(0, ui.dp(48), 0.85f);
        rbLp.setMarginEnd(ui.dp(8));
        resetBtn.setOnClickListener(v -> runRoot(false));
        actions.addView(resetBtn, rbLp);

        checkBtn = ui.pillButton("Check", ui.subtleFill, ui.textPrimary);
        checkBtn.setOnClickListener(v -> runVerify());
        actions.addView(checkBtn, new LinearLayout.LayoutParams(0, ui.dp(48), 0.85f));
        return actions;
    }

    private LinearLayout buildSystemPropsCard() {
        LinearLayout card = ui.cosCard();
        LinearLayout levelRow = new LinearLayout(this);
        levelRow.setOrientation(LinearLayout.VERTICAL);
        levelRow.setPadding(ui.dp(20), ui.dp(16), ui.dp(20), ui.dp(16));
        levelRow.addView(ui.text("Animation level", 15, ui.textPrimary, ui.medium()));
        TextView levelKey = ui.text("persist.sys.oplus.anim_level", 11.5f, ui.monoColor, Typeface.MONOSPACE);
        levelKey.setPadding(0, ui.dp(2), 0, ui.dp(4));
        levelRow.addView(levelKey);
        TextView levelDesc = ui.text("1 flagship • 2 balanced (album-art blur) • 3 stock", 12.5f, ui.textSecondary, Typeface.DEFAULT);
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
                if (Prefs.getAnimLevel(this) != lvl) {
                    Prefs.setAnimLevel(this, lvl);
                }
                animLevelDirty = (appliedAnimLevel <= 0 || lvl != appliedAnimLevel);
                updateApplyLabel();
                refreshAnimPills();
            });
            animPills[i] = pill;
            pills.addView(pill, plp);
        }
        levelRow.addView(pills);
        card.addView(levelRow);
        card.addView(ui.cosDivider());
        card.addView(ui.toggleRow(
                "Enable persist pinned",
                "config_feature.db SQLite triggers",
                "Optional. Keeps enabled AppFeatureProvider flags after reboot without root. Blur props still use Wireless ADB on boot.",
                Prefs.isPersistPinEnabled(this), 15, 14,
                (btn, isChecked) -> {
                    Prefs.setPersistPinEnabled(this, isChecked);
                    persistPinDirty = true;
                    updatePersistBadges(isChecked);
                    updateApplyLabel();
                }, null, null));
        refreshAnimPills();
        return card;
    }

    private LinearLayout buildTweaksCard(Tweak[] tweaks) {
        LinearLayout card = ui.cosCard();
        for (int i = 0; i < tweaks.length; i++) {
            final Tweak t = tweaks[i];
            if (i > 0) card.addView(ui.cosDivider());
            card.addView(ui.toggleRow(t.title, t.settingLabel, t.description,
                    Prefs.getOpt(this, t.prefKey, t.defaultEnabled), 15, 14,
                    (btn, isChecked) -> {
                        Prefs.setOpt(this, t.prefKey, isChecked);
                        dirtyKeys.add(t.prefKey);
                        updateApplyLabel();
                    }, null, null));
        }
        return card;
    }

    private void updatePersistBadges(boolean pinOn) {
        String label = pinOn ? "Persists" : "Resets on reboot";
        int fg = pinOn ? ui.okColor : ui.warnColor;
        int bg = pinOn ? ui.okSoft : ui.warnSoft;
        if (launcherBadge != null) {
            launcherBadge.setText(label);
            launcherBadge.setTextColor(fg);
            launcherBadge.setBackground(ui.pillBackground(bg));
        }
        if (sysuiBadge != null) {
            sysuiBadge.setText(label);
            sysuiBadge.setTextColor(fg);
            sysuiBadge.setBackground(ui.pillBackground(bg));
        }
        if (wallpaperBadge != null) {
            wallpaperBadge.setText(label);
            wallpaperBadge.setTextColor(fg);
            wallpaperBadge.setBackground(ui.pillBackground(bg));
        }
    }

    private void updateApplyLabel() {
        int count = dirtyKeys.size() + (animLevelDirty ? 1 : 0) + (persistPinDirty ? 1 : 0);
        applyBtn.setText(count > 0 ? "Apply (" + count + ")" : "Apply");
    }

    private void refreshAnimPills() {
        int cur = Prefs.getAnimLevel(this);
        for (int i = 0; i < 3; i++) {
            boolean sel = (i + 1) == cur;
            animPills[i].setTextColor(sel ? ui.accent : ui.textPrimary);
            animPills[i].setBackground(ui.pillBackground(sel ? ui.accentSoft : ui.subtleFill));
        }
    }

    private void appendLog(String line) {
        if (logBuf.length() > 0) logBuf.append('\n');
        logBuf.append(line);
        logText.setText(logBuf.toString());
        if (logCard.getVisibility() != View.VISIBLE) {
            logCard.setVisibility(View.VISIBLE);
        }
    }

    private void updateStatusUi(boolean ok) {
        rootAvailable = ok;
        statusLabel.setText(ok
                ? "Root active • Ready"
                : "Root not granted • Allow ReColor in KernelSU Manager");
        statusLabel.setTextColor(ok ? ui.okColor : ui.warnColor);
        if (!busy) {
            float a = ok ? 1f : 0.72f;
            applyBtn.setAlpha(a);
            resetBtn.setAlpha(a);
        }
    }

    private void setBusy(boolean b) {
        busy = b;
        applyBtn.setEnabled(!b);
        resetBtn.setEnabled(!b);
        checkBtn.setEnabled(!b);
        float a = b ? 0.55f : (rootAvailable ? 1f : 0.72f);
        applyBtn.setAlpha(a);
        resetBtn.setAlpha(a);
        checkBtn.setAlpha(b ? 0.55f : 1f);
    }

    private void detectRoot() {
        new Thread(() -> {
            boolean ok = RootRunner.isRootAvailable();
            int liveAnim = RootRunner.readAnimLevel();
            runOnUiThread(() -> {
                updateStatusUi(ok);
                if (liveAnim >= 1 && liveAnim <= 3) {
                    appliedAnimLevel = liveAnim;
                    if (!animLevelDirty) {
                        Prefs.setAnimLevel(this, liveAnim);
                        refreshAnimPills();
                    }
                }
            });
        }).start();
    }

    private void runVerify() {
        if (busy) return;
        logBuf.setLength(0);
        logText.setText("");
        setBusy(true);
        ui.showAnimated(feedback, "Checking live values…", ui.textSecondary);
        RootRunner.verifyLiveAsync(
                line -> runOnUiThread(() -> {
                    appendLog(line);
                    if (line.startsWith("[PROP] anim_level=")) {
                        try {
                            int v = Integer.parseInt(line.substring("[PROP] anim_level=".length()).trim());
                            if (v >= 1 && v <= 3) {
                                appliedAnimLevel = v;
                                if (!animLevelDirty) {
                                    Prefs.setAnimLevel(this, v);
                                    refreshAnimPills();
                                }
                            }
                        } catch (NumberFormatException ignored) {}
                    }
                }),
                (ok, msg) -> runOnUiThread(() -> {
                    setBusy(false);
                    ui.showAnimated(feedback, msg, ok ? ui.okColor : ui.errColor);
                }));
    }

    private void runRoot(boolean enable) {
        if (busy) return;
        final boolean hasDirty = enable && !persistPinDirty && (!dirtyKeys.isEmpty() || animLevelDirty);
        final Set<String> keysToRun = hasDirty ? new LinkedHashSet<>(dirtyKeys) : null;
        final boolean includeAnim = !hasDirty || animLevelDirty || persistPinDirty;

        logBuf.setLength(0);
        logText.setText("");
        setBusy(true);
        appendLog("$ checking root access...");
        ui.showAnimated(feedback, "Checking root…", ui.textSecondary);

        new Thread(() -> {
            boolean ok = RootRunner.isRootAvailable();
            if (!ok) {
                runOnUiThread(() -> {
                    setBusy(false);
                    updateStatusUi(false);
                    appendLog("[ERR] su denied or timed out");
                    ui.showAnimated(feedback, "Allow ReColor in KernelSU Manager, then try again.", ui.warnColor);
                });
                return;
            }
            runOnUiThread(() -> updateStatusUi(true));
            RootRunner.applyAsync(this, keysToRun, includeAnim, enable,
                    line -> runOnUiThread(() -> appendLog(line)),
                    (doneOk, msg) -> runOnUiThread(() -> {
                        setBusy(false);
                        if (doneOk) {
                            if (includeAnim) {
                                appliedAnimLevel = enable ? Prefs.getAnimLevel(this) : 3;
                                Prefs.setAnimLevel(this, appliedAnimLevel);
                                animLevelDirty = false;
                                refreshAnimPills();
                            }
                            persistPinDirty = false;
                            dirtyKeys.clear();
                            updateApplyLabel();
                        }
                        ui.showAnimated(feedback, msg, doneOk ? ui.okColor : ui.errColor);
                    }));
        }).start();
    }
}
