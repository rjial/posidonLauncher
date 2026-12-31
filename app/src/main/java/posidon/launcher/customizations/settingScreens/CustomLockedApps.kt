package posidon.launcher.customizations.settingScreens

import android.os.Bundle
import android.widget.TextView
import posidon.launcher.R
import posidon.launcher.applock.AppLock
import posidon.launcher.customizations.settingScreens.general.AppTickingActivity
import posidon.launcher.items.App
import posidon.launcher.tools.Sort

class CustomLockedApps : AppTickingActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        findViewById<TextView>(R.id.title).setText(R.string.app_lock_locked_apps)
    }

    override fun getApps(): List<App> {
        val apps = ArrayList<App>()
        // The lock is for the whole package, so there only has to be one entry for each
        for ((packageName, activities) in App) {
            if (packageName != this.packageName) apps.addAll(activities.distinctBy { it.userHandle })
        }
        Sort.labelSort(apps)
        return apps
    }

    override fun isTicked(app: App) = AppLock.isChosen(this, app.packageName, app.userHandle)
    override fun setTicked(app: App, isTicked: Boolean) = AppLock.setChosen(this, app.packageName, app.userHandle, isTicked)

    override fun onStart() {
        super.onStart()
        AppLock.onSettingsScreenStart()
        if (!AppLock.canAccessSettings(this)) finish()
    }

    override fun onStop() {
        AppLock.onSettingsScreenStop()
        super.onStop()
    }
}
