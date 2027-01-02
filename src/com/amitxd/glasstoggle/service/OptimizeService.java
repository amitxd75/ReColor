package com.amitxd.glasstoggle.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import com.amitxd.glasstoggle.OptimizeActivity;
import com.amitxd.glasstoggle.R;
import com.amitxd.glasstoggle.adb.GlassRunner;

public final class OptimizeService extends Service {
    public static final String CHANNEL_ID = "recolor_optimize";
    public static final String DONE_CHANNEL_ID = "recolor_optimize_done";
    public static final int NOTIF_ID = 4202;
    public static final int DONE_NOTIF_ID = 4203;
    public static final String EXTRA_LABELS = "labels";
    public static final String EXTRA_CMDS = "cmds";
    public static final String EXTRA_TIMEOUTS = "timeouts";
    private static final int MAX_LOG_CHARS = 16384;

    public interface Listener {
        void onStep(int index, int total, String label, String statusText);
        void onOutput(String line);
        void onDone(boolean ok, int completed, int total, String msg);
    }

    private static final StringBuilder logBuf = new StringBuilder();
    private static volatile boolean running = false;
    private static volatile String lastStatus = "";
    private static volatile boolean lastOk = true;
    private static volatile int currentStep = 0;
    private static volatile int totalSteps = 0;
    private static volatile String currentLabel = "";
    private static volatile Listener listener = null;

    public static void start(Context ctx, String[] labels, String[] cmds, int[] timeouts) {
        Intent i = new Intent(ctx, OptimizeService.class);
        i.putExtra(EXTRA_LABELS, labels);
        i.putExtra(EXTRA_CMDS, cmds);
        i.putExtra(EXTRA_TIMEOUTS, timeouts);
        ctx.startForegroundService(i);
    }

    public static boolean isRunning() {
        return running;
    }

    public static int getCurrentStep() {
        return currentStep;
    }

    public static int getTotalSteps() {
        return totalSteps;
    }

    public static String getCurrentLabel() {
        return currentLabel;
    }

    public static String getLogSnapshot() {
        synchronized (logBuf) {
            return logBuf.toString();
        }
    }

    public static void clearLog() {
        synchronized (logBuf) {
            logBuf.setLength(0);
        }
        lastStatus = "";
        currentStep = 0;
        totalSteps = 0;
        currentLabel = "";
    }

    public static String getLastStatus() {
        return lastStatus;
    }

    public static boolean wasLastOk() {
        return lastOk;
    }

    public static void setListener(Listener l) {
        listener = l;
    }

