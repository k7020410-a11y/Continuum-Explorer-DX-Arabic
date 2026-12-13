package com.troikoss.continuum_explorer.ui.activities

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.troikoss.continuum_explorer.R
import com.troikoss.continuum_explorer.ui.theme.FileExplorerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.nio.charset.Charset

class InternalFileViewerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val extension = intent.getStringExtra(EXTRA_EXTENSION).orEmpty().lowercase()

        setContent {
            FileExplorerTheme {
                InternalFileViewerScreen(
                    title = title,
                    extension = extension,
                    uri = uri,
                    onBack = { finish() }
                )
            }
        }
    }

    companion object {
        const val EXTRA_TITLE = "internal_viewer_title"
        const val EXTRA_EXTENSION = "internal_viewer_extension"
    }
}

private enum class LoadState { Loading, Ready, Error }

private data class ViewerContent(
    val text: String,
    val isBinaryPatch: Boolean = false,
)

@androidx.compose.runtime.Composable
private fun InternalFileViewerScreen(
    title: String,
    extension: String,
    uri: Uri?,
    onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var state by remember { mutableStateOf(LoadState.Loading) }
    var content by remember { mutableStateOf<ViewerContent?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(uri, extension) {
        if (uri == null) {
            state = LoadState.Error
            error = context.getString(R.string.internal_viewer_missing_file)
            return@LaunchedEffect
        }
        try {
            val result = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    readViewerContent(input, extension)
                } ?: throw IllegalStateException(context.getString(R.string.internal_viewer_read_failed))
            }
            content = result
            state = LoadState.Ready
        } catch (t: Throwable) {
            state = LoadState.Error
            error = t.message ?: context.getString(R.string.internal_viewer_read_failed)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(title.ifEmpty { context.getString(R.string.internal_viewer_title) }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (state == LoadState.Ready && content != null) {
                        IconButton(onClick = { clipboard.setText(AnnotatedString(content!!.text)) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.internal_viewer_copy))
                        }
                    }
                }
            )
        }
    ) { padding ->
        when (state) {
            LoadState.Loading -> Box(Modifier.fillMaxSize().padding(padding)) {
                Text(stringResource(R.string.loading), modifier = Modifier.padding(24.dp))
            }
            LoadState.Error -> Box(Modifier.fillMaxSize().padding(padding)) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.internal_viewer_error), style = MaterialTheme.typography.titleMedium)
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onBack) { Text(stringResource(R.string.close)) }
                }
            }
            LoadState.Ready -> {
                val loaded = content ?: return@Scaffold
                Column(Modifier.fillMaxSize().padding(padding)) {
                    Text(
                        text = if (loaded.isBinaryPatch) stringResource(R.string.internal_viewer_binary_patch)
                        else extension.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    Text(
                        text = loaded.text,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    )
                }
            }
        }
    }
}

private fun readViewerContent(input: InputStream, extension: String): ViewerContent {
    val binaryPatch = extension in setOf("ips", "bps", "ups", "xdelta")
    if (binaryPatch) {
        val bytes = input.readNBytes(MAX_BINARY_PREVIEW_BYTES)
        val hex = bytes.chunked(16).mapIndexed { row, chunk ->
            val offset = "%08X".format(row * 16)
            val values = chunk.joinToString(" ") { "%02X".format(it) }.padEnd(47)
            val ascii = chunk.joinToString("") { byte ->
                val value = byte.toInt() and 0xFF
                if (value in 32..126) value.toChar().toString() else "."
            }
            "$offset  $values  $ascii"
        }.joinToString("\n")
        return ViewerContent(hex.ifEmpty { "(empty)" }, isBinaryPatch = true)
    }

    val bytes = input.readNBytes(MAX_TEXT_BYTES + 1)
    val truncated = bytes.size > MAX_TEXT_BYTES
    val text = bytes.copyOf(MAX_TEXT_BYTES).toString(Charset.forName("UTF-8"))
    return ViewerContent(if (truncated) "$text\n\n…" else text)
}

private const val MAX_TEXT_BYTES = 8 * 1024 * 1024
private const val MAX_BINARY_PREVIEW_BYTES = 1024
