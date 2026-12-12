package com.liskovsoft.smartyoutubetv2.mobile.ui.dialogs;

import android.content.Context;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Upstream settings categories that only make sense on a TV (D-pad OK key, a TV panel's pixel
 * ratio). Dropped from the phone's settings screens and from the settings search, by title, so
 * common/ stays untouched.
 */
public final class TvOnlySettings {
    private static final int[] TITLES = {
            R.string.player_ok_button_behavior,
            R.string.player_pixel_ratio,
    };

    private TvOnlySettings() {
    }

    public static List<OptionCategory> strip(Context context, List<OptionCategory> categories) {
        if (context == null || categories == null) {
            return categories;
        }
        List<String> hidden = new ArrayList<>();
        for (int id : TITLES) {
            hidden.add(context.getString(id));
        }
        return strip(categories, hidden);
    }

    static List<OptionCategory> strip(List<OptionCategory> categories, List<String> hiddenTitles) {
        List<OptionCategory> result = new ArrayList<>(categories.size());
        for (OptionCategory category : categories) {
            if (category == null || category.title == null || !hiddenTitles.contains(category.title.toString())) {
                result.add(category);
            }
        }
        return result;
    }
}
