package com.example.screenrecorder

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.provider.DocumentsContract
import android.app.Activity
import android.os.*
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.*

class RecordingService : Service() {
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var recorder: MediaRecorder? = null
    private var outputFd: android.os.ParcelFileDescriptor? = null
    private var paused = false
    private var recordingStarted = false
    private var outputUri: Uri? = null
    private var startupFailed = false
    private var startupStage = "starting"
    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        when (intent?.action) {
            ACTION_PAUSE -> if (!paused && recordingStarted) {
                try {
                    recorder?.pause()
                    paused = true
                    update("Paused")
                } catch (error: Exception) {
                    android.util.Log.e("RecordingService", "Unable to pause recording", error)
                    update("Pause failed")
                }
            }
            ACTION_RESUME -> if (paused) {
                try {
                    recorder?.resume()
                    paused = false
                    update("Recording")
                } catch (error: Exception) {
                    android.util.Log.e("RecordingService", "Unable to resume recording", error)
                    update("Resume failed")
                }
            }
            ACTION_STOP -> stopSelf()
            else -> if (projection == null) startCapture(intent)
        }
        return START_NOT_STICKY
    }

    private fun startCapture(intent: Intent?) {
        try {
            val input = intent ?: error("Missing service intent")
            val data = if (Build.VERSION.SDK_INT >= 33) {
                input.getParcelableExtra(EXTRA_DATA, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                input.getParcelableExtra<Intent>(EXTRA_DATA)
            } ?: error("Missing MediaProjection result data")
            val tree = input.getStringExtra(EXTRA_TREE)
                ?: error("Missing save-folder URI")
            val result = input.getIntExtra(EXTRA_RESULT, Activity.RESULT_OK)
            val audioMode = input.getStringExtra(EXTRA_SOUND) ?: "No sound"
            val foregroundType = if (Build.VERSION.SDK_INT >= 29 &&
                (audioMode == "Microphone" || audioMode == "Device sound + microphone")) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else if (Build.VERSION.SDK_INT >= 29) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else 0
            startupStage = "starting foreground service"
            startForeground(NOTIFICATION_ID, notification("Starting"), foregroundType)
            startupStage = "creating MediaProjection"
            val projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = projectionManager.getMediaProjection(result, data)
                ?: error("MediaProjection was not granted")
            projection!!.registerCallback(projectionCallback, Handler(Looper.getMainLooper()))
            startupStage = "calculating output size"
            val dm = resources.displayMetrics
            val target = input.getStringExtra(EXTRA_WIDTH) ?: "720p"
            val targetHeight = when (target) { "480p" -> 480; "1080p" -> 1080; else -> 720 }
            val scale = targetHeight.toFloat() / dm.heightPixels.toFloat()
            val width = ((dm.widthPixels * scale).toInt() / 2) * 2
            val height = (targetHeight / 2) * 2
            val density = dm.densityDpi
            startupStage = "creating output file"
            val uri = createVideoUri(Uri.parse(tree))
                ?: error("Could not create a video in the selected folder")
            outputUri = uri
            startupStage = "configuring MediaRecorder"
            recorder = MediaRecorder().apply {
                val audioMode = input.getStringExtra(EXTRA_SOUND) ?: "No sound"
                if (audioMode == "Microphone" || audioMode == "Device sound + microphone") {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                }
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                if (audioMode == "Microphone") setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setVideoEncodingBitRate(input.getIntExtra(EXTRA_BITRATE, 8_000_000))
                setVideoFrameRate(input.getIntExtra(EXTRA_FPS, 30))
                setVideoSize(width, height)
                outputFd = contentResolver.openFileDescriptor(uri, "w")
                setOutputFile(outputFd!!.fileDescriptor)
                prepare()
            }
            startupStage = "creating virtual display"
            display = projection!!.createVirtualDisplay("ScreenRecorder", width, height, density, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, recorder!!.surface, null, null)
                ?: error("Could not create virtual display")
            startupStage = "starting MediaRecorder"
            recorder!!.start()
            recordingStarted = true
            startupStage = "recording"
            update("Recording")
        } catch (error: Exception) {
            android.util.Log.e("RecordingService", "Unable to start recording", error)
            startupFailed = true
            outputFd?.close()
            outputFd = null
            outputUri?.let { uri ->
                try { DocumentsContract.deleteDocument(contentResolver, uri) } catch (_: Exception) { }
            }
            outputUri = null
            getSystemService(NotificationManager::class.java).notify(
                NOTIFICATION_ID,
                failureNotification("Recording failed during $startupStage: ${error.javaClass.simpleName}")
            )
            // Detach the notification so the user can see the failure after the
            // service exits. STOP_FOREGROUND_REMOVE would hide the only clue.
            if (Build.VERSION.SDK_INT >= 24) {
                stopForeground(STOP_FOREGROUND_DETACH)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(false)
            }
            stopSelf()
        }
    }

    private fun createVideoUri(tree: Uri): Uri? = try {
        val name = "ScreenRecord_" + SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date()) + ".mp4"
        DocumentsContract.createDocument(contentResolver, tree, "video/mp4", name)
    } catch (_: Exception) { null }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, "Screen recording", NotificationManager.IMPORTANCE_LOW))
    }
    private fun update(text: String) { getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(text)) }
    private fun failureNotification(text: String): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Screen Recorder")
            .setContentText(text)
            .setAutoCancel(true)
            .build()

    private fun notification(text: String): Notification {
        val toggle = PendingIntent.getService(this, 1, Intent(this, RecordingService::class.java).setAction(if (paused) ACTION_RESUME else ACTION_PAUSE), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 2, Intent(this, RecordingService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.ic_menu_camera).setContentTitle("Screen Recorder").setContentText(text).setOngoing(true).addAction(0, if (paused) "Play" else "Pause", toggle).addAction(0, "Stop", stop).build()
    }
    override fun onDestroy() {
        if (recordingStarted && !startupFailed) {
            try { recorder?.stop() } catch (error: Exception) {
                android.util.Log.e("RecordingService", "Unable to finalize recording", error)
            }
        }
        recorder?.reset(); recorder?.release(); display?.release()
        projection?.unregisterCallback(projectionCallback)
        projection?.stop()
        recorder = null; display = null; projection = null
        outputFd?.close(); outputFd = null
        outputUri = null
        recordingStarted = false
        paused = false
        if (!startupFailed) stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
    companion object {
        const val CHANNEL = "screen_recording"; const val NOTIFICATION_ID = 101
        const val ACTION_PAUSE = "com.example.screenrecorder.PAUSE"; const val ACTION_RESUME = "com.example.screenrecorder.RESUME"; const val ACTION_STOP = "com.example.screenrecorder.STOP"
        const val EXTRA_DATA = "projection_data"; const val EXTRA_RESULT = "projection_result"; const val EXTRA_TREE = "tree_uri"; const val EXTRA_BITRATE = "bitrate"; const val EXTRA_FPS = "fps"; const val EXTRA_WIDTH = "resolution"; const val EXTRA_ORIENTATION = "orientation"; const val EXTRA_SOUND = "sound"; const val EXTRA_LOCK_END = "lock_end"
    }
}
