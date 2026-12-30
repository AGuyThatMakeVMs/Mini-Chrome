package com.thedarkone.minichrome;

import android.content.Context;
import android.content.Intent;
import android.webkit.ValueCallback;

/** Pede permissões do Android (microfone/câmera) em nome de um site a partir do serviço da janela. */
public final class PermissionHelper {
    private PermissionHelper() {}

    /**
     * Abre a Activity transparente que mostra o diálogo de permissões.
     * Retorna o id do pedido, ou 0 se não foi possível abrir.
     */
    public static int request(Context ctx, String[] permissions, ValueCallback<boolean[]> callback,
                              PermissionBridge.OnDone onDone) {
        int id = PermissionBridge.register(callback, onDone);
        try {
            Intent i = new Intent(ctx, PermissionActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION
                    | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            i.putExtra(PermissionActivity.EXTRA_REQUEST_ID, id);
            i.putExtra(PermissionActivity.EXTRA_PERMISSIONS, permissions);
            ctx.startActivity(i);
            return id;
        } catch (Throwable t) {
            PermissionBridge.cancelPending();
            return 0;
        }
    }
}
