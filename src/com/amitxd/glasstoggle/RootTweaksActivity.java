package com.amitxd.glasstoggle;

import android.animation.LayoutTransition;
import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import com.amitxd.glasstoggle.adb.FlagshipTierScript;
import com.amitxd.glasstoggle.adb.HiddenAppRunner;
import com.amitxd.glasstoggle.adb.RootRunner;
import com.amitxd.glasstoggle.data.HiddenAppCatalog;
import com.amitxd.glasstoggle.data.Prefs;
import com.amitxd.glasstoggle.data.Tweak;
import com.amitxd.glasstoggle.data.TweakCatalog;
import com.amitxd.glasstoggle.ui.HiddenAppsSection;
import com.amitxd.glasstoggle.ui.LogFormatter;
import com.amitxd.glasstoggle.ui.UiTheme;
import java.util.LinkedHashSet;
import java.util.Set;

public final class RootTweaksActivity extends Activity {
    private static final String[] ANIM_LABELS = {"1 · Flagship", "2 · Balanced", "3 · Stock"};
    private static final int COLOR_LAUNCHER = Color.parseColor("#8B5CF6");
    private static final int COLOR_SYSUI = Color.parseColor("#06B6D4");
    private static final int COLOR_WALLPAPER = Color.parseColor("#F59E0B");
    private static final int MAX_LOG_CHARS = 16384;
    private static final int MAX_RAW_LOG_CHARS = 65536;
    private static final StringBuilder SESSION_LOG = new StringBuilder();
    private static final StringBuilder SESSION_RAW_LOG = new StringBuilder();
    private static String sessionFeedback = "";
    private static int sessionFeedbackColor = 0;

    private UiTheme ui;
    private TextView statusLabel;
    private TextView feedback;
    private TextView applyBtn;
    private TextView resetBtn;
    private TextView checkBtn;
    private LinearLayout logCard;
    private TextView logText;
    private final StringBuilder logBuf = new StringBuilder();
    private final StringBuilder rawLogBuf = new StringBuilder();
    private final SpannableStringBuilder renderedLog = new SpannableStringBuilder();
    private boolean pendingSurfaceRefresh = false;
    private final TextView[] animPills = new TextView[3];
    private View animThumb;
    private FrameLayout animTrack;
    private final Set<String> dirtyFeatures = new LinkedHashSet<>();
    private int appliedAnimLevel = -1;
    private boolean animLevelDirty = false;
    private boolean persistPinDirty = false;
    private boolean flagshipTierActive = false;
    private Switch flagshipTierSwitch;
    private TextView flagshipTierSub;
    private TextView launcherBadge;
    private TextView sysuiBadge;
    private TextView wallpaperBadge;
    private HiddenAppsSection hiddenAppsSection;
    private boolean busy = false;
    private boolean rootAvailable = false;
    private boolean syncingUi = false;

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
        lt.setInterpolator(LayoutTransition.APPEARING, ui.moveEase);
        lt.setInterpolator(LayoutTransition.DISAPPEARING, ui.outEase);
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
        logCard = ui.logCard(
                outLog,
                () -> {
                    logBuf.setLength(0);
                    rawLogBuf.setLength(0);
                    renderedLog.clear();
                    SESSION_LOG.setLength(0);
                    SESSION_RAW_LOG.setLength(0);
                    sessionFeedback = "";
                    RootRunner.clearSavedSoftRebootLog();
                },
                this::shareDiagnostics);
        logText = outLog[0];
        col.addView(logCard);
        restoreSessionLogs();

        col.addView(ui.sectionHeader("System", UiTheme.ICON_SYSTEM, ui.accent, "Persists", ui.okColor, ui.okSoft, 22));
        col.addView(buildSystemPropsCard());

        boolean pinOn = Prefs.isPersistPinEnabled(this);
        launcherBadge = addFeatureSection(col, "Launcher", UiTheme.ICON_LAUNCHER, COLOR_LAUNCHER, TweakCatalog.ROOT_LAUNCHER, pinOn);
        sysuiBadge = addFeatureSection(col, "SystemUI", UiTheme.ICON_SYSUI, COLOR_SYSUI, TweakCatalog.ROOT_SYSTEMUI, pinOn);
        wallpaperBadge = addFeatureSection(col, "Wallpapers", UiTheme.ICON_WALLPAPER, COLOR_WALLPAPER, TweakCatalog.ROOT_WALLPAPERS, pinOn);
        LinearLayout wallpaperCard = (LinearLayout) col.getChildAt(col.getChildCount() - 1);
        wallpaperCard.addView(ui.cosDivider());
        wallpaperCard.addView(buildPanoramicAodRow());
        hiddenAppsSection = new HiddenAppsSection(this, ui, new HiddenAppsSection.Host() {
            @Override
            public boolean isAlive() {
                return isAliveUi();
            }

            @Override
            public boolean isBusy() {
                return busy;
            }

            @Override
            public void setBusy(boolean b) {
                RootTweaksActivity.this.setBusy(b);
            }

            @Override
            public void showLog(String header) {
                logCard.setVisibility(View.VISIBLE);
                appendLog(header);
            }

            @Override
            public void appendLog(String line) {
                RootTweaksActivity.this.appendLog(line);
            }

            @Override
            public void showFeedback(String msg, int color) {
                RootTweaksActivity.this.showFeedback(msg, color);
            }

            @Override
            public void requestRefresh() {
                detectRoot();
            }
        });
        hiddenAppsSection.attachTo(col);