    private static void appendBuf(String line) {
        synchronized (logBuf) {
            if (logBuf.length() > MAX_LOG_CHARS) {
                int drop = logBuf.indexOf("\n", logBuf.length() - MAX_LOG_CHARS / 2);
                if (drop > 0) logBuf.delete(0, drop + 1);
            }
            if (logBuf.length() > 0) logBuf.append('\n');
            logBuf.append(line);
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (running) {
            return START_NOT_STICKY;
        }
        String[] labels = intent.getStringArrayExtra(EXTRA_LABELS);
        String[] cmds = intent.getStringArrayExtra(EXTRA_CMDS);
        int[] timeouts = intent.getIntArrayExtra(EXTRA_TIMEOUTS);
        if (labels == null || cmds == null || cmds.length == 0 || labels.length != cmds.length) {
            stopSelf();
            return START_NOT_STICKY;
        }

        int total = cmds.length;
        running = true;
        lastOk = true;
        currentStep = 0;
        totalSteps = total;
        currentLabel = "Starting…";
        lastStatus = "Starting " + total + " tasks…";
        synchronized (logBuf) {
            logBuf.setLength(0);
        }
        String header = "$ optimize (" + total + " tasks)";
        appendBuf(header);

        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            ensureChannels(nm);
            nm.cancel(DONE_NOTIF_ID);
        }

        Notification initial = buildNotification("ReColor Optimize", lastStatus, true, 0, total, true);
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, initial, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, initial);
        }

        Listener initL = listener;
        if (initL != null) {
            initL.onOutput(header);
            initL.onStep(0, total, currentLabel, lastStatus);
        }

        GlassRunner.runStepsAsync(getApplicationContext(), labels, cmds, timeouts,
                (index, count, label) -> {
                    currentStep = index;
                    totalSteps = count;
                    currentLabel = label;
                    lastStatus = (index + 1) + "/" + count + " · " + label;
                    if (nm != null) {
                        nm.notify(NOTIF_ID, buildNotification(
                                "ReColor Optimize (" + (index + 1) + "/" + count + ")",
                                label,
                                true,
                                index,
                                count,
                                false));
                    }
                    Listener l = listener;
                    if (l != null) {
                        l.onStep(index, count, label, lastStatus);
                    }
                },
                stepText -> {
                    lastStatus = stepText;
                    String line = "[INFO] " + stepText;
                    appendBuf(line);
                    int step = currentStep;
                    int count = totalSteps;
                    String label = currentLabel;
                    if (nm != null && running) {
                        boolean indet = step == 0 && count > 0;
                        nm.notify(NOTIF_ID, buildNotification(
                                count > 0 && !indet
                                        ? "ReColor Optimize (" + (step + 1) + "/" + count + ")"
                                        : "ReColor Optimize",
                                stepText,
                                true,
                                step,
                                count,
                                indet));
                    }
                    Listener l = listener;
                    if (l != null) {
                        l.onStep(step, count, label, stepText);
                        l.onOutput(line);
                    }
                },
                outLine -> {
                    appendBuf(outLine);
                    Listener l = listener;
                    if (l != null) l.onOutput(outLine);
                },
                (ok, msg) -> {
                    running = false;
                    lastOk = ok;
                    lastStatus = msg;
                    if (ok) currentStep = total;
                    String line = (ok ? "[OK] " : "[ERR] ") + msg;
                    appendBuf(line);
                    Listener l = listener;
                    if (l != null) {
                        l.onOutput(line);
                        l.onDone(ok, currentStep, total, msg);
                    }
                    stopForeground(STOP_FOREGROUND_REMOVE);
                    if (nm != null) {
                        nm.cancel(NOTIF_ID);
                        nm.notify(DONE_NOTIF_ID, buildNotification(
                                DONE_CHANNEL_ID,
                                ok ? "Optimization complete" : "Optimization failed",
                                msg,
                                false,
                                0,
                                0,
                                false));
                    }
                    stopSelf();
                });

        return START_NOT_STICKY;
    }

    private Notification buildNotification(String title, String text, boolean ongoing,
                                           int progress, int max, boolean indeterminate) {
        return buildNotification(CHANNEL_ID, title, text, ongoing, progress, max, indeterminate);
    }

    private Notification buildNotification(String channelId, String title, String text, boolean ongoing,
                                           int progress, int max, boolean indeterminate) {
        Intent open = new Intent(this, OptimizeActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(
                this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder b = new Notification.Builder(this, channelId)
                .setSmallIcon(R.drawable.ic_qs_glass)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(ongoing)
                .setAutoCancel(!ongoing)
                .setOnlyAlertOnce(ongoing);
        if (ongoing && max > 0) {
            b.setProgress(max, progress, indeterminate);
        }
        return b.build();
    }

    private static void ensureChannels(NotificationManager nm) {
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "Optimize progress", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Ongoing progress for ART and storage optimization");
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(DONE_CHANNEL_ID) == null) {
            NotificationChannel done = new NotificationChannel(
                    DONE_CHANNEL_ID, "Optimize complete", NotificationManager.IMPORTANCE_DEFAULT);
            done.setDescription("Alerts when background optimization finishes");
            nm.createNotificationChannel(done);
        }
    }
}
