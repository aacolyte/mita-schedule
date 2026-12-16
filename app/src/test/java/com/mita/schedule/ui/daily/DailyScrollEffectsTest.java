package com.mita.schedule.ui.daily;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DailyScrollEffectsTest {

    private static final int COLLAPSE_PX = 360;
    private static final int SUBTITLE_FADE_PX = 168;

    @Test
    public void progressClampsBetweenRestAndCollapsed() {
        assertEquals(0f, DailyScrollEffects.progressForScroll(0, COLLAPSE_PX), 0f);
        assertEquals(0.5f, DailyScrollEffects.progressForScroll(COLLAPSE_PX / 2, COLLAPSE_PX), 0.0001f);
        assertEquals(1f, DailyScrollEffects.progressForScroll(COLLAPSE_PX, COLLAPSE_PX), 0f);
        assertEquals(1f, DailyScrollEffects.progressForScroll(COLLAPSE_PX * 3, COLLAPSE_PX), 0f);
        assertEquals(0f, DailyScrollEffects.progressForScroll(-50, COLLAPSE_PX), 0f);
    }

    @Test
    public void subtitleUsesShorterFadeDistanceThanOverallCollapse() {
        assertEquals(0.5f, DailyScrollEffects.subtitleProgressForScroll(SUBTITLE_FADE_PX / 2, SUBTITLE_FADE_PX), 0.0001f);
        assertEquals(1f, DailyScrollEffects.subtitleProgressForScroll(SUBTITLE_FADE_PX, SUBTITLE_FADE_PX), 0f);
        assertEquals(1f, DailyScrollEffects.subtitleProgressForScroll(COLLAPSE_PX, SUBTITLE_FADE_PX), 0f);
        assertEquals(0f, DailyScrollEffects.subtitleAlphaForScroll(SUBTITLE_FADE_PX, SUBTITLE_FADE_PX), 0f);
        assertEquals(1f, DailyScrollEffects.subtitleAlphaForScroll(0, SUBTITLE_FADE_PX), 0f);
        assertEquals(0.25f, DailyScrollEffects.subtitleAlphaForScroll(SUBTITLE_FADE_PX * 3 / 4, SUBTITLE_FADE_PX), 0.0001f);
    }

    @Test
    public void titleScaleCompactsSmoothlyToMinFactor() {
        assertEquals(1f, DailyScrollEffects.titleScaleForScroll(0, COLLAPSE_PX), 0f);
        float midpoint = DailyScrollEffects.titleScaleForScroll(COLLAPSE_PX / 2, COLLAPSE_PX);
        float collapsed = DailyScrollEffects.titleScaleForScroll(COLLAPSE_PX, COLLAPSE_PX);
        assertEquals(0.92f, midpoint, 0.0001f);
        assertEquals(0.84f, collapsed, 0.0001f);
        assertTrue(midpoint < 1f && midpoint > collapsed);
        assertEquals(1f, DailyScrollEffects.titleScaleForScroll(-100, COLLAPSE_PX), 0f);
    }

    @Test
    public void titleTranslationStaysPinnedAtRestPosition() {
        assertEquals(0f, DailyScrollEffects.titleTranslationForScroll(0, COLLAPSE_PX), 0f);
        assertEquals(0f, DailyScrollEffects.titleTranslationForScroll(100, COLLAPSE_PX), 0f);
        assertEquals(0f, DailyScrollEffects.titleTranslationForScroll(COLLAPSE_PX * 2, COLLAPSE_PX), 0f);
        assertEquals(0f, DailyScrollEffects.titleTranslationForScroll(-100, COLLAPSE_PX), 0f);
    }

    @Test
    public void subtitleTranslationSlidesUpAndClamps() {
        assertEquals(-0.35f * 50, DailyScrollEffects.subtitleTranslationForScroll(50, SUBTITLE_FADE_PX), 0.0001f);
        assertEquals(-0.35f * SUBTITLE_FADE_PX,
                DailyScrollEffects.subtitleTranslationForScroll(SUBTITLE_FADE_PX, SUBTITLE_FADE_PX), 0.0001f);
        assertEquals(-0.35f * SUBTITLE_FADE_PX,
                DailyScrollEffects.subtitleTranslationForScroll(SUBTITLE_FADE_PX * 5, SUBTITLE_FADE_PX), 0.0001f);
        assertEquals(0f, DailyScrollEffects.subtitleTranslationForScroll(-100, SUBTITLE_FADE_PX), 0f);
        assertEquals(-1f, DailyScrollEffects.subtitleTranslationForScroll(10, 0), 0f);
    }

    @Test
    public void lerpFollowsOverallCollapseProgress() {
        assertEquals(100f, DailyScrollEffects.lerpForScroll(0, COLLAPSE_PX, 100f, 60f), 0.0001f);
        assertEquals(80f, DailyScrollEffects.lerpForScroll(COLLAPSE_PX / 2, COLLAPSE_PX, 100f, 60f), 0.0001f);
        assertEquals(60f, DailyScrollEffects.lerpForScroll(COLLAPSE_PX, COLLAPSE_PX, 100f, 60f), 0.0001f);
        assertEquals(60f, DailyScrollEffects.lerpForScroll(COLLAPSE_PX * 2, COLLAPSE_PX, 100f, 60f), 0.0001f);
    }

    @Test
    public void backgroundOffsetDriftsUpUnclamped() {
        assertEquals(0f, DailyScrollEffects.backgroundOffsetForScroll(0), 0f);
        assertEquals(-30f, DailyScrollEffects.backgroundOffsetForScroll(100), 0.0001f);
        assertEquals(-0.3f * 10_000, DailyScrollEffects.backgroundOffsetForScroll(10_000), 0.0001f);
        assertEquals(0f, DailyScrollEffects.backgroundOffsetForScroll(-500), 0f);
    }

    @Test
    public void nonPositiveDistancesStepDeterministically() {
        assertEquals(1f, DailyScrollEffects.progressForScroll(1, 0), 0f);
        assertEquals(0f, DailyScrollEffects.progressForScroll(0, 0), 0f);
        assertEquals(0f, DailyScrollEffects.subtitleAlphaForScroll(1, 0), 0f);
        assertEquals(DailyScrollEffects.TITLE_MIN_SCALE_FACTOR,
                DailyScrollEffects.titleScaleForScroll(1, 0), 0f);
    }

    @Test
    public void factorsStayWithinRequestedRanges() {
        assertEquals(120f, DailyScrollEffects.COLLAPSE_DISTANCE_DP, 0f);
        assertTrue(DailyScrollEffects.SUBTITLE_FADE_DISTANCE_DP >= 48f
                && DailyScrollEffects.SUBTITLE_FADE_DISTANCE_DP <= 64f);
        assertTrue(DailyScrollEffects.TITLE_MIN_SCALE_FACTOR >= 0.82f
                && DailyScrollEffects.TITLE_MIN_SCALE_FACTOR <= 0.88f);
        assertEquals(0f, DailyScrollEffects.titleTranslationForScroll(500, 100), 0f);
        assertTrue(DailyScrollEffects.BACKGROUND_PARALLAX_FACTOR >= 0.25f
                && DailyScrollEffects.BACKGROUND_PARALLAX_FACTOR <= 0.35f);
    }
}