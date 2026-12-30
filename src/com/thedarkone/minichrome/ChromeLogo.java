package com.thedarkone.minichrome;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Desenho do logo estilo Chrome (vermelho/amarelo/verde + centro azul), usado na bolinha, abas, título e ícone. */
public final class ChromeLogo {
    public static final int RED = 0xFFEA4335;
    public static final int YELLOW = 0xFFFBBC05;
    public static final int GREEN = 0xFF34A853;
    public static final int BLUE = 0xFF4285F4;

    private ChromeLogo() {}

    /** Desenha o logo centrado em (cx, cy) com raio r. */
    public static void draw(Canvas cv, float cx, float cy, float r, Paint p) {
        if (r <= 0.5f) return;
        int save = cv.save();
        Path clip = new Path();
        clip.addCircle(cx, cy, r, Path.Direction.CW);
        cv.clipPath(clip);

        p.setStyle(Paint.Style.FILL);
        p.setColor(RED);
        cv.drawArc(cx - r, cy - r, cx + r, cy + r, 210f, 120f, true, p);
        p.setColor(GREEN);
        cv.drawArc(cx - r, cy - r, cx + r, cy + r, 330f, 120f, true, p);
        p.setColor(YELLOW);
        cv.drawArc(cx - r, cy - r, cx + r, cy + r, 90f, 120f, true, p);

        p.setColor(Color.WHITE);
        cv.drawCircle(cx, cy, r * 0.47f, p);
        p.setColor(BLUE);
        cv.drawCircle(cx, cy, r * 0.37f, p);
        cv.restore();
    }
}
