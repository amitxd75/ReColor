package com.amitxd.glasstoggle.ui;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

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
    public final int warnColor;
    public final int errColor;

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
        this.warnColor = Color.parseColor("#EAB308");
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
        Switch sw = new Switch(activity);
        sw.setChecked(checked);
        sw.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{accent, dark ? Color.parseColor("#3E4046") : Color.parseColor("#D4D7DD")}));
        sw.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
        sw.setOnCheckedChangeListener(listener);
        return sw;
    }

    public TextView sectionLabel(String label, int topDp) {
        TextView tv = text(label, 13, textSecondary, medium());
        tv.setPadding(dp(12), dp(topDp), dp(12), dp(10));
        return tv;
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
            view.setTranslationY(dp(4));
            view.setVisibility(View.VISIBLE);
            view.animate().alpha(1f).translationY(0f).setDuration(180)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    public void playEntrance(LinearLayout col) {
        DecelerateInterpolator interp = new DecelerateInterpolator(1.6f);
        int delay = 0;
        for (int i = 0; i < col.getChildCount(); i++) {
            View child = col.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            child.setAlpha(0f);
            child.setTranslationY(dp(12));
            child.animate().alpha(1f).translationY(0f)
                    .setStartDelay(delay)
                    .setDuration(240)
                    .setInterpolator(interp)
                    .start();
            delay += 35;
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    public void attachPress(View v) {
        v.setOnTouchListener((view, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(80).start();
            } else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(140)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }
            return false;
        });
    }

    public int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, activity.getResources().getDisplayMetrics()));
    }
}
