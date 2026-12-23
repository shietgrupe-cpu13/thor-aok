package org.openaok.game;

import android.database.Cursor;
import android.database.MatrixCursor;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import android.provider.DocumentsProvider;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/** Private test storage exposed through the real Android document-provider protocol. */
public final class SmokeDocumentsProvider extends DocumentsProvider {
    private File root() { return new File(getContext().getFilesDir(), "sync-test-remote"); }
    private File resolve(String id) throws FileNotFoundException {
        try {
            if (!id.equals("root") && !id.startsWith("root/")) throw new IOException("Invalid id");
            File f = new File(root(), id.equals("root") ? "" : id.substring(5));
            if (!f.getCanonicalFile().equals(root().getCanonicalFile())
                    && !f.getCanonicalPath().startsWith(root().getCanonicalPath() + File.separator))
                throw new IOException("Invalid path");
            return f;
        } catch (IOException e) { throw new FileNotFoundException(e.getMessage()); }
    }
    private String id(File f) throws FileNotFoundException {
        try {
            String path = root().getCanonicalFile().toPath().relativize(f.getCanonicalFile().toPath()).toString();
            return path.isEmpty() ? "root" : "root/" + path;
        } catch (IOException e) { throw new FileNotFoundException(e.getMessage()); }
    }
    @Override public boolean onCreate() { return true; }
    @Override public boolean isChildDocument(String parent, String child) {
        return child.startsWith(parent + "/");
    }
    @Override public Cursor queryRoots(String[] projection) {
        String[] cols = projection != null ? projection : new String[]{Root.COLUMN_ROOT_ID, Root.COLUMN_DOCUMENT_ID};
        MatrixCursor cursor = new MatrixCursor(cols);
        MatrixCursor.RowBuilder row = cursor.newRow();
        for (String col : cols) row.add(Root.COLUMN_ROOT_ID.equals(col) || Root.COLUMN_DOCUMENT_ID.equals(col)
                ? "root" : Root.COLUMN_TITLE.equals(col) ? "Smoke Documents" : null);
        return cursor;
    }
    private MatrixCursor cursor(String[] projection) {
        return new MatrixCursor(projection != null ? projection : new String[]{Document.COLUMN_DOCUMENT_ID,
                Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_FLAGS, Document.COLUMN_SIZE});
    }
    private void row(MatrixCursor cursor, File f) throws FileNotFoundException {
        MatrixCursor.RowBuilder row = cursor.newRow();
        for (String col : cursor.getColumnNames()) {
            Object value = null;
            if (Document.COLUMN_DOCUMENT_ID.equals(col)) value = id(f);
            else if (Document.COLUMN_DISPLAY_NAME.equals(col)) value = f.equals(root()) ? "Documents" : f.getName();
            else if (Document.COLUMN_MIME_TYPE.equals(col)) value = f.isDirectory() ? Document.MIME_TYPE_DIR : "application/octet-stream";
            else if (Document.COLUMN_FLAGS.equals(col)) value = Document.FLAG_SUPPORTS_WRITE | Document.FLAG_SUPPORTS_DELETE
                    | Document.FLAG_SUPPORTS_RENAME | (f.isDirectory() ? Document.FLAG_DIR_SUPPORTS_CREATE : 0);
            else if (Document.COLUMN_SIZE.equals(col)) value = f.length();
            row.add(value);
        }
    }
    @Override public Cursor queryDocument(String id, String[] projection) throws FileNotFoundException {
        File f = resolve(id);
        if (!f.exists()) throw new FileNotFoundException(id);
        MatrixCursor c = cursor(projection); row(c, f); return c;
    }
    @Override public Cursor queryChildDocuments(String id, String[] projection, String sort) throws FileNotFoundException {
        MatrixCursor c = cursor(projection);
        File[] children = resolve(id).listFiles();
        if (children != null) for (File f : children) row(c, f);
        return c;
    }
    @Override public ParcelFileDescriptor openDocument(String id, String mode, CancellationSignal signal)
            throws FileNotFoundException {
        return ParcelFileDescriptor.open(resolve(id), ParcelFileDescriptor.parseMode(mode));
    }
    private File child(File parent, String name) throws FileNotFoundException {
        if (!LaunchPolicy.safePath(name) || name.contains("/")) throw new FileNotFoundException("Invalid name");
        return new File(parent, name);
    }
    @Override public String createDocument(String parent, String mime, String name) throws FileNotFoundException {
        File f = child(resolve(parent), name);
        try {
            if (!(Document.MIME_TYPE_DIR.equals(mime) ? f.mkdir() : f.createNewFile()))
                throw new IOException("Already exists");
            return id(f);
        } catch (IOException e) { throw new FileNotFoundException(e.getMessage()); }
    }
    @Override public String renameDocument(String id, String name) throws FileNotFoundException {
        File f = resolve(id), out = child(f.getParentFile(), name);
        if (out.exists() || !f.renameTo(out)) throw new FileNotFoundException("Rename failed");
        return id(out);
    }
    @Override public void deleteDocument(String id) throws FileNotFoundException {
        File f = resolve(id);
        if (f.equals(root()) || !f.delete()) throw new FileNotFoundException("Delete failed");
    }
}
