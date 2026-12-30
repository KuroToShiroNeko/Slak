package `in`.slak.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import `in`.slak.app.data.PendingUpiAlertRecord
import `in`.slak.app.data.SlakDatabase
import `in`.slak.feature.capture.UpiNotificationParser
import java.util.UUID
import java.util.concurrent.Executors

object PendingAlertBus {
    @Volatile
    private var listener: (() -> Unit)? = null

    fun register(handler: () -> Unit) {
        listener = handler
    }

    fun clear() {
        listener = null
    }

    fun notifyNewAlert() {
        listener?.invoke()
    }
}

/**
 * Opt-in on-device UPI notification listener.
 * - Strictly ZERO READ_SMS permission.
 * - Strictly ZERO raw notification text persistence or upload.
 * - Durably queues parsed (amount, merchant, package, epochSeconds) into local SQLite
 *   on a background single-thread executor so alerts survive app kills.
 */
class SlakNotificationListenerService : NotificationListenerService() {
    private val allowedPackages = setOf(
        "com.google.android.apps.nbu.paisa.user",
        "com.phonepe.app",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "com.dreamplug.androidapp",
    )

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var db: SlakDatabase? = null

    override fun onCreate() {
        super.onCreate()
        db = SlakDatabase(applicationContext)
    }

    override fun onDestroy() {
        ioExecutor.shutdown()
        db?.close()
        db = null
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        if (pkg !in allowedPackages) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val combined = "$title $body".trim()
        if (combined.isEmpty()) return

        val parsed = UpiNotificationParser.parse(combined, pkg) ?: return
        val record = PendingUpiAlertRecord(
            id = "upi_${UUID.randomUUID()}",
            amountPaise = parsed.amount.value,
            merchant = parsed.merchant,
            sourcePackage = parsed.sourcePackage,
            epochSeconds = (sbn.postTime / 1000L).coerceAtLeast(1L),
        )

        val database = db ?: return
        ioExecutor.execute {
            runCatching {
                database.insertPendingAlert(record)
                PendingAlertBus.notifyNewAlert()
            }
        }
    }
}
