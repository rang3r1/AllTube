package com.liskovsoft.smartyoutubetv2.mobile.ui.playback;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Wischrichtung im Hochkant-Streifen: hoch = Vollbild, runter = PIP. */
public class StripSwipeTest {
    @Test
    public void clearVerticalSwipesAreRecognised() {
        assertEquals(-1, MobilePlaybackFragment.stripSwipeDirection(10, -100, 48));
        assertEquals(1, MobilePlaybackFragment.stripSwipeDirection(-10, 100, 48));
    }

    @Test
    public void shortOrSidewaysSwipesAreIgnored() {
        assertEquals(0, MobilePlaybackFragment.stripSwipeDirection(0, 40, 48));
        assertEquals(0, MobilePlaybackFragment.stripSwipeDirection(60, 100, 48));
    }
}
