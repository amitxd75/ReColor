package com.amitxd.glasstoggle;

import android.animation.LayoutTransition;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import com.amitxd.glasstoggle.adb.RootRunner;
import com.amitxd.glasstoggle.data.Prefs;
import com.amitxd.glasstoggle.service.OptimizeService;
import com.amitxd.glasstoggle.ui.LogFormatter;
import com.amitxd.glasstoggle.ui.UiTheme;

public final class OptimizeActivity extends Activity {
    private static final int MAX_LOG_CHARS = 16384;

    private static final class OptItem {
        final String prefKey;
        final String title;
        final String label;
        final String description;
        final boolean defaultOn;
        final int timeoutSec;
        final String command;

        OptItem(String prefKey, String title, String label, String description,
                boolean defaultOn, int timeoutSec, String command) {
            this.prefKey = prefKey;
            this.title = title;
            this.label = label;
            this.description = description;
            this.defaultOn = defaultOn;
            this.timeoutSec = timeoutSec;
            this.command = command;
        }
    }

    private static final OptItem[] ITEMS = {
            new OptItem(
                    "opt_sys_conflicts",
                    "Prop conflict cleanup",
                    "Clear redundant debug.systemui.* props",
                    "Checks persist.sys.oplus.anim_level and ro.oplus.lightos; clears debug.systemui.gaussblur_level and debug.systemui.anim_level when on anim_level 1–2 or Flagship tier.",
                    true,
                    30,
                    "L=$(getprop persist.sys.oplus.anim_level); LO=$(getprop ro.oplus.lightos); "
                            + "if [ \"$L\" = \"1\" ] || [ \"$L\" = \"2\" ] || [ \"$LO\" = \"false\" ]; then "
                            + "setprop debug.systemui.gaussblur_level ''; setprop debug.systemui.anim_level ''; "
                            + "echo \"[OK] Cleared conflicting debug.systemui props (anim_level=$L, lightos=$LO)\"; "
                            + "else echo \"[OK] No prop conflicts (anim_level=$L, lightos=$LO)\"; fi"),
            new OptItem(
                    "opt_sys_art_cleanup",
                    "Clean obsolete ART files",
                    "cmd package art cleanup",
                    "Removes outdated or orphaned dexopt artifacts left behind by app and system updates.",
                    true,
                    120,
                    "cmd package art cleanup"),
            new OptItem(
                    "opt_sys_fstrim",
                    "Storage TRIM",
                    "sm fstrim",
                    "Discards deleted blocks on UFS flash storage so write performance stays consistent (normally runs only while idle and charging).",
                    true,
                    120,
                    "sm fstrim >/dev/null && echo \"[OK] Storage TRIM finished\""),
            new OptItem(
                    "opt_sys_quick_compile",
                    "Quick-compile SystemUI & Launcher",
                    "speed-profile on UI packages",
                    "Recompiles com.android.systemui and com.android.launcher with speed-profile for smoother animations and recents without waiting on every app.",
                    false,
                    180,
                    "cmd package compile -m speed-profile -f com.android.systemui com.android.launcher"),
            new OptItem(
                    "opt_sys_bg_dexopt",
                    "Full ART dexopt",
                    "cmd package bg-dexopt-job",
                    "Compiles app bytecode ahead-of-time using collected profiles. Best after OTA updates; takes 2–5 minutes.",
                    false,
                    600,
                    "cmd package bg-dexopt-job"),
            new OptItem(
                    "opt_sys_trim_caches",
                    "Trim app caches",
                    "pm trim-caches 1G",
                    "Frees up to 1 GB of disposable app cache files without touching logins or app data.",
                    false,
                    60,
                    "pm trim-caches 1G && echo \"[OK] Cache trim requested\"")
    };

