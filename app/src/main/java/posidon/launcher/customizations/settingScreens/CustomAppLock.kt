package posidon.launcher.customizations.settingScreens

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.TextViewCompat
import posidon.launcher.Global
import posidon.launcher.R
import posidon.launcher.applock.AppLock
import posidon.launcher.applock.AppLock.Method
import posidon.launcher.applock.LockActivity
import posidon.launcher.drawable.FastColorDrawable
import posidon.launcher.tools.Tools
import posidon.launcher.tools.theme.applyFontSetting
import posidon.launcher.view.Spinner
import posidon.launcher.view.Switch

class CustomAppLock : AppCompatActivity() {

    private val methodSpinner by lazy { findViewById<Spinner>(R.id.lockMethod) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyFontSetting()
        setContentView(R.layout.custom_app_lock)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) window.setDecorFitsSystemWindows(false)
        else window.setFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        findViewById<View>(R.id.settings).setPadding(0, 0, 0, Tools.navbarHeight)
        window.setBackgroundDrawable(FastColorDrawable(Global.getBlackAccent()))

        val tint = ColorStateList.valueOf(Global.getPastelAccent())
        TextViewCompat.setCompoundDrawableTintList(findViewById(R.id.lockMethodLabel), tint)
        TextViewCompat.setCompoundDrawableTintList(findViewById(R.id.fingerprintLabel), tint)

        methodSpinner.data = resources.getStringArray(R.array.appLockMethods)
        methodSpinner.setSelectionChangedListener { onMethodSelected(Method.entries[it.selectionI]) }
        findViewById<Switch>(R.id.fingerprintSwitch).setOnCheckedChangeListener { _, isChecked ->
            AppLock.setFingerprintEnabled(this, isChecked)
        }
    }

    private fun onMethodSelected(method: Method) {
        when (method) {
            Method.NONE -> AppLock.disable(this)
            Method.SYSTEM -> if (AppLock.isSystemLockAvailable(this)) AppLock.useSystemLock(this)
                else Toast.makeText(this, R.string.app_lock_no_system_lock, Toast.LENGTH_LONG).show()
            // Only gets changed after the new PIN or pattern is confirmed
            else -> setup(method)
        }
        Global.customized = true
        update()
    }

    private fun setup(method: Method) = startActivityForResult(
        Intent(this, LockActivity::class.java).putExtra(LockActivity.EXTRA_SETUP, method.name), REQUEST_SETUP)

    private fun update() {
        val method = AppLock.getMethod(this)
        val hasSecret = method == Method.PIN || method == Method.PATTERN
        methodSpinner.selectionI = method.ordinal
        findViewById<View>(R.id.changeSecret).visibility = if (hasSecret) View.VISIBLE else View.GONE
        findViewById<View>(R.id.fingerprintSetting).visibility =
            if (hasSecret && AppLock.isFingerprintAvailable(this)) View.VISIBLE else View.GONE
        findViewById<Switch>(R.id.fingerprintSwitch).isChecked = AppLock.isFingerprintEnabled(this)
        findViewById<View>(R.id.settingsContent).visibility = View.VISIBLE
    }

    fun changeSecret(v: View) = setup(AppLock.getMethod(this))
    fun chooseApps(v: View) = startActivity(Intent(this, CustomLockedApps::class.java))

    override fun onStart() {
        super.onStart()
        AppLock.onSettingsScreenStart()
    }

    override fun onResume() {
        super.onResume()
        if (AppLock.canAccessSettings(this)) update()
        else {
            findViewById<View>(R.id.settingsContent).visibility = View.INVISIBLE
            startActivityForResult(Intent(this, LockActivity::class.java), REQUEST_UNLOCK)
        }
    }

    override fun onStop() {
        AppLock.onSettingsScreenStop()
        super.onStop()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_UNLOCK && resultCode != RESULT_OK) finish()
    }

    companion object {
        private const val REQUEST_UNLOCK = 1
        private const val REQUEST_SETUP = 2
    }
}
