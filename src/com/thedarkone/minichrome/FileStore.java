package com.thedarkone.minichrome;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

/**
 * v2.2: os arquivos escolhidos no seletor do Android são copiados para o cache do app
 * (cacheDir/uploads) e entregues ao WebView por um ContentProvider próprio. Assim o site
 * recebe sempre o conteúdo de verdade (antes o content:// temporário do seletor chegava
 * vazio ao WebView) e o nome/MIME originais são preservados.
 */
public final class FileStore {
    private FileStore() {}

    public static final String DIR = "uploads";
    public static final long MAX_BYTES = 120L * 1024 * 1024; // 120 MB por arquivo

    /** Pasta de uploads (criada se não existir). */
    public static File uploadsDir(Context c) {
        File d = new File(c.getCacheDir(), DIR);
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** Limpa nomes vindos do seletor: sem caminho, sem caracteres de controle, tamanho limitado. */
    public static String sanitizeName(String raw) {
        if (raw == null) return "arquivo";
        String s = raw.trim();
        int cut = Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\'));
        if (cut >= 0) s = s.substring(cut + 1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c == 0x7f || c == ':' || c == '*' || c == '?' || c == '"' || c == '<' || c == '>' || c == '|') continue;
            sb.append(c);
        }
        s = sb.toString().trim();
        while (s.startsWith(".")) s = s.substring(1);
        if (s.isEmpty()) s = "arquivo";
        if (s.length() > 80) {
            String ext = "";
            int dot = s.lastIndexOf('.');
            if (dot > 0 && s.length() - dot <= 12) ext = s.substring(dot);
            s = s.substring(0, Math.min(80 - ext.length(), dot > 0 ? dot : s.length())) + ext;
        }
        return s;
    }

    /** Nome único na pasta: "foto.png", "foto_1.png", "foto_2.png"... */
    public static String uniqueName(File dir, String name) {
        String n = sanitizeName(name);
        if (dir == null) return n;
        File f = new File(dir, n);
        if (!f.exists()) return n;
        String base = n, ext = "";
        int dot = n.lastIndexOf('.');
        if (dot > 0) { base = n.substring(0, dot); ext = n.substring(dot); }
        for (int i = 1; i < 10000; i++) {
            String cand = base + "_" + i + ext;
            if (!new File(dir, cand).exists()) return cand;
        }
        return base + "_" + System.currentTimeMillis() + ext;
    }

    /** MIME pela extensão (tabela própria; não depende do Android). */
    public static String mimeForName(String name) {
        if (name == null) return "application/octet-stream";
        String n = name.toLowerCase(Locale.ROOT);
        int dot = n.lastIndexOf('.');
        String ext = dot >= 0 ? n.substring(dot + 1) : "";
        switch (ext) {
            case "jpg": case "jpeg": return "image/jpeg";
            case "png": return "image/png";
            case "gif": return "image/gif";
            case "webp": return "image/webp";
            case "bmp": return "image/bmp";
            case "heic": case "heif": return "image/heic";
            case "svg": return "image/svg+xml";
            case "pdf": return "application/pdf";
            case "txt": case "log": case "md": return "text/plain";
            case "csv": return "text/csv";
            case "html": case "htm": return "text/html";
            case "json": return "application/json";
            case "xml": return "application/xml";
            case "js": return "application/javascript";
            case "css": return "text/css";
            case "mp3": return "audio/mpeg";
            case "wav": return "audio/wav";
            case "ogg": return "audio/ogg";
            case "m4a": return "audio/mp4";
            case "mp4": return "video/mp4";
            case "webm": return "video/webm";
            case "mkv": return "video/x-matroska";
            case "mov": return "video/quicktime";
            case "avi": return "video/x-msvideo";
            case "zip": return "application/zip";
            case "rar": return "application/vnd.rar";
            case "7z": return "application/x-7z-compressed";
            case "apk": return "application/vnd.android.package-archive";
            case "doc": return "application/msword";
            case "docx": return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "xls": return "application/vnd.ms-excel";
            case "xlsx": return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "ppt": return "application/vnd.ms-powerpoint";
            case "pptx": return "application/vnd.openxmlformats-officedocument.presentationml.presentation";
            case "gifv": return "video/mp4";
            default: return "application/octet-stream";
        }
    }

