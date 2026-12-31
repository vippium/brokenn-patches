package app.brokenn.patches.jiohotstartv.playback

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.brokenn.patches.jiohotstartv.shared.Constants.COMPATIBILITY_HOTSTAR_TV

@Suppress("unused")
val forceHdr10Patch = bytecodePatch(
    name = "Force HDR10",
    description = "Enables HDR10 and HDR10+ playback on compatible devices."
) {
    compatibleWith(COMPATIBILITY_HOTSTAR_TV)

    execute {
        val method = IsHdr10SupportedFingerprint.method
        require(method.returnType == "Z") { "Force HDR10: HDR check no longer returns boolean" }
        require(method.implementation!!.registerCount > 0) { "Force HDR10: no scratch register" }

        method.addInstructions(0, """
            const/4 v0, 0x1
            return v0
        """)
    }
}
