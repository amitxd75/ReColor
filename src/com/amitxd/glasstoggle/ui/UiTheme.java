package com.amitxd.glasstoggle.ui;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import com.amitxd.glasstoggle.data.ReportProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

public final class UiTheme {
    public final Activity activity;
    public final boolean dark;
    public final int bgColor;
    public final int cardColor;
    public final int subtleFill;
    public final int dividerColor;
    public final int textPrimary;
    public final int textSecondary;
    public final int textTertiary;
    public final int monoColor;
    public final int accent;
    public final int accentSoft;
    public final int okColor;
    public final int okSoft;
    public final int warnColor;
    public final int warnSoft;
    public final int errColor;
    public final Interpolator moveEase = new PathInterpolator(0.3f, 0.0f, 0.1f, 1.0f);
    public final Interpolator outEase = new PathInterpolator(0.3f, 0.0f, 1.0f, 1.0f);
    public final Interpolator springEase = t -> {
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        double damping = 0.68d;
        double freq = 14.0d;
        double damped = freq * Math.sqrt(1.0d - damping * damping);
        return (float) (1.0d - Math.exp(-damping * freq * t)
                * (Math.cos(damped * t) + (damping * freq / damped) * Math.sin(damped * t)));
    };

    public UiTheme(Activity activity) {
        this.activity = activity;
        int night = activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        this.dark = (night == Configuration.UI_MODE_NIGHT_YES);
        this.bgColor = dark ? Color.parseColor("#000000") : Color.parseColor("#F4F5F7");
        this.cardColor = dark ? Color.parseColor("#1D1E20") : Color.parseColor("#FFFFFF");
        this.subtleFill = dark ? Color.parseColor("#2A2B2F") : Color.parseColor("#EFF1F5");
        this.dividerColor = dark ? Color.parseColor("#2D2E32") : Color.parseColor("#EBECEF");
        this.textPrimary = dark ? Color.parseColor("#FFFFFF") : Color.parseColor("#121316");
        this.textSecondary = dark ? Color.parseColor("#8F9299") : Color.parseColor("#6E727C");
        this.textTertiary = dark ? Color.parseColor("#666970") : Color.parseColor("#9095A0");
        this.monoColor = dark ? Color.parseColor("#7D8590") : Color.parseColor("#57606A");
        this.accent = dark ? Color.parseColor("#3B82F6") : Color.parseColor("#2A6EF6");
        this.accentSoft = dark ? Color.parseColor("#243B82F6") : Color.parseColor("#182A6EF6");
        this.okColor = Color.parseColor("#16A34A");
        this.okSoft = Color.parseColor("#2216A34A");
        this.warnColor = Color.parseColor("#EAB308");
        this.warnSoft = Color.parseColor("#22EAB308");
        this.errColor = Color.parseColor("#EF4444");
    }

