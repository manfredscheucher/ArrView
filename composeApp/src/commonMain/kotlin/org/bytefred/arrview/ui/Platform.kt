package org.bytefred.arrview.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** True in the browser build: the header then shows the web-only subtitle. */
expect val isWeb: Boolean

/** Ctrl+click opens the context menu like a right-click (macOS). */
expect val ctrlClickIsRightClick: Boolean

/**
 * How the canvas context menu opens: a right-click and/or a long press. Right-click on the
 * desktop, both on the web (a touch screen has no right-click).
 */
data class MenuGestures(val rightClick: Boolean, val longPress: Boolean)

expect val platformMenuGestures: MenuGestures

/** The gestures in use; tests can switch on the web's ones. */
val LocalMenuGestures = staticCompositionLocalOf { platformMenuGestures }

/** The query of the page URL (`?...`, example links): the address bar on the web, nothing elsewhere. */
interface PageQuery {
    fun read(): String

    /** Replaces the query, keeping path and hash, without a reload or a new history entry. */
    fun replace(search: String)
}

expect val pageQuery: PageQuery
