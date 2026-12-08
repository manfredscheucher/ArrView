package org.bytefred.arrview.ui

actual val isWeb: Boolean = false

actual val ctrlClickIsRightClick: Boolean = System.getProperty("os.name").orEmpty().startsWith("Mac")

actual val platformMenuGestures = MenuGestures(rightClick = true, longPress = false)

actual val pageQuery: PageQuery = object : PageQuery {
    override fun read() = ""

    override fun replace(search: String) {}
}
