package de.ranger.alltube

import android.app.Application
import com.liskovsoft.sharedutils.prefs.GlobalPreferences

class AllTubeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // MediaServiceCore liest Konto und Einstellungen über diesen Singleton
        GlobalPreferences.instance(this)
    }
}
