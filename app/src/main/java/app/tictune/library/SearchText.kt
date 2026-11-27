package app.tictune.library

import java.text.Normalizer
import java.util.Locale

private val diacritics = "\\p{M}+".toRegex()

internal fun String.searchKey(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(diacritics, "")
        .lowercase(Locale.ROOT)
        .trim()
