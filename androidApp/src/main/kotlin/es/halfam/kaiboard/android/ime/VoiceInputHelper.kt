package es.halfam.kaiboard.android.ime

import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import androidx.core.content.getSystemService

object VoiceInputHelper {

    /**
     * Switches directly to Google Voice Typing (or any enabled system voice IME subtype)
     * without requiring microphone permissions inside RandomKey.
     * Falls back to the system input method picker if no voice subtype is enabled.
     */
    fun launchVoiceTyping(service: InputMethodService) {
        val imm = service.getSystemService<InputMethodManager>() ?: return
        val match = findVoiceIme(imm)

        if (match != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            service.switchInputMethod(match.first, match.second)
            return
        }

        if (match != null) {
            @Suppress("DEPRECATION")
            val token = service.window?.window?.attributes?.token
            if (token != null) {
                @Suppress("DEPRECATION")
                imm.setInputMethodAndSubtype(token, match.first, match.second)
                return
            }
        }

        imm.showInputMethodPicker()
    }

    private fun findVoiceIme(imm: InputMethodManager): Pair<String, InputMethodSubtype>? {
        var fallbackVoice: Pair<String, InputMethodSubtype>? = null

        for (imi in imm.enabledInputMethodList) {
            val subtypes = imm.getEnabledInputMethodSubtypeList(imi, true)
            for (subtype in subtypes) {
                if (subtype.mode.equals("voice", ignoreCase = true)) {
                    val candidate = imi.id to subtype
                    if (isGoogleVoicePackage(imi.packageName)) {
                        return candidate
                    }
                    if (fallbackVoice == null) {
                        fallbackVoice = candidate
                    }
                }
            }
        }
        return fallbackVoice
    }

    private fun isGoogleVoicePackage(packageName: String): Boolean {
        return packageName.contains("google", ignoreCase = true)
    }
}
