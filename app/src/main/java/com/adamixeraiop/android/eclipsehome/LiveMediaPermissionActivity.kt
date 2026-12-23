package com.adamixeraiop.android.eclipsehome

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.adamixeraiop.android.eclipsehome.core.EclipseLiveCoordinator
import com.adamixeraiop.android.eclipsehome.core.EclipseLiveScreenService
import com.adamixeraiop.android.eclipsehome.core.LiveOverlayMode
import com.adamixeraiop.android.eclipsehome.core.configureAppCheck
import kotlin.math.max

/**
 * Transparent trampoline Activity used by the cross-app AI Live overlay when
 * runtime Camera, Microphone, Android Photo Picker, or MediaProjection Screen Share
 * consent is needed.
 *
 * Automatically hides floating overlay windows while Android system dialogs are open
 * so Android 12-16 tapjacking protection never blocks taps on "Start now" or "Allow".
 */
class LiveMediaPermissionActivity : ComponentActivity() {

    private var requestedAction: String = ACTION_REQUEST_SCREEN_SHARE

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        EclipseLiveCoordinator.setCameraEnabled(granted)
        if (!granted) {
            EclipseLiveCoordinator.setStatusBanner("Camera permission is required for live video.")
        }
        finishWithoutAnim()
    }

    private val micLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            EclipseLiveCoordinator.setMicMuted(false)
            EclipseLiveCoordinator.setLivePaused(false)
        } else {
            EclipseLiveCoordinator.setMicMuted(true)
            EclipseLiveCoordinator.setStatusBanner("Microphone permission is required for live voice.")
        }
        finishWithoutAnim()
    }

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bitmap = decodeDownscaledBitmap(uri, maxDimensionPx = 1024)
            if (bitmap != null) {
                EclipseLiveCoordinator.setAttachedPhoto(bitmap)
            } else {
                EclipseLiveCoordinator.setStatusBanner("Could not read selected photo.")
            }
        }
        finishWithoutAnim()
    }

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            EclipseLiveScreenService.start(this, res.resultCode, res.data!!)
            EclipseLiveCoordinator.setStatusBanner("Screen sharing live")
            val showMode = intent?.getStringExtra(EXTRA_POST_SHARE_MODE)
            if (showMode == LiveOverlayMode.REDUCED_ORB.name && EclipseLiveCoordinator.canDrawOverlays(this)) {
                EclipseLiveCoordinator.collapseToReducedOrb(this)
            } else {
                EclipseLiveCoordinator.showFullOverlay(this)
            }
        } else {
            EclipseLiveCoordinator.setStatusBanner("Screen sharing canceled.")
        }
        finishWithoutAnim()
    }

    private val notifThenProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        launchScreenCapturePrompt()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        // Hide floating overlay windows before launching any system dialog so taps are never blocked
        EclipseLiveCoordinator.setTemporarilyHiddenForDialog(true)
        requestedAction = intent?.getStringExtra(EXTRA_ACTION) ?: ACTION_REQUEST_SCREEN_SHARE

        when (requestedAction) {
            ACTION_REQUEST_CAMERA -> {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    EclipseLiveCoordinator.setCameraEnabled(true)
                    finishWithoutAnim()
                } else {
                    cameraLauncher.launch(Manifest.permission.CAMERA)
                }
            }

            ACTION_REQUEST_MIC -> {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    EclipseLiveCoordinator.setMicMuted(false)
                    EclipseLiveCoordinator.setLivePaused(false)
                    finishWithoutAnim()
                } else {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }

            ACTION_PICK_PHOTO -> {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }

            ACTION_REQUEST_SCREEN_SHARE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notifThenProjectionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    launchScreenCapturePrompt()
                }
            }

            else -> finishWithoutAnim()
        }
    }

    override fun onDestroy() {
        EclipseLiveCoordinator.setTemporarilyHiddenForDialog(false)
        super.onDestroy()
    }

    private fun launchScreenCapturePrompt() {
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(mgr.createScreenCaptureIntent())
    }

    private fun decodeDownscaledBitmap(uri: Uri, maxDimensionPx: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val srcMax = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (srcMax / (sampleSize * 2) >= maxDimensionPx) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val longest = max(decoded.width, decoded.height)
            if (longest <= maxDimensionPx) {
                decoded
            } else {
                val scale = maxDimensionPx.toFloat() / longest.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== decoded) decoded.recycle()
                scaled
            }
        }.getOrNull()
    }

    private fun finishWithoutAnim() {
        EclipseLiveCoordinator.setTemporarilyHiddenForDialog(false)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    companion object {
        const val EXTRA_ACTION = "extra_live_perm_action"
        const val EXTRA_POST_SHARE_MODE = "extra_post_share_mode"
        const val ACTION_REQUEST_CAMERA = "camera"
        const val ACTION_REQUEST_MIC = "mic"
        const val ACTION_PICK_PHOTO = "pick_photo"
        const val ACTION_REQUEST_SCREEN_SHARE = "screen_share"

        fun launch(
            context: Context,
            action: String,
            postShareMode: LiveOverlayMode? = null
        ) {
            val intent = Intent(context, LiveMediaPermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(EXTRA_ACTION, action)
                if (postShareMode != null) {
                    putExtra(EXTRA_POST_SHARE_MODE, postShareMode.name)
                }
            }
            context.startActivity(intent)
        }
    }
}
