package es.halfam.kaiboard.android.ime

import android.os.Build
import android.text.InputType
import android.view.inputmethod.EditorInfo

object SensitiveFieldDetector {

    /**
     * Returns true when the target input field requests password/PIN entry or private/incognito
     * input (IME_FLAG_NO_PERSONALIZED_LEARNING).
     */
    fun isSensitive(info: EditorInfo?): Boolean {
        if (info == null) return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if ((info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0) {
                return true
            }
        }

        val inputClass = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION

        return when (inputClass) {
            InputType.TYPE_CLASS_TEXT -> {
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            }
            InputType.TYPE_CLASS_NUMBER -> {
                variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            }
            else -> false
        }
    }
}
