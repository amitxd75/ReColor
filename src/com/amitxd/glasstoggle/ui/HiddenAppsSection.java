package com.amitxd.glasstoggle.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import com.amitxd.glasstoggle.adb.GlassRunner;
import com.amitxd.glasstoggle.adb.HiddenAppRunner;
import com.amitxd.glasstoggle.adb.RootRunner;
import com.amitxd.glasstoggle.data.HiddenAppCatalog;
import java.util.HashMap;
import java.util.Map;

public final class HiddenAppsSection {
    private static final int ACCENT = Color.parseColor("#10B981");

    public interface Host {
        boolean isAlive();
        boolean isBusy();
        void setBusy(boolean busy);
        void showLog(String header);
        void appendLog(String line);
        void showFeedback(String msg, int color);
        void requestRefresh();
    }

    private final Activity activity;
    private final UiTheme ui;
    private final Host host;
    private TextView badge;
    private final Map<String, TextView> subs = new HashMap<>();
    private final Map<String, TextView> installBtns = new HashMap<>();
    private final Map<String, TextView> removeBtns = new HashMap<>();
    private final Map<String, Switch> gestureSwitches = new HashMap<>();
    private final Map<String, Boolean> gestureActive = new HashMap<>();
    private boolean syncing = false;

    public HiddenAppsSection(Activity activity, UiTheme ui, Host host) {
        this.activity = activity;
        this.ui = ui;
        this.host = host;
    }

    public void attachTo(LinearLayout parent) {
        LinearLayout header = ui.sectionHeader(
                "Hidden apps",
                UiTheme.ICON_SYSTEM,
                ACCENT,
                "Checking…",
                ui.textSecondary,
                ui.subtleFill,
                22);
        badge = (TextView) header.getChildAt(header.getChildCount() - 1);
        parent.addView(header);

        LinearLayout card = ui.cosCard();
        for (int i = 0; i < HiddenAppCatalog.ALL.length; i++) {
            final HiddenAppCatalog.HiddenApp app = HiddenAppCatalog.ALL[i];
            if (i > 0) card.addView(ui.cosDivider());
            card.addView(buildAppRow(app));
            if (app.oplusFeature != null && !app.oplusFeature.isEmpty()) {
                card.addView(ui.cosDivider());
                card.addView(buildGestureRow(app));
            }
        }
        parent.addView(card);
    }

