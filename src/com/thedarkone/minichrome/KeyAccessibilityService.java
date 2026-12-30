package com.thedarkone.minichrome;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Context;
import android.content.Intent;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * Serviço de acessibilidade opcional: captura o botão START do controle mesmo quando a janela
 * do Mini Chrome está minimizada (ou fechada) e alterna entre janela aberta e minimizada.
 * Não lê conteúdo de tela nem de outros apps.
 */
public class KeyAccessibilityService extends AccessibilityService {

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        try {
            AccessibilityServiceInfo info = getServiceInfo();
            if (info == null) info = new AccessibilityServiceInfo();
            info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
            setServiceInfo(info);
        } catch (Throwable ignored) {}
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { /* não usa eventos */ }

    @Override public void onInterrupt() { }

    @Override protected boolean onKeyEvent(KeyEvent event) {
        if (event == null) return false;
        int code = event.getKeyCode();
        if (code == KeyEvent.KEYCODE_BUTTON_START) {
            if (isStartKey(event)) handleStart();
            return true;
        }
        // demais botões do controle: só quando a janela do Mini Chrome está aberta (o app de baixo não perde os botões)
        if (isGamepadButton(event) && OverlayService.running && OverlayService.browserOpen && !OverlayService.browserMinimized) {
            return OverlayService.onGamepadKeyFromAccessibility(code, event.getAction(), event.getEventTime());
        }
        return false;
    }

    /** true para botões do controle que a janela do Mini Chrome usa (A/B/X/Y, SELECT, L1/R1, D-pad, PAGE_UP/DOWN). */
    public static boolean isGamepadButton(KeyEvent event) {
        if (event == null) return false;
        int code = event.getKeyCode();
        if (!BrowserWindow.isGamepadKey(code)) return false;
        int src = event.getSource();
        if ((src & (InputDevice.SOURCE_GAMEPAD | InputDevice.SOURCE_JOYSTICK)) != 0) return true;
        // botões que só existem em controle (mesmo que o aparelho não informe a origem)
        return code == KeyEvent.KEYCODE_BUTTON_A || code == KeyEvent.KEYCODE_BUTTON_B
                || code == KeyEvent.KEYCODE_BUTTON_X || code == KeyEvent.KEYCODE_BUTTON_Y
                || code == KeyEvent.KEYCODE_BUTTON_SELECT || code == KeyEvent.KEYCODE_BUTTON_L1
                || code == KeyEvent.KEYCODE_BUTTON_R1;
    }

    /** true para o pressionar inicial do botão START do controle. */
    public static boolean isStartKey(KeyEvent event) {
        return event != null
                && event.getKeyCode() == KeyEvent.KEYCODE_BUTTON_START
                && event.getAction() == KeyEvent.ACTION_DOWN
                && event.getRepeatCount() == 0;
    }

    private void handleStart() {
        try {
            if (!android.provider.Settings.canDrawOverlays(this)) return;
            Intent i = new Intent(this, OverlayService.class);
            if (OverlayService.running) {
                i.setAction(OverlayService.ACTION_TOGGLE_BROWSER);
                startService(i);
            } else {
                i.setAction(OverlayService.ACTION_OPEN_BROWSER);
                startForegroundService(i);
            }
        } catch (Throwable ignored) {}
    }

    /** true se o serviço de acessibilidade do Mini Chrome está ligado nas configurações do Android. */
    public static boolean isEnabled(Context c) {
        try {
            String enabled = android.provider.Settings.Secure.getString(
                    c.getContentResolver(), android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (enabled == null) return false;
            String pkg = c.getPackageName();
            String full = pkg + "/" + KeyAccessibilityService.class.getName();
            String shortId = pkg + "/." + KeyAccessibilityService.class.getSimpleName();
            for (String s : enabled.split(":")) {
                String t = s.trim();
                if (t.equalsIgnoreCase(full) || t.equalsIgnoreCase(shortId)) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }
}
