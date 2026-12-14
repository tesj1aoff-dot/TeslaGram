/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

package com.teslagram.messenger.crash;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Process;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

/** Catches crashes and shows the error text in a small separate screen, so it can be copied. */
public final class TeslaCrash {

    static final String FILE = "teslagram_last_crash.txt";
    private static boolean installed;

    private TeslaCrash() {
    }

    public static boolean isCrashProcess() {
        return currentProcessName().endsWith(":crash");
    }

    public static void install(Context context) {
        if (installed) return;
        installed = true;
        final Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                StringWriter sw = new StringWriter();
                PrintWriter pw = new PrintWriter(sw);
                pw.println("TeslaGram crash");
                pw.println("Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + "), " + Build.MANUFACTURER + " " + Build.MODEL);
                pw.println("Thread: " + thread.getName());
                pw.println();
                error.printStackTrace(pw);
                pw.flush();
                String text = sw.toString();
                try (FileOutputStream out = new FileOutputStream(new File(app.getFilesDir(), FILE))) {
                    out.write(text.getBytes(StandardCharsets.UTF_8));
                }
                Intent intent = new Intent(app, TeslaCrashActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                app.startActivity(intent);
                Process.killProcess(Process.myPid());
                System.exit(10);
            } catch (Throwable t) {
                if (previous != null) previous.uncaughtException(thread, error);
            }
        });
    }

    static String read(Context context) {
        File f = new File(context.getFilesDir(), FILE);
        if (!f.exists()) return "";
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int r = 0;
            while (r < b.length) {
                int n = in.read(b, r, b.length - r);
                if (n < 0) break;
                r += n;
            }
            return new String(b, 0, r, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        }
    }

    private static String currentProcessName() {
        if (Build.VERSION.SDK_INT >= 28) {
            String name = Application.getProcessName();
            if (name != null) return name;
        }
        try (FileInputStream in = new FileInputStream("/proc/self/cmdline")) {
            byte[] b = new byte[256];
            int n = in.read(b);
            int len = 0;
            while (len < n && b[len] != 0) len++;
            return new String(b, 0, len, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return "";
        }
    }
}
