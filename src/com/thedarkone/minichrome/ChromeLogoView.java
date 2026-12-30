package com.thedarkone.minichrome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** View que desenha o logo estilo Chrome. */
public class ChromeLogoView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ChromeLogoView(Context c) { super(c); }

    @Override protected void onDraw(Canvas cv) {
        float r = Math.min(getWidth(), getHeight()) / 2f;
        ChromeLogo.draw(cv, getWidth() / 2f, getHeight() / 2f, r, paint);
    }
}
