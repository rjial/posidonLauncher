package posidon.launcher.feed.notifications

import android.app.Notification
import android.app.PendingIntent
import android.graphics.drawable.Drawable
import android.os.UserHandle
import posidon.launcher.applock.AppLock
import posidon.launcher.tools.Tools
import posidon.launcher.tools.sendAllowingActivityStart

class NotificationItem(
    val title: CharSequence?,
    val text: CharSequence?,
    val source: CharSequence,
    val isSummary: Boolean,
    val bigPic: Drawable?,
    val icon: Drawable?,
    val actions: Array<Notification.Action>?,
    private val contentIntent: PendingIntent?,
    val key: String,
    val progress: Int,
    val max: Int,
    val autoCancel: Boolean,
    val postTime: Long,
    private val packageName: String,
    private val user: UserHandle,
) {
    fun open() = AppLock.guard(Tools.appContext!!, packageName, user) {
        try {
            contentIntent?.sendAllowingActivityStart()
            if (autoCancel) cancel()
        }
        catch (e: Exception) {
            cancel()
            e.printStackTrace()
        }
    }

    fun cancel() {
        NotificationService.instance.cancelNotification(key)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as NotificationItem
        if (title != other.title) return false
        if (isSummary != other.isSummary) return false
        if (key != other.key) return false
        return true
    }

    override fun hashCode(): Int {
        var result = title?.hashCode() ?: 0
        result = 31 * result + isSummary.hashCode()
        result = 31 * result + (actions?.contentHashCode() ?: 0)
        result = 31 * result + (contentIntent?.hashCode() ?: 0)
        result = 31 * result + key.hashCode()
        result = 31 * result + progress.toInt()
        return result
    }
}