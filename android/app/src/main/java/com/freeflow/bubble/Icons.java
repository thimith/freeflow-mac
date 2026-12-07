package com.freeflow.bubble;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.TextView;

/** Material Symbols (Rounded) icons, tinted to fit the theme — used instead of emojis everywhere in the app's own UI. */
final class Icons {
    private Icons() { }

    static Drawable get(Context c, int res, int sizeDp, int color) {
        Drawable d = c.getDrawable(res).mutate();
        int px = Math.round(sizeDp * c.getResources().getDisplayMetrics().density);
        d.setBounds(0, 0, px, px);
        d.setTint(color);
        return d;
    }

    static ImageView view(Context c, int res, int sizeDp, int color) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(color));
        v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int px = Math.round(sizeDp * c.getResources().getDisplayMetrics().density);
        v.setMinimumWidth(px);
        v.setMinimumHeight(px);
        v.setAdjustViewBounds(true);
        return v;
    }

    /** Icon before the text of a button / label. */
    static void lead(TextView t, int res, int sizeDp) {
        Drawable d = get(t.getContext(), res, sizeDp, t.getCurrentTextColor());
        t.setCompoundDrawablesRelative(d, null, null, null);
        t.setCompoundDrawablePadding(Math.round(8 * t.getContext().getResources().getDisplayMetrics().density));
        t.setGravity(t.getGravity() | Gravity.CENTER_VERTICAL);
    }

    /** Turn a small text button into an icon-only button (keeps its size, click and colour). */
    static void only(TextView t, int res, int sizeDp) {
        t.setText("");
        Drawable d = get(t.getContext(), res, sizeDp, t.getCurrentTextColor());
        t.setCompoundDrawablesRelative(d, null, null, null);
        t.setCompoundDrawablePadding(0);
        t.setGravity(Gravity.CENTER);
    }

    /** Icon after the text (e.g. Next →). */
    static void trail(TextView t, int res, int sizeDp) {
        Drawable d = get(t.getContext(), res, sizeDp, t.getCurrentTextColor());
        t.setCompoundDrawablesRelative(null, null, d, null);
        t.setCompoundDrawablePadding(Math.round(6 * t.getContext().getResources().getDisplayMetrics().density));
        t.setGravity(t.getGravity() | Gravity.CENTER_VERTICAL);
    }

    /** The smart bubble's face for each mode: globe · smile · sparkles. */
    static int face(String mode) {
        // thin (light-weight) globe, smile and sparkles
        return "translate".equals(mode) ? R.drawable.ic_mode_translate : "general".equals(mode) ? R.drawable.ic_mode_general : R.drawable.ic_mode_lean;
    }
}
