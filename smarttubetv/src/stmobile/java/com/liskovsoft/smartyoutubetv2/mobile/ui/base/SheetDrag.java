package com.liskovsoft.smartyoutubetv2.mobile.ui.base;

import android.annotation.SuppressLint;
import android.view.MotionEvent;
import android.view.View;

/**
 * Ziehen nach unten am Griff oder Titel eines Bottom-Sheets: die Karte folgt dem Finger und
 * schließt ab einem Viertel ihrer Höhe, sonst federt sie zurück.
 */
public final class SheetDrag {
    private SheetDrag() {
    }

    /** Ersetzt einen vorhandenen OnTouchListener der Griffe; Klicks ihrer Kind-Views bleiben erhalten. */
    @SuppressLint("ClickableViewAccessibility")
    public static void attach(View card, Runnable dismiss, View... grips) {
        float[] downY = new float[1];
        View.OnTouchListener listener = (v, event) -> {
            float dy = event.getRawY() - downY[0];
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downY[0] = event.getRawY();
                    card.animate().cancel();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    card.setTranslationY(Math.max(0, dy));
                    return true;
                case MotionEvent.ACTION_UP:
                    if (shouldDismiss(dy, card.getHeight())) {
                        card.setTranslationY(0);
                        dismiss.run();
                    } else {
                        card.animate().translationY(0).setDuration(150).start();
                    }
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    card.animate().translationY(0).setDuration(150).start();
                    return true;
                default:
                    return false;
            }
        };
        for (View grip : grips) {
            if (grip != null) grip.setOnTouchListener(listener);
        }
    }

    public static void detach(View... grips) {
        for (View grip : grips) {
            if (grip != null) grip.setOnTouchListener(null);
        }
    }

    static boolean shouldDismiss(float dy, int cardHeight) {
        return cardHeight > 0 && dy > cardHeight / 4f;
    }
}
