package com.thedarkone.minichrome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * Ponteiro de mouse desenhado em código, movido pelo analógico do controle.
 * Não intercepta toques (os cliques são enviados pela janela do navegador).
 */
public class MouseCursorView extends View {
    public static final float HOTSPOT_DP = 2.5f;
    private final float density;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();

    public MouseCursorView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        setClickable(false);
        setFocusable(false);
        setFocusableInTouchMode(false);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFFFFFFFF);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(0xFF101114);
        stroke.setStrokeWidth(Math.max(1f, 1.6f * density));
        stroke.setStrokeJoin(Paint.Join.ROUND);
        buildArrow();
    }

    private void buildArrow() {
        float d = density;
        arrow.reset();
        arrow.moveTo(2.5f * d, 2.5f * d);
        arrow.lineTo(2.5f * d, 22f * d);
        arrow.lineTo(7.8f * d, 17f * d);
        arrow.lineTo(11.2f * d, 24.8f * d);
        arrow.lineTo(14.6f * d, 23.2f * d);
        arrow.lineTo(11.2f * d, 15.6f * d);
        arrow.lineTo(18.2f * d, 15.6f * d);
        arrow.close();
    }

    @Override protected void onDraw(Canvas cv) {
        // sombra suave
        cv.save();
        cv.translate(1.2f * density, 1.6f * density);
        Paint shadow = new Paint(fill);
        shadow.setColor(0x55000000);
        cv.drawPath(arrow, shadow);
        cv.restore();
        cv.drawPath(arrow, fill);
        cv.drawPath(arrow, stroke);
    }
}
