package com.freeflow.bubble;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Lays children left to right and wraps onto the next line when a row is full (for chips). */
public class FlowLayout extends ViewGroup {
    private final int gapX, gapY;

    public FlowLayout(Context c, int gapX, int gapY) {
        super(c);
        this.gapX = gapX; this.gapY = gapY;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int max = MeasureSpec.getSize(wSpec) - getPaddingLeft() - getPaddingRight();
        int x = 0, y = 0, rowH = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View ch = getChildAt(i);
            if (ch.getVisibility() == GONE) continue;
            ch.measure(MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            if (x > 0 && x + ch.getMeasuredWidth() > max) { x = 0; y += rowH + gapY; rowH = 0; }
            x += ch.getMeasuredWidth() + gapX;
            rowH = Math.max(rowH, ch.getMeasuredHeight());
        }
        setMeasuredDimension(MeasureSpec.getSize(wSpec), y + rowH + getPaddingTop() + getPaddingBottom());
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int max = r - l - getPaddingLeft() - getPaddingRight();
        int x = 0, y = 0, rowH = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View ch = getChildAt(i);
            if (ch.getVisibility() == GONE) continue;
            if (x > 0 && x + ch.getMeasuredWidth() > max) { x = 0; y += rowH + gapY; rowH = 0; }
            ch.layout(getPaddingLeft() + x, getPaddingTop() + y, getPaddingLeft() + x + ch.getMeasuredWidth(), getPaddingTop() + y + ch.getMeasuredHeight());
            x += ch.getMeasuredWidth() + gapX;
            rowH = Math.max(rowH, ch.getMeasuredHeight());
        }
    }
}
