package app.brokenn.patches.hitv.ui

import app.brokenn.patches.hitv.shared.Constants.COMPATIBILITY_HITV
import app.brokenn.patches.hitv.shared.TOP_BAR_CLASS
import app.brokenn.patches.hitv.shared.VIP_PILL_TEXT
import app.brokenn.patches.hitv.shared.VIP_PILL_TITLE_TEXT
import app.brokenn.patches.hitv.shared.hideElement
import app.brokenn.patches.hitv.shared.layoutEntries
import app.brokenn.patches.hitv.shared.layoutText
import app.brokenn.patches.hitv.shared.walk
import app.morphe.patcher.patch.resourcePatch

@Suppress("unused")
val hideVipUpsellsPatch = resourcePatch(
    name = "Hide VIP upsells",
    description = "Hides the VIP pills on the home header and in the video player.",
) {
    compatibleWith(COMPATIBILITY_HITV)

    execute {
        var hidden = 0

        for (path in layoutEntries()) {
            val text = layoutText(path)
            val hasHomePill = text.contains(VIP_PILL_TITLE_TEXT)
            val hasPlayerBar = text.contains("$VIP_PILL_TEXT\"") && text.contains(TOP_BAR_CLASS)
            if (!hasHomePill && !hasPlayerBar) continue

            document(path).use { doc ->
                val root = doc.documentElement ?: return@use
                for (element in root.walk()) {
                    val text0 = element.getAttribute("android:text")
                    val matches = text0 == VIP_PILL_TITLE_TEXT || (hasPlayerBar && text0 == VIP_PILL_TEXT)
                    if (!matches) continue

                    hideElement(element)
                    hidden += 1
                }
            }
        }

        if (hidden == 0) throw IllegalStateException("no VIP pill found in the layouts")
    }
}
