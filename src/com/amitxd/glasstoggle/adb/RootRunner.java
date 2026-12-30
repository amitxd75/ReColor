package com.amitxd.glasstoggle.adb;

import android.content.Context;
import com.amitxd.glasstoggle.data.Tweak;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public final class RootRunner {
    private RootRunner() {}

    public static boolean isRootAvailable() {
        Process p = null;
        try {
            p = new ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line = r.readLine();
                p.waitFor();
                return line != null && line.contains("uid=0");
            }
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (p != null) p.destroy();
        }
    }

    public static void applyAsync(final Context ctx, final boolean enable,
                                  final GlassRunner.ProgressListener progress,
                                  final GlassRunner.Callback cb) {
        final Context appCtx = ctx.getApplicationContext();
        new Thread(() -> {
            boolean ok = false;
            String msg;
            Process p = null;
            try {
                if (progress != null) progress.onStep(enable ? "Applying root flags…" : "Removing root overrides…");
                String script = Tweak.buildRootCommand(appCtx, enable);
                p = new ProcessBuilder("su", "-c", "sh").redirectErrorStream(true).start();
                try (OutputStream out = p.getOutputStream()) {
                    out.write(script.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                }
                StringBuilder output = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        if (output.length() > 0) output.append(' ');
                        output.append(line.trim());
                    }
                }
                int code = p.waitFor();
                if (code == 0) {
                    ok = true;
                    msg = enable ? "Root flags applied" : "Root overrides removed";
                } else {
                    msg = output.length() == 0 ? "su failed (" + code + ")" : output.toString();
                }
            } catch (Throwable t) {
                msg = t.getClass().getSimpleName() + ": " + t.getMessage();
            } finally {
                if (p != null) p.destroy();
            }
            if (cb != null) cb.onDone(ok, msg);
        }).start();
    }
}
