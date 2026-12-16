package com.mita.schedule.ui.common;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import androidx.annotation.DrawableRes;
import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.mita.schedule.R;

import java.util.Objects;

/**
 * Repeating bitmap wallpaper scaled up from the provided seamless tile.
 *
 * <p>The tile bitmap itself is used unchanged (no doodles are drawn): a
 * {@link BitmapShader} with {@link Shader.TileMode#REPEAT} tiles it, and a
 * shader local matrix scales the tile by {@link #TILE_SCALE} so the motifs
 * render noticeably larger and less dense than the raw 1:1 repeat, while the
 * uniform scale keeps every repeat perfectly seamless. The shader, its
 * matrix and the paint are created once in the constructor; {@link #draw}
 * performs no allocations.</p>
 *
 * <p>The tile resource lives in {@code drawable-nodpi}, so decoding yields the
 * bitmap at its native pixel size on every density and the fixed scale is the
 * only magnification factor. This drawable holds no {@code Context}.</p>
 *
 * <p>Parallax: {@link #setVerticalParallaxOffset(float)} shifts the pattern
 * by translating the existing shader local matrix. Because the shader tiles
 * infinitely with {@link Shader.TileMode#REPEAT}, any offset still covers the
 * full bounds — no blank edges can appear. A solid {@code #18181B} base
 * ({@code @color/bg_primary}) is drawn under the tile so the base colour is
 * exact even if sampling ever exposes a transparent tile pixel.</p>
 */
public final class ScaledTileBackgroundDrawable extends Drawable {

    /** Tile magnification; 1.85x of the native repeat period. */
    static final float TILE_SCALE = 1.85f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final BitmapShader shader;
    private final Matrix matrix = new Matrix();

    public ScaledTileBackgroundDrawable(@NonNull Resources resources,
                                        @DrawableRes int tileResourceId) {
        Objects.requireNonNull(resources, "resources must not be null");
        Bitmap tileBitmap = BitmapFactory.decodeResource(resources, tileResourceId);
        Objects.requireNonNull(tileBitmap, "tile bitmap must not be null");
        shader = new BitmapShader(
                tileBitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        matrix.setScale(TILE_SCALE, TILE_SCALE);
        shader.setLocalMatrix(matrix);
        paint.setShader(shader);
        basePaint.setColor(resources.getColor(R.color.bg_primary, null));
    }

    /**
     * Shifts the tile pattern vertically by {@code offsetPx} (negative
     * values drift the background upward, slower than the foreground list).
     * Reuses the shader's existing matrix — no allocation — and invalidates
     * so the host view redraws. Call from the main thread (scroll and
     * lifecycle callbacks).
     */
    @MainThread
    public void setVerticalParallaxOffset(float offsetPx) {
        matrix.setScale(TILE_SCALE, TILE_SCALE);
        if (offsetPx != 0f) {
            matrix.postTranslate(0f, offsetPx);
        }
        shader.setLocalMatrix(matrix);
        invalidateSelf();
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        canvas.drawRect(getBounds(), basePaint);
        canvas.drawRect(getBounds(), paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        basePaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        basePaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Deprecated
    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
