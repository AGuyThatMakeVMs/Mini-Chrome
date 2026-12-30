package com.thedarkone.minichrome;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;

/**
 * Activity transparente (sem interface) que mostra o diálogo de permissões do Android
 * (microfone/câmera pedidos por um site) e devolve o resultado ao serviço da janela.
 */
public class PermissionActivity extends Activity {
    public static final String EXTRA_REQUEST_ID = "mc_perm_id";
    public static final String EXTRA_PERMISSIONS = "mc_perm_perms";
    public static final int REQ_PERM = 2001;

    private int requestId;
    private String[] perms;
    private boolean delivered;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent in = getIntent();
        requestId = in != null ? in.getIntExtra(EXTRA_REQUEST_ID, 0) : 0;
        perms = in != null ? in.getStringArrayExtra(EXTRA_PERMISSIONS) : null;
        if (requestId == 0 || perms == null || perms.length == 0) { finish(); return; }
        if (savedInstanceState != null) return;
        try {
            requestPermissions(perms, REQ_PERM);
        } catch (Throwable t) {
            finishWith(new boolean[perms.length]);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_PERM || perms == null) return;
        boolean[] res = new boolean[perms.length];
        for (int i = 0; i < perms.length; i++) {
            for (int j = 0; permissions != null && grantResults != null && j < permissions.length && j < grantResults.length; j++) {
                if (perms[i].equals(permissions[j])) {
                    res[i] = grantResults[j] == PackageManager.PERMISSION_GRANTED;
                    break;
                }
            }
        }
        finishWith(res);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (isFinishing() && !delivered) PermissionBridge.cancel(requestId);
    }

    private void finishWith(boolean[] res) {
        if (delivered) return;
        delivered = true;
        PermissionBridge.deliver(requestId, res);
        finish();
    }
}
