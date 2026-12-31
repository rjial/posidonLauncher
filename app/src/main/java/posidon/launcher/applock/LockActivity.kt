package posidon.launcher.applock

import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import posidon.android.conveniencelib.dp
import posidon.launcher.BuildConfig
import posidon.launcher.Global
import posidon.launcher.R
import posidon.launcher.applock.AppLock.Method
import posidon.launcher.drawable.FastColorDrawable
import posidon.launcher.items.App
import posidon.launcher.storage.Settings
import posidon.launcher.tools.theme.applyFontSetting
import kotlin.concurrent.thread
import kotlin.math.ceil

/**
 * Asks for the PIN, pattern or system lock, or for a new PIN or pattern if [EXTRA_SETUP] is set
 */
class LockActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PACKAGE = "package"
        const val EXTRA_SETUP = "setup"
    }

    private val setupMethod by lazy { intent.getStringExtra(EXTRA_SETUP)?.let { Method.valueOf(it) } }
    private val method by lazy { setupMethod ?: AppLock.getMethod(this) }
    private val packageToOpen by lazy { intent.getStringExtra(EXTRA_PACKAGE) }

    private lateinit var message: TextView
    private var input: View? = null
    private var firstEntry: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.init(applicationContext)
        applyFontSetting()
        if (!BuildConfig.DEBUG) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        window.setBackgroundDrawable(FastColorDrawable(Global.getBlackAccent()))
        if (setupMethod != null && !AppLock.canAccessSettings(this)) {
            finish()
            return
        }
        setContentView(createLayout())
        when {
            setupMethod != null -> showPrompt()
            method == Method.NONE -> onSuccess()
            method == Method.SYSTEM -> message.post(::showSystemPrompt)
            else -> {
                showPrompt()
                updateLockout()
                if (AppLock.isFingerprintEnabled(this)) message.post(::showSystemPrompt)
            }
        }
    }

    private fun createLayout() = ScrollView(this).apply {
        isFillViewport = true
        fitsSystemWindows = true
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            val p = dp(24).toInt()
            setPadding(p, p, p, p)
            addView(ImageView(context).apply {
                val app = packageToOpen?.let { App.getFromPackage(it)?.firstOrNull() }
                if (app?.icon != null) setImageDrawable(app.icon!!.constantState?.newDrawable() ?: app.icon)
                else {
                    setImageResource(R.drawable.ic_lock)
                    setColorFilter(0xffffffff.toInt())
                }
            }, LinearLayout.LayoutParams(dp(64).toInt(), dp(64).toInt()))
            message = TextView(context).apply {
                textSize = 18f
                gravity = Gravity.CENTER
                setTextColor(0xffffffff.toInt())
                val v = dp(20).toInt()
                setPadding(0, v, 0, v)
            }
            addView(message, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            input = when (method) {
                Method.PIN -> PinView(context, ::onEntered)
                Method.PATTERN -> PatternView(context, ::onEntered)
                else -> null
            }
            input?.let { addView(it, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)) }
            if (setupMethod == null && (method == Method.SYSTEM || AppLock.isFingerprintEnabled(context))) {
                addView(TextView(context).apply {
                    setText(if (method == Method.SYSTEM) R.string.app_lock_unlock else R.string.app_lock_use_fingerprint)
                    textSize = 16f
                    gravity = Gravity.CENTER
                    setTextColor(Global.getPastelAccent())
                    val v = dp(16).toInt()
                    setPadding(v, v, v, v)
                    setOnClickListener { showSystemPrompt() }
                }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            }
        })
    }

    private fun showPrompt() = message.setText(when {
        firstEntry != null -> if (method == Method.PIN) R.string.app_lock_confirm_pin else R.string.app_lock_confirm_pattern
        setupMethod != null -> if (method == Method.PIN) R.string.app_lock_new_pin else R.string.app_lock_new_pattern
        else -> if (method == Method.PIN) R.string.app_lock_enter_pin else R.string.app_lock_enter_pattern
    })

    private fun clearInput() {
        (input as? PinView)?.clear()
        (input as? PatternView)?.clear()
    }

    private fun onEntered(secret: String) = if (setupMethod != null) onNewSecret(secret) else {
        input?.isEnabled = false
        thread {
            val isCorrect = AppLock.checkSecret(applicationContext, secret)
            runOnUiThread {
                if (isCorrect) onSuccess() else if (!isDestroyed) {
                    clearInput()
                    input?.isEnabled = true
                    message.setText(R.string.app_lock_wrong)
                    updateLockout()
                }
            }
        }
        Unit
    }

    private fun onNewSecret(secret: String) {
        clearInput()
        when (firstEntry) {
            null -> if (secret.length < AppLock.MIN_LENGTH) {
                message.setText(if (method == Method.PIN) R.string.app_lock_pin_too_short else R.string.app_lock_pattern_too_short)
            } else {
                firstEntry = secret
                showPrompt()
            }
            secret -> {
                input?.isEnabled = false
                thread {
                    AppLock.setSecret(applicationContext, method, secret)
                    runOnUiThread {
                        // It was just entered, so don't ask for it again right away
                        AppLock.areSettingsUnlocked = true
                        setResult(RESULT_OK)
                        finish()
                    }
                }
            }
            else -> {
                firstEntry = null
                message.setText(R.string.app_lock_no_match)
            }
        }
    }

    private val lockoutUpdater = Runnable { updateLockout() }
    private fun updateLockout() {
        val time = AppLock.getLockoutTime(this)
        if (time > 0) {
            input?.isEnabled = false
            message.text = getString(R.string.app_lock_wait, ceil(time / 1000f).toInt())
            message.removeCallbacks(lockoutUpdater)
            message.postDelayed(lockoutUpdater, 1000L)
        } else if (input?.isEnabled == false) {
            input?.isEnabled = true
            showPrompt()
        }
    }

    private fun showSystemPrompt() {
        if (method == Method.SYSTEM && !AppLock.isSystemLockAvailable(this)) {
            message.setText(R.string.app_lock_no_system_lock)
            return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (method == Method.SYSTEM) message.text = errString
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.app_lock))
            .setSubtitle(packageToOpen?.let { App.getFromPackage(it)?.firstOrNull()?.label })
            .setConfirmationRequired(false)
        if (method == Method.SYSTEM) info.setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
        else info.setAllowedAuthenticators(BIOMETRIC_WEAK)
            .setNegativeButtonText(getString(if (method == Method.PIN) R.string.app_lock_use_pin else R.string.app_lock_use_pattern))
        prompt.authenticate(info.build())
    }

    private fun onSuccess() {
        if (isFinishing || isDestroyed) return
        if (packageToOpen != null) AppLock.runPendingAction()
        else {
            AppLock.areSettingsUnlocked = true
            setResult(RESULT_OK)
        }
        finish()
    }

    override fun onStop() {
        super.onStop()
        // Before android 11 the system's lock is a separate activity, so this one has to wait for it
        val isShowingSystemLock = method == Method.SYSTEM && Build.VERSION.SDK_INT < Build.VERSION_CODES.R
        if (!isChangingConfigurations && !isShowingSystemLock) finish()
    }
}
