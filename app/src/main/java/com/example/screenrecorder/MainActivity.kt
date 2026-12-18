package com.example.screenrecorder

import android.os.Bundle
import android.os.Build
import android.os.Parcelable
import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import android.net.Uri
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class RecordingConfig(
    val resolution: String, val bitrate: Int, val fps: Int,
    val orientation: String, val sound: String, val area: String,
    val fixed: Boolean, val lockEnd: Boolean, val touches: Boolean
)

class MainActivity : ComponentActivity() {
    private var treeUri: Uri? = null
    private var pendingConfig: RecordingConfig? = null

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) {
            pendingConfig = null
            return@registerForActivityResult
        }
        treeUri = uri
        getPreferences(MODE_PRIVATE).edit().putString(PREF_TREE_URI, uri.toString()).apply()
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            Toast.makeText(this, "Could not keep access to this folder", Toast.LENGTH_SHORT).show()
        }
        pendingConfig?.let { launchProjection(it) }
    }

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingConfig?.let { launchProjection(it) }
        else Toast.makeText(this, "Notifications are required to control recording", Toast.LENGTH_SHORT).show()
    }

    private val audioPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingConfig?.let { launchProjection(it) }
        else {
            pendingConfig = null
            Toast.makeText(this, "Microphone permission denied", Toast.LENGTH_SHORT).show()
        }
    }
    private val projectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = treeUri
        val config = pendingConfig
        pendingConfig = null
        if (result.resultCode == Activity.RESULT_OK && uri != null && config != null) {
            val service = Intent(this, RecordingService::class.java).apply {
                putExtra(RecordingService.EXTRA_RESULT, result.resultCode); putExtra(RecordingService.EXTRA_DATA, result.data)
                putExtra(RecordingService.EXTRA_TREE, uri.toString()); putExtra(RecordingService.EXTRA_WIDTH, config.resolution)
                putExtra(RecordingService.EXTRA_BITRATE, config.bitrate); putExtra(RecordingService.EXTRA_FPS, config.fps)
                putExtra(RecordingService.EXTRA_ORIENTATION, config.orientation); putExtra(RecordingService.EXTRA_SOUND, config.sound)
                putExtra(RecordingService.EXTRA_LOCK_END, config.lockEnd)
            }
            try {
                ContextCompat.startForegroundService(this, service)
                Toast.makeText(this, "Starting recording…", Toast.LENGTH_SHORT).show()
            } catch (error: Exception) {
                Toast.makeText(this, "Could not start recording: ${error.message}", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "Screen recording was cancelled", Toast.LENGTH_SHORT).show()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        getPreferences(MODE_PRIVATE).getString(PREF_TREE_URI, null)?.let { saved ->
            treeUri = Uri.parse(saved)
        }
        setContent { RecorderApp({ requestRecording(it) }, { folderPicker.launch(null) }) }
    }

    private fun requestRecording(config: RecordingConfig) {
        pendingConfig = config
        if (treeUri == null || !hasPersistedFolderAccess(treeUri!!)) {
            treeUri = null
            getPreferences(MODE_PRIVATE).edit().remove(PREF_TREE_URI).apply()
            folderPicker.launch(null)
            return
        }
        launchProjection(config)
    }

    private fun hasPersistedFolderAccess(uri: Uri): Boolean =
        contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == uri && permission.isReadPermission && permission.isWritePermission
        }

    private fun launchProjection(config: RecordingConfig) {
        pendingConfig = config
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        if ((config.sound == "Microphone" || config.sound == "Device sound + microphone") &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            audioPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    companion object {
        private const val PREF_TREE_URI = "tree_uri"
    }
}

@Composable
fun RecorderApp(onRecord: (RecordingConfig) -> Unit, onChooseFolder: () -> Unit) {
    var resolution by remember { mutableStateOf("720p") }
    var bitrate by remember { mutableStateOf("8 Mbps") }
    var fps by remember { mutableStateOf("30 fps") }
    var orientation by remember { mutableStateOf("Auto") }
    var sound by remember { mutableStateOf("No sound") }
    var area by remember { mutableStateOf("Full screen") }
    var fixed by remember { mutableStateOf(true) }
    var lockEnd by remember { mutableStateOf(true) }
    var touches by remember { mutableStateOf(false) }
    var navigation by remember { mutableStateOf(false) }
    var back by remember { mutableStateOf(false) }
    var folder by remember { mutableStateOf("No folder selected") }

    MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF1689E8))) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 24.dp)) {
            Text("‹", style = MaterialTheme.typography.headlineLarge)
            Text("Screen Recorder", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Normal)
            Spacer(Modifier.height(28.dp)); Section("RECORDING PARAMETERS")
            Setting("Resolution", "Videos with higher resolution look sharper", resolution, listOf("480p", "720p", "1080p")) { resolution = it }
            Setting("Video quality", "Higher quality means bigger file size", bitrate, listOf("4 Mbps","8 Mbps","16 Mbps","24 Mbps","32 Mbps","64 Mbps","100 Mbps")) { bitrate = it }
            Setting("Orientation", "Automatic display orientation", orientation, listOf("Auto")) { orientation = it }
            Setting("Sound source", "Microphone recording is supported; device audio is not yet available", sound, listOf("No sound", "Microphone")) { sound = it }
            Setting("Frame rate", "Higher frame rates reduce motion blur", fps, listOf("15 fps", "24 fps", "30 fps")) { fps = it }
            Setting("Area", "Full-screen recording is supported", area, listOf("Full screen")) { area = it }
            Toggle("Fixed frame rate", "The recorder uses a fixed frame rate", fixed) { fixed = it }
            Divider(Modifier.padding(vertical = 18.dp)); Section("RECORDING OPTIONS")
            Toggle("Lock screen to end", "Stop recording when the screen is locked", lockEnd) { lockEnd = it }
            Toggle("Show touch gestures", "Not available in this MVP", false) { }
            Toggle("Visualize navigation buttons", "Not available in this MVP", false) { }
            Toggle("Go back to Screen Recorder", "The app remains on this screen after recording", false) { }
            Divider(Modifier.padding(vertical = 18.dp))
            Text("SAVE LOCATION", style = MaterialTheme.typography.labelMedium, color = Color.Gray)
            Text(folder, Modifier.padding(vertical = 8.dp), color = Color.Gray)
            OutlinedButton(onClick = { onChooseFolder(); folder = "Folder selected" }) { Text("Choose folder") }
            Spacer(Modifier.height(20.dp))
            Button(onClick = { onRecord(RecordingConfig(resolution, bitrate.removeSuffix(" Mbps").toInt() * 1_000_000, fps.removeSuffix(" fps").toInt(), orientation, sound, area, fixed, lockEnd, touches)) }, Modifier.fillMaxWidth().height(52.dp)) { Text("RECORD") }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable fun Section(text: String) { Text(text, style = MaterialTheme.typography.labelMedium, color = Color.Gray) }

@Composable fun Setting(title: String, description: String, value: String, values: List<String>, onChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium); Text(description, color = Color.Gray, style = MaterialTheme.typography.bodyMedium) }
            TextButton(onClick = { expanded = true }) { Text(value, color = Color.Gray) }
        }
        DropdownMenu(expanded, { expanded = false }) { values.forEach { DropdownMenuItem(text = { Text(it) }, onClick = { onChange(it); expanded = false }) } }
    }
}

@Composable fun Toggle(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium); Text(description, color = Color.Gray, style = MaterialTheme.typography.bodyMedium) }
        Switch(checked, onChange)
    }
}
