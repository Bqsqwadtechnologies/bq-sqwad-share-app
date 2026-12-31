package com.bqsqwad.share.transfer

import android.app.NotificationChannel
import android.app.PendingIntent
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.bqsqwad.share.R
import com.bqsqwad.share.MainActivity

class TransferService : Service() {
    private var transferWakeLock: PowerManager.WakeLock? = null

    private fun setTransferWakeLock(keepAwake: Boolean) {
        if (keepAwake) {
            val lock = transferWakeLock ?: getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:FileTransfer")
                .also { transferWakeLock = it }
            if (!lock.isHeld) lock.acquire(10 * 60 * 60 * 1000L)
        } else {
            transferWakeLock?.let { lock ->
                if (lock.isHeld) lock.release()
            }
            transferWakeLock = null
        }
    }

    override fun onDestroy() {
        setTransferWakeLock(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.channel_status), NotificationManager.IMPORTANCE_LOW))
            manager.createNotificationChannel(NotificationChannel(TIPS, getString(R.string.channel_tips), NotificationManager.IMPORTANCE_DEFAULT))
        }
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: getString(R.string.app_name)
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: getString(R.string.notif_done)
        val max = intent?.getIntExtra(EXTRA_MAX, 0) ?: 0
        val progress = intent?.getIntExtra(EXTRA_PROGRESS, 0) ?: 0
        val complete = intent?.getBooleanExtra(EXTRA_COMPLETE, false) ?: false
        val keepAwake = intent?.getBooleanExtra(EXTRA_KEEP_AWAKE, false) ?: false
        val builder = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setColor(Color.rgb(10, 77, 255))
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    42,
                    openTransfersIntent(this),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(!complete)
            .setProgress(max, progress.coerceIn(0, max.coerceAtLeast(0)), max <= 0)
        val largeIcon = runCatching {
            val options = BitmapFactory.Options().apply { inSampleSize = 4 }
            BitmapFactory.decodeResource(resources, R.drawable.brand_logo, options)
        }.getOrNull()
        if (largeIcon != null) builder.setLargeIcon(largeIcon)
        if (complete) builder.setProgress(0, 0, false)
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                androidx.core.app.ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    builder.build(),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
                )
            } else {
                startForeground(NOTIFICATION_ID, builder.build())
            }
        }.onFailure {
            android.util.Log.w("TransferService", "startForeground refused", it)
        }.isSuccess
        if (!started) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (complete) {
            setTransferWakeLock(false)
            val showCompletion = intent?.getBooleanExtra(EXTRA_SHOW_COMPLETE, true) ?: true
            stopForeground(if (showCompletion) STOP_FOREGROUND_DETACH else STOP_FOREGROUND_REMOVE)
            stopSelf(startId)
        }
        setTransferWakeLock(keepAwake && !complete)
        return START_NOT_STICKY
        } catch (failure: Throwable) {
            setTransferWakeLock(false)
            android.util.Log.w("TransferService", "Could not update transfer notification", failure)
            stopSelf(startId)
            return START_NOT_STICKY
        }
    }

    companion object {
        const val CHANNEL = "transfers"
        const val DONE_CHANNEL = "transfer_results"
        const val EXTRA_OPEN = "open_route"
        const val OPEN_TRANSFERS = "transfers"
        /** Set when the user taps a transfer notification; the app shell opens the Transfers tab. */
        val openRequests = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
        private val resultIds = java.util.concurrent.atomic.AtomicInteger(1000)

        fun openTransfersIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_OPEN, OPEN_TRANSFERS)

        /**
         * Posts the finished/stopped result as its own notification on an audible channel,
         * so it is not hidden by the silent progress channel and survives the service stopping.
         */
        private fun postResult(context: Context, success: Boolean, text: String) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= 26) {
                manager.createNotificationChannel(
                    NotificationChannel(DONE_CHANNEL, context.getString(R.string.channel_results), NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = context.getString(R.string.channel_results_desc)
                    },
                )
            }
            val open = PendingIntent.getActivity(
                context, 43, openTransfersIntent(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val largeIcon = runCatching {
                BitmapFactory.decodeResource(context.resources, R.drawable.brand_logo, BitmapFactory.Options().apply { inSampleSize = 2 })
            }.getOrNull()
            val title = context.getString(if (success) R.string.notif_result_done else R.string.notif_result_stopped)
            val n = NotificationCompat.Builder(context, DONE_CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_notify)
                .setColor(Color.rgb(31, 79, 255))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setCategory(if (success) NotificationCompat.CATEGORY_STATUS else NotificationCompat.CATEGORY_ERROR)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(open)
                .addAction(0, context.getString(R.string.notif_open_transfers), open)
                .apply { if (largeIcon != null) setLargeIcon(largeIcon) }
                .build()
            runCatching { manager.notify(resultIds.incrementAndGet(), n) }
        }

        const val TIPS = "tips"
        private const val NOTIFICATION_ID = 42
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_TEXT = "text"
        private const val EXTRA_MAX = "max"
        private const val EXTRA_PROGRESS = "progress"
        private const val EXTRA_COMPLETE = "complete"
        private const val EXTRA_SHOW_COMPLETE = "show_complete"
        private const val EXTRA_KEEP_AWAKE = "keep_awake"

        fun update(
            context: Context,
            text: String,
            transferred: Long,
            total: Long,
            complete: Boolean = false,
            showCompletionNotification: Boolean = true,
            keepAwake: Boolean = false,
            success: Boolean = true,
        ) {
            if (complete) {
                // Finishing never needs a foreground-service start (Android may refuse one from
                // the background). Stop the progress service and post the result directly.
                runCatching { context.stopService(Intent(context, TransferService::class.java)) }
                runCatching { context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID) }
                if (showCompletionNotification) runCatching { postResult(context, success, text) }
                return
            }
            val safeTotal = total.coerceAtLeast(0L)
            val max = if (safeTotal > Int.MAX_VALUE) 1000 else safeTotal.toInt()
            val progress = if (safeTotal <= 0L) 0 else if (safeTotal > Int.MAX_VALUE) {
                ((transferred.coerceAtLeast(0L).toDouble() / safeTotal) * 1000).toInt()
            } else transferred.coerceIn(0L, safeTotal).toInt()
            val intent = Intent(context, TransferService::class.java)
                .putExtra(EXTRA_TITLE, context.getString(R.string.app_name))
                .putExtra(EXTRA_TEXT, text)
                .putExtra(EXTRA_MAX, max)
                .putExtra(EXTRA_PROGRESS, progress)
                .putExtra(EXTRA_COMPLETE, complete)
                .putExtra(EXTRA_SHOW_COMPLETE, showCompletionNotification)
                .putExtra(EXTRA_KEEP_AWAKE, keepAwake)
            // Android 12+ may reject a foreground-service start when the app is no longer
            // eligible to start one from the background. Never let that platform exception
            // terminate the app while a transfer is finishing in the background.
            runCatching {
                if (Build.VERSION.SDK_INT >= 26) ContextCompat.startForegroundService(context, intent)
                else context.startService(intent)
            }
        }
    }
}
