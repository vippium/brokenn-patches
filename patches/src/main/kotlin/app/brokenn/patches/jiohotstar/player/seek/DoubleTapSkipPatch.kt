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
import com.android.tools.smali.dexlib2.iface.ClassDef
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
            // Classify against the immutable definition: wrapping every class in a mutable proxy
            // marks the whole dex dirty and turns patching into a full rewrite.
            val hits = candidate.methods.mapNotNull { method ->
                val kind = method.skipHook()
                if (kind == SkipHook.NONE) null else method to kind
            }
            if (hits.isEmpty()) return@classDefForEach

            val mutable = mutableClassDefBy(candidate.type)
            for ((original, kind) in hits) {
                val target = mutable.methods.firstOrNull { method ->
                    method.name == original.name &&
                        method.returnType == original.returnType &&
                        method.parameterTypes.map { it.toString() } ==
                        original.parameterTypes.map { it.toString() }
                } ?: continue
                when (kind) {
                    SkipHook.SEEK -> seekers += target
                    SkipHook.INDICATOR -> overlays += target
                    SkipHook.LABEL -> labels += target
                    SkipHook.NONE -> Unit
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

private enum class SkipHook { SEEK, INDICATOR, LABEL, NONE }

/**
 * Classifies a method as one of the three places JioHotstar hardcodes ten seconds.
 *
 * The cheap shape filters run first so most of the app never has its instructions read, and a
 * candidate is walked once instead of once per rule: on a 14 dex build this is the difference
 * between seconds and a minute of patching.
 */
private fun Method.skipHook(): SkipHook {
    val returnsVoid = returnType == "V"
    val takesInt = parameterTypes.isNotEmpty() && parameterTypes.first().toString() == "I"
    val returnsObject = returnType == "Ljava/lang/Object;"

    val seekShape = returnsVoid && parameterTypes.size == 1 && takesInt
    val labelShape = returnsVoid && takesInt
    if (!seekShape && !labelShape && !returnsObject) return SkipHook.NONE

    val instructions = implementation?.instructions ?: return SkipHook.NONE
    var scalesSeconds = false
    var convertsMillis = false
    var multiplies = false
    var readsDirection = false
    var scalesTapsByTen = false
    var makesText = false

    for (instruction in instructions) {
        val reference = (instruction as? ReferenceInstruction)?.reference
        if (reference is FieldReference && reference.definingClass == SKIP_DIRECTION) {
            readsDirection = true
            continue
        }
        if (reference is MethodReference &&
            reference.definingClass == "Ljava/lang/String;" &&
            reference.name == "valueOf" &&
            reference.returnType == "Ljava/lang/String;"
        ) {
            makesText = true
            continue
        }
        when (instruction.opcode) {
            Opcode.CONST_HIGH16 -> {
                if ((instruction as NarrowLiteralInstruction).narrowLiteral == TEN_SECONDS_FLOAT) {
                    scalesSeconds = true
                }
            }
            Opcode.CONST_16 -> {
                if ((instruction as NarrowLiteralInstruction).narrowLiteral == THOUSAND) {
                    convertsMillis = true
                }
            }
            Opcode.MUL_FLOAT -> multiplies = true
            Opcode.MUL_INT_LIT8 -> {
                if ((instruction as NarrowLiteralInstruction).narrowLiteral == TEN_SECONDS) {
                    scalesTapsByTen = true
                }
            }
            else -> Unit
        }
    }

    return when {
        seekShape && scalesSeconds && convertsMillis && multiplies -> SkipHook.SEEK
        returnsObject && readsDirection && scalesTapsByTen -> SkipHook.INDICATOR
        labelShape && scalesTapsByTen && makesText -> SkipHook.LABEL
        else -> SkipHook.NONE
    }
}
