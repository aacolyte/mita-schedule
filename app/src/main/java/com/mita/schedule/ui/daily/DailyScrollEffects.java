package com.mita.schedule.ui.daily;

/**
 * Pure, allocation-free calculations for the Daily screen's One
 * UI-style collapsing header and doodle-background parallax.
 *
 * <p>Driven by a single clamped vertical scroll offset ({@code >= 0}), the
 * header collapses continuously: the subtitle fades and slides away quickly,
 * the title scales down gently, header spacing contracts, and the doodle
 * background drifts with parallax. No discrete visibility toggles at scroll
 * boundaries, so holding a finger near the top does not flicker.</p>
 *
 * <p>Every method is a primitive {@code float} computation over pixel
 * offsets, so {@code RecyclerView.OnScrollListener.onScrolled} can call
 * them per scroll event without allocating. Negative scroll offsets clamp to
 * the rest position.</p>
 */
public final class DailyScrollEffects {

    /** Scroll distance over which the full header collapse completes, in dp. */
    public static final float COLLAPSE_DISTANCE_DP = 120f;

    /** Scroll distance over which the subtitle fully fades out, in dp. */
    public static final float SUBTITLE_FADE_DISTANCE_DP = 56f;

    /** Collapsed title scale: 1f at rest, this factor when fully collapsed. */
    public static final float TITLE_MIN_SCALE_FACTOR = 0.84f;

    /** Maximum upward subtitle translation as a fraction of the subtitle fade distance. */
    public static final float SUBTITLE_TRANSLATION_FACTOR = 0.35f;

    /** Background drift as a fraction of the cumulative scroll offset. */
    public static final float BACKGROUND_PARALLAX_FACTOR = 0.3f;

    private DailyScrollEffects() {
    }

    /** Overall header collapse progress in {@code [0f, 1f]}. */
    public static float progressForScroll(int scrollPx, int collapseDistancePx) {
        return normalizedProgress(scrollPx, collapseDistancePx);
    }

    /** Subtitle fade/slide progress in {@code [0f, 1f]} over its shorter distance. */
    public static float subtitleProgressForScroll(int scrollPx, int subtitleFadeDistancePx) {
        return normalizedProgress(scrollPx, subtitleFadeDistancePx);
    }

    /** Subtitle alpha: {@code 1f} at rest, {@code 0f} once subtitle progress completes. */
    public static float subtitleAlphaForScroll(int scrollPx, int subtitleFadeDistancePx) {
        return 1f - subtitleProgressForScroll(scrollPx, subtitleFadeDistancePx);
    }

    /**
     * Pinned-title scale: {@code 1f} at rest down to
     * {@link #TITLE_MIN_SCALE_FACTOR} when fully collapsed.
     */
    public static float titleScaleForScroll(int scrollPx, int collapseDistancePx) {
        return 1f - (1f - TITLE_MIN_SCALE_FACTOR) * progressForScroll(scrollPx, collapseDistancePx);
    }

    /**
     * Vertical title translation in px. Kept at rest so the title never drifts
     * upward into the status/safe-area boundary.
     */
    public static float titleTranslationForScroll(int scrollPx, int collapseDistancePx) {
        return 0f;
    }

    /** Upward subtitle translation in px, clamped to its fade distance. */
    public static float subtitleTranslationForScroll(int scrollPx, int subtitleFadeDistancePx) {
        if (subtitleFadeDistancePx <= 0) {
            return scrollPx > 0 ? -1f : 0f;
        }
        return -SUBTITLE_TRANSLATION_FACTOR * clampScroll(scrollPx, subtitleFadeDistancePx);
    }

    /**
     * Vertical background offset in px: {@code -0.3 * cumulativeScroll}.
     * Deliberately unclamped - the repeating shader tiles infinitely, so a
     * large offset can never expose blank edges.
     */
    public static float backgroundOffsetForScroll(int scrollPx) {
        return -BACKGROUND_PARALLAX_FACTOR * Math.max(0, scrollPx);
    }

    /**
     * Linear interpolation between expanded and collapsed values driven by the
     * overall collapse progress.
     */
    public static float lerpForScroll(int scrollPx, int collapseDistancePx,
                                      float expandedValue, float collapsedValue) {
        float progress = progressForScroll(scrollPx, collapseDistancePx);
        return expandedValue + (collapsedValue - expandedValue) * progress;
    }

    private static float normalizedProgress(int scrollPx, int distancePx) {
        int clampedScroll = clampScroll(scrollPx, distancePx);
        if (distancePx <= 0) {
            return clampedScroll == 0 ? 0f : 1f;
        }
        return (float) clampedScroll / (float) distancePx;
    }

    private static int clampScroll(int scrollPx, int distancePx) {
        int clamped = Math.max(0, scrollPx);
        if (distancePx > 0) {
            clamped = Math.min(clamped, distancePx);
        }
        return clamped;
    }
}