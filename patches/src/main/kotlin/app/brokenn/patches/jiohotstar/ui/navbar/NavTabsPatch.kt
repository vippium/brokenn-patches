package app.brokenn.patches.jiohotstar.ui.navbar

import app.brokenn.patches.jiohotstar.misc.settings.openBrokennSettingsPatch
import app.brokenn.patches.jiohotstar.shared.Constants.COMPATIBILITY_JIOHOTSTAR
import app.brokenn.patches.jiohotstar.shared.enableStatus
import app.brokenn.patches.shared.firstInstructionIndex
import app.brokenn.patches.shared.instructionIndices
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val NAV_HOOK_CLASS = "Lapp/brokenn/extension/jiohotstar/navbar/NavHook;"
private const val LIST_TYPE = "Ljava/util/List;"

private fun staticHookCall(register: Int, method: String): String =
    if (register <= 15) {
        "invoke-static {v$register}, $NAV_HOOK_CLASS->$method(Ljava/lang/Object;)V"
    } else {
        "invoke-static/range {v$register .. v$register}, $NAV_HOOK_CLASS->$method(Ljava/lang/Object;)V"
    }

@Suppress("unused")
val navTabsPatch = bytecodePatch(
    name = "Customize navigation bar",
    description = "Hides and reorders buttons in the bottom navigation bar."
) {
    compatibleWith(COMPATIBILITY_JIOHOTSTAR)

    dependsOn(openBrokennSettingsPatch)

    execute {
        enableStatus("navbar")

        var hooked = false
        var wrapperClass: String? = null

        val renderMethod = runCatching { NavRenderFingerprint.method }.getOrNull()
        if (renderMethod != null) {
            val listReadIndex = renderMethod.firstInstructionIndex { ins ->
                ins.opcode.name == "iget-object" &&
                    ((ins as? ReferenceInstruction)?.reference as? FieldReference)?.type == LIST_TYPE
            }
            if (listReadIndex >= 0) {
                wrapperClass = (renderMethod.getInstruction<ReferenceInstruction>(listReadIndex)
                    .reference as FieldReference).definingClass
                val listReg = renderMethod
                    .getInstruction<TwoRegisterInstruction>(listReadIndex).registerA
                renderMethod.addInstruction(
                    listReadIndex + 1,
                    staticHookCall(listReg, "processNavItems")
                )
                hooked = true
            }
        }

        val assemblerMethod = runCatching { NavItemsAssemblerFingerprint.method }.getOrNull()
        if (assemblerMethod != null && wrapperClass != null) {
            val wrapIndices = assemblerMethod.instructionIndices { ins ->
                if (ins.opcode.name != "invoke-static" && ins.opcode.name != "invoke-static/range") {
                    return@instructionIndices false
                }
                val reference = (ins as? ReferenceInstruction)?.reference as? MethodReference
                    ?: return@instructionIndices false
                reference.parameterTypes.size == 1 &&
                    reference.parameterTypes.first().toString() == LIST_TYPE &&
                    reference.returnType == wrapperClass
            }

            for (index in wrapIndices.sortedDescending()) {
                val argumentRegister = when (val invoke = assemblerMethod.getInstruction<Instruction>(index)) {
                    is FiveRegisterInstruction -> invoke.registerC
                    is RegisterRangeInstruction -> invoke.startRegister
                    else -> throw IllegalStateException(
                        "Customize navigation bar: unexpected invoke format at $index in ${assemblerMethod.name}"
                    )
                }
                assemblerMethod.addInstruction(index, staticHookCall(argumentRegister, "applyNavItems"))
            }
            if (wrapIndices.isNotEmpty()) hooked = true
        }

        require(hooked) { "Customize navigation bar: no navigation hook point found" }
    }
}
