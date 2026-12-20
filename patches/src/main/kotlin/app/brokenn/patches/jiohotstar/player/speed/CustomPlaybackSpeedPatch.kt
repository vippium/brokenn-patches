package app.brokenn.patches.jiohotstar.player.speed

import app.brokenn.patches.jiohotstar.misc.settings.openBrokennSettingsPatch
import app.brokenn.patches.jiohotstar.shared.Constants
import app.brokenn.patches.jiohotstar.shared.Constants.COMPATIBILITY_JIOHOTSTAR
import app.brokenn.patches.jiohotstar.shared.enableStatus
import app.brokenn.patches.shared.instrs
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

private const val STRING = "Ljava/lang/String;"
private const val ARRAY_LIST = "Ljava/util/ArrayList;"

/**
 * The PlayerSettingsWidgetV2 converter: it reads the speed option list and wraps the converted
 * options in a (String, type, ArrayList) model. Both anchors are structural, no obfuscated names.
 */
internal object PlayerSettingsConverterFingerprint : Fingerprint(
    parameters = listOf("Lcom/hotstar/ui/model/widget/PlayerSettingsWidgetV2;"),
    custom = { method, _ -> method.isSettingsConverter() },
)

private fun Method.isSettingsConverter(): Boolean {
    val instructions = implementation?.instructions ?: return false
    var readsSpeedOptions = false
    var wrapsSpeedList = false
    for (instruction in instructions) {
        val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
            ?: continue
        if (reference.name == "getPlaybackSpeedOptionList") readsSpeedOptions = true
        if (reference.name != "<init>") continue
        val types = reference.parameterTypes
        if (types.size == 3 &&
            types[0].toString() == STRING &&
            types[2].toString() == ARRAY_LIST
        ) {
            wrapsSpeedList = true
        }
    }
    return readsSpeedOptions && wrapsSpeedList
}

@Suppress("unused")
val customPlaybackSpeedPatch = bytecodePatch(
    name = "Custom playback speed",
    description = "Chooses which speeds the player's speed menu offers."
) {
    compatibleWith(COMPATIBILITY_JIOHOTSTAR)

    dependsOn(openBrokennSettingsPatch)

    execute {
        enableStatus("customSpeed")

        val converter = PlayerSettingsConverterFingerprint.method
        val impl = converter.instrs()

        val speedGetter = impl.indexOfFirst { instruction ->
            val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
            reference?.name == "getPlaybackSpeedOptionList"
        }
        require(speedGetter >= 0) { "Custom speed: speed option getter not found" }

        val wrapper = (speedGetter until impl.size).firstOrNull { index ->
            val instruction = impl[index]
            if (instruction.opcode != Opcode.INVOKE_DIRECT && instruction.opcode != Opcode.INVOKE_DIRECT_RANGE) {
                return@firstOrNull false
            }
            val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
                ?: return@firstOrNull false
            val types = reference.parameterTypes
            reference.name == "<init>" &&
                types.size == 3 &&
                types[0].toString() == STRING &&
                types[2].toString() == ARRAY_LIST
        } ?: throw IllegalStateException("Custom speed: speed list wrapper not found")

        // Three parameters plus the receiver: C=receiver, D=title, E=type, F=options list.
        val listRegister = when (val instruction = impl[wrapper]) {
            is FiveRegisterInstruction -> {
                require(instruction.registerCount == 4) {
                    "Custom speed: unexpected wrapper arity ${instruction.registerCount}"
                }
                instruction.registerF
            }
            is RegisterRangeInstruction -> instruction.startRegister + instruction.registerCount - 1
            else -> -1
        }
        require(listRegister in 0..15) { "Custom speed: unusable list register v$listRegister" }

        converter.addInstructions(
            wrapper,
            "invoke-static {v$listRegister}, ${Constants.BROKENN_PREFS_CLASS}" +
                "->applySpeedList(Ljava/util/ArrayList;)Ljava/util/ArrayList;\n" +
                "move-result-object v$listRegister",
        )
    }
}
