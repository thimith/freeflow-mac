package com.freeflow.bubble;

import android.content.Context;
import android.graphics.Typeface;
import android.widget.TextView;

/** The app's two fonts: Fraunces for titles and big words, Nunito for everything else (both SIL OFL, in assets/fonts). */
final class Fonts {
    private static Typeface body, bodyBold, title;

    private static Typeface make(Context c, String file, String axes) {
        try {
            return new Typeface.Builder(c.getAssets(), "fonts/" + file).setFontVariationSettings(axes).build();
        } catch (Throwable e) { return null; }
    }

    private static void load(Context c) {
        if (body != null) return;
        Context a = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        body = make(a, "Nunito.ttf", "'wght' 500");
        bodyBold = make(a, "Nunito.ttf", "'wght' 800");
        title = make(a, "Fraunces.ttf", "'wght' 700, 'opsz' 72, 'SOFT' 50");
        if (body == null) body = Typeface.DEFAULT;
        if (bodyBold == null) bodyBold = Typeface.DEFAULT_BOLD;
        if (title == null) title = bodyBold;
    }

    /** Big + bold → Fraunces; bold → Nunito ExtraBold; otherwise Nunito. */
    static void apply(TextView t, float sizeSp, boolean bold) {
        load(t.getContext());
        t.setTypeface(bold && sizeSp >= 20 ? title : bold ? bodyBold : body);
    }

    static Typeface title(Context c) { load(c); return title; }
    static Typeface body(Context c, boolean bold) { load(c); return bold ? bodyBold : body; }
}
