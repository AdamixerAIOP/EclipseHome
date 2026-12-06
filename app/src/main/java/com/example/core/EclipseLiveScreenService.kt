package com.example.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Android 14+ compliant foreground service (mediaProjection) for Eclipse AI Live screen sharing.
 */
class EclipseLiveScreenService : Service() {

    private var mediaProjection: MediaProjection? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopProjectionAndSelf()
            return START_NOT_STICKY
        }

        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        @Suppress("DEPRECATION")
        val dataIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_DATA_INTENT, Intent::class.java)
        } else {
            intent?.getParcelableExtra(EXTRA_DATA_INTENT)
        }

        if (resultCode != Int.MIN_VALUE && dataIntent != null) {
            try {
                val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                mediaProjection?.stop()
                mediaProjection = mgr.getMediaProjection(resultCode, dataIntent)?.also { projection ->
                    projection.registerCallback(object : MediaProjection.Callback() {
                        override fun onStop() {
                            activeProjection = null
                            _isScreenShareActive.value = false
                        }
                    }, Handler(Looper.getMainLooper()))
                    activeProjection = projection
                    _isScreenShareActive.value = true
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed starting MediaProjection", e)
                stopProjectionAndSelf()
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        activeProjection = null
        _isScreenShareActive.value = false
        mediaProjection?.stop()
        mediaProjection = null
        super.onDestroy()
    }

    private fun stopProjectionAndSelf() {
        activeProjection = null
        _isScreenShareActive.value = false
        mediaProjection?.stop()
        mediaProjection = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Eclipse AI Live Screen Share",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active while sharing your screen with Eclipse AI Live"
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Eclipse AI Live")
            .setContentText("Screen share active for Uranium visual analysis")
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val TAG = "EclipseLiveScreenSvc"
        private const val CHANNEL_ID = "eclipse_live_screen"
        private const val NOTIFICATION_ID = 4409
        const val ACTION_START = "com.example.action.START_LIVE_SCREEN"
        const val ACTION_STOP = "com.example.action.STOP_LIVE_SCREEN"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_DATA_INTENT = "extra_data_intent"

        @Volatile
        private var activeProjection: MediaProjection? = null

        private val _isScreenShareActive = MutableStateFlow(false)
        val isScreenShareActive: StateFlow<Boolean> = _isScreenShareActive.asStateFlow()

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, EclipseLiveScreenService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA_INTENT, data)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, EclipseLiveScreenService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        suspend fun captureCurrentFrame(context: Context): Bitmap? = withContext(Dispatchers.Main) {
            val projection = activeProjection ?: return@withContext null
            val metrics = context.resources.displayMetrics
            val width = (metrics.widthPixels / 2).coerceIn(360, 720)
            val height = (metrics.heightPixels / 2).coerceIn(640, 1280)
            val density = metrics.densityDpi.coerceAtLeast(160)

            var reader: ImageReader? = null
            var display: VirtualDisplay? = null
            try {
                reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
                val deferred = CompletableDeferred<Bitmap?>()
                reader.setOnImageAvailableListener({ r ->
                    if (deferred.isCompleted) return@setOnImageAvailableListener
                    val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                    try {
                        val plane = image.planes.firstOrNull()
                        if (plane == null) {
                            deferred.complete(null)
                        } else {
                            val pixelStride = plane.pixelStride
                            val rowStride = plane.rowStride
                            val rowPadding = rowStride - pixelStride * width
                            val rawBitmap = Bitmap.createBitmap(
                                width + rowPadding / pixelStride,
                                height,
                                Bitmap.Config.ARGB_8888
                            )
                            rawBitmap.copyPixelsFromBuffer(plane.buffer)
                            val cropped = Bitmap.createBitmap(rawBitmap, 0, 0, width, height)
                            if (rawBitmap !== cropped) rawBitmap.recycle()
                            deferred.complete(cropped)
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed decoding projected frame", e)
                        deferred.complete(null)
                    } finally {
                        image.close()
                    }
                }, Handler(Looper.getMainLooper()))

                display = projection.createVirtualDisplay(
                    "EclipseLiveCapture",
                    width,
                    height,
                    density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    reader.surface,
                    null,
                    null
                )
                withTimeoutOrNull(2500L) { deferred.await() }
            } catch (e: Exception) {
                Log.w(TAG, "Screen frame capture failed", e)
                null
            } finally {
                display?.release()
                reader?.close()
            }
        }
    }
}
