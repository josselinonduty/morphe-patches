package fr.josselinonduty.snapchat;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.widget.TextView;

final class Style {
    private Style() {}

    static final int YELLOW = 0xFFFFFC00;
    static final int BLUE = 0xFF0EADFF;

    // Avenir Next font resources of 14.33.1.0 (names are obfuscated).
    static final int BOLD = 0x7f090001;
    static final int DEMI = 0x7f090002;
    static final int MEDIUM = 0x7f090003;
    static final int REGULAR = 0x7f090004;

    static void font(TextView view, int id) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                view.setTypeface(view.getResources().getFont(id));
                return;
            } catch (RuntimeException missing) {
                // Another Snapchat build: fall back to the system font.
            }
        }
        view.setTypeface(id <= DEMI ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }

    static GradientDrawable pill(int color, float radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        return shape;
    }

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
