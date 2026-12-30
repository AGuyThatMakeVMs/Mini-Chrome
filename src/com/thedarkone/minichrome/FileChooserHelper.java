package com.thedarkone.minichrome;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.webkit.ValueCallback;

/** Abre o seletor de arquivos do Android a partir do serviço de janela flutuante. */
public final class FileChooserHelper {
    private FileChooserHelper() {}

    /** Intent de seleção de conteúdo (seletor do sistema) de acordo com o pedido do site. */
    public static Intent buildPickerIntent(FileChooserSpec spec) {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(spec.pickerType());
        if (spec.useExtraMimeTypes()) i.putExtra(Intent.EXTRA_MIME_TYPES, spec.mimeTypes);
        if (spec.allowMultiple) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        return i;
    }

    /**
     * Registra o callback e abre a Activity transparente que mostra o seletor.
     * Retorna o id do pedido, ou 0 se não foi possível abrir.
     */
    public static int open(Context ctx, String[] acceptTypes, boolean multiple, boolean capture,
                           ValueCallback<Uri[]> callback, FileChooserBridge.OnDone onDone) {
        FileChooserSpec spec = FileChooserSpec.parse(acceptTypes, multiple, capture);
        int id = FileChooserBridge.register(callback, onDone);
        try {
            Intent i = new Intent(ctx, FileChooserActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION
                    | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            i.putExtra(FileChooserActivity.EXTRA_REQUEST_ID, id);
            i.putExtra(FileChooserActivity.EXTRA_ACCEPT, spec.mimeTypes);
            i.putExtra(FileChooserActivity.EXTRA_MULTIPLE, spec.allowMultiple);
            i.putExtra(FileChooserActivity.EXTRA_CAPTURE, spec.capture);
            ctx.startActivity(i);
            return id;
        } catch (Throwable t) {
            FileChooserBridge.cancel(id);
            return 0;
        }
    }
}
