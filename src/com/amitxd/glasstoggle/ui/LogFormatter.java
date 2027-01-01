package com.amitxd.glasstoggle.ui;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class LogFormatter {
    private static final int COLOR_PURPLE = Color.parseColor("#8B5CF6");
    private static final int COLOR_CYAN = Color.parseColor("#06B6D4");

    private LogFormatter() {}

    public static void appendConsoleLine(UiTheme ui, SpannableStringBuilder out, String rawLine) {
        if (rawLine == null) return;
        String line = rawLine.trim();
        if (line.isEmpty()) return;
        if (out.length() > 0) out.append('\n');

        int tagEnd = 0;
        int tagColor = ui.monoColor;
        int bodyColor = ui.textPrimary;

        if (line.startsWith("[OK] ") || line.startsWith("[DONE] ") || line.startsWith("[PIN] ") || line.startsWith("[ON ] ")) {
            tagEnd = line.indexOf(']') + 1;
            tagColor = ui.okColor;
        } else if (line.startsWith("[ERR] ")) {
            tagEnd = line.indexOf(']') + 1;
            tagColor = ui.errColor;
            bodyColor = ui.errColor;
        } else if (line.startsWith("[WARN] ") || line.startsWith("[PRT] ")) {
            tagEnd = line.indexOf(']') + 1;
            tagColor = ui.warnColor;
        } else if (line.startsWith("[RESTART] ")) {
            tagEnd = line.indexOf(']') + 1;
            tagColor = COLOR_PURPLE;
        } else if (line.startsWith("[PROP] ") || line.startsWith("[SET] ") || line.startsWith("[ADB] ")) {
            tagEnd = line.indexOf(']') + 1;
            tagColor = COLOR_CYAN;
        } else if (line.startsWith("[DEL] ") || line.startsWith("[BAK] ")) {
            tagEnd = line.indexOf(']') + 1;
            tagColor = ui.textSecondary;
            bodyColor = ui.textSecondary;
        } else if (line.startsWith("[SKIP] ") || line.startsWith("[OFF] ") || line.startsWith("[INFO] ")) {
            tagEnd = line.indexOf(']') + 1;
            tagColor = ui.textTertiary;
            bodyColor = ui.textTertiary;
        } else if (line.startsWith("[STEP] ")) {
            tagEnd = line.indexOf(']') + 1;
            tagColor = ui.accent;
        } else if (line.startsWith("$ ")) {
            tagEnd = 2;
            tagColor = ui.accent;
            bodyColor = ui.textSecondary;
        }

        int start = out.length();
        out.append(line);
        int end = out.length();
        if (tagEnd > 0 && tagEnd <= line.length()) {
            out.setSpan(new ForegroundColorSpan(tagColor), start, start + tagEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.setSpan(new StyleSpan(Typeface.BOLD), start, start + tagEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.setSpan(new ForegroundColorSpan(bodyColor), start + tagEnd, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        } else {
            out.setSpan(new ForegroundColorSpan(ui.monoColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    public static CharSequence formatConsole(UiTheme ui, String raw) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        if (raw == null || raw.isEmpty()) return out;
        String[] lines = raw.split("\n");
        for (String line : lines) {
            appendConsoleLine(ui, out, line);
        }
        return out;
    }

    public static String buildDiagnosticReport(Context ctx, String screen,
                                               String contextMeta, String rawLogs) {
        String version = "unknown";
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            version = pi.versionName + " (" + pi.getLongVersionCode() + ")";
        } catch (Throwable ignored) {}

        String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        StringBuilder sb = new StringBuilder();
        sb.append("ReColor Diagnostic Report\n");
        sb.append("=========================\n");
        sb.append("Time: ").append(ts).append('\n');
        sb.append("App: ReColor ").append(version).append('\n');
        sb.append("Screen: ").append(screen).append('\n');
        sb.append("Device: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
                .append(" (").append(Build.DEVICE).append(")\n");
        sb.append("Build: ").append(Build.DISPLAY).append('\n');
        sb.append("Android: ").append(Build.VERSION.RELEASE)
                .append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n");
        if (contextMeta != null && !contextMeta.isEmpty()) {
            sb.append(contextMeta).append('\n');
        }
        sb.append("\n--- Raw logs ---\n");
        sb.append(rawLogs == null || rawLogs.isEmpty() ? "(empty)" : rawLogs);
        if (!sb.toString().endsWith("\n")) sb.append('\n');
        return sb.toString();
    }
}
