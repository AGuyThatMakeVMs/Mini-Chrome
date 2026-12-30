package com.thedarkone.minichrome;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * v2.2: ContentProvider próprio (o app não usa AndroidX/FileProvider) que entrega ao WebView os
 * arquivos copiados para cacheDir/uploads. O WebView do mesmo app lê o conteúdo direto, sem
 * depender de permissão temporária de outro app — é o que corrige o "arquivo vazio" no upload.
 * Authority: com.thedarkone.minichrome.files (exported=false, grantUriPermissions=true).
 */
public class MiniFilesProvider extends ContentProvider {
    public static final String AUTHORITY = "com.thedarkone.minichrome.files";
    public static final String PATH = "uploads";

    public static Uri uriFor(String name) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY)
                .appendPath(PATH).appendPath(name).build();
    }

    @Override public boolean onCreate() { return true; }

    private File fileFor(Uri uri) throws FileNotFoundException {
        if (uri == null) throw new FileNotFoundException("uri nulo");
        String name = null;
        try {
            if (uri.getPathSegments() != null && uri.getPathSegments().size() >= 2) name = uri.getPathSegments().get(1);
        } catch (Throwable ignored) {}
        if (name == null || name.isEmpty()) name = uri.getLastPathSegment();
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\") || name.equals("..")) {
            throw new FileNotFoundException("nome inválido");
        }
        File dir = new File(getContext().getCacheDir(), FileStore.DIR);
        File f = new File(dir, name);
        try {
            if (!f.getCanonicalPath().startsWith(dir.getCanonicalPath())) throw new FileNotFoundException("fora da pasta");
        } catch (FileNotFoundException e) { throw e; } catch (Throwable t) { throw new FileNotFoundException("caminho inválido"); }
        if (!f.exists() || !f.isFile()) throw new FileNotFoundException(name);
        return f;
    }

    @Override public String getType(Uri uri) {
        try {
            File f = fileFor(uri);
            return FileStore.mimeForName(f.getName());
        } catch (Throwable t) {
            return "application/octet-stream";
        }
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = fileFor(uri);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        File f;
        try { f = fileFor(uri); } catch (Throwable t) { return null; }
        String[] cols = projection != null && projection.length > 0 ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor c = new MatrixCursor(cols);
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            String col = cols[i];
            if (OpenableColumns.DISPLAY_NAME.equals(col)) row[i] = f.getName();
            else if (OpenableColumns.SIZE.equals(col)) row[i] = f.length();
            else row[i] = null;
        }
        c.addRow(row);
        return c;
    }

    @Override public Uri insert(Uri uri, ContentValues values) { return null; }

    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }

    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