    /** Extensão (com ponto) a partir do MIME, para dar nome a arquivos sem nome. */
    public static String extForMime(String mime) {
        if (mime == null) return "";
        String m = mime.toLowerCase(Locale.ROOT);
        int semi = m.indexOf(';');
        if (semi >= 0) m = m.substring(0, semi).trim();
        switch (m) {
            case "image/jpeg": return ".jpg";
            case "image/png": return ".png";
            case "image/gif": return ".gif";
            case "image/webp": return ".webp";
            case "application/pdf": return ".pdf";
            case "text/plain": return ".txt";
            case "video/mp4": return ".mp4";
            case "audio/mpeg": return ".mp3";
            case "application/zip": return ".zip";
            default: return "";
        }
    }

    /** Copia o conteúdo de um Uri (content:// ou file://) para uploads e devolve o novo Uri do provider. */
    public static Uri copyToUploads(Context ctx, Uri src) {
        if (ctx == null || src == null) return null;
        String name = displayName(ctx, src);
        String mime = null;
        try { mime = ctx.getContentResolver().getType(src); } catch (Throwable ignored) {}
        if (mime == null || mime.isEmpty() || mime.equals("application/octet-stream")) mime = mimeForName(name);
        if (name == null || name.trim().isEmpty()) name = "arquivo_" + System.currentTimeMillis() + extForMime(mime);
        if (!name.contains(".") && extForMime(mime).length() > 0) name = name + extForMime(mime);
        File dir = uploadsDir(ctx);
        String unique = uniqueName(dir, name);
        File out = new File(dir, unique);
        InputStream in = null;
        OutputStream os = null;
        try {
            in = ctx.getContentResolver().openInputStream(src);
            if (in == null) return null;
            os = new FileOutputStream(out);
            byte[] buf = new byte[64 * 1024];
            long total = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > MAX_BYTES) { throw new IllegalStateException("arquivo grande demais"); }
                os.write(buf, 0, n);
            }
            os.flush();
            return MiniFilesProvider.uriFor(unique);
        } catch (Throwable t) {
            try { if (os != null) os.close(); } catch (Throwable ignored) {}
            out.delete();
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
            try { if (os != null) os.close(); } catch (Throwable ignored) {}
        }
    }

    /** Nome original do arquivo (OpenableColumns.DISPLAY_NAME) ou o último trecho do Uri. */
    public static String displayName(Context ctx, Uri src) {
        if (src == null) return null;
        String name = null;
        Cursor c = null;
        try {
            ContentResolver cr = ctx.getContentResolver();
            c = cr.query(src, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = c.getString(idx);
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (c != null) c.close(); } catch (Throwable ignored) {}
        }
        if (name == null || name.trim().isEmpty()) {
            String seg = src.getLastPathSegment();
            if (seg != null) {
                int slash = seg.lastIndexOf('/');
                name = slash >= 0 ? seg.substring(slash + 1) : seg;
            }
        }
        return name;
    }

    /** true se o Uri já é um arquivo do nosso provider de uploads. */
    public static boolean isUploadUri(Uri u) {
        return u != null && MiniFilesProvider.AUTHORITY.equals(u.getAuthority());
    }

    /** Apaga os arquivos mais antigos de uploads (mantém os últimos maxAgeMs). */
    public static void prune(Context ctx, long maxAgeMs) {
        try {
            File dir = uploadsDir(ctx);
            File[] files = dir.listFiles();
            if (files == null) return;
            long now = System.currentTimeMillis();
            for (File f : files) if (now - f.lastModified() > maxAgeMs) f.delete();
        } catch (Throwable ignored) {}
    }
}
