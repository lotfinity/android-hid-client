package me.arianb.usb_hid_client.background

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect
import me.arianb.usb_hid_client.MainActivity
import me.arianb.usb_hid_client.hid_utils.BluetoothHidController

object HidRuntime {
    @Volatile private var instance: BluetoothHidController? = null
    @Synchronized fun controller(context: Context): BluetoothHidController =
        instance ?: BluetoothHidController(context.applicationContext).also { instance = it }
}

class HidConnectionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val controller by lazy { HidRuntime.controller(this) }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Bluetooth HID connection", NotificationManager.IMPORTANCE_LOW))
        startForeground(ID, notification("Starting Bluetooth HID"))
        running = true
        scope.launch { controller.state.collect { state ->
            getSystemService(NotificationManager::class.java).notify(ID, notification(state.message))
        } }
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) stopSelf() else controller.start()
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        running = false
        scope.cancel()
        if (controller.isRegistrationRequested()) controller.stop(false)
        super.onDestroy()
    }
    private fun notification(message: String): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        val stop = PendingIntent.getService(this, 1, Intent(this, HidConnectionService::class.java).setAction(STOP), flags)
        return NotificationCompat.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("c2q Bluetooth HID").setContentText(message).setContentIntent(open)
            .setOngoing(true).setOnlyAlertOnce(true).addAction(0, "Stop", stop).build()
    }
    companion object {
        private const val CHANNEL = "bluetooth_hid"
        private const val ID = 41
        private const val STOP = "stop_hid"
        @Volatile var running = false
            private set
        fun ensureRunning(context: Context) = ContextCompat.startForegroundService(context, Intent(context, HidConnectionService::class.java))
        fun stop(context: Context) { context.stopService(Intent(context, HidConnectionService::class.java)) }
    }
}
