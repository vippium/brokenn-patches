package app.brokenn.patches.jiohotstar.watchpage.shared

import app.brokenn.patches.jiohotstar.shared.Constants.TAB_WIDGET
import app.brokenn.patches.shared.instrs
import app.brokenn.patches.shared.prevInstructionIndex
import app.brokenn.patches.shared.referenceText
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import app.brokenn.patches.jiohotstar.watchpage.tabs.AdaptiveTabConverterFingerprint

/**
 * A tab list being assembled: the element register, the index of the cast that produced it and the
 * loop head to skip to when the element is dropped.
 *
 * Resolved once here so the player button and watch page patches share one description of the
 * converter instead of each re-walking the same instructions (AGENTS.md rule 2).
 */
internal data class TabLoop(
    val method: MutableMethod,
    val castIndex: Int,
    val elementRegister: Int,
    val loopHead: Int,
)

/** The portrait/main tab list: the first TabWidget cast inside the converter. */
internal fun BytecodePatchContext.portraitTabLoop(): TabLoop {
    val method = AdaptiveTabConverterFingerprint.method
    val implementation = method.instrs()
    val castIndex = implementation.indexOfFirst { instruction ->
        instruction.opcode == Opcode.CHECK_CAST &&
            instruction.referenceText()?.contains(TAB_WIDGET) == true
    }
    require(castIndex > 0) { "TabConverter: TabWidget cast not found" }

    val element = method.getInstruction<OneRegisterInstruction>(castIndex).registerA
    require(element == 1) { "TabConverter: unexpected tab register v$element" }
    return TabLoop(method, castIndex, element, loopHeadBefore(method, castIndex, "TabConverter"))
}

/** The landscape tab list, which follows the getLandscapeTabsList marker further down. */
internal fun BytecodePatchContext.landscapeTabLoop(): TabLoop {
    val method = AdaptiveTabConverterFingerprint.method
    val implementation = method.instrs()

    val marker = implementation.indexOfFirst { instruction ->
        instruction.opcode == Opcode.CONST_STRING &&
            instruction.referenceText() == LANDSCAPE_TABS_MARKER
    }
    require(marker >= 0) { "TabConverter: landscape tabs getter not found" }

    val nextList = implementation.withIndex().firstOrNull { (index, instruction) ->
        index > marker && instruction.opcode == Opcode.CONST_STRING &&
            instruction.referenceText()?.endsWith("List(...)") == true
    }?.index ?: implementation.size

    val castIndex = implementation.withIndex().firstOrNull { (index, instruction) ->
        index in marker + 1 until nextList &&
            instruction.opcode == Opcode.CHECK_CAST &&
            instruction.referenceText()?.contains(TAB_WIDGET) == true
    }?.index ?: throw IllegalStateException("TabConverter: landscape cast not found")

    val element = method.getInstruction<OneRegisterInstruction>(castIndex).registerA
    return TabLoop(method, castIndex, element, loopHeadBefore(method, castIndex, "TabConverter"))
}

private fun loopHeadBefore(method: MutableMethod, index: Int, tag: String): Int =
    method.prevInstructionIndex(index) { instruction ->
        instruction.opcode == Opcode.INVOKE_INTERFACE &&
            instruction.referenceText()?.contains("Iterator;->hasNext") == true
    }.also { require(it >= 0) { "$tag: loop head not found" } }

private const val LANDSCAPE_TABS_MARKER = "getLandscapeTabsList(...)"
