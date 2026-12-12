package com.liskovsoft.smartyoutubetv2.mobile.ui.base;

import android.app.Activity;
import android.content.res.Configuration;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;

import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * Keeps upstream's Fullscreen mode (bars hidden) in force on phone screens (#47).
 *
 * Upstream hides the status and navigation bars once, from MotherActivity.onResume. On a Redmi 9
 * (MIUI, Android 11) the bars came back over the landscape player and stayed, and the first tap
 * on a newly opened Settings screen did nothing (it only brought the bars back). Nothing hid
 * them again: rotation doesn't recreate the player (configChanges), and closing the notification
 * shade or a dialog returns focus without a resume.
 *
 * So the bars are hidden again on resume, whenever the window gets focus back, and after the
 * player rotates. The swipe-to-peek behaviour is set before hiding (upstream sets it after), so a
 * tap on the screen is never read as "show the bars".
 *
 * Upstream also asks for the cutout area by editing the window attributes in place, which only
 * reaches the window manager when something else updates the window; it is pushed explicitly
 * here so a hidden status bar doesn't leave an empty strip under the notch.
 */
public final class ImmersiveBars {
    private ImmersiveBars() {
    }

    /**
     * Status and navigation bars stay visible on content screens, as in the YouTube app; upstream's
     * Fullscreen mode then only applies to the player.
     * shortcut: below API 30 content screens stay immersive, SystemBarInsets can't pad there (stable insets).
     */
    public static void show(Activity activity) {
        if (activity == null || activity.isFinishing() || Build.VERSION.SDK_INT < 30) {
            return;
        }
        Window window = activity.getWindow();
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        boolean night = (activity.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        // Upstream's translucent flags draw a grey scrim behind the bars; the player theme's
        // windowFullscreen would keep the status bar hidden.
        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
                | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        int background = ContextCompat.getColor(activity, R.color.mobile_background);
        window.setStatusBarColor(background);
        window.setNavigationBarColor(background);
        controller.setAppearanceLightStatusBars(!night);
        controller.setAppearanceLightNavigationBars(!night);
        controller.show(WindowInsetsCompat.Type.systemBars());
    }

    public static void apply(Activity activity) {
        if (!isEnabled(activity)) {
            return;
        }

        // Upstream's own flags (and the legacy sticky-immersive path below API 30).
        Helpers.makeActivityFullscreen2(activity);

        if (Build.VERSION.SDK_INT < 30) {
            return;
        }

        Window window = activity.getWindow();
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        controller.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        controller.hide(WindowInsetsCompat.Type.systemBars());

        // Same condition as upstream's (API 30+ with a cutout).
        if (activity.getDisplay() != null && activity.getDisplay().getCutout() != null) {
            WindowManager.LayoutParams attrs = window.getAttributes();
            attrs.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(attrs);
        }
    }

    /**
     * Like {@link #apply}, for when the system has shown the bars again by itself (#47: on a Redmi
     * with MIUI and a Lenovo the status bar came back after the player rotated from portrait).
     *
     * Android skips a hide that doesn't change what the app asked for, and the app still "asks"
     * for hidden bars, so a plain re-hide does nothing there. On API 30+ the bars that really show
     * are asked for and then hidden again, which is a new request. Below API 30 the system clears
     * our flags when it shows the bars, so {@link #apply} already sends a change.
     */
    public static void reassert(Activity activity) {
        if (!isEnabled(activity)) {
            return;
        }

        apply(activity);

        if (Build.VERSION.SDK_INT < 30) {
            return;
        }

        Window window = activity.getWindow();
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(window.getDecorView());
        if (insets == null) {
            return;
        }

        // Bars peeking after a swipe don't count as visible here, so this doesn't fight a swipe.
        int showing = 0;
        if (insets.isVisible(WindowInsetsCompat.Type.statusBars())) {
            showing |= WindowInsetsCompat.Type.statusBars();
        }
        if (insets.isVisible(WindowInsetsCompat.Type.navigationBars())) {
            showing |= WindowInsetsCompat.Type.navigationBars();
        }
        if (showing == 0) {
            return;
        }

        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(window, window.getDecorView());
        controller.show(showing);
        controller.hide(showing);
    }

    /**
     * Player and the overlays opened over it: bars hide only for the landscape (full-screen)
     * video. Upright they stay, so a single swipe goes Home, as in the YouTube app.
     */
    public static boolean hideOverPlayer(Activity activity) {
        return activity.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    private static boolean isEnabled(Activity activity) {
        return activity != null && !activity.isFinishing()
                && GeneralData.instance(activity).isFullscreenModeEnabled();
    }
}
