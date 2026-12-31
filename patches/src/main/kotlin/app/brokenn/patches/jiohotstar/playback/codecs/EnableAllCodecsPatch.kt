package app.brokenn.patches.jiohotstar.playback.codecs

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.brokenn.patches.jiohotstar.shared.Constants.COMPATIBILITY_JIOHOTSTAR

@Suppress("unused")
val enableAllCodecsPatch = bytecodePatch(
    name = "Enable all codecs",
    description = "Unlocks H.265, VP9, AV1 and 4K playback on capable devices."
) {
    compatibleWith(COMPATIBILITY_JIOHOTSTAR)

    execute {
        val fourK = Is4kSupportedFingerprint.method
        val codec = IsCodecSupportedFingerprint.method
        require(fourK.returnType == "Z") { "Enable all codecs: 4k check no longer returns boolean" }
        require(codec.returnType == "Z") { "Enable all codecs: codec check no longer returns boolean" }
        require(fourK.implementation!!.registerCount > 0) { "Enable all codecs: 4k check has no scratch register" }
        require(codec.implementation!!.registerCount > 0) { "Enable all codecs: codec check has no scratch register" }

        fourK.addInstructions(0, """
            const/4 v0, 0x1
            return v0
        """)

        codec.addInstructions(0, """
            const/4 v0, 0x1
            return v0
        """)
    }
}
