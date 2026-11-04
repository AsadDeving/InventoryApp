package uz.ttpu.inventar.android.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import io.github.aakira.napier.Napier
import org.koin.android.ext.android.inject
import uz.ttpu.inventar.android.BuildConfig
import uz.ttpu.inventar.android.MainActivity
import uz.ttpu.inventar.android.R
import uz.ttpu.inventar.domain.push.PushEvent
import uz.ttpu.inventar.domain.push.PushRouter
import uz.ttpu.inventar.domain.push.PushTokenSync

/**
 * K3.6 FCM setup. The Firebase app is built from BuildConfig values instead of google-services.json,
 * so the repo holds no Firebase config and a build without it simply has no push (D79).
 */
object PushSetup {
    const val CHANNEL_DEFAULT = "inventar.default"

    /** FT-13.8 / FT-13.4: these can't be switched off by the user (TZ §5.13), so they get their own channel. */
    const val CHANNEL_CRITICAL = "inventar.critical"

    val enabled: Boolean get() = BuildConfig.FIREBASE_APP_ID.isNotBlank()

    fun init(context: Context, sync: PushTokenSync) {
        createChannels(context)
        if (!enabled) {
            Napier.i("Push disabled: no Firebase config in this build", tag = "Push")
            return
        }
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                    .setApiKey(BuildConfig.FIREBASE_API_KEY)
                    .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                    .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                    .build(),
            )
        }
        FirebaseMessaging.getInstance().token.addOnSuccessListener(sync::onNewToken)
    }

    private fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_DEFAULT, context.getString(R.string.push_channel_default), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CHANNEL_CRITICAL, context.getString(R.string.push_channel_critical), NotificationManager.IMPORTANCE_HIGH))
    }

    /** Notification extras → the String map [PushRouter] understands. */
    fun dataOf(extras: Bundle?): Map<String, String> =
        extras?.keySet()?.mapNotNull { k -> extras.getString(k)?.let { k to it } }?.toMap().orEmpty()
}

/** Receives tokens and data messages; shows a notification whose tap opens the routed screen. */
class InventarMessagingService : FirebaseMessagingService() {
    private val sync: PushTokenSync by inject()

    override fun onNewToken(token: String) = sync.onNewToken(token)

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val parsed = PushRouter.parse(data) ?: return
        val critical = parsed.event == PushEvent.ITEM_SEARCHING || parsed.event == PushEvent.RETURN_OVERDUE
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data.forEach { (k, v) -> putExtra(k, v) }
        }
        val pending = PendingIntent.getActivity(this, data.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(this, if (critical) PushSetup.CHANNEL_CRITICAL else PushSetup.CHANNEL_DEFAULT)
            .setSmallIcon(R.drawable.ic_tab_tasks)
            .setContentTitle(parsed.title ?: message.notification?.title ?: getString(R.string.app_name))
            .setContentText(parsed.body ?: message.notification?.body)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        // Without POST_NOTIFICATIONS (Android 13+) the system drops it; the Tasks tab still shows everything.
        if (NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            @Suppress("MissingPermission")
            NotificationManagerCompat.from(this).notify(data.hashCode(), notification)
        }
    }
}
