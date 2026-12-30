package com.morainet.mcos.android.demo.chat

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import com.morainet.mcos.android.demo.R
import java.io.File
import kotlinx.coroutines.Job

internal class CameraCapture(private val context: Context) {
    private val directory = File(context.cacheDir, "camera/chat")

    fun create(): File {
        check(directory.isDirectory || directory.mkdirs())
        // Recover abandoned captures after process death.
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        directory.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        return File.createTempFile("photo-", ".jpg", directory)
    }

    fun uri(file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun complete(file: File, success: Boolean, import: (Uri) -> Job?) {
        val job = if (success && file.length() > 0) import(uri(file)) else null
        if (job == null) file.delete() else job.invokeOnCompletion { file.delete() }
        check(!success || job != null)
    }
}

@Composable
internal fun rememberCameraCapture(onPhoto: (String, Uri) -> Job?): (String) -> Unit {
    val camera = CameraCapture(LocalContext.current.applicationContext)
    var file by rememberSaveable { mutableStateOf<File?>(null) }
    var task by rememberSaveable { mutableStateOf<String?>(null) }
    var failed by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val target = file
        val owner = task
        file = null
        task = null
        if (target != null) {
            try {
                camera.complete(target, success) { uri -> owner?.let { onPhoto(it, uri) } }
            } catch (_: Exception) {
                target.delete()
                failed = true
            }
        }
    }
    if (failed) {
        AgentDialog(stringResource(R.string.camera_title), { failed = false }) {
            Text(stringResource(R.string.camera_error))
        }
    }
    return { id ->
        if (file == null) {
            try {
                val target = camera.create()
                file = target
                task = id
                launcher.launch(camera.uri(target))
            } catch (_: Exception) {
                file?.delete()
                file = null
                task = null
                failed = true
            }
        }
    }
}
