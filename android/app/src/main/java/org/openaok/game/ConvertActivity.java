package org.openaok.game;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.view.WindowManager;
import android.widget.*;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class ConvertActivity extends Activity {
    static volatile boolean committing;
    private TextView stage;
    private ProgressBar bar;
    private Button cancel, close, share;
    private String lastStage = "";
    private File log, work;
    private boolean running;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); Immersive.safeWindow(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad,pad,pad,pad);
        ScrollView scroll = new ScrollView(this); MedievalStyle.screen(scroll); Immersive.padInsets(scroll, true);
        scroll.addView(box); setContentView(scroll);
        stage = new TextView(this); MedievalStyle.type(stage,20,MedievalStyle.GOLD,true); box.addView(stage);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100); MedievalStyle.progress(bar); box.addView(bar);
        cancel = new Button(this); cancel.setText("Cancel conversion"); box.addView(cancel);
        close = new Button(this); close.setText("Return to launcher"); box.addView(close);
        share = new Button(this); share.setText("Copy or share conversion diagnostics"); box.addView(share);
        MedievalStyle.button(cancel,false); MedievalStyle.button(close,true); MedievalStyle.button(share,false);
        close.setOnClickListener(v -> finish());
        share.setOnClickListener(v -> Diagnostics.actions(this));
        cancel.setOnClickListener(v -> requestCancel());
        close.setEnabled(false); share.setEnabled(false);
        log = new File(getFilesDir(),"conversion.log");
        work = new File(getFilesDir(),"conversion-work");
        if (b != null) {
            stage.setText(ConversionGate.running() ? "Conversion is already running. Return to its previous screen."
                    : "Conversion interrupted. The previous installation is intact. Start again from the launcher.");
            close.setEnabled(true); share.setEnabled(true); cancel.setEnabled(false); return;
        }
        if (!ConversionGate.acquire()) {
            stage.setText("A conversion is already running. Return to its previous screen.");
            close.setEnabled(true); share.setEnabled(true); cancel.setEnabled(false); return;
        }
        running = true; committing = false; ConverterNative.cancelled = false; ConverterNative.owner = this;
        try (FileWriter w = new FileWriter(log, false)) { w.write("Game data conversion started\n"); } catch (IOException ignored) {}
        Uri tree = getIntent().getData();
        boolean smokeSource = BuildConfig.SMOKE && getIntent().getBooleanExtra("smokeSource", false);
        new Thread(() -> convert(tree, smokeSource), "Game data converter").start();
    }
    private void requestCancel() {
        synchronized (ConvertActivity.class) {
            if (committing) return;
            ConverterNative.cancelled = true;
        }
        cancel.setEnabled(false); stage.setText("Cancelling after the current step…");
    }
    static synchronized void beginCommit() throws IOException {
        if (ConverterNative.cancelled) throw new IOException("Conversion cancelled");
        committing = true;
    }
    @Override public void onBackPressed() { if (running) requestCancel(); else super.onBackPressed(); }
    synchronized void progress(String name, int percent) {
        if (!name.equals(lastStage)) {
            lastStage = name;
            try (FileWriter w = new FileWriter(log,true)) { w.write(name + "\n"); } catch (IOException ignored) {}
        }
        runOnUiThread(() -> { if (running && !ConverterNative.cancelled) {
            stage.setText(name); bar.setProgress(Math.max(0,Math.min(100,percent)));
        }});
    }
    private static final class Doc {
        String id, path; boolean dir;
        Doc(String id, String path, boolean dir) { this.id=id; this.path=path; this.dir=dir; }
    }
    private List<Doc> children(Uri tree, String id) throws IOException {
        Uri u = DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);
        String[] cols = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE};
        ArrayList<Doc> out = new ArrayList<>();
        try (Cursor c = getContentResolver().query(u,cols,null,null,null)) {
            if (c == null) throw new IOException("Cannot read the selected folder.");
            while (c.moveToNext()) {
                String name = c.getString(1);
                if (name == null || name.equals(".") || name.equals("..") || name.contains("/") || name.indexOf(92) >= 0)
                    throw new IOException("Invalid document name.");
                out.add(new Doc(c.getString(0), name, DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))));
            }
        }
        return out;
    }
    private Doc find(Uri tree, String root, String path) throws IOException {
        Doc found = null;
        for (String part : path.split("/")) {
            found = null;
            for (Doc d : children(tree,root)) if (d.path.equalsIgnoreCase(part)) { found=d; break; }
            if (found == null) return null;
            root = found.id;
        }
        return found;
    }
    private static final String HD_DAT = "resources/_common/dat/empires2_x1_p1.dat";
    // Accept the game directory, its resources directory, or a parent containing
    // one game directory. All copied files retain their canonical HD paths.
    private String[] locateHd(Uri tree, String root) throws IOException {
        if (find(tree, root, HD_DAT) != null) return new String[]{root, ""};
        if (find(tree, root, "_common/dat/empires2_x1_p1.dat") != null)
            return new String[]{root, "resources/"};
        if (find(tree, root, "Data/empires2_x1_p1.dat") != null)
            return new String[]{root, "classic"};
        for (Doc child : children(tree, root)) {
            if (child.dir) {
                if (find(tree, child.id, HD_DAT) != null) return new String[]{child.id, ""};
                if (find(tree, child.id, "Data/empires2_x1_p1.dat") != null)
                    return new String[]{child.id, "classic"};
            }
        }
        StringBuilder names = new StringBuilder();
        for (Doc child : children(tree, root)) {
            if (names.length() > 160) break;
            if (names.length() > 0) names.append(", ");
            names.append(child.path);
        }
        throw new IOException("HD data was not found. Select the game folder or its resources folder. Selected contents: "
                + (names.length() == 0 ? "(empty)" : names));
    }
    private Doc hdFile(Uri tree, String root, String prefix, String path) throws IOException {
        return find(tree, root, prefix.isEmpty() ? path : path.substring(prefix.length()));
    }
    private void copyClassic(Uri tree, String root, File source) throws IOException {
        String[] required = {"Data/empires2_x1_p1.dat", "Data/graphics.drs", "Data/interfac.drs",
                "Data/terrain.drs", "Data/gamedata_x1.drs", "Data/sounds.drs",
                "Data/blendomatic_x1.dat", "Data/BlkEdge.Dat", "Data/TileEdge.Dat",
                "Data/fonts", "Bin/en/language.dll"};
        String[] optional = {"Data/gamedata_x1_p1.drs", "Data/sounds_x1.drs",
                "Bin/en/language_x1.dll", "Bin/en/language_x1_p1.dll",
                "Campaign", "Sound/campaign", "Sound/stream", "Sound/music"};
        for (String path : required) {
            Doc doc = find(tree, root, path);
            if (doc == null) throw new IOException("Classic data is missing: " + path);
            copy(tree, doc, new File(source, path));
        }
        for (String path : optional) {
            Doc doc = find(tree, root, path);
            if (doc != null) copy(tree, doc, new File(source, path));
        }
    }
    private void copy(Uri tree, Doc doc, File target) throws IOException {
        ConverterNative.check("Copying selected game files", 5);
        if (doc.dir) {
            if (!target.isDirectory() && !target.mkdirs()) throw new IOException("Not enough storage.");
            for (Doc child : children(tree,doc.id)) copy(tree, child, new File(target,child.path));
        } else {
            File parent = target.getParentFile(); if (parent != null) parent.mkdirs();
            Uri u = DocumentsContract.buildDocumentUriUsingTree(tree,doc.id);
            try (InputStream in = getContentResolver().openInputStream(u); OutputStream out = new FileOutputStream(target)) {
                if (in == null) throw new IOException("Cannot open selected file.");
                byte[] b = new byte[1 << 20]; int n;
                while ((n=in.read(b)) != -1) {
                    if (ConverterNative.cancelled) throw new IOException("Conversion cancelled");
                    out.write(b,0,n);
                }
            }
        }
    }
    private void scripts() throws IOException {
        File dst = new File(work,"tools/data"); dst.mkdirs();
        String[] names = getAssets().list("converter");
        if (names == null || names.length == 0) throw new IOException("Converter scripts missing.");
        for (String name : names) {
            try (InputStream in = getAssets().open("converter/"+name);
                 OutputStream out = new FileOutputStream(new File(dst,name))) {
                byte[] b = new byte[8192]; int n; while ((n=in.read(b)) != -1) out.write(b,0,n);
            }
        }
    }
    private void convert(Uri tree, boolean smokeSource) {
        String result;
        boolean ok = false;
        try {
            CopyActivity.removeTree(work);
            if (!work.mkdirs()) throw new IOException("Cannot create conversion workspace.");
            File source = new File(work,"hd");
            boolean classic;
            if (smokeSource && BuildConfig.SMOKE) {
                source = new File(getFilesDir(),"smoke-source");
                classic = new File(source,"Data/empires2_x1_p1.dat").isFile();
            } else {
                if (tree == null) throw new IOException("No folder selected.");
                String[] location = locateHd(tree, DocumentsContract.getTreeDocumentId(tree));
                String root = location[0], prefix = location[1];
                classic = prefix.equals("classic");
                String[] required = {"resources/_common/dat/empires2_x1_p1.dat",
                    "resources/en/strings/key-value/key-value-strings-utf8.txt",
                    "resources/_common/drs/graphics", "resources/_common/drs/interface",
                    "resources/_common/drs/sounds", "resources/_common/drs/gamedata_x1",
                    "resources/_common/dat/blendomatic_x1.dat", "resources/_common/dat/BlkEdge.Dat",
                    "resources/_common/dat/TileEdge.Dat", "resources/_common/terrain/textures",
                    "resources/_common/fonts"};
                for (String path : required) if (!classic && hdFile(tree,root,prefix,path) == null)
                    throw new IOException("Missing HD file or folder: " + path);
                // Optional music is copied only if present.
                ArrayList<String> paths = new ArrayList<>(Arrays.asList(required));
                for (String optional : new String[]{"resources/_common/dat/empires2_x2_p1.dat",
                        "resources/_common/drs/gamedata_x2", "resources/_common/ai",
                        "resources/_common/random-map-scripts", "resources/_common/drs/retail-campaigns"}) {
                    if (!classic && hdFile(tree,root,prefix,optional) != null) paths.add(optional);
                }
                if (!classic && hdFile(tree,root,prefix,"resources/_common/sound") != null) paths.add("resources/_common/sound");
                if (classic) {
                    copyClassic(tree, root, source);
                } else {
                    for (String path : paths) {
                        Doc doc = hdFile(tree,root,prefix,path);
                        copy(tree,doc,new File(source,path));
                    }
                }
            }
            scripts();
            if (!Python.isStarted()) Python.start(new AndroidPlatform(this));
            Python.getInstance().getModule("mobile_converter").callAttr("run",work.getAbsolutePath(),source.getAbsolutePath(),classic);
            LocalDataImport.install(this,new File(work,"OpenAoK-data"));
            ok = true; result = "Conversion and import completed. Return to the launcher to play.";
        } catch (Throwable e) {
            if (!ConverterNative.cancelled) {
                android.util.Log.e("OpenAoKConvert", "Conversion failed", e);
                try (PrintWriter w = new PrintWriter(new FileWriter(log,true))) { e.printStackTrace(w); }
                catch (IOException ignored) {}
            }
            result = ConverterNative.cancelled ? "Conversion cancelled. Existing data was kept."
                    : "Conversion failed. Existing data was kept. " + e.getMessage();
        } finally {
            ConverterNative.owner = null;
            CopyActivity.removeTree(work);
            if (!committing) CopyActivity.removeTree(new File(getFilesDir(),"game-import"));
        }
        try (FileWriter w = new FileWriter(log,true)) { w.write(result + "\n"); } catch (IOException ignored) {}
        ConversionGate.release();
        final String message = result; final boolean success = ok;
        runOnUiThread(() -> {
            running = false; stage.setText(message); if (success) bar.setProgress(100);
            cancel.setEnabled(false); close.setEnabled(true); share.setEnabled(true);
        });
    }
}