    private UiTheme ui;
    private TextView feedback;
    private TextView runBtn;
    private TextView modeBadge;
    private LinearLayout progressCard;
    private TextView progressLabel;
    private TextView progressCount;
    private ProgressBar progressBar;
    private int lastBarColor = 0;
    private LinearLayout logCard;
    private TextView logText;
    private final SpannableStringBuilder renderedLog = new SpannableStringBuilder();
    private boolean busy = false;
    private final OptimizeService.Listener serviceListener = new OptimizeService.Listener() {
        @Override
        public void onStep(int index, int total, String label, String statusText) {
            runOnUiThread(() -> {
                if (!isAliveUi()) return;
                updateProgress(true, index, total, label, true);
                feedback.setVisibility(View.GONE);
                if (total > 0) runBtn.setText("Optimizing (" + (index + 1) + "/" + total + ")…");
            });
        }

        @Override
        public void onOutput(String line) {
            runOnUiThread(() -> appendLog(line));
        }

        @Override
        public void onDone(boolean ok, int completed, int total, String msg) {
            runOnUiThread(() -> {
                if (!isAliveUi()) return;
                setBusy(false);
                updateProgress(false, completed, total, msg, ok);
                feedback.setVisibility(View.GONE);
            });
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = new UiTheme(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(ui.bgColor);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        scroll.setFillViewport(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(ui.dp(16), ui.dp(24), ui.dp(16), ui.dp(32));
        col.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LayoutTransition lt = new LayoutTransition();
        lt.setDuration(260);
        lt.setInterpolator(LayoutTransition.CHANGING, ui.moveEase);
        lt.enableTransitionType(LayoutTransition.CHANGING);
        col.setLayoutTransition(lt);
        ui.setupEdgeToEdge(scroll, col, 18);

        TextView back = ui.text("‹  Back", 15, ui.accent, ui.medium());
        back.setPadding(ui.dp(8), ui.dp(8), ui.dp(16), ui.dp(8));
        back.setOnClickListener(v -> finish());
        col.addView(back);

        TextView title = ui.text("Optimize", 30, ui.textPrimary, Typeface.create("sans-serif", Typeface.NORMAL));
        title.setPadding(ui.dp(8), ui.dp(6), ui.dp(8), ui.dp(4));
        title.setLetterSpacing(-0.025f);
        col.addView(title);

        TextView sub = ui.text("No root • Runs via local Wireless debugging", 13.5f, ui.textSecondary, Typeface.DEFAULT);
        sub.setPadding(ui.dp(8), 0, ui.dp(8), ui.dp(18));
        col.addView(sub);
        new Thread(() -> {
            if (RootRunner.isRootAvailable()) {
                runOnUiThread(() -> {
                    sub.setText("Root active • Runs directly via su (no ADB needed)");
                    if (modeBadge != null) modeBadge.setText("Via root");
                });
            }
        }).start();

        runBtn = ui.pillButton("Run optimize", ui.accent, Color.WHITE);
        runBtn.setOnClickListener(v -> runOptimize());
        col.addView(runBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(48)));

        progressCard = buildProgressCard();
        LinearLayout.LayoutParams pcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pcLp.topMargin = ui.dp(12);
        col.addView(progressCard, pcLp);

        feedback = ui.text("", 12.5f, ui.textSecondary, Typeface.DEFAULT);
        feedback.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), 0);
        feedback.setVisibility(View.GONE);
        col.addView(feedback);

        TextView[] outLog = new TextView[1];
        logCard = ui.logCard(
                outLog,
                () -> {
                    OptimizeService.clearLog();
                    renderedLog.clear();
                },
                () -> {
                    String report = LogFormatter.buildDiagnosticReport(
                            this, "Optimize", null, OptimizeService.getLogSnapshot());
                    ui.shareLogFile("recolor-optimize-log", report);
                });
        logText = outLog[0];
        col.addView(logCard);

        LinearLayout secHeader = ui.sectionHeader(
                "Maintenance tasks",
                "No root",
                ui.okColor,
                ui.okSoft,
                22);
        if (secHeader.getChildCount() > 1 && secHeader.getChildAt(1) instanceof TextView) {
            modeBadge = (TextView) secHeader.getChildAt(1);
        }
        col.addView(secHeader);
        col.addView(buildItemsCard());

        col.addView(ui.noteCard(
                "Notes",
                "• All tasks work over Wireless debugging without root, and automatically use su if root is active.\n"
                        + "• No apps are killed and RAM is never wiped — only real ART, storage, and prop maintenance.\n"
                        + "• Full ART dexopt can take 2–5 minutes; keep the screen on or wait for completion in Logs.\n"
                        + "• Wireless debugging turns off automatically after each run."));

        scroll.addView(col);
        root.addView(scroll);
        setContentView(root);
        ui.playEntrance(col);
    }

    @Override
    protected void onResume() {
        super.onResume();
        syncFromService();
        OptimizeService.setListener(serviceListener);
    }

    @Override
    protected void onPause() {
        OptimizeService.setListener(null);
        super.onPause();
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private LinearLayout buildProgressCard() {
        LinearLayout card = ui.cosCard();
        card.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(14));
        card.setVisibility(View.GONE);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        progressLabel = ui.text("Ready", 13, ui.textPrimary, ui.medium());
        header.addView(progressLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        progressCount = ui.text("0/0", 12, ui.textSecondary, Typeface.MONOSPACE);
        header.addView(progressCount);
        card.addView(header);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressBar.setProgressDrawable(makeProgressDrawable(ui.accent));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(6));
        pbLp.topMargin = ui.dp(10);
        card.addView(progressBar, pbLp);
        return card;
    }

    private Drawable makeProgressDrawable(int fillColor) {
        Drawable track = ui.roundRect(ui.subtleFill, ui.dp(4));
        ClipDrawable fill = new ClipDrawable(ui.roundRect(fillColor, ui.dp(4)), Gravity.START, ClipDrawable.HORIZONTAL);
        LayerDrawable layer = new LayerDrawable(new Drawable[]{track, fill});
        layer.setId(0, android.R.id.background);
        layer.setId(1, android.R.id.progress);
        return layer;
    }

