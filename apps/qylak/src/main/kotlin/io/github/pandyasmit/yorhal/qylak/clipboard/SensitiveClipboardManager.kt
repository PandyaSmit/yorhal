package io.github.pandyasmit.yorhal.qylak.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.security.MessageDigest

/**
 * Copies secrets with `EXTRA_IS_SENSITIVE` (API 33+) and clears the clipboard after a timeout
 * only if the clipboard still contains Qylak's copied value.
 */
object SensitiveClipboardManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var clearJob: Job? = null
    private var lastCopiedSha256: ByteArray? = null

    fun copy(
        context: Context,
        label: String,
        value: String,
        sensitive: Boolean,
        autoClear: Boolean,
        timeoutSec: Int,
    ) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, value)
        if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        manager.setPrimaryClip(clip)

        clearJob?.cancel()
        if (sensitive && autoClear) {
            val expectedHash = sha256(value)
            lastCopiedSha256 = expectedHash
            clearJob = scope.launch {
                delay(timeoutSec.coerceIn(15, 120) * 1000L)
                clearIfOwned(context, expectedHash)
            }
        } else {
            lastCopiedSha256 = null
        }
    }

    fun clearNowIfOwned(context: Context) {
        val expected = lastCopiedSha256 ?: return
        clearJob?.cancel()
        clearIfOwned(context, expected)
    }

    private fun clearIfOwned(context: Context, expectedHash: ByteArray) {
        runCatching {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val currentText = manager.primaryClip?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.text?.toString()
            if (currentText != null && MessageDigest.isEqual(sha256(currentText), expectedHash)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    manager.clearPrimaryClip()
                } else {
                    manager.setPrimaryClip(ClipData.newPlainText("", ""))
                }
            }
        }
        if (lastCopiedSha256 === expectedHash) {
            lastCopiedSha256 = null
        }
    }

    private fun sha256(value: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
}
