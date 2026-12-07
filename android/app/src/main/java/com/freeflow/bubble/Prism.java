package com.freeflow.bubble;

import android.animation.ValueAnimator;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.os.Build;
import android.view.View;

/**
 * The "hold to unblur" look: a GPU shader (Android 13+) that smears the word through flowing ripples
 * with prism-like colour fringes, swirling as it goes. amount 1 = unreadable, 0 = sharp.
 * Keeps gently flowing while it's on screen.
 */
final class Prism {
    // White only: the word is seen through moving water — slow ripples bend it, a soft blur melts it,
    // and a faint shimmer catches where the ripples crest. As amt → 0 the water calms and the word surfaces.
    private static final String SRC =
            "uniform shader content;\n" +
            "uniform float t;\n" +
            "uniform float amt;\n" +
            "uniform float px;\n" +
            "float wave(float2 p, float t) {\n" +
            "  return sin(p.x * 0.045 / px + t * 1.3) * 0.6 + sin((p.x * 0.6 + p.y) * 0.06 / px - t * 1.7) * 0.4\n" +
            "       + sin((p.y - p.x * 0.4) * 0.03 / px + t * 0.9) * 0.5;\n" +
            "}\n" +
            "half4 main(float2 p) {\n" +
            "  float a = amt * amt * (3.0 - 2.0 * amt);\n" +
            "  float e = 1.5 * px;\n" +
            "  float h = wave(p, t);\n" +
            "  float2 grad = float2(wave(p + float2(e, 0.0), t) - h, wave(p + float2(0.0, e), t) - h) / e;\n" +
            "  float2 bend = grad * 80.0 * px * px * a;\n" +   // refraction through the ripples
            "  float rad = 14.0 * px * a;\n" +                 // soft blur radius
            "  half4 acc = half4(0.0);\n" +
            "  float wsum = 0.0;\n" +
            "  for (int i = 0; i < 12; i++) {\n" +
            "    float fi = float(i);\n" +
            "    float ang = fi * 2.39996 + t * 0.25;\n" +     // golden-angle spiral = smooth, round blur
            "    float r = sqrt((fi + 0.5) / 12.0) * rad;\n" +
            "    float w = 1.0 - (fi / 13.0);\n" +
            "    acc += content.eval(p + bend + float2(cos(ang), sin(ang)) * r) * w;\n" +
            "    wsum += w;\n" +
            "  }\n" +
            "  half4 col = acc / wsum;\n" +
            "  float crest = clamp(h * 0.5 + 0.5, 0.0, 1.0);\n" +
            "  float shimmer = pow(crest, 6.0) * 0.35 * a;\n" +   // light catching the crests, white
            "  return half4(col.rgb + col.a * shimmer, col.a);\n" +
            "}\n";

    static boolean supported() { return Build.VERSION.SDK_INT >= 33; }

    private final View v;
    private final float dp;
    private Object shader;   // RuntimeShader (kept as Object so older phones never load the class)
    private ValueAnimator clock;
    private float amount = 1f, time = 0f;

    Prism(View v) {
        this.v = v;
        dp = v.getResources().getDisplayMetrics().density;
        if (!supported()) return;
        try { shader = new RuntimeShader(SRC); }
        catch (Throwable e) { Diag.error("prism shader", e); return; }   // fall back to the plain blur
        clock = ValueAnimator.ofFloat(0f, 1f);
        clock.setDuration(1000);
        clock.setRepeatCount(ValueAnimator.INFINITE);
        long start = android.os.SystemClock.uptimeMillis();
        clock.addUpdateListener(a -> {
            time = (android.os.SystemClock.uptimeMillis() - start) / 1000f;
            try { apply(); } catch (Throwable e) { Diag.error("prism", e); clock.cancel(); v.setRenderEffect(null); shader = null; }
        });
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View x) { if (amount > 0.001f) clock.start(); }
            @Override public void onViewDetachedFromWindow(View x) { clock.cancel(); }
        });
        apply();
    }

    /** False if the shader couldn't be built on this phone (then use the plain blur). */
    boolean ok() { return shader != null; }

    void amount(float a) {
        amount = Math.max(0f, Math.min(1f, a));
        if (shader == null) return;
        if (amount <= 0.001f) { clock.cancel(); v.setRenderEffect(null); return; }
        if (!clock.isStarted() && v.isAttachedToWindow()) clock.start();
        apply();
    }

    private void apply() {
        if (shader == null || amount <= 0.001f) return;
        RuntimeShader s = (RuntimeShader) shader;
        s.setFloatUniform("t", time);
        s.setFloatUniform("amt", amount);
        s.setFloatUniform("px", dp);
        v.setRenderEffect(RenderEffect.createRuntimeShaderEffect(s, "content"));
    }
}
