package es.halfam.kaiboard.android.ime

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.core.content.getSystemService

data class ClipboardEntry(
    val text: String,
    val isSensitive: Boolean
) {
    fun displayLabel(maxLength: Int = 64): String {
        if (isSensitive) return "🔒 Sensitive clipboard item (tap to paste)"
        val singleLine = text.replace('\n', ' ').replace('\r', ' ').trim()
        return if (singleLine.length > maxLength) {
            singleLine.take(maxLength - 1) + "…"
        } else {
            singleLine
        }
    }
}

/**
 * Privacy-first in-memory clipboard helper for the IME.
 * Never persists clipboard contents to disk and masks items flagged with EXTRA_IS_SENSITIVE.
 */
class ClipboardHelper(context: Context) {

    private val clipboardManager: ClipboardManager? = context.applicationContext.getSystemService()
    private val recentNonSensitive = ArrayDeque<String>()

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentClipToMemory()
    }

    fun startListening() {
        captureCurrentClipToMemory()
        clipboardManager?.addPrimaryClipChangedListener(clipListener)
    }

    fun stopListening() {
        clipboardManager?.removePrimaryClipChangedListener(clipListener)
        recentNonSensitive.clear()
    }

    fun currentEntry(): ClipboardEntry? {
        val clip = clipboardManager?.primaryClip ?: return null
        if (clip.itemCount == 0) return null

        val rawText = clip.getItemAt(0)?.text?.toString()
        if (rawText.isNullOrEmpty()) return null

        val isSensitive = isClipSensitive(clip.description)
        return ClipboardEntry(text = rawText, isSensitive = isSensitive)
    }

    fun getEntries(): List<ClipboardEntry> {
        val result = ArrayList<ClipboardEntry>()
        val current = currentEntry()
        if (current != null) {
            result.add(current)
        }
        for (item in recentNonSensitive) {
            if (current == null || current.text != item) {
                result.add(ClipboardEntry(text = item, isSensitive = false))
            }
        }
        return result
    }

    fun clearHistory() {
        recentNonSensitive.clear()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboardManager?.clearPrimaryClip()
        }
    }

    private fun captureCurrentClipToMemory() {
        val entry = currentEntry() ?: return
        if (entry.isSensitive) return
        recentNonSensitive.remove(entry.text)
        recentNonSensitive.addFirst(entry.text)
        while (recentNonSensitive.size > MAX_RECENT_ITEMS) {
            recentNonSensitive.removeLast()
        }
    }

    private fun isClipSensitive(description: ClipDescription?): Boolean {
        val extras = description?.extras ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false)) {
                return true
            }
        }
        return extras.getBoolean(LEGACY_EXTRA_IS_SENSITIVE, false)
    }

    companion object {
        private const val MAX_RECENT_ITEMS = 6
        private const val LEGACY_EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
    }
}
