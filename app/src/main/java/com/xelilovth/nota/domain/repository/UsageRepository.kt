package com.xelilovth.nota.domain.repository

import com.xelilovth.nota.domain.model.AppUpdate
import kotlinx.coroutines.flow.StateFlow

interface UsageRepository {
    /** Newer release than the installed one, or null. */
    val availableUpdate: StateFlow<AppUpdate?>

    /** Sends the anonymous daily ping at most once per UTC day, if enabled in settings. */
    fun onAppOpened()
}
