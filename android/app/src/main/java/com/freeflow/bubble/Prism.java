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
    private static final String SRC =
            "uniform shader content;\n" +
            "uniform float t;\n" +
            "uniform float amt;\n" +
            "uniform float px;\n" +   // 1 dp in pixels
            "half4 main(float2 p) {\n" +
            "  float a = amt * amt * (3.0 - 2.0 * amt);\n" +   // smoothstep: clears gently at the end
            "  float wx = sin(p.y * 0.07 / px + t * 2.6) + 0.6 * sin(p.y * 0.023 / px - t * 1.5 + p.x * 0.015 / px);\n" +
            "  float wy = cos(p.x * 0.05 / px + t * 2.1) + 0.6 * sin(p.x * 0.019 / px + t * 1.2);\n" +
            "  float2 flow = float2(wx, wy) * 7.0 * px * a;\n" +
            "  float ang = t * 0.9 + p.x * 0.006 / px;\n" +
            "  float2 split = float2(cos(ang), sin(ang)) * 6.0 * px * a;\n" +
            "  half r = 0.0; half g = 0.0; half b = 0.0; half al = 0.0;\n" +
            "  for (int i = 0; i < 8; i++) {\n" +
            "    float fi = float(i);\n" +
            "    float s = fi * 0.785 + t * 1.3;\n" +
            "    float2 o = float2(cos(s), sin(s)) * (16.0 * px * a) * (fi / 8.0);\n" +
            "    half4 cr = content.eval(p + flow + o + split);\n" +
            "    half4 cg = content.eval(p + flow + o);\n" +
            "    half4 cb = content.eval(p + flow + o - split);\n" +
            "    r += cr.r; g += cg.g; b += cb.b; al += max(cr.a, max(cg.a, cb.a));\n" +
            "  }\n" +
            "  return half4(r / 8.0, g / 8.0, b / 8.0, al / 8.0);\n" +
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
