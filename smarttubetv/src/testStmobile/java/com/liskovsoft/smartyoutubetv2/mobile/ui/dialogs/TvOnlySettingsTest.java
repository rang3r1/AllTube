package com.liskovsoft.smartyoutubetv2.mobile.ui.dialogs;

import static org.junit.Assert.assertEquals;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** TV-Kategorien fallen weg, der Rest bleibt in Reihenfolge. */
public class TvOnlySettingsTest {
    @Test
    public void stripsOnlyHiddenTitles() {
        List<OptionCategory> in = Arrays.asList(
                OptionCategory.radioList("Speed", new ArrayList<>()),
                OptionCategory.radioList("OK button", new ArrayList<>()),
                OptionCategory.radioList("Zoom", new ArrayList<>()));

        List<OptionCategory> out = TvOnlySettings.strip(in, Arrays.asList("OK button", "Pixel ratio"));

        assertEquals(2, out.size());
        assertEquals("Speed", out.get(0).title);
        assertEquals("Zoom", out.get(1).title);
    }
}
