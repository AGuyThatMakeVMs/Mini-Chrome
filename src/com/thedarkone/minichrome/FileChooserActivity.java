package com.thedarkone.minichrome;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Activity transparente (sem interface) usada só para abrir o seletor de arquivos do Android
 * (ou a câmera, quando o site pede captura) e devolver o(s) Uri(s) ao WebView da janela flutuante.
 */
public class FileChooserActivity extends Activity {
    public static final String EXTRA_REQUEST_ID = "mc_fc_id";
    public static final String EXTRA_ACCEPT = "mc_fc_accept";
    public static final String EXTRA_MULTIPLE = "mc_fc_multiple";
    public static final String EXTRA_CAPTURE = "mc_fc_capture";
    public static final int REQ_PICK = 1001;

    private int requestId;
    private boolean multiple;
    private boolean delivered;
    private Uri captureUri;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent in = getIntent();
        requestId = in != null ? in.getIntExtra(EXTRA_REQUEST_ID, 0) : 0;
        multiple = in != null && in.getBooleanExtra(EXTRA_MULTIPLE, false);
        if (savedInstanceState != null) {
            try { captureUri = savedInstanceState.getParcelable("capture_uri"); } catch (Throwable ignored) {}
        }
        if (requestId == 0) { finish(); return; }
        if (savedInstanceState != null && captureUri != null) return; // câmera aberta, aguardando resultado
        String[] accept = in != null ? in.getStringArrayExtra(EXTRA_ACCEPT) : null;
        boolean capture = in != null && in.getBooleanExtra(EXTRA_CAPTURE, false);
        FileChooserSpec spec = FileChooserSpec.parse(accept, multiple, capture);
        Intent pick = FileChooserHelper.buildPickerIntent(spec);
        if (spec.capture && spec.imageOnly && Build.VERSION.SDK_INT >= 29) {
            try {
                Uri out = createCaptureUri();
                if (out != null) {
                    Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                    cam.putExtra(MediaStore.EXTRA_OUTPUT, out);
                    cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    if (cam.resolveActivity(getPackageManager()) != null) {
                        Intent chooser = Intent.createChooser(pick, L.s("Escolher arquivo"));
                        chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{cam});
                        chooser.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivityForResult(chooser, REQ_PICK);
                        return;
                    }
                }
            } catch (Throwable ignored) {}
        }
        try {
            startActivityForResult(pick, REQ_PICK);
        } catch (Throwable t) {
            finishWith(null);
        }
    }

    @Override public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK) return;
        Uri[] result = null;
        if (resultCode == RESULT_OK) {
            List<Uri> list = new ArrayList<>();
            ClipData clip = data != null ? data.getClipData() : null;
            if (clip != null && clip.getItemCount() > 0) {
                if (multiple) {
                    for (int i = 0; i < clip.getItemCount(); i++) {
                        Uri u = clip.getItemAt(i).getUri();
                        if (u != null) list.add(u);
                    }
                } else if (clip.getItemAt(0) != null) {
                    Uri u = clip.getItemAt(0).getUri();
                    if (u != null) list.add(u);
                }
            }
            if (list.isEmpty() && data != null && data.getData() != null) list.add(data.getData());
            if (list.isEmpty() && captureUri != null) list.add(captureUri);
            if (!list.isEmpty()) {
                // v2.2: copia o conteúdo para cacheDir/uploads e devolve o Uri do nosso provider
                // (o content:// temporário do seletor chegava vazio ao WebView da janela flutuante).
                List<Uri> safe = new ArrayList<>();
                for (Uri u : list) {
                    if (u == null) continue;
                    Uri copied = null;
                    try { copied = FileStore.copyToUploads(this, u); } catch (Throwable ignored) {}
                    safe.add(copied != null ? copied : u);
                }
                if (!safe.isEmpty()) result = safe.toArray(new Uri[0]);
            }
        }
        if (captureUri != null) {
            if (result != null && listContains(result, captureUri)) finalizeCapture(captureUri);
            else deleteQuietly(captureUri);
        }
        finishWith(result);
    }

    private static boolean listContains(Uri[] arr, Uri u) {
        for (Uri x : arr) if (u.equals(x)) return true;
        return false;
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (captureUri != null) outState.putParcelable("capture_uri", captureUri);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (isFinishing() && !delivered && !isChangingConfigurations()) {
            if (captureUri != null) deleteQuietly(captureUri);
            FileChooserBridge.cancel(requestId);
        }
    }

    private void finishWith(Uri[] uris) {
        if (delivered) return;
        delivered = true;
        FileChooserBridge.deliver(requestId, uris);
        finish();
    }

    private Uri createCaptureUri() {
        try {
            ContentValues v = new ContentValues();
            String name = "MC_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".jpg";
            v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MiniChrome");
            v.put(MediaStore.Images.Media.IS_PENDING, 1);
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            if (uri != null) captureUri = uri;
            return uri;
        } catch (Throwable t) {
            return null;
        }
    }

    private void finalizeCapture(Uri uri) {
        try {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Images.Media.IS_PENDING, 0);
            getContentResolver().update(uri, v, null, null);
        } catch (Throwable ignored) {}
    }

    private void deleteQuietly(Uri uri) {
        try { getContentResolver().delete(uri, null, null); } catch (Throwable ignored) {}
    }
}