    public void setupEdgeToEdge(ScrollView scroll, LinearLayout col, int topExtraDp) {
        Window w = activity.getWindow();
        w.setDecorFitsSystemWindows(false);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);

        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getInsets(WindowInsets.Type.systemBars()).top;
            int bot = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
            col.setPadding(dp(16), top + dp(topExtraDp), dp(16), bot + dp(32));
            WindowInsetsController ctrl = w.getInsetsController();
            if (ctrl != null) {
                int flag = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                ctrl.setSystemBarsAppearance(dark ? 0 : flag, flag);
            }
            return insets;
        });
    }

    public LinearLayout toggleRow(String title, String monoKey, String desc, boolean checked,
                                  float titleSp, int vPadDp, CompoundButton.OnCheckedChangeListener listener,
                                  Switch[] outSwitch, TextView[] outSub) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(vPadDp), dp(18), dp(vPadDp));

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, 0, dp(12), 0);
        box.addView(text(title, titleSp, textPrimary, medium()));

        if (monoKey != null) {
            TextView k = text(monoKey, 11.5f, monoColor, Typeface.MONOSPACE);
            k.setPadding(0, dp(2), 0, dp(3));
            box.addView(k);
        }

        TextView sub = text(desc, monoKey != null ? 12.5f : 13, textSecondary, Typeface.DEFAULT);
        if (monoKey == null) sub.setPadding(0, dp(2), 0, 0);
        sub.setLineSpacing(dp(2), 1f);
        box.addView(sub);
        if (outSub != null) outSub[0] = sub;

        row.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = makeSwitch(checked, listener);
        if (outSwitch != null) outSwitch[0] = sw;
        row.addView(sw);
        return row;
    }

    public Switch makeSwitch(boolean checked, CompoundButton.OnCheckedChangeListener listener) {
        return makeSwitch(checked, accent, listener);
    }

    public Switch makeSwitch(boolean checked, int onColor, CompoundButton.OnCheckedChangeListener listener) {
        Switch sw = new Switch(activity);
        sw.setShowText(false);
        sw.setSplitTrack(false);
        sw.setThumbTextPadding(0);
        sw.setSwitchMinWidth(dp(48));
        sw.setMinHeight(dp(28));
        sw.setMinWidth(dp(48));
        sw.setPadding(0, 0, 0, 0);

        GradientDrawable trackOn = new GradientDrawable();
        trackOn.setShape(GradientDrawable.RECTANGLE);
        trackOn.setCornerRadius(dp(99));
        trackOn.setColor(onColor);
        trackOn.setSize(dp(48), dp(28));

        GradientDrawable trackOff = new GradientDrawable();
        trackOff.setShape(GradientDrawable.RECTANGLE);
        trackOff.setCornerRadius(dp(99));
        trackOff.setColor(dark ? Color.parseColor("#32343B") : Color.parseColor("#D5D9E2"));
        trackOff.setStroke(dp(1), dark ? Color.parseColor("#444752") : Color.parseColor("#C6CBD6"));
        trackOff.setSize(dp(48), dp(28));

        StateListDrawable track = new StateListDrawable();
        track.addState(new int[]{android.R.attr.state_checked}, trackOn);
        track.addState(new int[]{}, trackOff);
        sw.setTrackDrawable(track);

        GradientDrawable thumbShape = new GradientDrawable();
        thumbShape.setShape(GradientDrawable.OVAL);
        thumbShape.setColor(Color.WHITE);
        thumbShape.setSize(dp(22), dp(22));
        if (!dark) {
            thumbShape.setStroke(1, Color.parseColor("#18000000"));
        }
        sw.setThumbDrawable(new InsetDrawable(thumbShape, dp(3)));
        sw.setThumbTintList(null);
        sw.setTrackTintList(null);

        sw.setChecked(checked);
        sw.setOnCheckedChangeListener((btn, isChecked) -> {
            btn.animate().cancel();
            btn.setScaleX(0.9f);
            btn.setScaleY(0.9f);
            btn.animate().scaleX(1f).scaleY(1f)
                    .setDuration(320)
                    .setInterpolator(springEase)
                    .start();
            if (listener != null) listener.onCheckedChanged(btn, isChecked);
        });
        return sw;
    }

    public TextView sectionLabel(String label, int topDp) {
        TextView tv = text(label, 13, textSecondary, medium());
        tv.setPadding(dp(12), dp(topDp), dp(12), dp(10));
        return tv;
    }

    public static final int ICON_SYSTEM = 1;
    public static final int ICON_LAUNCHER = 2;
    public static final int ICON_SYSUI = 3;
    public static final int ICON_WALLPAPER = 4;

    public LinearLayout sectionHeader(String label, String badgeText, int badgeFg, int badgeBg, int topDp) {
        return sectionHeader(label, 0, 0, badgeText, badgeFg, badgeBg, topDp);
    }

    public LinearLayout sectionHeader(String label, int iconKind, int iconColor, String badgeText, int badgeFg, int badgeBg, int topDp) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(topDp), dp(12), dp(10));

        if (iconKind != 0) {
            View icon = sectionIconView(iconKind, iconColor);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(24), dp(24));
            ilp.setMarginEnd(dp(8));
            row.addView(icon, ilp);
        } else if (iconColor != 0) {
            View dot = new View(activity);
            dot.setBackground(roundRect(iconColor, dp(99)));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(7), dp(7));
            dlp.setMarginEnd(dp(8));
            row.addView(dot, dlp);
        }

        TextView tv = text(label, 13, textSecondary, medium());
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (badgeText != null) {
            TextView badge = text(badgeText, 10.5f, badgeFg, medium());
            badge.setPadding(dp(9), dp(3), dp(9), dp(3));
            badge.setBackground(roundRect(badgeBg, dp(99)));
            row.addView(badge);
        }
        return row;
    }

    private View sectionIconView(int kind, int color) {
        final float stroke = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 1.5f, activity.getResources().getDisplayMetrics());
        int softBg = Color.argb(dark ? 0x2C : 0x1D, Color.red(color), Color.green(color), Color.blue(color));
        View v = new View(activity) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path path = new Path();
            {
                p.setColor(color);
                p.setStrokeWidth(stroke);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
            }

            @Override
            protected void onDraw(Canvas c) {
                float w = getWidth();
                float h = getHeight();
                float cx = w / 2f;
                float cy = h / 2f;
                float u = Math.min(w, h) * 0.042f;
                if (kind == ICON_SYSTEM) {
                    p.setStyle(Paint.Style.STROKE);
                    c.drawLine(cx - 5.5f * u, cy - 3.2f * u, cx + 5.5f * u, cy - 3.2f * u, p);
                    c.drawLine(cx - 5.5f * u, cy + 3.2f * u, cx + 5.5f * u, cy + 3.2f * u, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(cx - 2.0f * u, cy - 3.2f * u, 2.0f * u, p);
                    c.drawCircle(cx + 2.2f * u, cy + 3.2f * u, 2.0f * u, p);
                } else if (kind == ICON_LAUNCHER) {
                    p.setStyle(Paint.Style.FILL);
                    float s = 3.8f * u;
                    float g = 1.6f * u;
                    c.drawRoundRect(cx - s - g / 2f, cy - s - g / 2f, cx - g / 2f, cy - g / 2f, 1.3f * u, 1.3f * u, p);
                    c.drawRoundRect(cx + g / 2f, cy - s - g / 2f, cx + s + g / 2f, cy - g / 2f, 1.3f * u, 1.3f * u, p);
                    c.drawRoundRect(cx - s - g / 2f, cy + g / 2f, cx - g / 2f, cy + s + g / 2f, 1.3f * u, 1.3f * u, p);
                    c.drawRoundRect(cx + g / 2f, cy + g / 2f, cx + s + g / 2f, cy + s + g / 2f, 1.3f * u, 1.3f * u, p);
                } else if (kind == ICON_SYSUI) {
                    p.setStyle(Paint.Style.STROKE);
                    c.drawRoundRect(cx - 5.4f * u, cy - 4.8f * u, cx + 5.4f * u, cy + 4.8f * u, 2.0f * u, 2.0f * u, p);
                    c.drawLine(cx - 2.6f * u, cy - 1.6f * u, cx + 2.6f * u, cy - 1.6f * u, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawRoundRect(cx - 3.0f * u, cy + 1.0f * u, cx + 3.0f * u, cy + 2.8f * u, 0.9f * u, 0.9f * u, p);
                } else if (kind == ICON_WALLPAPER) {
                    p.setStyle(Paint.Style.STROKE);
                    c.drawRoundRect(cx - 5.4f * u, cy - 4.6f * u, cx + 5.4f * u, cy + 4.6f * u, 1.8f * u, 1.8f * u, p);
                    path.reset();
                    path.moveTo(cx - 4.2f * u, cy + 3.2f * u);
                    path.lineTo(cx - 1.2f * u, cy - 0.5f * u);
                    path.lineTo(cx + 1.0f * u, cy + 1.9f * u);
                    path.lineTo(cx + 2.6f * u, cy + 0.3f * u);
                    path.lineTo(cx + 4.2f * u, cy + 3.2f * u);
                    c.drawPath(path, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(cx + 2.5f * u, cy - 2.0f * u, 1.15f * u, p);
                }
            }
        };
        v.setBackground(roundRect(softBg, dp(7)));
        return v;
    }

    public LinearLayout navRow(String title, String subtitle, String badgeText, int badgeFg, int badgeBg,
                               TextView[] outBadge, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(16), dp(20), dp(16));
        int rip = dark ? Color.parseColor("#20FFFFFF") : Color.parseColor("#12000000");
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(rip), null, new ColorDrawable(Color.WHITE)));

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, 0, dp(10), 0);

        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(text(title, 15.5f, textPrimary, medium()));
        if (badgeText != null) {
            TextView badge = text(badgeText, 10f, badgeFg, medium());
            badge.setPadding(dp(7), dp(2), dp(7), dp(2));
            badge.setBackground(roundRect(badgeBg, dp(99)));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.setMarginStart(dp(8));
            titleRow.addView(badge, blp);
            if (outBadge != null) outBadge[0] = badge;
        }
        box.addView(titleRow);

        TextView sub = text(subtitle, 12.5f, textSecondary, Typeface.DEFAULT);
        sub.setPadding(0, dp(3), 0, 0);
        box.addView(sub);

        row.addView(box, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(text("›", 22, textSecondary, Typeface.DEFAULT));
        row.setOnClickListener(onClick);
        return row;
    }

    public LinearLayout noteCard(String title, String body) {
        LinearLayout card = cosCard();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        card.setLayoutParams(lp);
        card.setPadding(dp(18), dp(14), dp(18), dp(14));

        card.addView(text(title, 13, textPrimary, medium()));
        TextView b = text(body, 12.5f, textSecondary, Typeface.DEFAULT);
        b.setPadding(0, dp(4), 0, 0);
        b.setLineSpacing(dp(3), 1f);
        card.addView(b);
        return card;
    }

    private TextView logAction(String label, int color) {
        TextView tv = text(label, 12.5f, color, medium());
        tv.setPadding(dp(10), dp(8), dp(10), dp(8));
        tv.setClickable(true);
        tv.setFocusable(true);
        int rip = dark ? Color.parseColor("#25FFFFFF") : Color.parseColor("#14000000");
        tv.setBackground(new RippleDrawable(ColorStateList.valueOf(rip), null, roundRect(Color.WHITE, dp(8))));
        return tv;
    }

    public LinearLayout logCard(TextView[] outLog, Runnable onClear) {
        return logCard(outLog, onClear, null);
    }

    public LinearLayout logCard(TextView[] outLog, Runnable onClear, Runnable onShare) {
        LinearLayout card = cosCard();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        card.setLayoutParams(lp);
        card.setVisibility(View.GONE);

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(6), dp(10), dp(6));
        header.addView(text("Logs", 12.5f, textSecondary, medium()),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout consoleWrap = new LinearLayout(activity);
        consoleWrap.setOrientation(LinearLayout.VERTICAL);
        consoleWrap.setBackground(roundRect(dark ? Color.parseColor("#0D0F12") : Color.parseColor("#F1F3F7"), dp(14)));
        LinearLayout.LayoutParams cwlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(190));
        cwlp.setMargins(dp(12), dp(2), dp(12), dp(8));
        consoleWrap.setLayoutParams(cwlp);

        final ScrollView logScroll = new ScrollView(activity);
        logScroll.setVerticalScrollBarEnabled(true);
        logScroll.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        logScroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        logScroll.setOnTouchListener((v, ev) -> {
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                ViewParent parent = v.getParent();
                while (parent != null) {
                    parent.requestDisallowInterceptTouchEvent(true);
                    parent = parent.getParent();
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                ViewParent parent = v.getParent();
                while (parent != null) {
                    parent.requestDisallowInterceptTouchEvent(false);
                    parent = parent.getParent();
                }
            }
            return false;
        });

        TextView log = text("", 10.5f, monoColor, Typeface.MONOSPACE);
        log.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        log.setPadding(dp(12), dp(10), dp(12), dp(10));
        log.setLineSpacing(dp(3), 1f);
        logScroll.addView(log);
        consoleWrap.addView(logScroll);
        if (outLog != null) outLog[0] = log;

        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(dp(10), dp(0), dp(10), dp(6));

        TextView toggle = logAction("Hide", textSecondary);
        toggle.setOnClickListener(v -> {
            boolean open = consoleWrap.getVisibility() == View.VISIBLE;
            consoleWrap.setVisibility(open ? View.GONE : View.VISIBLE);
            footer.setVisibility(open ? View.GONE : View.VISIBLE);
            toggle.setText(open ? "Show" : "Hide");
        });
        header.addView(toggle);

        TextView copy = logAction("Copy", textSecondary);
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && log.getText() != null) {
                cm.setPrimaryClip(ClipData.newPlainText("ReColor logs", log.getText()));
            }
            copy.setText("Copied");
            copy.setTextColor(okColor);
            copy.postDelayed(() -> {
                copy.setText("Copy");
                copy.setTextColor(textSecondary);
            }, 1400);
        });
        footer.addView(copy);

        if (onShare != null) {
            TextView share = logAction("Share .txt", accent);
            share.setOnClickListener(v -> onShare.run());
            footer.addView(share);
        }

        footer.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));

        TextView clear = logAction("Clear", errColor);
        clear.setOnClickListener(v -> {
            if (onClear != null) onClear.run();
            log.setText("");
            consoleWrap.setVisibility(View.VISIBLE);
            footer.setVisibility(View.VISIBLE);
            toggle.setText("Hide");
            card.animate().cancel();
            card.setVisibility(View.GONE);
        });
        footer.addView(clear);

        card.addView(header);
        card.addView(consoleWrap);
        card.addView(footer);
        return card;
    }

    public void shareLogFile(String prefix, String body) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        try {
            File dir = new File(activity.getCacheDir(), "reports");
            if (!dir.exists()) dir.mkdirs();
            pruneOldReports(dir, 5);
            String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
            String name = prefix + "-" + stamp + ".txt";
            File file = new File(dir, name);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(body.getBytes(StandardCharsets.UTF_8));
            }
            Uri uri = new Uri.Builder()
                    .scheme("content")
                    .authority(ReportProvider.AUTHORITY)
                    .appendPath(name)
                    .build();
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, name);
            send.setClipData(ClipData.newRawUri(name, uri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(Intent.createChooser(send, "Share log file"));
        } catch (Throwable t) {
            Intent fallback = new Intent(Intent.ACTION_SEND);
            fallback.setType("text/plain");
            fallback.putExtra(Intent.EXTRA_TEXT, body);
            activity.startActivity(Intent.createChooser(fallback, "Share log"));
        }
    }

    private static void pruneOldReports(File dir, int keep) {
        File[] files = dir.listFiles();
        if (files == null || files.length <= keep) return;
        Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        for (int i = keep; i < files.length; i++) {
            files[i].delete();
        }
    }

    public View infoButton(View.OnClickListener onClick) {
        return infoButton(textTertiary, onClick);
    }

    public View infoButton(int tint, View.OnClickListener onClick) {
        final float stroke = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 1.25f, activity.getResources().getDisplayMetrics());
        View icon = new View(activity) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            {
                paint.setColor(tint);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                float cx = getWidth() / 2f;
                float cy = getHeight() / 2f;
                float r = Math.min(getWidth(), getHeight()) * 0.25f;
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(stroke);
                canvas.drawCircle(cx, cy, r, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy - r * 0.42f, stroke * 0.72f, paint);
                paint.setStrokeCap(Paint.Cap.ROUND);
                canvas.drawLine(cx, cy - r * 0.08f, cx, cy + r * 0.46f, paint);
            }
        };
        int rip = dark ? Color.parseColor("#25FFFFFF") : Color.parseColor("#14000000");
        icon.setBackground(new RippleDrawable(ColorStateList.valueOf(rip), null, roundRect(Color.WHITE, dp(99))));
        icon.setClickable(true);
        icon.setFocusable(true);
        icon.setOnClickListener(onClick);
        return icon;
    }

    public void showInfoDialog(String title, String body, String badge, int badgeFg, int badgeBg,
                               String metaLine, String flagsText) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout card = cosCard();
        card.setPadding(dp(22), dp(20), dp(22), dp(18));

        LinearLayout top = new LinearLayout(activity);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(text(title, 18, textPrimary, medium()),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (badge != null && !badge.isEmpty()) {
            TextView pill = text(badge, 10.5f, badgeFg, medium());
            pill.setPadding(dp(8), dp(3), dp(8), dp(3));
            pill.setBackground(roundRect(badgeBg, dp(99)));
            top.addView(pill);
        }
        card.addView(top);

        TextView desc = text(body, 13.5f, textSecondary, Typeface.DEFAULT);
        desc.setPadding(0, dp(10), 0, 0);
        desc.setLineSpacing(dp(3), 1f);
        card.addView(desc);

        if (metaLine != null && !metaLine.isEmpty()) {
            TextView meta = text(metaLine, 12f, monoColor, medium());
            meta.setPadding(0, dp(10), 0, 0);
            card.addView(meta);
        }

        if (flagsText != null && !flagsText.isEmpty()) {
            TextView code = text(flagsText, 10.5f, monoColor, Typeface.MONOSPACE);
            code.setPadding(dp(12), dp(10), dp(12), dp(10));
            code.setLineSpacing(dp(3), 1f);
            code.setTextIsSelectable(true);
            code.setBackground(roundRect(subtleFill, dp(12)));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(12);
            card.addView(code, clp);
        }

        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = dp(16);
        actions.setLayoutParams(alp);

        if (flagsText != null && !flagsText.isEmpty()) {
            TextView copyBtn = pillButton("Copy flag", subtleFill, textPrimary);
            copyBtn.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("ReColor flag", flagsText));
                }
                copyBtn.setText("Copied");
                copyBtn.setTextColor(okColor);
                copyBtn.postDelayed(() -> {
                    copyBtn.setText("Copy flag");
                    copyBtn.setTextColor(textPrimary);
                }, 1200);
            });
            LinearLayout.LayoutParams cpLp = new LinearLayout.LayoutParams(0, dp(42), 1f);
            cpLp.setMarginEnd(dp(8));
            actions.addView(copyBtn, cpLp);
        }

        TextView closeBtn = pillButton("Done", accent, Color.WHITE);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        actions.addView(closeBtn, new LinearLayout.LayoutParams(0, dp(42), 1f));
        card.addView(actions);

        dialog.setContentView(card);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int maxW = activity.getResources().getDisplayMetrics().widthPixels - dp(36);
            w.setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.55f);
        }
        dialog.show();
    }

    public LinearLayout cosCard() {
        LinearLayout ll = new LinearLayout(activity);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setBackground(roundRect(cardColor, dp(22)));
        ll.setClipToOutline(true);
        return ll;
    }

    public View cosDivider() {
        View v = new View(activity);
        v.setBackgroundColor(dividerColor);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.setMarginStart(dp(20));
        lp.setMarginEnd(dp(20));
        v.setLayoutParams(lp);
        return v;
    }

    public TextView pillButton(String label, int bg, int fg) {
        TextView tv = text(label, 14.5f, fg, medium());
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(pillBackground(bg));
        attachPress(tv);
        return tv;
    }

    public Drawable pillBackground(int bg) {
        Drawable shape = roundRect(bg, dp(99));
        int rip = (bg == accent)
                ? Color.parseColor("#33FFFFFF")
                : (bg == accentSoft ? Color.parseColor("#2A3B82F6")
                : (dark ? Color.parseColor("#20FFFFFF") : Color.parseColor("#12000000")));
        return new RippleDrawable(ColorStateList.valueOf(rip), shape, null);
    }

    public TextView text(String s, float sp, int color, Typeface tf) {
        TextView tv = new TextView(activity);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(tf);
        return tv;
    }

    public Typeface medium() {
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    public Drawable roundRect(int fill, int radius) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(radius);
        return gd;
    }

    public void showAnimated(TextView view, String msg, int color) {
        boolean hidden = view.getVisibility() != View.VISIBLE;
        view.setText(msg);
        view.setTextColor(color);
        if (hidden) {
            view.setAlpha(0f);
            view.setTranslationY(dp(6));
            view.setScaleX(0.98f);
            view.setScaleY(0.98f);
            view.setVisibility(View.VISIBLE);
            view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setDuration(260)
                    .setInterpolator(moveEase)
                    .start();
        }
    }

    public void playEntrance(LinearLayout col) {
        int delay = 0;
        for (int i = 0; i < col.getChildCount(); i++) {
            View child = col.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            child.setAlpha(0f);
            child.setTranslationY(dp(18));
            child.setScaleX(0.975f);
            child.setScaleY(0.975f);
            child.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setStartDelay(delay)
                    .setDuration(340)
                    .setInterpolator(moveEase)
                    .start();
            delay += 32;
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    public void attachPress(View v) {
        attachPress(v, 0.96f);
    }

    @SuppressLint("ClickableViewAccessibility")
    public void attachPress(View v, float downScale) {
        v.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                view.animate().cancel();
                view.animate().scaleX(downScale).scaleY(downScale)
                        .setDuration(90)
                        .setInterpolator(outEase)
                        .start();
            } else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().cancel();
                view.animate().scaleX(1f).scaleY(1f)
                        .setDuration(380)
                        .setInterpolator(springEase)
                        .start();
            }
            return false;
        });
    }

    public View chevronView(int color) {
        final float stroke = dp(2);
        return new View(activity) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path path = new Path();
            {
                paint.setColor(color);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(stroke);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
            }

            @Override
            protected void onDraw(Canvas canvas) {
                float w = getWidth();
                float h = getHeight();
                float cx = w / 2f;
                float cy = h / 2f;
                float rx = w * 0.24f;
                float ry = h * 0.14f;
                path.reset();
                path.moveTo(cx - rx, cy - ry);
                path.lineTo(cx, cy + ry);
                path.lineTo(cx + rx, cy - ry);
                canvas.drawPath(path, paint);
            }
        };
    }

    public int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, activity.getResources().getDisplayMetrics()));
    }
}
