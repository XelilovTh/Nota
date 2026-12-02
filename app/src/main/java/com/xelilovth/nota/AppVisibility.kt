package com.xelilovth.nota

/** Whether a Nota screen is currently visible (MainActivity between onStart and onStop). */
object AppVisibility {
    @Volatile
    var isAppVisible: Boolean = false
}
