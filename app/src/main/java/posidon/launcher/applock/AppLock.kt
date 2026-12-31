package posidon.launcher.applock

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.os.UserHandle
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Asks for authentication before opening the chosen apps from the launcher.
 *
 * It can't stop apps from being opened in other ways, like from the recents screen.
 *
 * This has its own storage, instead of being in Settings, so that the lock
 * isn't included in settings backups, and can't be removed by restoring one
 */
object AppLock {

    enum class Method { NONE, PIN, PATTERN, SYSTEM }

    const val MIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 12

    private const val MAX_ATTEMPTS = 5
    private const val LOCKOUT_DURATION = 30_000L
    private const val HASH_ITERATIONS = 100_000

    private const val KEY_METHOD = "method"
    private const val KEY_HASH = "hash"
    private const val KEY_SALT = "salt"
    private const val KEY_APPS = "apps"
    private const val KEY_FINGERPRINT = "fingerprint"
    private const val KEY_ATTEMPTS = "attempts"
    private const val KEY_LOCKOUT_END = "lockout_end"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("applock", Context.MODE_PRIVATE)

    fun getMethod(context: Context) = try {
        Method.valueOf(prefs(context).getString(KEY_METHOD, null) ?: "NONE")
    } catch (e: IllegalArgumentException) { Method.NONE }

    fun disable(context: Context) = prefs(context).edit()
        .remove(KEY_METHOD)
        .remove(KEY_HASH)
        .remove(KEY_SALT)
        .remove(KEY_ATTEMPTS)
        .remove(KEY_LOCKOUT_END)
        .apply()

    fun useSystemLock(context: Context) {
        disable(context)
        prefs(context).edit().putString(KEY_METHOD, Method.SYSTEM.name).apply()
    }

    /**
     * Slow, don't call this on the main thread
     */
    fun setSecret(context: Context, method: Method, secret: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs(context).edit()
            .putString(KEY_METHOD, method.name)
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH, Base64.encodeToString(hash(secret, salt), Base64.NO_WRAP))
            .remove(KEY_ATTEMPTS)
            .remove(KEY_LOCKOUT_END)
            .apply()
    }

    /**
     * Slow, don't call this on the main thread
     */
    fun checkSecret(context: Context, secret: String): Boolean {
        val prefs = prefs(context)
        if (getLockoutTime(context) > 0) return false
        val salt = Base64.decode(prefs.getString(KEY_SALT, null) ?: return false, Base64.NO_WRAP)
        val hash = Base64.decode(prefs.getString(KEY_HASH, null) ?: return false, Base64.NO_WRAP)
        // Saved before checking, so that killing the app doesn't give extra attempts
        val attempts = prefs.getInt(KEY_ATTEMPTS, 0) + 1
        prefs.edit().putInt(KEY_ATTEMPTS, attempts).commit()
        if (MessageDigest.isEqual(hash, hash(secret, salt))) {
            prefs.edit().remove(KEY_ATTEMPTS).remove(KEY_LOCKOUT_END).apply()
            return true
        }
        if (attempts >= MAX_ATTEMPTS) prefs.edit()
            .remove(KEY_ATTEMPTS)
            .putLong(KEY_LOCKOUT_END, SystemClock.elapsedRealtime() + LOCKOUT_DURATION)
            .commit()
        return false
    }

    /**
     * Milliseconds left until another attempt is allowed
     */
    fun getLockoutTime(context: Context): Long {
        val now = SystemClock.elapsedRealtime()
        val left = prefs(context).getLong(KEY_LOCKOUT_END, 0L) - now
        if (left > LOCKOUT_DURATION) {
            // The device was restarted, so the clock started from 0 again
            prefs(context).edit().putLong(KEY_LOCKOUT_END, now + LOCKOUT_DURATION).apply()
            return LOCKOUT_DURATION
        }
        return left.coerceAtLeast(0L)
    }

    private fun hash(secret: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, HASH_ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    fun isFingerprintEnabled(context: Context) =
        prefs(context).getBoolean(KEY_FINGERPRINT, false) && isFingerprintAvailable(context)

    fun setFingerprintEnabled(context: Context, isEnabled: Boolean) =
        prefs(context).edit().putBoolean(KEY_FINGERPRINT, isEnabled).apply()

    fun isFingerprintAvailable(context: Context) =
        BiometricManager.from(context).canAuthenticate(BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

    fun isSystemLockAvailable(context: Context) =
        BiometricManager.from(context).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS

    private fun appKey(packageName: String, user: UserHandle) = "$packageName/${user.hashCode()}"

    /**
     * Whether the app was chosen to be locked, even if the lock is currently turned off
     */
    fun isChosen(context: Context, packageName: String, user: UserHandle) =
        prefs(context).getStringSet(KEY_APPS, null)?.contains(appKey(packageName, user)) == true

    fun setChosen(context: Context, packageName: String, user: UserHandle, isChosen: Boolean) {
        // The returned set can't be modified directly
        val apps = HashSet(prefs(context).getStringSet(KEY_APPS, null) ?: emptySet())
        if (isChosen) apps.add(appKey(packageName, user))
        else apps.remove(appKey(packageName, user))
        prefs(context).edit().putStringSet(KEY_APPS, apps).apply()
    }

    fun isLocked(context: Context, packageName: String, user: UserHandle) =
        getMethod(context) != Method.NONE && isChosen(context, packageName, user)

    private var pendingAction: (() -> Unit)? = null

    /**
     * Runs [action] right away if the app isn't locked, otherwise after successful authentication
     */
    fun guard(context: Context, packageName: String, user: UserHandle, action: () -> Unit) {
        if (!isLocked(context, packageName, user)) {
            action()
            return
        }
        pendingAction = action
        context.startActivity(Intent(context, LockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra(LockActivity.EXTRA_PACKAGE, packageName))
    }

    fun runPendingAction() {
        val action = pendingAction
        pendingAction = null
        action?.invoke()
    }

    /**
     * The lock's settings stay unlocked for as long as one of their screens is visible
     */
    var areSettingsUnlocked = false
    private var visibleSettingsScreens = 0

    fun onSettingsScreenStart() { visibleSettingsScreens++ }
    fun onSettingsScreenStop() {
        if (--visibleSettingsScreens == 0) areSettingsUnlocked = false
    }

    fun canAccessSettings(context: Context) = areSettingsUnlocked || getMethod(context) == Method.NONE
}
