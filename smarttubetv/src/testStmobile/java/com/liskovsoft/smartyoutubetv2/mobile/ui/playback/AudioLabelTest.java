package com.liskovsoft.smartyoutubetv2.mobile.ui.playback;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Locale;

/** Tonspur-Namen: Sprachcode und YouTube-Spurart werden lesbar. */
public class AudioLabelTest {
    private static String label(String raw) {
        return ModernPlayerChrome.audioLabel(raw, Locale.GERMAN, "Original", "synchronisiert", "automatisch synchronisiert");
    }

    @Test
    public void knownLanguageAndKind() {
        assertEquals("Deutsch (automatisch synchronisiert)", label("de-de (dubbed-auto)"));
        assertEquals("Englisch (Original)", label("en-us (original)"));
        assertEquals("Französisch", label("fr"));
    }

    @Test
    public void unknownPartsStay() {
        assertEquals("xx-yy (weird)", label("xx-yy (weird)"));
    }
}
