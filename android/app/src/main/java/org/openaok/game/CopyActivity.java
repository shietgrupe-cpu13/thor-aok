package org.openaok.game;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.ScrollView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/**
 * The launcher. The engine reads the game's data from files beside its build
 * directory, and the APK holds none of it: the player makes a folder of it on
 * a computer from their own CD (android/package.py) and copies it to the
 * phone. On first start this asks for that folder and copies it into the app's
 * own storage, checking every file against the folder's manifest.txt (its
 * CRC-32, size and path), then starts the game. Data of another version than
 * this build plays from (BuildConfig.DATA_VERSION, the folder's version.txt)
 * is asked for again.
 */
public class CopyActivity extends Activity {
    private static final int kChooseFolder = 1;
    private static final int kChooseHd = 2;
    private static final int kUserData = 3;
    private boolean importing;
    private boolean syncing, gameLaunched;
    // The name android/package.py gives the folder, looked for inside the one
    // chosen if that is not it.
    private static final String kFolderName = "OpenAoK-data";

    private LinearLayout layout;
    private TextView status;
    private ProgressBar bar;
    private Button choose;
    private Button play;
    private Button convert;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Diagnostics.stage(this, "Launcher opened");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        recoverImport();
        final int installed = installedVersion();
        build();
        Immersive.safeWindow(this);
        if (installed == BuildConfig.DATA_VERSION) {
            // Thor AoK's start screen: play, or choose a new data folder.
            play.setText(getString(R.string.play));
            show(getString(R.string.launch_ready), true);
        } else if (installed > 0) {
            show(getString(R.string.launch_newer), false);
        } else {
            show(getString(R.string.launch_need), false);
        }
        if (!ReleaseInfo.accepted(this)) {
            ReleaseInfo.firstLaunch(this, () -> {
                if (!UserDataSync.configured(this)) offerDocumentsSetup();
            });
        }
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private File game() {
        return new File(getFilesDir(), "game");
    }

    private File marker() {
        return new File(game(), ".installed");
    }

    // The version of the data copied in, or 0 when there is none.
    private int installedVersion() {
        try {
            if (!new File(game(), "assets/extracted_data/rules.json").isFile()) return 0;
            return Integer.parseInt(new String(Files.readAllBytes(marker().toPath()), StandardCharsets.UTF_8).trim());
        } catch (IOException | NumberFormatException e) {
            return 0;
        }
    }

