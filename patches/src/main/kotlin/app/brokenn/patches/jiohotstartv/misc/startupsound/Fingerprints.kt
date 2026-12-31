package app.brokenn.patches.jiohotstartv.misc.startupsound

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/**
 * The coroutine that loads and plays the splash-screen sound. Anchored on the SoundPool load call,
 * not on the generated lambda's name, so it survives renames of the splash classes.
 */
internal object StartupSoundFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    name = "invokeSuspend",
    custom = { method, _ ->
        method.implementation?.instructions?.any { instruction ->
            val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
            reference?.definingClass == "Landroid/media/SoundPool;" && reference.name == "load"
        } == true
    },
)
