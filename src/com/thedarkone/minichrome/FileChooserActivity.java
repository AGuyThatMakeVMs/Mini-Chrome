package com.thedarkone.minichrome;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.widget.Toast;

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
    // v2.3: cópia de arquivos grandes em segundo plano (com progresso)
    private Uri[] copyResults;
    private int pendingCopies = 0;
    private boolean capturePicked = false;
    private long lastProgressToast = 0;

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
        List<Uri> list = new ArrayList<>();
        if (resultCode == RESULT_OK) {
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
        }
        if (list.isEmpty()) {
            if (captureUri != null) deleteQuietly(captureUri);
            finishWith(null);
            return;
        }
        capturePicked = captureUri != null && list.contains(captureUri);
        // v2.2: copia o conteúdo para cacheDir/uploads e devolve o Uri do nosso provider
        // (o content:// temporário do seletor chegava vazio ao WebView da janela flutuante).
        // v2.3: arquivos pequenos (ou que falham, ex.: Uri sem permissão) são resolvidos na hora;
        //       arquivos grandes continuam em segundo plano com aviso de progresso.
        final int n = list.size();
        copyResults = new Uri[n];
        pendingCopies = 0;
        for (int i = 0; i < n; i++) {
            final Uri u = list.get(i);
            if (u == null) continue;
            final int idx = i;
            FileStore.CopyTask task = null;
            try {
                task = FileStore.copyToUploadsMaybeAsync(this, u,
                        new FileStore.Progress() {
                            @Override public void onProgress(final long done, final long total) {
                                runOnUiThread(new Runnable() {
                                    @Override public void run() { showCopyProgress(done, total); }
                                });
                            }
                        },
                        new FileStore.Done() {
                            @Override public void onDone(Uri uri) { onCopyDone(idx, u, uri); }
                        });
            } catch (Throwable ignored) {}
            if (task != null && task.pending) {
                pendingCopies++;
                copyResults[i] = u; // provisório; trocado quando a cópia terminar
            } else {
                copyResults[i] = (task != null && task.uri != null) ? task.uri : u;
            }
        }
        if (pendingCopies == 0) {
            finishWithCopies();
            return;
        }
        showCopyProgress(0, -1);
    }

    /** Chamado na thread principal quando uma cópia em segundo plano termina. */
    private void onCopyDone(int idx, Uri original, Uri copied) {
        if (isFinishing() || isDestroyed()) return;
        if (copyResults == null || idx < 0 || idx >= copyResults.length) return;
        copyResults[idx] = copied != null ? copied : original;
        pendingCopies--;
        if (pendingCopies <= 0) finishWithCopies();
    }

    private void showCopyProgress(long done, long total) {
        if (isFinishing() || isDestroyed()) return;
        long now = SystemClock.uptimeMillis();
        if (lastProgressToast != 0 && now - lastProgressToast < 400) return;
        lastProgressToast = now;
        String msg;
        if (total > 0) msg = L.s("Copiando arquivo… ") + Math.min(99, (int) (done * 100 / total)) + "%";
        else msg = L.s("Copiando arquivo… ") + Math.max(1, done / 1024) + " KB";
        try { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); } catch (Throwable ignored) {}
    }

    private Uri[] compact(Uri[] arr) {
        if (arr == null) return null;
        List<Uri> out = new ArrayList<>();
        for (Uri u : arr) if (u != null) out.add(u);
        return out.isEmpty() ? null : out.toArray(new Uri[0]);
    }

    private void finishWithCopies() {
        Uri[] result = compact(copyResults);
        if (captureUri != null) {
            if (result != null && capturePicked) finalizeCapture(captureUri);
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
