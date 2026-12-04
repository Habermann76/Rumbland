package com.rumbland;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

/** Gemeinsame TV-UI-Helfer: Rumble-Grün + sichtbarer Fokus-Rahmen. */
public class Brand {

    // Rumble-Brand-Grün
    public static final int GREEN = Color.rgb(125, 203, 66);
    public static final int BG = Color.rgb(18, 18, 22);
    public static final int CELL = Color.rgb(30, 30, 38);
    public static final int CELL_HI = Color.rgb(40, 46, 38);
    public static final int INPUT = Color.rgb(35, 35, 45);
    public static final int ACCENT = GREEN;

    /** GradientDrawable fuer Zell-Hintergrund (Fokus = gruener Rahmen). */
    public static android.graphics.drawable.GradientDrawable cellBg(boolean focused) {
        android.graphics.drawable.GradientDrawable gd =
                new android.graphics.drawable.GradientDrawable();
        gd.setCornerRadius(12f);
        gd.setColor(focused ? CELL_HI : CELL);
        if (focused) gd.setStroke(4, GREEN);
        return gd;
    }

    /** Sichtbarer Fokus: gruener Rahmen + heller Hintergrund. */
    public static void focusable(final View cell) {
        cell.setFocusable(true);
        cell.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean f) {
                GradientDrawable gd = new GradientDrawable();
                gd.setCornerRadius(12f);
                gd.setColor(f ? CELL_HI : CELL);
                if (f) gd.setStroke(4, GREEN);
                v.setBackground(gd);
            }
        });
    }
}
