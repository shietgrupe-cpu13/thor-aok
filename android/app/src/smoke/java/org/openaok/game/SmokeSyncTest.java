package org.openaok.game;

import android.content.Context;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.util.Log;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

/** Runs only in the isolated smoke package, using its private test directories. */
final class SmokeSyncTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    private static void write(File file, String text) throws Exception {
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }
    private static String read(File file) throws Exception {
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }
    static void run(Context c) {
        File local = new File(c.getFilesDir(), "sync-test-local");
        File remote = new File(c.getFilesDir(), "sync-test-remote");
        File report = new File(c.getFilesDir(), "sync-test-results.txt");
        String result;
        try {
            CopyActivity.removeTree(local); CopyActivity.removeTree(remote);
            Files.createDirectories(local.toPath()); Files.createDirectories(remote.toPath());
            android.content.SharedPreferences prefs = c.getSharedPreferences("sync-smoke", 0);
            prefs.edit().clear().commit();
            Uri tree = DocumentsContract.buildTreeDocumentUri(c.getPackageName() + ".smokedocs", "root");
            UserDataSync sync = new UserDataSync(c, tree, local, prefs);
            File save = new File(local, "sample.gam");
            File exported = new File(remote, "OpenAoK/SaveGame/sample.gam");
            write(save, "original");
            write(new File(local, "userdata-mods/example/settings.txt"), "mod");
            write(new File(local, "diagnostics.log"), "log");
            sync.run();
            check(read(exported).equals("original"), "Initial save export");
            check(read(new File(remote, "OpenAoK/Mods/example/settings.txt")).equals("mod"), "Nested mod export");
            check(read(new File(remote, "OpenAoK/Logs/diagnostics.log")).equals("log"), "Log export");
            write(exported, "remote edit");
            sync.run();
            check(read(save).equals("remote edit"), "Remote edit download");
            write(save, "local edit");
            sync.run();
            check(read(exported).equals("local edit"), "Local edit replacement");
            write(save, "local conflict"); write(exported, "remote conflict");
            sync.run();
            check(read(save).equals("remote conflict"), "Remote conflict retained");
            File[] conflicts = local.listFiles(f -> f.getName().startsWith("sample (conflict "));
            check(conflicts != null && conflicts.length == 1 && read(conflicts[0]).equals("local conflict"),
                    "Local conflict retained");
            sync.run();
            check(read(new File(remote, "OpenAoK/SaveGame/" + conflicts[0].getName())).equals("local conflict"),
                    "Conflict exported");
            check(save.delete(), "Remove test save");
            sync.run();
            check(read(save).equals("remote conflict"), "Missing local save restored");
            result = "PASS: folder creation, save export/import, replacement, conflicts, nested mods, logs, deletion safety";
        } catch (Throwable e) {
            result = "FAIL: " + Log.getStackTraceString(e);
        }
        try { write(report, result); } catch (Exception ignored) {}
        Log.i("OpenAoKSmoke", result);
    }
    private SmokeSyncTest() {}
}