    private void build() {
        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER_HORIZONTAL);
        layout.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{MobileStyle.BACK, 0xff172434}));
        int pad = dp(24);
        layout.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(layout);
        Immersive.padInsets(scroll, true);
        status = new TextView(this);
        status.setTextColor(MobileStyle.TEXT);
        status.setTextSize(16);
        status.setGravity(Gravity.CENTER);
        status.setBackground(MobileStyle.surface(status, MobileStyle.PANEL, MobileStyle.EDGE, 12));
        status.setPadding(dp(12), dp(10), dp(12), dp(10));
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setVisibility(View.GONE);
        choose = new Button(this);
        choose.setText(getString(R.string.choose_folder));
        choose.setOnClickListener(v -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            try { startActivityForResult(pick, kChooseFolder); }
            catch (android.content.ActivityNotFoundException e) { status.setText("No folder picker is available."); }
        });
        play = new Button(this);
        play.setText(getString(R.string.play));
        MobileStyle.button(play, true);
        play.setOnClickListener(v -> play());
        TextView title = new TextView(this);
        title.setText("THOR AoK");
        title.setTextColor(MobileStyle.GOLD);
        title.setTextSize(34);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 0, 0, dp(2));
        layout.addView(title);
        TextView version = new TextView(this);
        version.setText("Android • " + BuildConfig.VERSION_NAME);
        version.setTextColor(MobileStyle.MUTED); version.setTextSize(13);
        version.setPadding(0, 0, 0, dp(14)); layout.addView(version);
        layout.addView(status, new LinearLayout.LayoutParams(-1, -2));
        layout.addView(bar, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams playParams = new LinearLayout.LayoutParams(-1, -2);
        playParams.topMargin = dp(12);
        layout.addView(play, playParams);
        Button diagnostics = new Button(this);
        diagnostics.setText("Copy or share diagnostics");
        diagnostics.setOnClickListener(v -> Diagnostics.actions(this));
        convert = new Button(this);
        convert.setText("Convert game folder (HD or classic)");
        convert.setOnClickListener(v -> {
            try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), kChooseHd); }
            catch (android.content.ActivityNotFoundException e) { status.setText("No folder picker is available."); }
        });
        Button settings = new Button(this);
        settings.setText("Touch and shortcut settings");
        settings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));
        Button userData = new Button(this);
        userData.setText("Manage Documents/OpenAoK");
        userData.setOnClickListener(v -> manageUserData());
        Button credits = new Button(this);
        credits.setText("About and credits");
        credits.setOnClickListener(v -> ReleaseInfo.credits(this));
        TextView tools = new TextView(this); tools.setText("Game setup & tools");
        tools.setTextColor(MobileStyle.MUTED); tools.setTextSize(14);
        tools.setPadding(0, dp(16), 0, dp(4)); layout.addView(tools);
        actionRow(choose, convert);
        actionRow(settings, userData);
        actionRow(diagnostics, credits);
        setContentView(scroll);
    }

    private void actionRow(Button first, Button second) {
        boolean wide = getResources().getConfiguration().screenWidthDp >= 560;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        layout.addView(row, new LinearLayout.LayoutParams(-1, -2));
        for (Button b : new Button[]{first, second}) {
            MobileStyle.button(b, false);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(wide ? 0 : -1, -2, wide ? 1 : 0);
            p.setMargins(dp(3), dp(4), dp(3), dp(4)); row.addView(b, p);
        }
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) Immersive.safeWindow(this);
    }

    // The words, and the buttons beneath them; `playable` offers to play with
    // the data already copied in.
    private void show(String text, boolean playable) {
        status.setText(text);
        if (convert != null) convert.setEnabled(true);
        bar.setVisibility(View.GONE);
        choose.setVisibility(View.VISIBLE);
        play.setVisibility(View.VISIBLE);
        play.setEnabled(playable);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (request == kUserData) {
            try {
                UserDataSync.configure(this, data.getData(), data.getFlags());
                syncUserData(false);
            } catch (IOException e) { status.setText(e.getMessage()); }
            return;
        }
        if (request == kChooseHd) {
            // A converted package can be selected in either picker.
            try {
                Map<String, Entry> top = children(data.getData(), DocumentsContract.getTreeDocumentId(data.getData()));
                if (LaunchPolicy.convertedPackage(top.keySet())
                        || (top.containsKey(kFolderName) && top.get(kFolderName).folder)) {
                    onActivityResult(kChooseFolder, result, data);
                    return;
                }
            } catch (IOException e) {
                status.setText(e.getMessage());
                return;
            }
            Intent convert = new Intent(this, ConvertActivity.class).setData(data.getData())
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if (data.getClipData() != null) convert.setClipData(data.getClipData());
            startActivity(convert);
            return;
        }
        if (request != kChooseFolder || importing) return;
        importing = true;
        final Uri tree = data.getData();
        Diagnostics.stage(this, "Import started");
        choose.setVisibility(View.GONE);
        play.setVisibility(View.GONE);
        convert.setEnabled(false);
        bar.setVisibility(View.VISIBLE);
        bar.setProgress(0);
        status.setText(getString(R.string.reading));
        new Thread(() -> {
            try {
                install(tree);
                Diagnostics.stage(this, "Import completed");
                runOnUiThread(() -> { importing = false; show(getString(R.string.launch_ready), true); });
            } catch (IOException | RuntimeException e) {
                Diagnostics.stage(this, "Import failed");
                final boolean playable = installedVersion() == BuildConfig.DATA_VERSION;
                runOnUiThread(() -> { importing = false; show(e.getMessage(), playable); });
            }
        }).start();
    }

    // A document in the chosen tree: its id, and whether it is a folder.
    private static final class Entry {
        final String id;
        final boolean folder;

        Entry(String id, boolean folder) {
            this.id = id;
            this.folder = folder;
        }
    }

    private Map<String, Entry> children(Uri tree, String folder) throws IOException {
        Map<String, Entry> out = new HashMap<>();
        Uri uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folder);
        String[] columns = {DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                            DocumentsContract.Document.COLUMN_MIME_TYPE};
        try (Cursor c = getContentResolver().query(uri, columns, null, null, null)) {
            if (c == null) throw new IOException("Could not read the folder.");
            while (c.moveToNext()) {
                out.put(c.getString(1), new Entry(c.getString(0),
                    DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))));
            }
        }
        return out;
    }

    // Every file under `folder`, by its path from it.
    private void walk(Uri tree, String folder, String prefix, Map<String, String> files) throws IOException {
        for (Map.Entry<String, Entry> child : children(tree, folder).entrySet()) {
            String path = prefix + child.getKey();
            if (child.getValue().folder) {
                walk(tree, child.getValue().id, path + "/", files);
            } else {
                files.put(path, child.getValue().id);
            }
        }
    }

    private InputStream open(Uri tree, String id) throws IOException {
        InputStream in = getContentResolver().openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, id));
        if (in == null) throw new IOException("Could not open a file in the folder.");
        return in;
    }

    private List<String> lines(Uri tree, String id) throws IOException {
        List<String> out = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(open(tree, id), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) out.add(line);
        }
        return out;
    }

    private void install(Uri tree) throws IOException {
        // The folder chosen, or the one package.py made inside it.
        String root = DocumentsContract.getTreeDocumentId(tree);
        Map<String, Entry> top = children(tree, root);
        if (!top.containsKey("manifest.txt") && top.containsKey(kFolderName) && top.get(kFolderName).folder) {
            root = top.get(kFolderName).id;
        }
        Map<String, String> files = new HashMap<>();
        walk(tree, root, "", files);
        if (!files.containsKey("manifest.txt") || !files.containsKey("version.txt")) {
            throw new IOException("That folder is not the game's data: choose the " + kFolderName
                + " folder made by android/package.py.");
        }
        int version;
        try {
            version = Integer.parseInt(lines(tree, files.get("version.txt")).get(0).trim());
        } catch (RuntimeException e) {
            version = 0;
        }
        if (version != BuildConfig.DATA_VERSION) {
            throw new IOException("That folder holds game data of version " + version + "; this OpenAoK "
                + "plays from version " + BuildConfig.DATA_VERSION + ". Make it again with this "
                + "release's source code.");
        }

        // CRC-32, size, path.
        List<String[]> wanted = new ArrayList<>();
        long total = 0;
        for (String line : lines(tree, files.get("manifest.txt"))) {
            String[] parts = line.split(" ", 3);
            if (parts.length != 3) continue;
            if (!LaunchPolicy.safePath(parts[2])) throw new IOException("Invalid manifest path.");
            wanted.add(parts);
            total += Long.parseLong(parts[1]);
        }

        // Import into a separate directory. Existing game files and saves remain
        // untouched until every requested file has passed its checksum.
        File game = new File(getFilesDir(), "game-import");
        File backup = new File(getFilesDir(), "game-backup");
        removeTree(game);
        if (!game.mkdirs()) throw new IOException("Could not create the import folder.");
        if (game().exists()) copyTree(game(), game);
        new File(game, "build").mkdirs();
        byte[] buffer = new byte[1 << 20];
        long done = 0;
        int shown = -1;
        for (String[] item : wanted) {
            String id = files.get(item[2]);
            if (id == null) throw new IOException("The folder is missing " + item[2] + ": copy it to the phone again.");
            File out = new File(game, item[2]);
            if (!out.getCanonicalPath().startsWith(game.getCanonicalPath() + File.separator))
                throw new IOException("Invalid path in data manifest.");
            if (out.exists() && !out.delete()) throw new IOException("Could not replace staged file.");
            File parent = out.getParentFile();
            if (parent != null) parent.mkdirs();
            CRC32 crc = new CRC32();
            long size = 0;
            try (InputStream in = open(tree, id); OutputStream os = new FileOutputStream(out)) {
                int n;
                while ((n = in.read(buffer)) > 0) {
                    os.write(buffer, 0, n);
                    crc.update(buffer, 0, n);
                    size += n;
                    done += n;
                    final int permille = total > 0 ? (int) (done * 1000 / total) : 1000;
                    if (permille != shown) {
                        shown = permille;
                        final long mb = done >> 20, all = total >> 20;
                        runOnUiThread(() -> {
                            bar.setProgress(permille);
                            status.setText(getString(R.string.copying, mb, all));
                        });
                    }
                }
            }
            if (size != Long.parseLong(item[1]) || crc.getValue() != Long.parseLong(item[0], 16)) {
                throw new IOException(item[2] + " in the folder is damaged: copy the folder to the phone again.");
            }
        }
        Files.deleteIfExists(new File(game, ".installed").toPath());
        try (FileWriter w = new FileWriter(new File(game, ".installed"))) {
            w.write(Integer.toString(BuildConfig.DATA_VERSION));
        }
        if (!new File(game, "assets/extracted_data/rules.json").isFile())
            throw new IOException("The imported data is missing rules.json.");
        removeTree(backup);
        if (game().exists() && !game().renameTo(backup))
            throw new IOException("Could not preserve the existing game folder.");
        if (!game.renameTo(game())) {
            if (backup.exists()) backup.renameTo(game());
            throw new IOException("Could not activate the imported data.");
        }
        removeTree(backup);
    }

    private void recoverImport() {
        File backup = new File(getFilesDir(), "game-backup");
        if (!game().exists() && backup.exists()) backup.renameTo(game());
    }

    static void removeTree(File f) {
        if (Files.isSymbolicLink(f.toPath())) { f.delete(); return; }
        File[] children = f.listFiles();
        if (children != null) for (File child : children) removeTree(child);
        f.delete();
    }

    static void copyTree(File from, File to) throws IOException {
        if (Files.isSymbolicLink(from.toPath())) throw new IOException("Unexpected symbolic link in game data.");
        if (from.isDirectory()) {
            if (!to.isDirectory() && !to.mkdirs()) throw new IOException("Could not preserve game data.");
            File[] children = from.listFiles();
            if (children == null) throw new IOException("Could not read existing game data.");
            for (File child : children) copyTree(child, new File(to, child.getName()));
        } else {
            try { Files.createLink(to.toPath(), from.toPath()); }
            catch (IOException | UnsupportedOperationException e) {
                Files.copy(from.toPath(), to.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    @Override public void onBackPressed() {
        if (importing) { status.setText("Import in progress. Please wait."); return; }
        super.onBackPressed();
    }

    @Override protected void onResume() {
        super.onResume();
        if (syncing) return;
        if (gameLaunched) {
            gameLaunched = false;
            if (UserDataSync.configured(this)) { syncUserData(false); return; }
        }
        if (status != null && !importing && installedVersion() == BuildConfig.DATA_VERSION)
            show(getString(R.string.launch_ready), true);
    }

    private void chooseUserData() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            pick.putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri(
                    "com.android.externalstorage.documents", "primary:Documents"));
        }
        try { startActivityForResult(pick, kUserData); }
        catch (android.content.ActivityNotFoundException e) { status.setText("No folder picker is available."); }
    }
    private void offerDocumentsSetup() {
        new android.app.AlertDialog.Builder(this).setTitle("Set up Documents/OpenAoK")
                .setMessage("Choose your Documents folder to create OpenAoK inside it for editable saves, scenarios, AI, mods and logs. You can set this up later.")
                .setPositiveButton("Choose Documents", (d, w) -> chooseUserData())
                .setNegativeButton("Later", null).show();
    }
    private void manageUserData() {
        if (syncing || importing) return;
        if (!UserDataSync.configured(this)) { chooseUserData(); return; }
        new android.app.AlertDialog.Builder(this).setTitle("Documents/OpenAoK")
                .setItems(new String[]{"Sync now", "Change folder", "Stop syncing"}, (d, which) -> {
                    if (which == 0) syncUserData(false);
                    else if (which == 1) chooseUserData();
                    else UserDataSync.disable(this);
                }).setNegativeButton("Cancel", null).show();
    }
    private void syncUserData(boolean launch) {
        if (syncing || importing) return;
        syncing = true;
        play.setEnabled(false); choose.setEnabled(false); convert.setEnabled(false);
        bar.setIndeterminate(true); bar.setVisibility(View.VISIBLE);
        status.setText("Syncing player files with OpenAoK…");
        new Thread(() -> {
            String error = null;
            try { UserDataSync.sync(this); }
            catch (IOException | RuntimeException e) { error = e.getMessage(); }
            final String failure = error;
            runOnUiThread(() -> {
                syncing = false; bar.setIndeterminate(false);
                boolean playable = installedVersion() == BuildConfig.DATA_VERSION;
                choose.setEnabled(true);
                show(failure == null ? (playable ? getString(R.string.launch_ready) : getString(R.string.launch_need))
                        : "Player file sync failed. " + failure, playable);
                if (failure != null) Diagnostics.stage(this, "Player file sync failed");
                if (launch && failure == null && playable) launchGame();
            });
        }, "Player file sync").start();
    }
    private void play() {
        if (!LaunchPolicy.playable(installedVersion(), BuildConfig.DATA_VERSION,
                new File(game(), "assets/extracted_data/rules.json").isFile())) return;
        if (syncing || importing) return;
        if (UserDataSync.configured(this)) { syncUserData(true); return; }
        launchGame();
    }
    private void launchGame() {
        File runDirectory = new File(game(), "build");
        if (!runDirectory.isDirectory() && !runDirectory.mkdirs()) {
            status.setText("Could not create the game working directory.");
            return;
        }
        Intent intent = new Intent(this, GameActivity.class);
        ControlSettings.attach(this, intent);
        gameLaunched = true;
        startActivity(intent);
    }
}
