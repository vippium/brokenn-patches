package app.brokenn.patches.jiohotstar.bypass.integrity

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import app.brokenn.patches.jiohotstar.shared.Constants.COMPATIBILITY_JIOHOTSTAR

@Suppress("unused")
val signatureBypassPatch = bytecodePatch(
    name = "Bypass signature check",
    description = "Bypasses app signature verification to allow API access."
) {
    compatibleWith(COMPATIBILITY_JIOHOTSTAR)

    execute {
        val method = SignatureCheckFingerprint.method
        val matches = SignatureCheckFingerprint.instructionMatches
        require(matches.size >= 2) {
            "Bypass signature check: expected both signature anchors, found ${matches.size}"
        }

        val encodeIndex = matches[1].index
        val moveResultIndex = encodeIndex + 1
        require(method.implementation!!.instructions.elementAt(moveResultIndex).opcode ==
            Opcode.MOVE_RESULT_OBJECT
        ) { "Bypass signature check: encode call is no longer followed by a result move" }
        val reg = method.getInstruction<OneRegisterInstruction>(moveResultIndex).registerA

        method.addInstructions(moveResultIndex + 1, """
            const-string v$reg, "GnwgdTsKCP54v02ZSST5iA"
        """)
    }
}
