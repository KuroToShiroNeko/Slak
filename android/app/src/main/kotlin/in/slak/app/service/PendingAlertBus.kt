package `in`.slak.app.service

/**
 * Lightweight in-process bus notifying SlakStateHolder when the opt-in
 * SlakNotificationListenerService (play flavor) persists a new parsed UPI alert.
 */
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
