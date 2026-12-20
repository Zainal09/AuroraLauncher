package id.aurora.launcher

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import id.aurora.launcher.logic.Badges
import id.aurora.launcher.logic.NotifInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Jumlah notifikasi per paket, dibaca UI untuk menggambar badge. */
object BadgeStore {
    private val _counts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val counts: StateFlow<Map<String, Int>> = _counts

    fun set(map: Map<String, Int>) {
        _counts.value = map
    }
}

fun isNotificationAccessGranted(ctx: Context): Boolean =
    NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

/** Aktif setelah pengguna memberi "Akses notifikasi" di pengaturan sistem. */
class AuroraNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() = refresh()

    override fun onListenerDisconnected() = BadgeStore.set(emptyMap())

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        val list = try {
            activeNotifications?.toList().orEmpty()
        } catch (e: SecurityException) {
            emptyList()
        }
        BadgeStore.set(
            Badges.count(
                list.map {
                    NotifInfo(
                        pkg = it.packageName,
                        ongoing = it.isOngoing,
                        groupSummary = (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0,
                    )
                },
            ),
        )
    }
}
