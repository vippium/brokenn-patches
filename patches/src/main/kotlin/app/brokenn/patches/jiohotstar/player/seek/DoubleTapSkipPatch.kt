package app.brokenn.patches.jiohotstar.player.seek

import app.brokenn.patches.jiohotstar.misc.settings.openBrokennSettingsPatch
import app.brokenn.patches.jiohotstar.shared.Constants
import app.brokenn.patches.jiohotstar.shared.Constants.COMPATIBILITY_JIOHOTSTAR
import app.brokenn.patches.jiohotstar.shared.enableStatus
import app.brokenn.patches.shared.instrs
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/** JioHotstar ships ten seconds and repeats that value in three unrelated places. */
private const val TEN_SECONDS = 10
private const val TEN_SECONDS_FLOAT = 0x41200000 // 10.0f
private const val THOUSAND = 0x3e8 // seconds to millis
private const val ONE_FLOAT = 0x3f800000 // 1.0f, neutral factor
private const val PREFS = Constants.BROKENN_PREFS_CLASS
private const val SKIP_DIRECTION =
    "Lcom/hotstar/event/model/client/watch/SkippedVideoProperties\$SkipDirection;"

@Suppress("unused")
val doubleTapSkipPatch = bytecodePatch(
    name = "Double tap skip",
    description = "Sets how far a double tap skips and how much each extra tap adds."
) {
    compatibleWith(COMPATIBILITY_JIOHOTSTAR)

    dependsOn(openBrokennSettingsPatch)

    execute {
        enableStatus("doubleTapSkip")

        val seekers = mutableListOf<MutableMethod>()
        val overlays = mutableListOf<MutableMethod>()
        val labels = mutableListOf<MutableMethod>()
        classDefForEach { candidate ->
            for (method in mutableClassDefBy(candidate).methods) {
                when {
                    method.isSkipSeek() -> seekers += method
                    method.isSkipLabel() -> labels += method
                    method.isSkipIndicator() -> overlays += method
                }
            }
        }
        require(seekers.size == 2) {
            "Double tap skip: expected 2 seek methods, found ${seekers.size}"
        }
        require(overlays.isNotEmpty()) { "Double tap skip: skip indicator not found" }
        require(labels.isNotEmpty()) { "Double tap skip: ripple label not found" }

        seekers.forEach { it.applyConfiguredSeek() }
        overlays.forEach { it.applyConfiguredScale() }
        labels.forEach { it.applyConfiguredScale() }
    }
}

/** Forward and backward seek: the tap count becomes seconds before it is turned into progress. */
private fun MutableMethod.applyConfiguredSeek() {
    val implementation = instrs()
    val scaleIndex = implementation.indexOfFirst { instruction ->
        instruction.opcode == Opcode.CONST_HIGH16 &&
            (instruction as NarrowLiteralInstruction).narrowLiteral == TEN_SECONDS_FLOAT
    }
    require(scaleIndex > 0) { "Double tap skip: ten second scale not found" }

    val convertIndex = (0 until scaleIndex).lastOrNull {
        implementation[it].opcode == Opcode.INT_TO_FLOAT
    } ?: throw IllegalStateException("Double tap skip: tap count conversion not found")

    val seconds = (implementation[convertIndex] as OneRegisterInstruction).registerA
    // The constant keeps its own register; reusing the seconds register would overwrite it.
    val factor = (implementation[scaleIndex] as OneRegisterInstruction).registerA

    replaceInstruction(scaleIndex, "const/high16 v$factor, 0x3f800000    # 1.0f")
    replaceInstruction(convertIndex, "invoke-static {v$seconds}, $PREFS->skipSeconds(I)I")
    addInstructions(convertIndex + 1, "move-result v$seconds\nint-to-float v$seconds, v$seconds")
}

/** The indicator and ripple label only need the scale swapped; both keep the register layout. */
private fun MutableMethod.applyConfiguredScale() {
    val implementation = instrs()
    for (index in implementation.indices.reversed()) {
        val instruction = implementation[index]
        if (instruction.opcode != Opcode.MUL_INT_LIT8) continue
        if ((instruction as NarrowLiteralInstruction).narrowLiteral != TEN_SECONDS) continue

        val registers = instruction as TwoRegisterInstruction
        replaceInstruction(
            index,
            "invoke-static {v${registers.registerB}}, $PREFS->skipSeconds(I)I",
        )
        addInstructions(index + 1, "move-result v${registers.registerA}")
    }
}

/**
 * A double tap seek: it takes the tap count, scales it by 10.0f, converts seconds to millis and
 * turns the result into a progress delta. Forward and backward share this shape.
 */
private fun Method.isSkipSeek(): Boolean {
    if (returnType != "V") return false
    if (parameterTypes.size != 1 || parameterTypes.first().toString() != "I") return false
    val instructions = implementation?.instructions ?: return false
    var scalesSeconds = false
    var convertsMillis = false
    var multiplies = false
    for (instruction in instructions) {
        if (instruction.opcode == Opcode.CONST_HIGH16 &&
            (instruction as NarrowLiteralInstruction).narrowLiteral == TEN_SECONDS_FLOAT
        ) {
            scalesSeconds = true
        }
        if (instruction.opcode == Opcode.CONST_16 &&
            (instruction as NarrowLiteralInstruction).narrowLiteral == THOUSAND
        ) {
            convertsMillis = true
        }
        if (instruction.opcode == Opcode.MUL_FLOAT) multiplies = true
    }
    return scalesSeconds && convertsMillis && multiplies
}

/**
 * The ripple composable: it stringifies the tap count times ten to show the jump size over the
 * video. Anchored on that multiply together with String.valueOf, which no other overlay does.
 */
private fun Method.isSkipLabel(): Boolean {
    var scalesByTen = false
    var makesText = false
    implementation?.instructions?.forEach { instruction ->
        if (instruction.opcode == Opcode.MUL_INT_LIT8 &&
            (instruction as NarrowLiteralInstruction).narrowLiteral == TEN_SECONDS
        ) {
            scalesByTen = true
        }
        val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
        if (reference != null &&
            reference.definingClass == "Ljava/lang/String;" &&
            reference.name == "valueOf" &&
            reference.returnType == "Ljava/lang/String;"
        ) {
            makesText = true
        }
    }
    return scalesByTen && makesText
}

/**
 * The skip event and its indicator: it scales the tap count by ten and reports the direction.
 * Anchored on the SkipDirection enum, which is a named proto type and survives every release.
 */
private fun Method.isSkipIndicator(): Boolean {
    if (returnType != "Ljava/lang/Object;") return false
    val instructions = implementation?.instructions ?: return false
    var readsDirection = false
    var scalesByTen = false
    for (instruction in instructions) {
        val reference = (instruction as? ReferenceInstruction)?.reference
        if (reference is FieldReference && reference.definingClass == SKIP_DIRECTION) {
            readsDirection = true
        }
        if (instruction.opcode == Opcode.MUL_INT_LIT8 &&
            (instruction as NarrowLiteralInstruction).narrowLiteral == TEN_SECONDS
        ) {
            scalesByTen = true
        }
    }
    return readsDirection && scalesByTen
}
