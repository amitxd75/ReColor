package com.amitxd.glasstoggle;

import android.animation.LayoutTransition;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import com.amitxd.glasstoggle.adb.GlassRunner;
import com.amitxd.glasstoggle.adb.RootRunner;
import com.amitxd.glasstoggle.data.Prefs;
import com.amitxd.glasstoggle.data.TweakCatalog;
import com.amitxd.glasstoggle.service.PairingReplyReceiver;
import com.amitxd.glasstoggle.ui.UiTheme;

public final class MainActivity extends Activity {
    private UiTheme ui;
    private ScrollView scroll;
    private Switch blurSwitch;
    private TextView blurSub;
    private TextView applyBtn;
    private TextView offBtn;
    private TextView feedback;
    private TextView pairSectionLabel;
    private LinearLayout pairCard;
    private EditText codeInput;
    private boolean busy = false;
    private boolean ignoreSwitch = false;
    private boolean rootReady = false;
    private TextView adbBadge;
    private TextView optBadge;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ui = new UiTheme(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(ui.bgColor);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setFillViewport(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(ui.dp(16), ui.dp(24), ui.dp(16), ui.dp(32));
        col.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LayoutTransition lt = new LayoutTransition();
        lt.setDuration(220);
        lt.enableTransitionType(LayoutTransition.CHANGING);
        col.setLayoutTransition(lt);
        ui.setupEdgeToEdge(scroll, col, 28);

        col.addView(buildHeader());

        TextView bigTitle = ui.text("ReColor", 32, ui.textPrimary, Typeface.create("sans-serif", Typeface.NORMAL));
        bigTitle.setPadding(ui.dp(8), ui.dp(18), ui.dp(8), ui.dp(4));
        bigTitle.setLetterSpacing(-0.025f);
        col.addView(bigTitle);

        TextView bigSub = ui.text("Blur, animations & curated ColorOS flags", 14, ui.textSecondary, Typeface.DEFAULT);
        bigSub.setPadding(ui.dp(8), 0, ui.dp(8), ui.dp(18));
        col.addView(bigSub);

        col.addView(ui.sectionLabel("ADB tweaks", 6));
        col.addView(buildControlCard());
        col.addView(buildActionRow());

        pairSectionLabel = ui.sectionLabel("Setup required", 24);
        col.addView(pairSectionLabel);
        pairCard = buildPairingCard();
        col.addView(pairCard);

        col.addView(ui.sectionLabel("Tweaks", 26));
        col.addView(buildNavigationCard());

        TextView foot = ui.text(
                "Add the \"Glass UI\" tile to Control Center to toggle blur anytime. "
                        + "Wireless debugging is turned off automatically after each ADB run.",
                12, ui.textTertiary, Typeface.DEFAULT);
        foot.setPadding(ui.dp(12), ui.dp(14), ui.dp(12), 0);
        foot.setLineSpacing(ui.dp(3), 1f);
        col.addView(foot);

        col.addView(buildRepoRow());

        scroll.addView(col);
        root.addView(scroll);
        setContentView(root);
        refreshStatus();
        ui.playEntrance(col);
    }

    private View buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(ui.dp(8), 0, ui.dp(8), 0);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_launcher);
        icon.setBackground(ui.roundRect(ui.subtleFill, ui.dp(12)));
        icon.setClipToOutline(true);
        header.addView(icon, new LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)));
        return header;
    }

    private LinearLayout buildControlCard() {
        LinearLayout card = ui.cosCard();

        Switch[] outBlur = new Switch[1];
        TextView[] outSub = new TextView[1];
        card.addView(ui.toggleRow("Gaussian blur", null, "Checking status…", false, 16.5f, 18,
                (btn, isChecked) -> {
                    if (!ignoreSwitch) runToggle(isChecked);
                }, outBlur, outSub));
        blurSwitch = outBlur[0];
        blurSub = outSub[0];

        card.addView(ui.cosDivider());
        card.addView(ui.toggleRow("Auto-apply on reboot", null, "Re-runs selected ADB tweaks after restart",
                Prefs.isAutoBootEnabled(this), 15, 14,
                (btn, isChecked) -> {
                    Prefs.setAutoBootEnabled(this, isChecked);
                    refreshStatus();
                }, null, null));

        feedback = ui.text("", 12.5f, ui.textSecondary, Typeface.DEFAULT);
        feedback.setPadding(ui.dp(20), 0, ui.dp(20), ui.dp(16));
        feedback.setVisibility(View.GONE);
        card.addView(feedback);
        return card;
    }

    private View buildActionRow() {
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ui.dp(12);
        actions.setLayoutParams(lp);

        applyBtn = ui.pillButton("Apply blur", ui.accent, Color.WHITE);
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(0, ui.dp(48), 1f);
        abLp.setMarginEnd(ui.dp(10));
        applyBtn.setOnClickListener(v -> runToggle(true));
        actions.addView(applyBtn, abLp);

        offBtn = ui.pillButton("Reset", ui.cardColor, ui.textPrimary);
        offBtn.setOnClickListener(v -> runToggle(false));
        actions.addView(offBtn, new LinearLayout.LayoutParams(0, ui.dp(48), 1f));
        return actions;
    }

    private LinearLayout buildPairingCard() {
        LinearLayout card = ui.cosCard();

        LinearLayout step1 = new LinearLayout(this);
        step1.setOrientation(LinearLayout.VERTICAL);
        step1.setPadding(ui.dp(20), ui.dp(18), ui.dp(20), ui.dp(14));
        step1.addView(ui.text("Step 1 · Open Wireless debugging", 15, ui.textPrimary, ui.medium()));
        TextView s1Desc = ui.text("Turn it on, then tap \"Pair device with pairing code\".", 12.5f, ui.textSecondary, Typeface.DEFAULT);
        s1Desc.setPadding(0, ui.dp(3), 0, ui.dp(12));
        step1.addView(s1Desc);
        TextView openDevBtn = ui.pillButton("Open settings", ui.subtleFill, ui.textPrimary);
        openDevBtn.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(44)));
        openDevBtn.setOnClickListener(v -> openDevOptions());
        step1.addView(openDevBtn);
        card.addView(step1);
        card.addView(ui.cosDivider());

        LinearLayout step2 = new LinearLayout(this);
        step2.setOrientation(LinearLayout.VERTICAL);
        step2.setPadding(ui.dp(20), ui.dp(16), ui.dp(20), ui.dp(18));
        step2.addView(ui.text("Step 2 · Enter the 6-digit code", 15, ui.textPrimary, ui.medium()));
        TextView s2Desc = ui.text("Enter it right inside the notification without closing Settings.", 12.5f, ui.textSecondary, Typeface.DEFAULT);
        s2Desc.setPadding(0, ui.dp(3), 0, ui.dp(12));
        step2.addView(s2Desc);

        TextView notifBtn = ui.pillButton("Start pairing notification", ui.accent, Color.WHITE);
        notifBtn.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(46)));
        notifBtn.setOnClickListener(v -> startNotificationPairing());
        step2.addView(notifBtn);

        LinearLayout manualRow = new LinearLayout(this);
        manualRow.setOrientation(LinearLayout.HORIZONTAL);
        manualRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams mrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mrLp.topMargin = ui.dp(12);

        codeInput = new EditText(this);
        codeInput.setHint("Or type 6-digit code");
        codeInput.setHintTextColor(ui.textSecondary);
        codeInput.setTextColor(ui.textPrimary);
        codeInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        codeInput.setGravity(Gravity.CENTER);
        codeInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        codeInput.setSingleLine(true);
        codeInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        codeInput.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL);
        codeInput.setLetterSpacing(0.10f);
        codeInput.setBackground(ui.roundRect(ui.subtleFill, ui.dp(14)));
        LinearLayout.LayoutParams ciLp = new LinearLayout.LayoutParams(0, ui.dp(44), 1.4f);
        ciLp.setMarginEnd(ui.dp(8));
        manualRow.addView(codeInput, ciLp);

        TextView pairBtn = ui.pillButton("Pair", ui.accentSoft, ui.accent);
        pairBtn.setOnClickListener(v -> doPair());
        manualRow.addView(pairBtn, new LinearLayout.LayoutParams(0, ui.dp(44), 0.7f));
        step2.addView(manualRow, mrLp);
        card.addView(step2);
        return card;
    }

    private LinearLayout buildNavigationCard() {
        LinearLayout card = ui.cosCard();
        TextView[] outBadge = new TextView[1];
        card.addView(ui.navRow(
                "View ADB tweaks",
                TweakCatalog.ALL.length + " no-root blur & UI flags",
                "No root",
                ui.okColor,
                ui.okSoft,
                outBadge,
                v -> {
                    startActivity(new Intent(this, AdbTweaksActivity.class));
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                }));
        adbBadge = outBadge[0];
        card.addView(ui.cosDivider());
        TextView[] outOptBadge = new TextView[1];
        card.addView(ui.navRow(
                "Optimize",
                "ART cleanup, TRIM & conflict check",
                "No root",
                ui.okColor,
                ui.okSoft,
                outOptBadge,
                v -> {
                    startActivity(new Intent(this, OptimizeActivity.class));
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                }));
        optBadge = outOptBadge[0];
        card.addView(ui.cosDivider());
        card.addView(ui.navRow(
                "View root tweaks",
                TweakCatalog.rootTotalCount() + " grouped flags & anim_level",
                "Root",
                ui.warnColor,
                ui.warnSoft,
                null,
                v -> {
                    startActivity(new Intent(this, RootTweaksActivity.class));
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                }));
        return card;
    }

    private View buildRepoRow() {
        LinearLayout repoRow = new LinearLayout(this);
        repoRow.setOrientation(LinearLayout.HORIZONTAL);
        repoRow.setGravity(Gravity.CENTER);
        repoRow.setPadding(0, ui.dp(22), 0, ui.dp(6));

        ImageView ghIcon = new ImageView(this);
        ghIcon.setImageResource(R.drawable.ic_github);
        ghIcon.setImageTintList(ColorStateList.valueOf(ui.textSecondary));
        LinearLayout.LayoutParams ghLp = new LinearLayout.LayoutParams(ui.dp(15), ui.dp(15));
        ghLp.setMarginEnd(ui.dp(7));
        repoRow.addView(ghIcon, ghLp);

        repoRow.addView(ui.text("Source on GitHub", 12.5f, ui.textSecondary, ui.medium()));
        repoRow.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://github.com/amitxd75/ReColor")));
            } catch (Throwable ignored) {}
        });
        return repoRow;
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        new Thread(() -> {
            boolean r = RootRunner.isRootAvailable();
            runOnUiThread(() -> {
                rootReady = r;
                refreshStatus();
            });
        }).start();
    }

    private void refreshStatus() {
        boolean paired = Prefs.isPaired(this);
        boolean perm = GlassRunner.hasWriteSecure(this);
        boolean on = GlassRunner.isEnabled(this);

        ignoreSwitch = true;
        blurSwitch.setChecked(on);
        ignoreSwitch = false;

        boolean setupNeeded = !rootReady && !(paired && perm);
        pairSectionLabel.setVisibility(setupNeeded ? View.VISIBLE : View.GONE);
        pairCard.setVisibility(setupNeeded ? View.VISIBLE : View.GONE);

        if (adbBadge != null) {
            adbBadge.setText(rootReady ? "Via root" : "No root");
        }
        if (optBadge != null) {
            optBadge.setText(rootReady ? "Via root" : "No root");
        }

        if (rootReady) {
            blurSub.setText(on ? "Enabled • root bypass active" : "Disabled • tap to enable via root");
        } else if (!setupNeeded) {
            boolean autoBoot = Prefs.isAutoBootEnabled(this);
            blurSub.setText(on ? (autoBoot ? "Enabled • re-applies on reboot" : "Enabled") : "Disabled • tap to enable");
        } else if (paired) {
            blurSub.setText("Tap Apply once to finish setup");
        } else {
            blurSub.setText("Complete pairing below to use");
        }
    }

    private void setBusy(boolean b, String msg) {
        busy = b;
        blurSwitch.setEnabled(!b);
        applyBtn.setEnabled(!b);
        offBtn.setEnabled(!b);
        float a = b ? 0.55f : 1f;
        applyBtn.setAlpha(a);
        offBtn.setAlpha(a);
        ui.showAnimated(feedback, msg, ui.textSecondary);
    }

    private void openDevOptions() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
        } catch (Throwable ignored) {}
    }

    private void startNotificationPairing() {
        if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 101);
            return;
        }
        PairingReplyReceiver.postPairingNotification(this);
        ui.showAnimated(feedback, "Notification posted. Open Wireless debugging and enter the code there.", ui.accent);
        openDevOptions();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == 101 && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startNotificationPairing();
        } else {
            ui.showAnimated(feedback, "Allow notifications to enter the code from the shade.", ui.warnColor);
        }
    }

    private void doPair() {
        if (busy) return;
        String code = codeInput.getText().toString().trim();
        if (code.length() != 6) {
            ui.showAnimated(feedback, "Enter the 6-digit pairing code.", ui.warnColor);
            return;
        }
        setBusy(true, "Pairing locally…");
        GlassRunner.pairAsync(this, 0, code, (ok, msg) -> runOnUiThread(() -> {
            setBusy(false, msg);
            ui.showAnimated(feedback, msg, ok ? ui.okColor : ui.errColor);
            refreshStatus();
        }));
    }

    private void runToggle(boolean enable) {
        if (busy) {
            refreshStatus();
            return;
        }
        if (!rootReady && !Prefs.isPaired(this)) {
            refreshStatus();
            pairSectionLabel.setVisibility(View.VISIBLE);
            pairCard.setVisibility(View.VISIBLE);
            ui.showAnimated(feedback, "Complete Wireless debugging pairing below first.", ui.warnColor);
            scroll.post(() -> scroll.smoothScrollTo(0, Math.max(0, pairSectionLabel.getTop() - ui.dp(16))));
            return;
        }
        setBusy(true, "Starting…");
        GlassRunner.applyAsync(this, enable, false,
                stepText -> runOnUiThread(() -> ui.showAnimated(feedback, stepText, ui.textSecondary)),
                (ok, msg) -> runOnUiThread(() -> {
                    setBusy(false, msg);
                    ui.showAnimated(feedback, msg, ok ? ui.okColor : ui.errColor);
                    refreshStatus();
                    if (ok) {
                        finishAndRemoveTask();
                        System.exit(0);
                    }
                }));
    }
}
