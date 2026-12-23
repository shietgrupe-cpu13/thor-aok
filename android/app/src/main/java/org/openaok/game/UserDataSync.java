package org.openaok.game;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.*;

/** Copies only player files through a user-authorized document tree. Never deletes user files. */
final class UserDataSync {
    private static final String PREFS = "user-data-sync";
    private static final String DIR = DocumentsContract.Document.MIME_TYPE_DIR;
    private final Context context;
    private final SharedPreferences prefs;
    private final Uri tree;
    private final File base;

    private UserDataSync(Context context) {
        this.context = context;
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = prefs.getString("tree", "");
        tree = saved.isEmpty() ? null : Uri.parse(saved);
        base = context.getFilesDir();
    }
    // Allows the isolated Android smoke test to exercise the same document operations.
    UserDataSync(Context context, Uri tree, File base, SharedPreferences prefs) {
        this.context = context;
        this.tree = tree;
        this.base = base;
        this.prefs = prefs;
    }
    static boolean configured(Context c) {
        return !c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("tree", "").isEmpty();
    }
    static void configure(Context c, Uri uri, int flags) throws IOException {
        int access = flags & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if (access != (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
            throw new IOException("Choose a folder with read and write access.");
        try { c.getContentResolver().takePersistableUriPermission(uri, access); }
        catch (SecurityException e) { throw new IOException("Could not retain folder access.", e); }
        SharedPreferences prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String old = prefs.getString("tree", "");
        prefs.edit().putString("tree", uri.toString()).commit();
        if (!old.isEmpty() && !old.equals(uri.toString())) try {
            c.getContentResolver().releasePersistableUriPermission(Uri.parse(old), access);
        } catch (SecurityException ignored) {}
    }
    static void sync(Context c) throws IOException { new UserDataSync(c).run(); }
    static void disable(Context c) {
        SharedPreferences prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = prefs.getString("tree", "");
        prefs.edit().remove("tree").apply();
        if (!saved.isEmpty()) try {
            c.getContentResolver().releasePersistableUriPermission(Uri.parse(saved),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (SecurityException ignored) {}
    }

    private static final class Entry {
        final Uri uri;
        final boolean directory;
        Entry(Uri uri, boolean directory) { this.uri = uri; this.directory = directory; }
    }
    private Map<String, Entry> children(Uri dir) throws IOException {
        String id = DocumentsContract.getDocumentId(dir);
        Uri query = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id);
        String[] cols = {DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE};
        Map<String, Entry> result = new HashMap<>();
        try (Cursor cursor = context.getContentResolver().query(query, cols, null, null, null)) {
            if (cursor == null) throw new IOException("Cannot read the OpenAoK folder.");
            while (cursor.moveToNext()) {
                String name = cursor.getString(1);
                if (name == null || name.isEmpty() || name.equals(".") || name.equals("..")
                        || name.contains("/") || name.indexOf(92) >= 0) continue;
                result.put(name, new Entry(DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0)),
                        DIR.equals(cursor.getString(2))));
            }
        } catch (SecurityException e) { throw new IOException("Folder access expired. Select it again.", e); }
        return result;
    }
    private Uri create(Uri parent, String mime, String name) throws IOException {
        Uri uri = DocumentsContract.createDocument(context.getContentResolver(), parent, mime, name);
        if (uri == null) throw new IOException("Cannot create " + name + " in the selected folder.");
        return uri;
    }
    private Uri directory(Uri parent, String name) throws IOException {
        Entry e = children(parent).get(name);
        if (e != null) {
            if (!e.directory) throw new IOException(name + " is not a folder.");
            return e.uri;
        }
        return create(parent, DIR, name);
    }
    private String displayName(Uri uri) throws IOException {
        try (Cursor c = context.getContentResolver().query(uri,
                new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        }
        throw new IOException("Cannot identify the selected folder.");
    }
    private InputStream open(Uri uri) throws IOException {
        InputStream in = context.getContentResolver().openInputStream(uri);
        if (in == null) throw new IOException("Cannot read a document.");
        return in;
    }
    private static String hash(InputStream in) throws IOException {
        try (InputStream stream = in) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536]; int n;
            while ((n = stream.read(buf)) != -1) digest.update(buf, 0, n);
            StringBuilder result = new StringBuilder();
            for (byte b : digest.digest()) result.append(String.format(Locale.ROOT, "%02x", b & 255));
            return result.toString();
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
    }
    private static void copy(InputStream in, OutputStream out) throws IOException {
        if (out == null) { in.close(); throw new IOException("Cannot write a document."); }
        try (InputStream input = in; OutputStream output = out) {
            byte[] buf = new byte[65536]; int n;
            while ((n = input.read(buf)) != -1) output.write(buf, 0, n);
        }
    }
    private void download(Uri remote, File local) throws IOException {
        File temp = File.createTempFile("sync-", ".tmp", local.getParentFile());
        try {
            copy(open(remote), new FileOutputStream(temp));
            Files.move(temp.toPath(), local.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } finally { temp.delete(); }
    }
    private void upload(File local, Uri remote) throws IOException {
        copy(new FileInputStream(local), context.getContentResolver().openOutputStream(remote, "wt"));
    }
    private Uri rename(Uri uri, String name) throws IOException {
        Uri renamed = DocumentsContract.renameDocument(context.getContentResolver(), uri, name);
        if (renamed == null) throw new IOException("The folder provider cannot rename files.");
        return renamed;
    }
    private void removeCreated(Uri uri) {
        try { DocumentsContract.deleteDocument(context.getContentResolver(), uri); }
        catch (Exception ignored) {}
    }
    private void replaceRemote(Uri parent, File local, Uri remote, String expected) throws IOException {
        String name = local.getName();
        String suffix = Long.toString(System.currentTimeMillis());
        Uri temp = create(parent, "application/octet-stream", ".openaok-sync-" + suffix);
        Uri backup = null;
        try {
            upload(local, temp);
            if (!hash(open(temp)).equals(expected)) throw new IOException("Could not verify the synced file.");
            backup = rename(remote, ".openaok-backup-" + suffix + "-" + name);
            Uri installed = rename(temp, name);
            temp = null;
            if (!hash(open(installed)).equals(expected))
                throw new IOException("Synced file verification failed. The previous copy remains in the folder.");
            removeCreated(backup);
            backup = null;
        } catch (IOException | RuntimeException e) {
            if (backup != null) {
                try { rename(backup, name); } catch (Exception ignored) {}
            }
            throw e;
        } finally {
            if (temp != null) removeCreated(temp);
        }
    }
    private void file(Uri parent, String relative, File local, Entry remote, boolean exportOnly) throws IOException {
        if (remote != null && remote.directory) throw new IOException(relative + " is a folder.");
        String key = tree + "|" + relative;
        String previous = prefs.getString(key, "");
        String localHash = local.isFile() ? hash(new FileInputStream(local)) : "";
        String remoteHash = remote == null ? "" : hash(open(remote.uri));
        LaunchPolicy.SyncAction action = LaunchPolicy.syncAction(localHash, remoteHash, previous, exportOnly);
        if (action == LaunchPolicy.SyncAction.NONE) {
            if (!localHash.isEmpty()) prefs.edit().putString(key, localHash).apply();
            return;
        }
        if (remote == null) {
            Uri out = create(parent, "application/octet-stream", local.getName());
            try {
                upload(local, out);
                if (!hash(open(out)).equals(localHash)) throw new IOException("Could not verify the synced file.");
            } catch (IOException | RuntimeException e) { removeCreated(out); throw e; }
            prefs.edit().putString(key, localHash).apply();
            return;
        }
        if (action == LaunchPolicy.SyncAction.UPLOAD) {
            replaceRemote(parent, local, remote.uri, localHash);
            prefs.edit().putString(key, localHash).apply();
        } else if (action == LaunchPolicy.SyncAction.DOWNLOAD) {
            download(remote.uri, local);
            prefs.edit().putString(key, remoteHash).apply();
        } else {
            // Preserve both versions. The conflict copy is exported on the next sync.
            String name = local.getName();
            int dot = name.lastIndexOf('.');
            String stem = dot > 0 ? name.substring(0, dot) : name;
            String ext = dot > 0 ? name.substring(dot) : "";
            File conflict = new File(local.getParentFile(), stem + " (conflict " + System.currentTimeMillis() + ")" + ext);
            Files.copy(local.toPath(), conflict.toPath());
            download(remote.uri, local);
            prefs.edit().putString(key, remoteHash).apply();
        }
    }
    private void mods(Uri remote, File local, String prefix) throws IOException {
        if (!local.isDirectory() && !local.mkdirs()) throw new IOException("Cannot create mods folder.");
        Map<String, Entry> docs = children(remote);
        Set<String> names = new HashSet<>(docs.keySet());
        String[] locals = local.list();
        if (locals != null) Collections.addAll(names, locals);
        for (String name : names) {
            if (!LaunchPolicy.safePath(name) || name.contains("/")) continue;
            File item = new File(local, name);
            Entry e = docs.get(name);
            if (item.isDirectory() || (e != null && e.directory)) {
                if (item.isFile()) throw new IOException("Conflicting mod file and folder: " + name);
                mods(e == null ? directory(remote, name) : e.uri, item, prefix + name + "/");
            } else file(remote, prefix + name, item, e, false);
        }
    }
    private static boolean matches(String category, String name) {
        String n = name.toLowerCase(Locale.ROOT);
        switch (category) {
            case "SaveGame": return n.endsWith(".gam") || n.endsWith(".mgl");
            case "Scenario": return n.endsWith(".scn") || n.endsWith(".scx");
            case "AI": return n.endsWith(".per") || n.endsWith(".ai");
            case "Campaign": return n.endsWith(".cpn") || n.endsWith(".cpx");
            case "Profile": return n.equals("profile.txt");
            case "Logs": return n.equals("diagnostics.log") || n.equals("diagnostics.previous")
                    || n.equals("conversion.log") || n.equals("openaok.log");
            default: return false;
        }
    }
    void run() throws IOException {
        if (tree == null) return;
        Uri root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
        if (!"OpenAoK".equalsIgnoreCase(displayName(root))) root = directory(root, "OpenAoK");
        for (String category : new String[]{"SaveGame", "Scenario", "AI", "Campaign", "Profile", "Logs"}) {
            Uri dir = directory(root, category);
            Map<String, Entry> docs = children(dir);
            Set<String> names = new HashSet<>(docs.keySet());
            String[] local = base.list();
            if (local != null) Collections.addAll(names, local);
            for (String name : names) {
                if (!LaunchPolicy.safePath(name) || name.contains("/") || !matches(category, name)) continue;
                File f = new File(base, name);
                if (f.isDirectory()) continue;
                file(dir, category + "/" + name, f, docs.get(name), category.equals("Logs"));
            }
        }
        mods(directory(root, "Mods"), new File(base, "userdata-mods"), "Mods/");
    }
}
