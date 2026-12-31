package app.brokenn.patches.octogram.premium

import app.brokenn.patches.octogram.shared.Constants.COMPATIBILITY_OCTOGRAM
import app.brokenn.patches.octogram.shared.readsBooleanNamed
import app.brokenn.patches.shared.classStrings
import app.brokenn.patches.shared.isStatic
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.ClassDef

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Enable premium",
    description = "Unlocks premium feature UI and shows the premium badge on self only.",
) {
    compatibleWith(COMPATIBILITY_OCTOGRAM)

    execute {
        // Anchored on the proto field name, because OctoGram renames TLRPC$User on every release.
        val premiumGetters = mutableListOf<Pair<ClassDef, String>>()
        classDefForEach { c ->
            if ("registeredForPush" in c.classStrings()) {
                c.methods.forEach { m ->
                    if (!m.isStatic() && m.returnType == "Z" && m.parameters.isEmpty() &&
                        m.readsBooleanNamed("premium")
                    ) {
                        premiumGetters.add(c to m.name)
                    }
                }
            }
        }

        var patched = 0
        for ((cls, name) in premiumGetters) {
            mutableClassDefBy(cls).methods.filter { it.name == name && it.returnType == "Z" }.forEach { m ->
                m.addInstructions(0, """
                    const/4 v0, 0x1
                    return v0
                """)
                patched++
            }
        }
        if (patched < 1) throw PatchException("Premium getter not found in the user config class")
    }
}
