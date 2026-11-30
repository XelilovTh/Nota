package com.xelilovth.nota.domain.model

import java.text.Collator

/**
 * Locale-aware, case- and accent-insensitive ordering for titles and names, so letters such as
 * Ç, Ə, Ö, Ş and Ü sort next to C, E, O, S and U instead of after Z.
 */
val localeCollator: Collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
