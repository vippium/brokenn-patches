package app.brokenn.patches.jiohotstar.bypass.screenshot

import app.morphe.patcher.util.returnEarly
import app.morphe.patcher.extensions.InstructionExtensions.instructionsOrNull
import app.morphe.patcher.extensions.InstructionExtensions.removeInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.brokenn.patches.jiohotstar.shared.Constants.COMPATIBILITY_JIOHOTSTAR
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private fun MutableMethod.disableSurfaceSecure(): Boolean {
    val instructions = instructionsOrNull?.toList() ?: return false

    val targetIndex = instructions.indexOfFirst { instruction ->
        instruction is ReferenceInstruction &&
            (instruction.reference as? MethodReference)?.let { reference ->
                reference.name == "setSecure" &&
                    reference.definingClass == "Landroid/view/SurfaceView;"
            } == true
    }
    if (targetIndex < 0) return false

    removeInstruction(targetIndex)
    return true
}

@Suppress("unused")
val enableScreenshotPatch = bytecodePatch(
    name = "Enable screenshots",
    description = "Allows screenshots and screen recording, including during playback. " +
        "Will not work on DRM-protected content (Widevine L1).",
) {
    compatibleWith(COMPATIBILITY_JIOHOTSTAR)

    execute {
        // Three independent routes clear the secure flag; any one of them is enough.
        var applied = 0

        runCatching { ComposeFlagSecureFingerprint.method.returnEarly() }.onSuccess { applied++ }
        runCatching { UseSecureViewFingerprint.method.returnEarly(false) }.onSuccess { applied++ }
        SurfaceSetSecureFingerprint.matchAllOrNull()?.forEach { candidate ->
            runCatching { candidate.method.disableSurfaceSecure() }.onSuccess { applied++ }
        }

        check(applied > 0) { "Enable screenshots: no secure flag target could be patched" }
    }
}
