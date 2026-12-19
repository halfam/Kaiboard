package es.halfam.kaiboard.android.ui

import android.content.Context
import com.randomkey.core.model.ShufflePattern
import es.halfam.kaiboard.android.R

fun ShufflePattern.localizedDisplayName(context: Context): String {
    val resId = when (this) {
        ShufflePattern.FULL_RANDOM -> R.string.pattern_full_random
        ShufflePattern.WITHIN_ROWS -> R.string.pattern_within_rows
        ShufflePattern.VOWELS_ONLY -> R.string.pattern_vowels_only
        ShufflePattern.MIRRORED -> R.string.pattern_mirrored
        ShufflePattern.STANDARD_QWERTY -> R.string.pattern_standard_qwerty
    }
    return context.getString(resId)
}

fun ShufflePattern.localizedShortLabel(context: Context): String {
    val resId = when (this) {
        ShufflePattern.FULL_RANDOM -> R.string.pattern_full_random_short
        ShufflePattern.WITHIN_ROWS -> R.string.pattern_within_rows_short
        ShufflePattern.VOWELS_ONLY -> R.string.pattern_vowels_only_short
        ShufflePattern.MIRRORED -> R.string.pattern_mirrored_short
        ShufflePattern.STANDARD_QWERTY -> R.string.pattern_standard_qwerty_short
    }
    return context.getString(resId)
}
