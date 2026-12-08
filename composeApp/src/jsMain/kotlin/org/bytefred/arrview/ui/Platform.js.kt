package org.bytefred.arrview.ui

import kotlinx.browser.window

actual val isWeb: Boolean = true

// navigator.platform is deprecated; the user agent names the Mac ("Macintosh")
actual val ctrlClickIsRightClick: Boolean = "Mac" in window.navigator.userAgent

actual val platformMenuGestures = MenuGestures(rightClick = true, longPress = true)

actual val pageQuery: PageQuery = object : PageQuery {
    override fun read(): String = window.location.search

    override fun replace(search: String) {
        if (search == window.location.search) return
        window.history.replaceState(null, "", window.location.pathname + search + window.location.hash)
    }
}
