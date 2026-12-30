package com.thedarkone.minichrome;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Confirmação "Você quer mesmo fechar?" mostrada por cima da janela/barrinha, no idioma escolhido.
 * Toque fora do cartão, botão Cancelar ou Voltar cancelam; Fechar confirma.
 */
public class ConfirmDialog extends FrameLayout {
    public interface Listener {
        void onCancel();
        void onConfirm();
    }

    private final float density;
    private final Listener listener;
    private LinearLayout card;
    private TextView titleView, cancelView, confirmView;

    public ConfirmDialog(Context c, Listener l) {
        super(c);
        this.listener = l;
        this.density = c.getResources().getDisplayMetrics().density;
        setBackgroundColor(0x99000000);
        setClickable(true);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { cancel(); }
        });
        build();
    }

    private int dp(float v) { return Math.round(v * density); }

    private void build() {
        card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(BrowserWindow.C_FRAME);
        bg.setCornerRadius(dp(16));
        bg.setStroke(Math.max(1, dp(1)), BrowserWindow.C_LINE);
        card.setBackground(bg);
        card.setPadding(dp(20), dp(20), dp(20), dp(16));
        card.setClickable(true);

        titleView = new TextView(getContext());
        titleView.setText(L.s("Você quer mesmo fechar?"));
        titleView.setTextColor(BrowserWindow.C_TEXT);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setGravity(Gravity.CENTER);
        titleView.setIncludeFontPadding(false);
        card.addView(titleView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(18);
        card.addView(row, rlp);

        cancelView = new TextView(getContext());
        cancelView.setText(L.s("Cancelar"));
        cancelView.setTextColor(BrowserWindow.C_TEXT);
        cancelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        cancelView.setTypeface(Typeface.DEFAULT_BOLD);
        cancelView.setGravity(Gravity.CENTER);
        cancelView.setPadding(dp(14), dp(11), dp(14), dp(11));
        cancelView.setBackground(round(10, BrowserWindow.C_TOOLBAR));
        cancelView.setClickable(true);
        cancelView.setFocusable(true);
        cancelView.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { cancel(); }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        clp.rightMargin = dp(8);
        row.addView(cancelView, clp);

        confirmView = new TextView(getContext());
        confirmView.setText(L.s("Fechar"));
        confirmView.setTextColor(0xFFFFFFFF);
        confirmView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        confirmView.setTypeface(Typeface.DEFAULT_BOLD);
        confirmView.setGravity(Gravity.CENTER);
        confirmView.setPadding(dp(14), dp(11), dp(14), dp(11));
        confirmView.setBackground(round(10, BrowserWindow.C_CLOSE));
        confirmView.setClickable(true);
        confirmView.setFocusable(true);
        confirmView.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { confirm(); }
        });
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        flp.leftMargin = dp(8);
        row.addView(confirmView, flp);

        FrameLayout.LayoutParams clpCard = new FrameLayout.LayoutParams(
                Math.min(dp(330), getResources().getDisplayMetrics().widthPixels - dp(40)),
                FrameLayout.LayoutParams.WRAP_CONTENT);
        clpCard.gravity = Gravity.CENTER;
        addView(card, clpCard);
    }

    private GradientDrawable round(float radiusDp, int fill) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private void cancel() {
        if (listener != null) listener.onCancel();
    }

    private void confirm() {
        if (listener != null) listener.onConfirm();
    }

    public String titleText() { return titleView.getText().toString(); }
    public String cancelText() { return cancelView.getText().toString(); }
    public String confirmText() { return confirmView.getText().toString(); }
    public View cancelButton() { return cancelView; }
    public View confirmButton() { return confirmView; }

    /** Animação de entrada (o serviço chama depois de adicionar à tela). */
    public void animateIn() {
        card.setScaleX(0.9f);
        card.setScaleY(0.9f);
        card.setAlpha(0f);
        setAlpha(0f);
        animate().alpha(1f).setDuration(140).start();
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).start();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event != null && event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP) cancel();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
}
