package app.brokenn.patches.hitv.ads

import app.brokenn.patches.hitv.shared.Constants.COMPATIBILITY_HITV
import app.brokenn.patches.hitv.shared.PROMO_GROUP_CLASS
import app.brokenn.patches.hitv.shared.hideElement
import app.brokenn.patches.hitv.shared.layoutEntries
import app.brokenn.patches.hitv.shared.layoutText
import app.brokenn.patches.hitv.shared.walk
import app.morphe.patcher.patch.resourcePatch
import java.io.File

private val AD_CHANNELS = listOf(
    "ad_tradplus_native",
    "ad_tradplus_channel_",
    "ad_tradplus",
)

private fun ByteArray.renameAll(from: String, to: String): Int {
    require(from.length == to.length) { "replacement must keep the length" }
    val src = from.toByteArray(Charsets.US_ASCII)
    val dst = to.toByteArray(Charsets.US_ASCII)
    var hits = 0
    var i = 0
    while (i <= size - src.size) {
        var same = true
        for (k in src.indices) {
            if (this[i + k] != src[k]) {
                same = false
                break
            }
        }
        if (same) {
            dst.copyInto(this, i)
            i += src.size
            hits++
        } else {
            i++
        }
    }
    return hits
}

@Suppress("unused")
val disableAdsPatch = resourcePatch(
    name = "Remove ads",
    description = "Removes the splash, interstitial, banner and rewarded video ads.",
) {
    compatibleWith(COMPATIBILITY_HITV)

    execute {
        val file: File = get("lib/arm64-v8a/libapp.so")
        if (!file.isFile) throw IllegalStateException("missing lib/arm64-v8a/libapp.so in the APK")

        val bytes = file.readBytes()
        var patched = 0
        for (channel in AD_CHANNELS) {
            patched += bytes.renameAll(channel, channel.dropLast(1) + "X")
        }
        if (patched == 0) throw IllegalStateException("no ad channel names found in libapp.so")
        file.writeBytes(bytes)

        var hidden = 0
        for (path in layoutEntries()) {
            if (!layoutText(path).contains(PROMO_GROUP_CLASS)) continue

            document(path).use { doc ->
                val root = doc.documentElement ?: return@use
                for (element in root.walk()) {
                    if (element.tagName != PROMO_GROUP_CLASS) continue
                    hideElement(element)
                    hidden += 1
                }
            }
        }
        if (hidden == 0) throw IllegalStateException("no floating promo view found in the layouts")
    }
}
