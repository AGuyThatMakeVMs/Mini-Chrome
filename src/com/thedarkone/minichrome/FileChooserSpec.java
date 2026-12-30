package com.thedarkone.minichrome;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * Traduz o pedido de um site (input type=file) em parâmetros concretos para o seletor do Android:
 * tipos MIME aceitos, se pode escolher vários arquivos e se o site pediu captura por câmera.
 * Classe pura (sem Android) para ser testada na JVM.
 */
public final class FileChooserSpec {
    public final String[] mimeTypes;
    public final boolean allowMultiple;
    public final boolean capture;
    public final boolean imageOnly;

    private FileChooserSpec(String[] mimeTypes, boolean allowMultiple, boolean capture, boolean imageOnly) {
        this.mimeTypes = mimeTypes;
        this.allowMultiple = allowMultiple;
        this.capture = capture;
        this.imageOnly = imageOnly;
    }

    /** "image/*, .png, application/pdf" → {"image/*", "image/png", "application/pdf"}; vazio/inválido → {"* / *"}. */
    public static FileChooserSpec parse(String[] acceptTypes, boolean multiple, boolean capture) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (acceptTypes != null) {
            for (String raw : acceptTypes) {
                if (raw == null) continue;
                for (String part : raw.split(",")) {
                    String t = normalizeToken(part);
                    if (t != null) out.add(t);
                }
            }
        }
        if (out.contains("*/*")) {
            out.clear();
            out.add("*/*");
        }
        String[] mimes = out.isEmpty() ? new String[]{"*/*"} : out.toArray(new String[0]);
        boolean imageOnly = isImageOnly(mimes);
        return new FileChooserSpec(mimes, multiple, capture && imageOnly, imageOnly);
    }

    /** Normaliza um token de accept: minúsculas, sem parâmetros (";q=0.9"), extensões → MIME, curingas simplificados. */
    public static String normalizeToken(String token) {
        if (token == null) return null;
        String t = token.trim().toLowerCase(Locale.US);
        int semi = t.indexOf(';');
        if (semi >= 0) t = t.substring(0, semi).trim();
        if (t.isEmpty()) return null;
        if (t.startsWith(".")) t = t.substring(1);
        if (t.isEmpty()) return null;
        int slash = t.indexOf('/');
        if (slash > 0 && slash < t.length() - 1) {
            String major = t.substring(0, slash);
            String minor = t.substring(slash + 1);
            if (minor.equals("x-") || minor.equals("x") || minor.equals("x-*")) minor = "*";
            return major + "/" + minor;
        }
        // sem barra: pode ser extensão ("jpg", "png") ou MIME abreviado ("image")
        String byExt = extensionToMime(t);
        if (byExt != null) return byExt;
        if (t.equals("image") || t.equals("video") || t.equals("audio") || t.equals("text")) return t + "/*";
        return null;
    }

    /** Extensão (sem ponto, minúscula) → MIME, ou null se desconhecida. */
    public static String extensionToMime(String ext) {
        switch (ext) {
            case "jpg": case "jpeg": return "image/jpeg";
            case "png": return "image/png";
            case "gif": return "image/gif";
            case "webp": return "image/webp";
            case "bmp": return "image/bmp";
            case "heic": case "heif": return "image/heic";
            case "svg": return "image/svg+xml";
            case "pdf": return "application/pdf";
            case "txt": case "log": return "text/plain";
            case "csv": return "text/csv";
            case "json": return "application/json";
            case "xml": return "text/xml";
            case "html": case "htm": return "text/html";
            case "mp4": case "m4v": return "video/mp4";
            case "mov": return "video/quicktime";
            case "webm": return "video/webm";
            case "3gp": return "video/3gpp";
            case "mkv": return "video/x-matroska";
            case "mp3": return "audio/mpeg";
            case "wav": return "audio/wav";
            case "m4a": return "audio/mp4";
            case "aac": return "audio/aac";
            case "ogg": case "oga": return "audio/ogg";
            case "doc": return "application/msword";
            case "docx": return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "xls": return "application/vnd.ms-excel";
            case "xlsx": return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "ppt": return "application/vnd.ms-powerpoint";
            case "pptx": return "application/vnd.openxmlformats-officedocument.presentationml.presentation";
            case "zip": return "application/zip";
            case "rar": return "application/x-rar-compressed";
            case "7z": return "application/x-7z-compressed";
            case "apk": return "application/vnd.android.package-archive";
            default: return null;
        }
    }

    /** true se todos os MIMEs são de imagem (image/* ou image/xxx). */
    public static boolean isImageOnly(String[] mimes) {
        if (mimes == null || mimes.length == 0) return false;
        for (String m : mimes) {
            if (m == null || !m.startsWith("image/")) return false;
        }
        return true;
    }

    /** Tipo principal para Intent.setType: o único MIME, ou "* / *" quando há vários. */
    public String pickerType() {
        return mimeTypes.length == 1 ? mimeTypes[0] : "*/*";
    }

    /** true quando é preciso passar EXTRA_MIME_TYPES (mais de um tipo, ou um tipo específico diferente do pickerType). */
    public boolean useExtraMimeTypes() {
        return mimeTypes.length > 1;
    }
}