    private LinearLayout buildAppRow(final HiddenAppCatalog.HiddenApp app) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ui.dp(20), ui.dp(14), ui.dp(18), ui.dp(14));

        LinearLayout top = new LinearLayout(activity);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setPadding(0, 0, ui.dp(8), 0);
        textCol.addView(ui.text(app.title, 15, ui.textPrimary, ui.medium()));
        TextView sub = ui.text(app.subtitle, 12.5f, ui.textSecondary, Typeface.DEFAULT);
        subs.put(app.id, sub);
        textCol.addView(sub);
        top.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        View info = ui.infoButton(v -> ui.showInfoDialog(
                app.title,
                app.infoText,
                "ROM app", ACCENT, ui.subtleFill,
                app.helperPkg.isEmpty() ? app.pkg : app.pkg + "\nHelper: " + app.helperLabel,
                app.romApkPath + "\n" + app.oplusFeature));
        top.addView(info, new LinearLayout.LayoutParams(ui.dp(28), ui.dp(28)));
        box.addView(top);

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, ui.dp(10), 0, 0);

        TextView installBtn = ui.pillButton("Install", ACCENT, Color.WHITE);
        LinearLayout.LayoutParams ibLp = new LinearLayout.LayoutParams(0, ui.dp(38), 1f);
        ibLp.setMarginEnd(ui.dp(8));
        installBtn.setOnClickListener(v -> runAction(app, true));
        installBtns.put(app.id, installBtn);
        btnRow.addView(installBtn, ibLp);

        TextView removeBtn = ui.pillButton("Remove", ui.subtleFill, ui.textPrimary);
        removeBtn.setOnClickListener(v -> runAction(app, false));
        removeBtns.put(app.id, removeBtn);
        btnRow.addView(removeBtn, new LinearLayout.LayoutParams(0, ui.dp(38), 1f));
        box.addView(btnRow);
        return box;
    }

    private LinearLayout buildGestureRow(final HiddenAppCatalog.HiddenApp app) {
        LinearLayout gRow = new LinearLayout(activity);
        gRow.setOrientation(LinearLayout.HORIZONTAL);
        gRow.setGravity(Gravity.CENTER_VERTICAL);
        gRow.setPadding(ui.dp(20), ui.dp(12), ui.dp(18), ui.dp(12));

        LinearLayout gCol = new LinearLayout(activity);
        gCol.setOrientation(LinearLayout.VERTICAL);
        gCol.setPadding(0, 0, ui.dp(8), 0);
        gCol.addView(ui.text("Capture hook (3-finger & screenshot)", 14, ui.textPrimary, ui.medium()));
        gCol.addView(ui.text("Per-boot · bind-mounts oplus-feature.xml", 12, ui.textSecondary, Typeface.DEFAULT));
        gRow.addView(gCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch gSw = ui.makeSwitch(false, ACCENT, (btn, isChecked) -> {
            if (syncing) return;
            confirmGesture(app, isChecked);
        });
        gestureSwitches.put(app.id, gSw);
        gRow.addView(gSw);
        return gRow;
    }

    public void update(boolean rootOk, Map<String, HiddenAppRunner.HiddenAppState> states) {
        int active = 0;
        for (HiddenAppCatalog.HiddenApp app : HiddenAppCatalog.ALL) {
            HiddenAppRunner.HiddenAppState st = states.get(app.id);
            if (st == null) continue;
            if (st.installed) active++;
            TextView sub = subs.get(app.id);
            if (sub != null) {
                if (!st.installed) {
                    sub.setText(st.romApkExists ? "Not installed · ROM APK found" : "ROM APK not found on this device");
                } else if (!st.libsPresent) {
                    sub.setText("Installed · missing native libs (tap Repair)");
                } else if (!st.helperInstalled) {
                    sub.setText("Installed · needs " + app.helperLabel);
                } else {
                    sub.setText(st.featureMounted ? "Active · libs, helper & capture hook OK" : "Installed · libs & helper OK");
                }
            }
            TextView ib = installBtns.get(app.id);
            if (ib != null) {
                boolean canInstall = rootOk && (st.installed || st.romApkExists);
                ib.setText(st.installed ? "Repair" : "Install");
                ib.setEnabled(canInstall);
                ib.setAlpha(canInstall ? 1f : 0.45f);
            }
            TextView rb = removeBtns.get(app.id);
            if (rb != null) {
                boolean canRemove = rootOk && st.installed;
                rb.setEnabled(canRemove);
                rb.setAlpha(canRemove ? 1f : 0.45f);
            }
            Switch gSw = gestureSwitches.get(app.id);
            if (gSw != null) {
                boolean canToggle = rootOk && st.installed && st.featureXmlExists;
                gestureActive.put(app.id, st.featureMounted);
                syncing = true;
                gSw.setChecked(st.featureMounted);
                gSw.setEnabled(canToggle);
                gSw.setAlpha(canToggle ? 1f : 0.45f);
                syncing = false;
            }
        }
        if (badge != null) {
            if (!rootOk) {
                badge.setText("Needs root");
                badge.setTextColor(ui.textSecondary);
            } else {
                badge.setText(active + "/" + HiddenAppCatalog.ALL.length + " installed");
                badge.setTextColor(active > 0 ? ACCENT : ui.textSecondary);
            }
        }
    }

    private void runAction(final HiddenAppCatalog.HiddenApp app, final boolean install) {
        if (host.isBusy()) return;
        host.setBusy(true);
        host.showLog((install ? "$ installing " : "$ removing ") + app.title + "...");
        host.showFeedback((install ? "Installing " : "Removing ") + app.title + "…", ui.textSecondary);
        RootRunner.LogListener log = line -> activity.runOnUiThread(() -> {
            if (host.isAlive()) host.appendLog(line);
        });
        GlassRunner.Callback done = (ok, msg) -> activity.runOnUiThread(() -> {
            if (!host.isAlive()) return;
            host.setBusy(false);
            host.showFeedback(msg, ok ? ui.okColor : ui.errColor);
            host.requestRefresh();
        });
        if (install) {
            HiddenAppRunner.install(activity.getApplicationContext(), app, log, done);
        } else {
            HiddenAppRunner.remove(app, log, done);
        }
    }

    private void confirmGesture(final HiddenAppCatalog.HiddenApp app, final boolean enable) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = ui.cosCard();
        card.setPadding(ui.dp(22), ui.dp(20), ui.dp(22), ui.dp(18));
        card.addView(ui.text(enable ? "Enable capture hook?" : "Disable capture hook?", 18, ui.textPrimary, ui.medium()));
        TextView desc = ui.text(
                enable
                        ? "Bind-mounts oplus-feature.xml with " + app.oplusFeature + " and soft-reboots zygote (~10s, closes open apps). Enables both 3-finger swipe up and screenshot Add to Mind Space. Resets on normal reboot."
                        : "Unmounts oplus-feature.xml and soft-reboots zygote (~10s, closes open apps).",
                13.5f, ui.textSecondary, Typeface.DEFAULT);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = ui.dp(8);
        card.addView(desc, dlp);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        row.setPadding(0, ui.dp(18), 0, 0);

        final Switch gSw = gestureSwitches.get(app.id);
        final boolean prev = Boolean.TRUE.equals(gestureActive.get(app.id));

        TextView cancel = ui.pillButton("Cancel", ui.subtleFill, ui.textPrimary);
        cancel.setPadding(ui.dp(18), ui.dp(10), ui.dp(18), ui.dp(10));
        cancel.setOnClickListener(v -> {
            resetSwitch(gSw, prev);
            dialog.dismiss();
        });
        row.addView(cancel);

        TextView ok = ui.pillButton("Soft reboot", enable ? ACCENT : ui.errColor, Color.WHITE);
        ok.setPadding(ui.dp(18), ui.dp(10), ui.dp(18), ui.dp(10));
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.setMarginStart(ui.dp(8));
        ok.setOnClickListener(v -> {
            dialog.dismiss();
            if (host.isBusy()) return;
            host.setBusy(true);
            host.showLog((enable ? "$ enabling " : "$ disabling ") + app.oplusFeature + "...");
            host.showFeedback(enable ? "Mounting & soft rebooting…" : "Unmounting & soft rebooting…", ui.textSecondary);
            HiddenAppRunner.applyOplusFeatureAndSoftReboot(app.oplusFeature, enable,
                    line -> activity.runOnUiThread(() -> {
                        if (host.isAlive()) host.appendLog(line);
                    }),
                    (success, msg) -> activity.runOnUiThread(() -> {
                        if (!host.isAlive()) return;
                        host.setBusy(false);
                        host.showFeedback(msg, success ? ui.okColor : ui.errColor);
                        if (!success) {
                            resetSwitch(gSw, prev);
                        } else {
                            gestureActive.put(app.id, enable);
                        }
                    }));
        });
        row.addView(ok, olp);
        card.addView(row);

        dialog.setOnCancelListener(d -> resetSwitch(gSw, prev));
        dialog.setContentView(card);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(activity.getResources().getDisplayMetrics().widthPixels - ui.dp(40),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void resetSwitch(Switch sw, boolean val) {
        if (sw == null) return;
        syncing = true;
        sw.setChecked(val);
        syncing = false;
    }
}
