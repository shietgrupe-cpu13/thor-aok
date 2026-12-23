package org.openaok.game;

import android.content.Context;
import java.io.*;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.zip.CRC32;

/** Verifies a generated package before atomically replacing the live data. */
final class LocalDataImport {
    static void install(Context ctx, File source) throws IOException {
        File base = ctx.getFilesDir(), live = new File(base,"game");
        File stage = new File(base,"game-import"), backup = new File(base,"game-backup");
        int version = Integer.parseInt(new String(Files.readAllBytes(new File(source,"version.txt").toPath()),
                StandardCharsets.UTF_8).trim());
        if (version != BuildConfig.DATA_VERSION) throw new IOException("Converted data version mismatch.");
        CopyActivity.removeTree(stage);
        if (!stage.mkdirs()) throw new IOException("Could not create staging directory.");
        if (live.exists()) CopyActivity.copyTree(live, stage);
        byte[] buf = new byte[1 << 20];
        HashSet<String> seen = new HashSet<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                new FileInputStream(new File(source,"manifest.txt")), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                ConverterNative.check("Verifying and importing", 99);
                String[] parts = line.split(" ", 3);
                if (parts.length != 3 || !LaunchPolicy.safePath(parts[2]) || !seen.add(parts[2])) throw new IOException("Invalid manifest.");
                File from = new File(source, parts[2]), to = new File(stage, parts[2]);
                if (!from.getCanonicalPath().startsWith(source.getCanonicalPath()+File.separator)
                        || !to.getCanonicalPath().startsWith(stage.getCanonicalPath()+File.separator))
                    throw new IOException("Invalid manifest path.");
                if (to.exists() && !to.delete()) throw new IOException("Could not replace staged file.");
                File parent = to.getParentFile(); if (parent != null) parent.mkdirs();
                CRC32 crc = new CRC32(); long size = 0;
                try (InputStream in = new FileInputStream(from); OutputStream out = new FileOutputStream(to)) {
                    int n; while ((n=in.read(buf)) != -1) {
                        ConverterNative.check("Verifying and importing", 99);
                        out.write(buf,0,n); crc.update(buf,0,n); size += n;
                    }
                }
                if (size != Long.parseLong(parts[1]) || crc.getValue() != Long.parseLong(parts[0],16))
                    throw new IOException("Checksum mismatch in " + parts[2]);
            }
        }
        if (!seen.contains("version.txt") || !seen.contains("assets/extracted_data/rules.json")
                || !seen.contains("assets/original/Data/graphics.drs"))
            throw new IOException("Incomplete converted package.");
        File runDirectory = new File(stage, "build");
        if (!runDirectory.isDirectory() && !runDirectory.mkdirs())
            throw new IOException("Could not create the game working directory.");
        Files.deleteIfExists(new File(stage,".installed").toPath());
        try (FileWriter w = new FileWriter(new File(stage,".installed"))) { w.write(Integer.toString(version)); }
        ConverterNative.check("Activating data", 100);
        ConvertActivity.beginCommit();
        CopyActivity.removeTree(backup);
        if (live.exists() && !live.renameTo(backup)) throw new IOException("Could not preserve previous data.");
        if (!stage.renameTo(live)) {
            if (backup.exists()) backup.renameTo(live);
            throw new IOException("Could not activate converted data.");
        }
        CopyActivity.removeTree(backup);
    }
    private LocalDataImport() {}
}
