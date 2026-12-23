package org.openaok.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.WindowInsets;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

// Only fixed stage names and numeric platform information enter the log.
final class Diagnostics {
    private static File log(Context c) { return new File(c.getFilesDir(), "diagnostics.log"); }
    static synchronized void stage(Context c, String stage) {
        File file = log(c);
        try {
            if (file.length() > 16384) {
                Files.move(file.toPath(), new File(c.getFilesDir(), "diagnostics.previous").toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            try (FileOutputStream out = new FileOutputStream(file, true)) {
                out.write((System.currentTimeMillis() + " " + stage + "\n").getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }
    static String report(Activity a) {
        StringBuilder s = new StringBuilder("OpenAoK diagnostics\n");
        s.append("Version ").append(BuildConfig.VERSION_NAME).append(" (").append(BuildConfig.GIT_SHA).append(")\n");
        s.append("Android API ").append(Build.VERSION.SDK_INT).append(", model ").append(Build.MODEL)
                .append(", ABI ").append(Build.SUPPORTED_ABIS[0]).append("\n");
        android.util.DisplayMetrics m = a.getResources().getDisplayMetrics();
        s.append("Display ").append(m.widthPixels).append("x").append(m.heightPixels)
                .append(", density ").append(m.density).append("\n");
        WindowInsets in = a.getWindow().getDecorView().getRootWindowInsets();
        if (in != null && Build.VERSION.SDK_INT >= 28) {
            DisplayCutout cut = in.getDisplayCutout();
            if (cut != null) s.append("Cutout L/T/R/B ").append(cut.getSafeInsetLeft()).append("/")
                    .append(cut.getSafeInsetTop()).append("/").append(cut.getSafeInsetRight()).append("/")
                    .append(cut.getSafeInsetBottom()).append("\n");
        }
        android.os.Debug.MemoryInfo memory = new android.os.Debug.MemoryInfo();
        android.os.Debug.getMemoryInfo(memory);
        s.append("Process PSS ").append(memory.getTotalPss()).append(" KiB\n");
        try { s.append(ThorBridge.diagnostics()).append("\n"); } catch (UnsatisfiedLinkError ignored) {}
        try {
            if (log(a).length() <= 20000) s.append("Stages\n")
                    .append(new String(Files.readAllBytes(log(a).toPath()), StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
        try {
            File conversion = new File(a.getFilesDir(), "conversion.log");
            if (conversion.isFile() && conversion.length() <= 32768)
                s.append("Conversion\n").append(new String(Files.readAllBytes(conversion.toPath()), StandardCharsets.UTF_8));
        } catch (IOException ignored) {}
        return s.toString();
    }
    static void actions(Activity a) {
        String report = report(a);
        MedievalStyle.show(new AlertDialog.Builder(a).setTitle("Diagnostics").setMessage("Copy or share the current diagnostic report.")
                .setPositiveButton("Share", (d, w) -> {
                    Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report);
                    a.startActivity(Intent.createChooser(i, "Share diagnostics"));
                }).setNegativeButton("Copy", (d, w) -> {
                    ClipboardManager c = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                    c.setPrimaryClip(ClipData.newPlainText("Diagnostics", report));
                    Toast.makeText(a, "Diagnostics copied", Toast.LENGTH_SHORT).show();
                }).setNeutralButton("Cancel", null));
    }
    private Diagnostics() {}
}
