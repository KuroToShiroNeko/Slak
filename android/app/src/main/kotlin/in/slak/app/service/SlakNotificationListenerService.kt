package `in`.slak.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import `in`.slak.feature.capture.UpiNotificationParser

data class PendingUpiEvent(
    val amountPaise: Long,
    val merchant: String,
    val sourcePackage: String,
    val epochSeconds: Long,
)

object PendingAlertBus {
    @Volatile
    private var listener: ((PendingUpiEvent) -> Unit)? = null

    fun register(handler: (PendingUpiEvent) -> Unit) {
        listener = handler
    }

    fun clear() {
        listener = null
    }

    fun emit(event: PendingUpiEvent) {
        listener?.invoke(event)
    }
}

/**
 * Opt-in on-device UPI notification listener.
 * Strictly ZERO READ_SMS permission and zero raw text persistence/upload.
 */
class SlakNotificationListenerService : NotificationListenerService() {
    private val allowedPackages = setOf(
        "com.google.android.apps.nbu.paisa.user",
        "com.phonepe.app",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "com.dreamplug.androidapp",
    )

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
        PendingAlertBus.emit(
            PendingUpiEvent(
                amountPaise = parsed.amount.value,
                merchant = parsed.merchant,
                sourcePackage = parsed.sourcePackage,
                epochSeconds = sbn.postTime / 1000L,
            )
        )
    }
}
