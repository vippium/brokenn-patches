package app.brokenn.patches.hitv.shared

import app.morphe.patcher.patch.ResourcePatchContext
import org.w3c.dom.Element

internal const val PROMO_GROUP_CLASS = "com.captha.didymoi.module_home.home.widget.FloatViewGroup"
internal const val TOP_BAR_CLASS = "UnTouchLinearLayout"
internal const val VIP_PILL_TEXT = "@string/get_vip"
internal const val VIP_PILL_TITLE_TEXT = "@string/get_vip_title"

internal fun ResourcePatchContext.layoutEntries(): List<String> =
    listApkEntries("res/").filter { it.endsWith(".xml", ignoreCase = true) }

internal fun ResourcePatchContext.layoutText(path: String): String =
    runCatching { get(path).readText() }.getOrDefault("")

internal fun hideElement(element: Element) {
    element.setAttribute("android:visibility", "gone")
    if (element.hasAttribute("android:layout_width")) {
        element.setAttribute("android:layout_width", "0dp")
    }
    if (element.hasAttribute("android:layout_height")) {
        element.setAttribute("android:layout_height", "0dp")
    }
}

internal fun Element.walk(): Sequence<Element> = sequence {
    yield(this@walk)
    val children = childNodes
    for (index in 0 until children.length) {
        val child = children.item(index)
        if (child is Element) yieldAll(child.walk())
    }
}