        col.addView(ui.noteCard(
                "Notes",
                "• Tap a group chevron to toggle individual flags, or (i) for details and exact flag names.\n"
                        + "• On anim_level 1–2 or Flagship unlock tier, debug blur props are auto-cleared so they don't stack.\n"
                        + "• Flagship unlock tier (props, XML overlays, weather assets) is session-only and resets on a full reboot.\n"
                        + "• Changing animation level restarts Launcher, SystemUI, and running Wallpapers, Settings, or ODialer processes.\n"
                        + "• Lower levels (1–2) increase GPU blur cost at 120 Hz. Use Share .txt in Logs when reporting issues."));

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
        if (pendingSurfaceRefresh) {
            pendingSurfaceRefresh = false;
            getWindow().getDecorView().requestApplyInsets();
            getWindow().getDecorView().invalidate();
        }
        if (!busy) detectRoot();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && pendingSurfaceRefresh) {
            pendingSurfaceRefresh = false;
            getWindow().getDecorView().requestApplyInsets();
            getWindow().getDecorView().requestLayout();
            getWindow().getDecorView().invalidate();
        }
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
        levelRow.setPadding(ui.dp(20), ui.dp(15), ui.dp(18), ui.dp(16));

        LinearLayout levelTop = new LinearLayout(this);
        levelTop.setOrientation(LinearLayout.HORIZONTAL);
        levelTop.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout levelTextBox = new LinearLayout(this);
        levelTextBox.setOrientation(LinearLayout.VERTICAL);
        levelTextBox.addView(ui.text("Animation level", 15, ui.textPrimary, ui.medium()));
        levelTextBox.addView(ui.text("Persists across reboots", 12f, ui.textSecondary, Typeface.DEFAULT));
        levelTop.addView(levelTextBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        View levelInfo = ui.infoButton(v -> ui.showInfoDialog(
                "Animation level",
                "Controls ColorOS blur and transition tier.\n\n• 1 · Flagship: strongest blur and animations.\n• 2 · Balanced: medium blur (supports lockscreen album-art blur).\n• 3 · Stock: lightest blur and best 120 Hz efficiency.\n\nChanging this restarts Launcher, SystemUI, and any running Wallpapers, Settings, or ODialer process.",
                "Persists", ui.okColor, ui.okSoft,
                "Restarts: Launcher, SystemUI, Wallpapers, Settings, ODialer",
                "persist.sys.oplus.anim_level"));
        levelTop.addView(levelInfo, new LinearLayout.LayoutParams(ui.dp(28), ui.dp(28)));
        levelRow.addView(levelTop);

        animTrack = new FrameLayout(this);
        animTrack.setBackground(ui.roundRect(ui.subtleFill, ui.dp(14)));
        animTrack.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(44));
        tlp.topMargin = ui.dp(12);

        animThumb = new View(this);
        animThumb.setBackground(ui.roundRect(ui.cardColor, ui.dp(10)));
        animTrack.addView(animThumb, new FrameLayout.LayoutParams(0, ui.dp(36)));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < 3; i++) {
            final int lvl = i + 1;
            TextView pill = ui.text(ANIM_LABELS[i], 12.5f, ui.textSecondary, ui.medium());
            pill.setGravity(Gravity.CENTER);
            ui.attachPress(pill, 0.93f);
            pill.setOnClickListener(v -> {
                if (Prefs.getAnimLevel(this) != lvl) {
                    Prefs.setAnimLevel(this, lvl);
                }
                animLevelDirty = (appliedAnimLevel <= 0 || lvl != appliedAnimLevel);
                updateApplyLabel();
                refreshAnimPills(true);
            });
            animPills[i] = pill;
            labels.addView(pill, new LinearLayout.LayoutParams(0, ui.dp(36), 1f));
        }
        animTrack.addView(labels, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(36)));
        animTrack.post(() -> refreshAnimPills(false));
        levelRow.addView(animTrack, tlp);
        card.addView(levelRow);
        card.addView(ui.cosDivider());

        LinearLayout pinRow = new LinearLayout(this);
        pinRow.setOrientation(LinearLayout.HORIZONTAL);
        pinRow.setGravity(Gravity.CENTER_VERTICAL);
        pinRow.setPadding(ui.dp(20), ui.dp(14), ui.dp(18), ui.dp(14));

        LinearLayout pinBox = new LinearLayout(this);
        pinBox.setOrientation(LinearLayout.VERTICAL);
        pinBox.setPadding(0, 0, ui.dp(8), 0);
        pinBox.addView(ui.text("Persist across reboots", 15, ui.textPrimary, ui.medium()));
        pinBox.addView(ui.text("Keep AppFeatureProvider flags after reboot", 12.5f, ui.textSecondary, Typeface.DEFAULT));
        pinRow.addView(pinBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        View pinInfo = ui.infoButton(v -> ui.showInfoDialog(
                "Persist across reboots",
                "When enabled, Apply saves your enabled AppFeatureProvider flags in a table inside config_feature.db with SQLite triggers so ColorOS cannot overwrite them on reboot. A backup is saved before the first write.",
                "Optional", ui.accent, ui.accentSoft,
                "Cleared automatically when you tap Reset.",
                "/data/system/config_feature.db"));
        LinearLayout.LayoutParams pilp = new LinearLayout.LayoutParams(ui.dp(28), ui.dp(28));
        pilp.setMarginEnd(ui.dp(6));
        pinRow.addView(pinInfo, pilp);

        pinRow.addView(ui.makeSwitch(Prefs.isPersistPinEnabled(this), (btn, isChecked) -> {
            Prefs.setPersistPinEnabled(this, isChecked);
            persistPinDirty = true;
            updatePersistBadges(isChecked);
            updateApplyLabel();
        }));
        card.addView(pinRow);
        card.addView(ui.cosDivider());

        LinearLayout tierRow = new LinearLayout(this);
        tierRow.setOrientation(LinearLayout.HORIZONTAL);
        tierRow.setGravity(Gravity.CENTER_VERTICAL);
        tierRow.setPadding(ui.dp(20), ui.dp(14), ui.dp(18), ui.dp(14));

        LinearLayout tierBox = new LinearLayout(this);
        tierBox.setOrientation(LinearLayout.VERTICAL);
        tierBox.setPadding(0, 0, ui.dp(8), 0);
        tierBox.addView(ui.text("Flagship unlock tier", 15, ui.textPrimary, ui.medium()));
        flagshipTierSub = ui.text("Optional · tap to customize options", 12.5f, ui.textSecondary, Typeface.DEFAULT);
        tierBox.addView(flagshipTierSub);
        tierRow.addView(tierBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        View tierInfo = ui.infoButton(v -> ui.showInfoDialog(
                "Flagship unlock tier",
                "Enables selected non-persistent flagship overrides and soft-reboots zygote (~10s, closes open apps). Resets on normal reboot:\n\n"
                        + "• Tier & blur props: lightos=false, animationlevel=3, gaussianlevel=3, blur & rounded corner props\n"
                        + "• App features XML: product & stock com.oplus.app-features.xml (incl. weather mountain)\n"
                        + "• Weather & Orbuculum assets: .coz2 files if staged in /data/adb/recolor_weather_assets\n"
                        + "• OnePlus red 1 clock: system_ext.brand=oneplus + oneplus_red_one_enable=1\n"
                        + "• All-day AOD XML: removes disable_aod_all_day_mode & video_mode_aod_support",
                "Temp root", ui.warnColor, ui.warnSoft,
                "Requires KernelSU resetprop + soft reboot.",
                "ro.oplus.lightos = false\nro.oplus.image.system_ext.brand = oneplus"));
        LinearLayout.LayoutParams tilp = new LinearLayout.LayoutParams(ui.dp(28), ui.dp(28));
        tilp.setMarginEnd(ui.dp(4));
        tierRow.addView(tierInfo, tilp);

        View tierChevron = ui.chevronView(COLOR_LAUNCHER);
        LinearLayout.LayoutParams tclp = new LinearLayout.LayoutParams(ui.dp(26), ui.dp(26));
        tclp.setMarginEnd(ui.dp(6));
        tierRow.addView(tierChevron, tclp);

        flagshipTierSwitch = ui.makeSwitch(Prefs.isFlagshipTierEnabled(this), COLOR_LAUNCHER, (btn, isChecked) -> {
            if (syncingUi) return;
            confirmFlagshipTier(isChecked);
        });
        tierRow.addView(flagshipTierSwitch);

        LinearLayout tierList = new LinearLayout(this);
        tierList.setOrientation(LinearLayout.VERTICAL);
        tierList.setVisibility(View.GONE);
        for (String[] item : FLAGSHIP_OPTIONS) {
            tierList.addView(ui.cosDivider());
            LinearLayout sub = new LinearLayout(this);
            sub.setOrientation(LinearLayout.HORIZONTAL);
            sub.setGravity(Gravity.CENTER_VERTICAL);
            sub.setPadding(ui.dp(28), ui.dp(10), ui.dp(18), ui.dp(10));
            LinearLayout subText = new LinearLayout(this);
            subText.setOrientation(LinearLayout.VERTICAL);
            subText.setPadding(0, 0, ui.dp(8), 0);
            subText.addView(ui.text(item[1], 13.5f, ui.textPrimary, ui.medium()));
            subText.addView(ui.text(item[2], 11.5f, ui.textTertiary, Typeface.DEFAULT));
            sub.addView(subText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Switch sw = ui.makeSwitch(Prefs.getOpt(this, item[0], true), COLOR_LAUNCHER,
                    (b, checked) -> Prefs.setOpt(this, item[0], checked));
            sub.addView(sw);
            tierList.addView(sub);
        }

        tierRow.setOnClickListener(v -> {
            boolean show = tierList.getVisibility() != View.VISIBLE;
            tierList.setVisibility(show ? View.VISIBLE : View.GONE);
            tierChevron.animate().rotation(show ? 180f : 0f).setDuration(180).start();
        });

        card.addView(tierRow);
        card.addView(tierList);
        return card;
    }

    private static final String[][] FLAGSHIP_OPTIONS = {
            {"flagship_opt_props", "Tier & blur props", "lightos=false, anim/gauss=3, volume & bg blur"},
            {"flagship_opt_xml", "App features XML", "product & stock overrides + weather mountain"},
            {"flagship_opt_weather", "Weather & Orbuculum assets", "mounts staged .coz2 live wallpapers"},
            {"flagship_opt_red1", "OnePlus red 1 clock", "system_ext.brand=oneplus + red_one_enable"},
            {"flagship_opt_aod", "All-day AOD XML override", "removes disable & video-mode AOD XML flags"}
    };

    private LinearLayout buildPanoramicAodRow() {
        LinearLayout aodRow = new LinearLayout(this);
        aodRow.setOrientation(LinearLayout.HORIZONTAL);
        aodRow.setGravity(Gravity.CENTER_VERTICAL);
        aodRow.setPadding(ui.dp(20), ui.dp(14), ui.dp(18), ui.dp(14));

        LinearLayout aodBox = new LinearLayout(this);
        aodBox.setOrientation(LinearLayout.VERTICAL);
        aodBox.setPadding(0, 0, ui.dp(8), 0);
        aodBox.addView(ui.text("Panoramic / Full-screen AOD", 15, ui.textPrimary, ui.medium()));
        aodBox.addView(ui.text("Persists across reboots · no soft reboot", 12.5f, ui.textSecondary, Typeface.DEFAULT));
        aodRow.addView(aodBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        View aodInfo = ui.infoButton(v -> ui.showInfoDialog(
                "Panoramic / Full-screen AOD",
                "Sets persistent Settings.Secure keys immediately without a soft reboot:\n\n"
                        + "• oplus_keyguard_panoramic_aod_support\n"
                        + "• panoramic_aod_enable\n"
                        + "• full_screen_aod\n\n"
                        + "For all-day non-video-mode AOD, also enable All-day AOD XML override inside Flagship unlock tier.",
                "Persists", ui.okColor, ui.okSoft,
                "Reverts immediately when switched off.",
                "oplus_keyguard_panoramic_aod_support = 1\npanoramic_aod_enable = 1\nfull_screen_aod = 1"));
        LinearLayout.LayoutParams ailp = new LinearLayout.LayoutParams(ui.dp(28), ui.dp(28));
        ailp.setMarginEnd(ui.dp(6));
        aodRow.addView(aodInfo, ailp);

        aodRow.addView(ui.makeSwitch(Prefs.getOpt(this, "root_panoramic_aod", false), COLOR_WALLPAPER, (btn, isChecked) -> {
            Prefs.setOpt(this, "root_panoramic_aod", isChecked);
            String val = isChecked ? "1" : "0";
            String cmd = "settings put secure oplus_keyguard_panoramic_aod_support " + val
                    + " && settings put secure panoramic_aod_enable " + val
                    + " && settings put secure full_screen_aod " + val
                    + " && echo '[SET] Panoramic AOD = " + val + "'";
            RootRunner.runShellAsync(true, cmd, 10,
                    line -> runOnUiThread(() -> {
                        appendLog(line);
                        appendRawLog(line);
                    }),
                    (ok, msg) -> runOnUiThread(() -> {
                        if (!isAliveUi()) return;
                        showFeedback(ok
                                ? (isChecked ? "Panoramic AOD enabled" : "Panoramic AOD disabled")
                                : "Failed to update Panoramic AOD",
                                ok ? ui.okColor : ui.errColor);
                    }));
        }));
        return aodRow;
    }

    private FlagshipTierScript.Options currentFlagshipOptions() {
        return new FlagshipTierScript.Options(
                Prefs.getOpt(this, FLAGSHIP_OPTIONS[0][0], true),
                Prefs.getOpt(this, FLAGSHIP_OPTIONS[1][0], true),
                Prefs.getOpt(this, FLAGSHIP_OPTIONS[2][0], true),
                Prefs.getOpt(this, FLAGSHIP_OPTIONS[3][0], true),
                Prefs.getOpt(this, FLAGSHIP_OPTIONS[4][0], true));
    }

    private void confirmFlagshipTier(boolean enable) {
        FlagshipTierScript.Options opts = currentFlagshipOptions();
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = ui.cosCard();
        card.setPadding(ui.dp(22), ui.dp(20), ui.dp(22), ui.dp(18));
        card.addView(ui.text(enable ? "Enable flagship unlock tier?" : "Revert to stock tier?", 18, ui.textPrimary, ui.medium()));
        TextView desc = ui.text(
                enable
                        ? "Applies " + opts.enabledCount() + "/5 selected Flagship tier option(s) and soft-reboots zygote.\n\nUnchecked options are skipped and cleaned up. Open apps will close (~10s). Resets on normal reboot."
                        : "Unmounts temporary XML/wallpaper overlays, restores stock props (lightos=true, brand, disable.volume_blur=1), resets AOD/red 1 settings, and soft-reboots zygote (~10s).",
                13.5f, ui.textSecondary, Typeface.DEFAULT);
        desc.setPadding(0, ui.dp(10), 0, 0);
        desc.setLineSpacing(ui.dp(3), 1f);
        card.addView(desc);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = ui.dp(16);
        actions.setLayoutParams(alp);

        TextView cancel = ui.pillButton("Cancel", ui.subtleFill, ui.textPrimary);
        cancel.setOnClickListener(v -> {
            syncingUi = true;
            flagshipTierSwitch.setChecked(flagshipTierActive);
            syncingUi = false;
            dialog.dismiss();
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ui.dp(42), 1f);
        clp.setMarginEnd(ui.dp(8));
        actions.addView(cancel, clp);

        TextView go = ui.pillButton("Soft reboot", ui.accent, Color.WHITE);
        go.setOnClickListener(v -> {
            dialog.dismiss();
            Prefs.setFlagshipTierEnabled(this, enable);
            setBusy(true);
            appendLog(enable ? "$ enabling flagship unlock tier (" + opts.enabledCount() + "/5)..." : "$ reverting to stock tier...");
            showFeedback(enable ? "Applying resetprop & soft rebooting…" : "Reverting & soft rebooting…", ui.textSecondary);
            RootRunner.applyFlagshipTierAndSoftReboot(enable, opts,
                    line -> runOnUiThread(() -> {
                        appendLog(line);
                        appendRawLog(line);
                    }),
                    (ok, msg) -> runOnUiThread(() -> {
                        if (!isAliveUi()) return;
                        setBusy(false);
                        if (!ok) {
                            syncingUi = true;
                            flagshipTierSwitch.setChecked(flagshipTierActive);
                            Prefs.setFlagshipTierEnabled(this, flagshipTierActive);
                            syncingUi = false;
                        }
                        showFeedback(msg, ok ? ui.okColor : ui.errColor);
                    }));
        });
        actions.addView(go, new LinearLayout.LayoutParams(0, ui.dp(42), 1f));
        card.addView(actions);

        dialog.setOnCancelListener(d -> {
            syncingUi = true;
            flagshipTierSwitch.setChecked(flagshipTierActive);
            syncingUi = false;
        });
        dialog.setContentView(card);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int maxW = getResources().getDisplayMetrics().widthPixels - ui.dp(36);
            w.setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.55f);
        }
        dialog.show();
    }

    private TextView addFeatureSection(LinearLayout col, String title, int iconKind, int accentColor, Tweak[] tweaks, boolean pinOn) {
        LinearLayout header = ui.sectionHeader(
                title,
                iconKind,
                accentColor,
                pinOn ? "Persists" : "Session",
                pinOn ? ui.okColor : ui.warnColor,
                pinOn ? ui.okSoft : ui.warnSoft,
                22);
        col.addView(header);
        col.addView(buildCategoryCard(tweaks, accentColor));
        return (TextView) header.getChildAt(2);
    }

    private LinearLayout buildCategoryCard(Tweak[] tweaks, int accentColor) {
        LinearLayout card = ui.cosCard();
        for (int i = 0; i < tweaks.length; i++) {
            final Tweak group = tweaks[i];
            if (i > 0) card.addView(ui.cosDivider());
            addCategoryRow(card, group, accentColor);
        }
        return card;
    }

    private void addCategoryRow(LinearLayout card, Tweak group, int accentColor) {
        final boolean expandable = group.features.length > 1;
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setPadding(ui.dp(20), ui.dp(14), ui.dp(18), ui.dp(14));
        if (expandable) {
            int rip = ui.dark ? Color.parseColor("#20FFFFFF") : Color.parseColor("#12000000");
            headerRow.setBackground(new RippleDrawable(ColorStateList.valueOf(rip), null, new ColorDrawable(Color.WHITE)));
            ui.attachPress(headerRow, 0.985f);
        }

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(0, 0, ui.dp(6), 0);
        info.addView(ui.text(group.title, 15, ui.textPrimary, ui.medium()));
        TextView sub = ui.text("", 12.5f, ui.textSecondary, Typeface.DEFAULT);
        sub.setPadding(0, ui.dp(2), 0, 0);
        info.addView(sub);
        headerRow.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        View groupInfoBtn = ui.infoButton(v -> showGroupInfo(group));
        LinearLayout.LayoutParams gilp = new LinearLayout.LayoutParams(ui.dp(28), ui.dp(28));
        gilp.setMarginEnd(ui.dp(2));
        headerRow.addView(groupInfoBtn, gilp);

        final View chevron = expandable ? ui.chevronView(accentColor) : null;
        if (chevron != null) {
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ui.dp(26), ui.dp(26));
            clp.setMarginEnd(ui.dp(6));
            headerRow.addView(chevron, clp);
        }

        final Switch[] childSwitches = new Switch[group.features.length];
        final Switch masterSwitch = ui.makeSwitch(false, accentColor, null);
        headerRow.addView(masterSwitch);
        card.addView(headerRow);

        final LinearLayout subBox = expandable ? new LinearLayout(this) : null;
        if (subBox != null) {
            subBox.setOrientation(LinearLayout.VERTICAL);
            subBox.setBackgroundColor(ui.dark ? Color.parseColor("#151618") : Color.parseColor("#F7F8FA"));
            subBox.setVisibility(View.GONE);
        }

        final Runnable refreshGroupState = () -> {
            int enabledCount = Prefs.countEnabledFeatures(this, group);
            int total = group.features.length;
            if (expandable) {
                sub.setText(enabledCount == 0
                        ? group.description
                        : enabledCount + " of " + total + " enabled · " + group.description);
            } else {
                sub.setText(group.description);
            }
            syncingUi = true;
            masterSwitch.setChecked(enabledCount > 0);
            for (int j = 0; j < total; j++) {
                if (childSwitches[j] != null) {
                    childSwitches[j].setChecked(Prefs.getFeatureOpt(this, group, j));
                }
            }
            syncingUi = false;
        };

        if (subBox != null) {
            for (int j = 0; j < group.features.length; j++) {
                final int idx = j;
                if (j > 0) {
                    View div = new View(this);
                    div.setBackgroundColor(ui.dividerColor);
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, 1);
                    dlp.setMarginStart(ui.dp(30));
                    dlp.setMarginEnd(ui.dp(18));
                    subBox.addView(div, dlp);
                }
                LinearLayout subRow = new LinearLayout(this);
                subRow.setOrientation(LinearLayout.HORIZONTAL);
                subRow.setGravity(Gravity.CENTER_VERTICAL);
                subRow.setPadding(ui.dp(30), ui.dp(10), ui.dp(18), ui.dp(10));

                LinearLayout subInfo = new LinearLayout(this);
                subInfo.setOrientation(LinearLayout.VERTICAL);
                subInfo.setPadding(0, 0, ui.dp(8), 0);
                subInfo.addView(ui.text(group.featureTitles[j], 14, ui.textPrimary, ui.medium()));
                String noteText = group.featureNotes[j];
                TextView note = ui.text(noteText, 10.5f, noteColor(noteText), ui.medium());
                note.setPadding(ui.dp(7), ui.dp(2), ui.dp(7), ui.dp(2));
                note.setBackground(ui.roundRect(noteBg(noteText), ui.dp(99)));
                LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                nlp.topMargin = ui.dp(4);
                subInfo.addView(note, nlp);
                subRow.addView(subInfo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                View itemInfoBtn = ui.infoButton(v -> showFeatureInfo(group, idx));
                LinearLayout.LayoutParams iilp = new LinearLayout.LayoutParams(ui.dp(26), ui.dp(26));
                iilp.setMarginEnd(ui.dp(6));
                subRow.addView(itemInfoBtn, iilp);

                Switch childSw = ui.makeSwitch(Prefs.getFeatureOpt(this, group, j), accentColor, (btn, isChecked) -> {
                    if (syncingUi) return;
                    Prefs.setFeatureOpt(this, group, idx, isChecked);
                    dirtyFeatures.add(group.features[idx]);
                    refreshGroupState.run();
                    updateApplyLabel();
                });
                childSwitches[j] = childSw;
                subRow.addView(childSw);
                subBox.addView(subRow);
            }

            headerRow.setOnClickListener(v -> {
                boolean open = subBox.getVisibility() == View.VISIBLE;
                subBox.setVisibility(open ? View.GONE : View.VISIBLE);
                if (!open) {
                    int delay = 0;
                    for (int k = 0; k < subBox.getChildCount(); k++) {
                        View child = subBox.getChildAt(k);
                        child.setAlpha(0f);
                        child.setTranslationY(ui.dp(8));
                        child.animate().alpha(1f).translationY(0f)
                                .setStartDelay(delay)
                                .setDuration(220)
                                .setInterpolator(ui.moveEase)
                                .start();
                        delay += 18;
                    }
                }
                chevron.animate().rotation(open ? 0f : 180f)
                        .setDuration(360)
                        .setInterpolator(ui.springEase)
                        .start();
            });
            card.addView(subBox);
        }

        masterSwitch.setOnCheckedChangeListener((btn, isChecked) -> {
            if (syncingUi) return;
            Prefs.setGroupFeatures(this, group, isChecked);
            for (String f : group.features) {
                dirtyFeatures.add(f);
            }
            refreshGroupState.run();
            updateApplyLabel();
        });

        refreshGroupState.run();
    }

    private void showGroupInfo(Tweak group) {
        StringBuilder flags = new StringBuilder();
        for (int i = 0; i < group.features.length; i++) {
            if (i > 0) flags.append('\n');
            flags.append(group.features[i]);
            String p = group.featureParams[i];
            if (p != null && !p.isEmpty() && !"boolean:true".equals(p)) {
                flags.append(" (").append(p).append(')');
            }
        }
        String restart = restartTarget(group);
        int enabled = Prefs.countEnabledFeatures(this, group);
        ui.showInfoDialog(
                group.title,
                group.description,
                enabled + "/" + group.features.length + " on",
                enabled > 0 ? ui.accent : ui.textSecondary,
                enabled > 0 ? ui.accentSoft : ui.subtleFill,
                "Restarts: " + restart,
                flags.toString());
    }

    private void showFeatureInfo(Tweak group, int index) {
        String note = group.featureNotes[index];
        int fg = noteColor(note);
        int bg = note.contains("2 only") ? ui.warnSoft
                : (note.contains("1–2") ? ui.accentSoft : ui.subtleFill);
        String p = group.featureParams[index];
        String flagLine = group.features[index]
                + (p != null && !p.isEmpty() ? "\nparameter = " + p : "\nparameter = (empty)");
        ui.showInfoDialog(
                group.featureTitles[index],
                group.featureDetails[index],
                note,
                fg,
                bg,
                "Restarts: " + restartTarget(group),
                flagLine);
    }

    private String restartTarget(Tweak group) {
        if (group.restartLauncher && group.restartSystemUi) return "Launcher & SystemUI";
        if (group.restartLauncher) return "Launcher";
        if (group.restartSystemUi) return "SystemUI";
        return "None";
    }

    private int noteColor(String note) {
        if (note.contains("2 only")) return ui.warnColor;
        if (note.contains("1–2")) return ui.accent;
        if (note.contains("base blur")) return COLOR_SYSUI;
        return ui.okColor;
    }

    private int noteBg(String note) {
        if (note.contains("2 only")) return ui.warnSoft;
        if (note.contains("1–2")) return ui.accentSoft;
        if (note.contains("base blur")) return Color.parseColor("#2006B6D4");
        return ui.okSoft;
    }

    private void updatePersistBadges(boolean pinOn) {
        String label = pinOn ? "Persists" : "Session";
        int fg = pinOn ? ui.okColor : ui.warnColor;
        int bg = pinOn ? ui.okSoft : ui.warnSoft;
        updateBadge(launcherBadge, label, fg, bg);
        updateBadge(sysuiBadge, label, fg, bg);
        updateBadge(wallpaperBadge, label, fg, bg);
    }

    private void updateBadge(TextView badge, String label, int fg, int bg) {
        if (badge == null) return;
        badge.setText(label);
        badge.setTextColor(fg);
        badge.setBackground(ui.pillBackground(bg));
    }

    private void updateApplyLabel() {
        int count = dirtyFeatures.size()
                + (animLevelDirty ? 1 : 0)
                + (persistPinDirty ? 1 : 0);
        applyBtn.setText(count > 0 ? "Apply (" + count + ")" : "Apply");
    }

    private void refreshAnimPills(boolean animate) {
        int cur = Prefs.getAnimLevel(this);
        int idx = Math.max(0, Math.min(2, cur - 1));
        int[] fg = {COLOR_LAUNCHER, ui.accent, ui.okColor};
        int[] bg = {
                Color.parseColor(ui.dark ? "#2C8B5CF6" : "#1C8B5CF6"),
                ui.accentSoft,
                ui.okSoft
        };
        for (int i = 0; i < 3; i++) {
            boolean sel = i == idx;
            animPills[i].setTextColor(sel ? fg[i] : ui.textSecondary);
        }
        animThumb.setBackground(ui.roundRect(bg[idx], ui.dp(10)));
        if (flagshipTierSub != null) {
            flagshipTierSub.setText(cur == 3
                    ? "Optional · only needed on level 1–2"
                    : "Optional · restores unlock anim (soft reboot)");
        }
        int innerW = animTrack.getWidth() - animTrack.getPaddingLeft() - animTrack.getPaddingRight();
        if (innerW <= 0) return;
        int segW = innerW / 3;
        ViewGroup.LayoutParams lp = animThumb.getLayoutParams();
        if (lp.width != segW) {
            lp.width = segW;
            animThumb.setLayoutParams(lp);
        }
        float targetX = segW * idx;
        if (animate) {
            animThumb.animate().translationX(targetX)
                    .setDuration(380)
                    .setInterpolator(ui.springEase)
                    .start();
        } else {
            animThumb.animate().cancel();
            animThumb.setTranslationX(targetX);
        }
    }

    private boolean isAliveUi() {
        return !isFinishing() && !isDestroyed();
    }

    private static void appendBounded(StringBuilder buf, String line, int maxChars) {
        if (buf.length() > maxChars) {
            int drop = buf.indexOf("\n", buf.length() - maxChars / 2);
            if (drop > 0) buf.delete(0, drop + 1);
        }
        if (buf.length() > 0) buf.append('\n');
        buf.append(line);
    }

    private void restoreSessionLogs() {
        if (SESSION_LOG.length() > 0) {
            logBuf.setLength(0);
            logBuf.append(SESSION_LOG);
            rawLogBuf.setLength(0);
            rawLogBuf.append(SESSION_RAW_LOG);
            renderedLog.clear();
            renderedLog.append(LogFormatter.formatConsole(ui, logBuf.toString()));
            logText.setText(renderedLog);
            logCard.setVisibility(View.VISIBLE);
        }
        if (sessionFeedback != null && !sessionFeedback.isEmpty()) {
            feedback.setText(sessionFeedback);
            feedback.setTextColor(sessionFeedbackColor != 0 ? sessionFeedbackColor : ui.textSecondary);
            feedback.setVisibility(View.VISIBLE);
        }
    }

    private void appendLog(String line) {
        if (!isAliveUi()) return;
        appendBounded(logBuf, line, MAX_LOG_CHARS);
        SESSION_LOG.setLength(0);
        SESSION_LOG.append(logBuf);
        if (renderedLog.length() > MAX_LOG_CHARS) {
            renderedLog.clear();
            renderedLog.append(LogFormatter.formatConsole(ui, logBuf.toString()));
        } else {
            LogFormatter.appendConsoleLine(ui, renderedLog, line);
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

    private void shareDiagnostics() {
        String meta = "Root: " + rootAvailable
                + "\nAnim level: " + Prefs.getAnimLevel(this) + " (live: " + appliedAnimLevel + ")"
                + "\nPersist pinned: " + Prefs.isPersistPinEnabled(this);
        String payload = rawLogBuf.length() > 0 ? rawLogBuf.toString() : logBuf.toString();
        String report = LogFormatter.buildDiagnosticReport(
                this, "Root tweaks", meta, payload);
        ui.shareLogFile("recolor-root-log", report);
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
            RootRunner.DeviceSnapshot snap = RootRunner.readDeviceSnapshot();
            int liveAnim = snap.animLevel;
            boolean liveTier = snap.flagshipTier;
            final java.util.Map<String, HiddenAppRunner.HiddenAppState> hStates = new java.util.HashMap<>();
            String savedLog = "";
            if (ok) {
                for (HiddenAppCatalog.HiddenApp app : HiddenAppCatalog.ALL) {
                    hStates.put(app.id, HiddenAppRunner.readState(app));
                }
                if (SESSION_LOG.length() == 0) {
                    savedLog = RootRunner.readSavedSoftRebootLog();
                }
            }
            final String lastSoftRebootLog = savedLog;
            runOnUiThread(() -> {
                if (!isAliveUi()) return;
                updateStatusUi(ok);
                if (liveAnim >= 1 && liveAnim <= 3) {
                    appliedAnimLevel = liveAnim;
                    if (!animLevelDirty) {
                        Prefs.setAnimLevel(this, liveAnim);
                        refreshAnimPills(true);
                    }
                }
                flagshipTierActive = liveTier;
                Prefs.setFlagshipTierEnabled(this, liveTier);
                if (flagshipTierSwitch != null) {
                    syncingUi = true;
                    flagshipTierSwitch.setChecked(liveTier);
                    syncingUi = false;
                }
                if (hiddenAppsSection != null) {
                    hiddenAppsSection.update(ok, hStates);
                }
                if (!lastSoftRebootLog.isEmpty() && logBuf.length() == 0) {
                    for (String line : lastSoftRebootLog.split("\n")) {
                        appendLog(line);
                        appendRawLog(line);
                    }
                    showFeedback("Loaded last soft-reboot log", ui.textSecondary);
                }
            });
        }).start();
    }

    private void appendRawLog(String line) {
        appendBounded(rawLogBuf, line, MAX_RAW_LOG_CHARS);
        SESSION_RAW_LOG.setLength(0);
        SESSION_RAW_LOG.append(rawLogBuf);
    }

    private void showFeedback(String msg, int color) {
        sessionFeedback = msg;
        sessionFeedbackColor = color;
        if (isAliveUi()) ui.showAnimated(feedback, msg, color);
    }

    private void runVerify() {
        if (busy) return;
        logBuf.setLength(0);
        rawLogBuf.setLength(0);
        renderedLog.clear();
        SESSION_LOG.setLength(0);
        SESSION_RAW_LOG.setLength(0);
        logText.setText("");
        setBusy(true);
        showFeedback("Checking live values…", ui.textSecondary);
        RootRunner.verifyLiveAsync(
                line -> runOnUiThread(() -> {
                    if (!isAliveUi()) return;
                    appendLog(line);
                    if (line.startsWith("[PROP] anim_level=")) {
                        try {
                            int v = Integer.parseInt(line.substring("[PROP] anim_level=".length()).trim());
                            if (v >= 1 && v <= 3) {
                                appliedAnimLevel = v;
                                if (!animLevelDirty) {
                                    Prefs.setAnimLevel(this, v);
                                    refreshAnimPills(true);
                                }
                            }
                        } catch (NumberFormatException ignored) {}
                    }
                }),
                line -> runOnUiThread(() -> appendRawLog(line)),
                (ok, msg) -> runOnUiThread(() -> {
                    if (!isAliveUi()) return;
                    setBusy(false);
                    showFeedback(msg, ok ? ui.okColor : ui.errColor);
                }));
    }

    private void runRoot(boolean enable) {
        if (busy) return;
        final boolean hasDirty = enable && !persistPinDirty
                && (!dirtyFeatures.isEmpty() || animLevelDirty);
        final Set<String> featuresToRun = hasDirty ? new LinkedHashSet<>(dirtyFeatures) : null;
        final boolean includeAnim = !hasDirty || animLevelDirty || persistPinDirty;

        logBuf.setLength(0);
        rawLogBuf.setLength(0);
        renderedLog.clear();
        SESSION_LOG.setLength(0);
        SESSION_RAW_LOG.setLength(0);
        logText.setText("");
        setBusy(true);
        appendLog("$ checking root access...");
        showFeedback("Checking root…", ui.textSecondary);

        new Thread(() -> {
            boolean ok = RootRunner.isRootAvailable();
            if (!ok) {
                runOnUiThread(() -> {
                    if (!isAliveUi()) return;
                    setBusy(false);
                    updateStatusUi(false);
                    appendLog("[ERR] su denied or timed out");
                    appendRawLog("[ERR] su denied or timed out");
                    showFeedback("Allow ReColor in KernelSU Manager, then try again.", ui.warnColor);
                });
                return;
            }
            runOnUiThread(() -> {
                if (isAliveUi()) updateStatusUi(true);
            });
            RootRunner.applyAsync(this, featuresToRun, includeAnim, enable,
                    line -> runOnUiThread(() -> appendLog(line)),
                    line -> runOnUiThread(() -> appendRawLog(line)),
                    (doneOk, msg) -> runOnUiThread(() -> {
                        if (!isAliveUi()) return;
                        setBusy(false);
                        pendingSurfaceRefresh = true;
                        if (doneOk) {
                            if (includeAnim) {
                                appliedAnimLevel = enable ? Prefs.getAnimLevel(this) : 3;
                                Prefs.setAnimLevel(this, appliedAnimLevel);
                                animLevelDirty = false;
                                refreshAnimPills(true);
                            }
                            persistPinDirty = false;
                            dirtyFeatures.clear();
                            updateApplyLabel();
                        }
                        getWindow().getDecorView().requestApplyInsets();
                        showFeedback(msg, doneOk ? ui.okColor : ui.errColor);
                    }));
        }).start();
    }
}
