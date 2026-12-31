package app.brokenn.patches.octogram.content

import app.brokenn.patches.octogram.shared.Constants.COMPATIBILITY_OCTOGRAM
import app.brokenn.patches.octogram.shared.readsBooleanNamed
import app.brokenn.patches.shared.stringConstants
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.ClassDef

@Suppress("unused")
val bypassContentRestrictionsPatch = bytecodePatch(
    name = "Bypass content restrictions",
    description = "Bypasses restricted-content gates and channel no-forward checks.",
) {
    compatibleWith(COMPATIBILITY_OCTOGRAM)

    execute {
        val platformCheckers = mutableListOf<ClassDef>()
        val noForwardCheckers = mutableListOf<ClassDef>()
        classDefForEach { c ->
            c.methods.forEach { m ->
                val strings = m.stringConstants()
                if (m.returnType == "Z" && m.parameters.toList() == listOf("Ljava/lang/String;") &&
                    setOf("all", "android", "android-all").all { it in strings }
                ) {
                    platformCheckers.add(c)
                }
            }

            // The chat model is renamed on every release, the noforwards proto field is not.
            if (c.methods.any {
                    it.returnType == "Z" && it.parameters.size == 1 && it.readsBooleanNamed("noforwards")
                }
            ) {
                noForwardCheckers.add(c)
            }
        }
        if (platformCheckers.isEmpty()) throw PatchException("platform restriction check not found")
        if (noForwardCheckers.isEmpty()) throw PatchException("no-forward check not found")

        var patched = 0
        for (c in platformCheckers) {
            mutableClassDefBy(c).methods.filter {
                it.returnType == "Z" && it.parameters.toList() == listOf("Ljava/lang/String;") &&
                    setOf("all", "android", "android-all").all { s -> s in it.stringConstants() }
            }.forEach { m ->
                m.addInstructions(0, """
                    const/4 v0, 0x0
                    return v0
                """)
                patched++
            }
        }
        for (c in noForwardCheckers) {
            mutableClassDefBy(c).methods.filter {
                it.returnType == "Z" && it.parameters.size == 1 &&
                    it.readsBooleanNamed("noforwards")
            }.forEach { m ->
                m.addInstructions(0, """
                    const/4 v0, 0x0
                    return v0
                """)
                patched++
            }
        }
        if (patched < 2) {
            throw PatchException("Expected the platform and no-forward checks, patched $patched")
        }
    }
}