    private void updateProgress(boolean running, int step, int total, String label, boolean ok) {
        if (total <= 0) {
            progressCard.setVisibility(View.GONE);
            return;
        }
        progressCard.setVisibility(View.VISIBLE);
        int shown = running ? Math.min(total, step + 1) : step;
        progressCount.setText(shown + "/" + total);
        progressLabel.setText(label == null ? "" : label);
        progressBar.setMax(total);
        if (running && step == 0) {
            progressBar.setIndeterminate(true);
        } else {
            progressBar.setIndeterminate(false);
            progressBar.setProgress(step, true);
        }
        int color = running ? ui.accent : (ok ? ui.okColor : ui.errColor);
        if (lastBarColor != color) {
            lastBarColor = color;
            progressBar.setProgressDrawable(makeProgressDrawable(color));
        }
        progressLabel.setTextColor(running ? ui.textPrimary : (ok ? ui.okColor : ui.errColor));
    }

    private void syncFromService() {
        String snap = OptimizeService.getLogSnapshot();
        renderedLog.clear();
        if (!snap.isEmpty()) {
            renderedLog.append(LogFormatter.formatConsole(ui, snap));
            logText.setText(renderedLog);
            logCard.setVisibility(View.VISIBLE);
        }
        boolean running = OptimizeService.isRunning();
        int step = OptimizeService.getCurrentStep();
        int total = OptimizeService.getTotalSteps();
        String status = OptimizeService.getLastStatus();
        setBusy(running);
        if (total > 0) {
            updateProgress(running, step, total,
                    running ? OptimizeService.getCurrentLabel() : status,
                    OptimizeService.wasLastOk());
            if (running) runBtn.setText("Optimizing (" + (step + 1) + "/" + total + ")…");
            feedback.setVisibility(View.GONE);
        } else {
            progressCard.setVisibility(View.GONE);
            if (!status.isEmpty()) {
                int color = running ? ui.textSecondary : (OptimizeService.wasLastOk() ? ui.okColor : ui.errColor);
                ui.showAnimated(feedback, status, color);
            }
        }
    }

    private LinearLayout buildItemsCard() {
        LinearLayout card = ui.cosCard();
        for (int i = 0; i < ITEMS.length; i++) {
            final OptItem item = ITEMS[i];
            if (i > 0) card.addView(ui.cosDivider());
            card.addView(ui.toggleRow(
                    item.title,
                    item.label,
                    item.description,
                    Prefs.getOpt(this, item.prefKey, item.defaultOn),
                    15,
                    14,
                    (btn, isChecked) -> Prefs.setOpt(this, item.prefKey, isChecked),
                    null,
                    null));
        }
        return card;
    }

    private boolean isAliveUi() {
        return !isFinishing() && !isDestroyed();
    }

    private void appendLog(String line) {
        if (!isAliveUi()) return;
        LogFormatter.appendConsoleLine(ui, renderedLog, line);
        if (renderedLog.length() > MAX_LOG_CHARS) {
            String snap = OptimizeService.getLogSnapshot();
            renderedLog.clear();
            renderedLog.append(LogFormatter.formatConsole(ui, snap));
        }
        logText.setText(renderedLog);
        if (logCard.getVisibility() != View.VISIBLE) {
            logCard.setVisibility(View.VISIBLE);
        }
        if (logText.getParent() instanceof ScrollView) {
            ScrollView sv = (ScrollView) logText.getParent();
            sv.post(() -> {
                if (isAliveUi()) sv.fullScroll(View.FOCUS_DOWN);
            });
        }
    }

    private void setBusy(boolean b) {
        busy = b;
        runBtn.setEnabled(!b);
        runBtn.setAlpha(b ? 0.55f : 1f);
        runBtn.setText(b ? "Optimizing…" : "Run optimize");
    }

    private void runOptimize() {
        if (busy) return;
        int count = 0;
        for (OptItem item : ITEMS) {
            if (Prefs.getOpt(this, item.prefKey, item.defaultOn)) count++;
        }
        if (count == 0) {
            ui.showAnimated(feedback, "Enable at least one task first.", ui.warnColor);
            return;
        }

        String[] labels = new String[count];
        String[] cmds = new String[count];
        int[] timeouts = new int[count];
        int idx = 0;
        for (OptItem item : ITEMS) {
            if (!Prefs.getOpt(this, item.prefKey, item.defaultOn)) continue;
            labels[idx] = item.title;
            cmds[idx] = item.command;
            timeouts[idx] = item.timeoutSec;
            idx++;
        }

        renderedLog.clear();
        logText.setText("");
        setBusy(true);
        feedback.setVisibility(View.GONE);
        updateProgress(true, 0, count, "Starting…", true);
        OptimizeService.start(this, labels, cmds, timeouts);
    }
}
