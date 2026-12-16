package com.mita.schedule.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;

public class RoundedListFrameLayout extends ViewGroup {

    private static final float DEFAULT_CORNER_RADIUS_DP = 16f;
    private float cornerRadiusPx;

    public RoundedListFrameLayout(Context context) {
        super(context);
        cornerRadiusPx = DEFAULT_CORNER_RADIUS_DP;
    }

    public RoundedListFrameLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        cornerRadiusPx = DEFAULT_CORNER_RADIUS_DP;
    }

    public RoundedListFrameLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        cornerRadiusPx = DEFAULT_CORNER_RADIUS_DP;
    }

    public void setCornerRadius(float cornerRadiusDP) {
        cornerRadiusPx = cornerRadiusDP;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        final int count = getChildCount();
        for (int i = 0; i < count; i++) {
            final View child = getChildAt(i);
            if (child.getVisibility() != GONE) {
                child.measure(
                        MeasureSpec.makeMeasureSpec(getMeasuredWidth(), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));
            }
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        final int count = getChildCount();
        for (int i = 0; i < count; i++) {
            final View child = getChildAt(i);
            if (child.getVisibility() != GONE) {
                child.layout(l, t, r, b);
            }
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            super.dispatchDraw(canvas);
            return;
        }

        float radius = cornerRadiusPx;
        if (radius <= 0) {
            radius = dpToPx(DEFAULT_CORNER_RADIUS_DP);
        }

        RectF rectF = new RectF(0f, 0f, width, height);
        Path path = new Path();
        path.addRoundRect(rectF, radius, radius, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(path);
        super.dispatchDraw(canvas);
        canvas.restore();
    }

    private float dpToPx(float dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics()));
    }
}