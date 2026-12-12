package app.brokenn.patches.netwall.premium

import app.brokenn.patches.netwall.shared.COMPATIBILITY_NETWALL
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/**
 * Everything below is discovered from the code's shape, never from a name. The app is obfuscated
 * and every class/method name is regenerated on each release, so a patch keyed on `k7/a->D()`
 * would stop matching the day 2.1.0 ships. What does survive re-obfuscation is:
 *
 *   - the premium marker is an `int` read from DataStore by a synthetic no-argument accessor;
 *   - every premium decision compares that marker for *equality* against the accessor's value;
 *   - feature gates test a *different* no-argument `int` accessor with `< = 0`.
 */
@Suppress("unused")
val enablePremiumPatch = bytecodePatch(
    name = "Enable Premium",
    description = "Unlocks all features locked behind the subscription paywall.",
) {
    compatibleWith(COMPATIBILITY_NETWALL)

    execute {
        // ------------------------------------------------------------------------------------
        // 1. Find the marker accessor (`D()`, 501) without naming it.
        //    The profile-list transform compares its own int field with this accessor's value, so
        //    the reference can be lifted out of that comparison instead of hardcoded.
        // ------------------------------------------------------------------------------------
        val markerAccessor = findMarkerAccessor()
        println("Enable Premium: marker accessor ${markerAccessor.definingClass}->${markerAccessor.name}")
        val markerInvoke = "invoke-static {}, ${markerAccessor.definingClass}->" +
            "${markerAccessor.name}(${markerAccessor.parameterTypes.joinToString("")})" +
            "${markerAccessor.returnType}"

        // ------------------------------------------------------------------------------------
        // 2. The single premium accessor used by every feature gate (`a() <= 0`). Identified by
        //    usage: the no-argument int getter that the most `if-lez`/`if-gtz` gates branch on.
        //    It is rewritten to answer the marker accessor's value — a purchased install reports
        //    D(), not 1, and the equality checks elsewhere depend on that.
        // ------------------------------------------------------------------------------------
        val premiumAccessor = findGateAccessor()
        val accessorMethod = mutableClassDefByOrNull(premiumAccessor.definingClass)
            ?.methods
            ?.firstOrNull {
                it.name == premiumAccessor.name &&
                    it.parameterTypes == premiumAccessor.parameterTypes
            }
            ?: error("Enable Premium: premium accessor body not found")

        val accessorSize = accessorMethod.implementation!!.instructions.count()
        accessorMethod.removeInstructions(0, accessorSize)
        accessorMethod.addInstructions(
            0,
            """
                $markerInvoke
                move-result v0
                return v0
            """,
        )

        // ------------------------------------------------------------------------------------
        // 3. Every `marker == accessor` comparison becomes "equal". That covers the profile-list
        //    cap (which otherwise keeps only the first two profiles), the Settings row text, the
        //    purchase checks and any comparison a future release adds — one rule, no site names.
        // ------------------------------------------------------------------------------------
        var comparisons = 0

        classDefForEach { classDef ->
            val mutable = mutableClassDefBy(classDef)

            mutable.methods.toList().forEach { method ->
                val instructions = method.implementation?.instructions?.toList()
                    ?: return@forEach

                instructions.forEachIndexed { index, instruction ->
                    val invoke = instruction as? ReferenceInstruction ?: return@forEachIndexed
                    if (invoke.opcode != Opcode.INVOKE_STATIC) return@forEachIndexed

                    val reference = invoke.reference as? MethodReference ?: return@forEachIndexed
                    if (!sameMethod(reference, markerAccessor)) return@forEachIndexed

                    if (instructions.getOrNull(index + 1)?.opcode != Opcode.MOVE_RESULT) {
                        return@forEachIndexed
                    }

                    val branch = instructions.getOrNull(index + 2) ?: return@forEachIndexed
                    if (branch.opcode != Opcode.IF_NE) return@forEachIndexed

                    // Fall-through is the "marker is premium" path in every one of these shapes.
                    method.replaceInstruction(index + 2, BuilderInstruction10x(Opcode.NOP))
                    comparisons++
                }
            }
        }

        check(comparisons > 0) { "Enable Premium: no premium comparisons found" }

        // ------------------------------------------------------------------------------------
        // 4. Best effort: the Settings row's tap handler raises the upsell sheet while the stored
        //    marker is zero. Its shape is Compose-specific, so a failure here only costs the sheet
        //    suppression — it must never fail the whole patch.
        // ------------------------------------------------------------------------------------
        runCatching {
            val rowClick = PremiumRowClickFingerprint.method
            val instructions = rowClick.implementation!!.instructions.toList()

            val branchIndex = instructions.indices.first { index ->
                instructions[index].opcode == Opcode.IF_GTZ &&
                    instructions.getOrNull(index - 1)?.opcode == Opcode.MOVE_RESULT
            }

            val stateRegister = (instructions[branchIndex] as OneRegisterInstruction).registerA
            rowClick.addInstructions(branchIndex, "const/16 v$stateRegister, 0x1")
        }.onFailure {
            println("Enable Premium: upsell-sheet suppression skipped (${it.message})")
        }
    }
}

private fun sameMethod(a: MethodReference, b: MethodReference): Boolean =
    a.definingClass == b.definingClass &&
        a.name == b.name &&
        a.returnType == b.returnType &&
        a.parameterTypes == b.parameterTypes

/**
 * Locates the premium marker accessor: the no-argument static `int` getter whose value the profile
 * transform compares against the transform's own `int` state. Matching only uses JDK type names
 * (`Iterable`, `Object`, `Number`) so it survives obfuscation.
 */
private fun app.morphe.patcher.patch.BytecodePatchContext.findMarkerAccessor(): MethodReference {
    var found: MethodReference? = null

    classDefForEach { classDef ->
        if (found != null) return@classDefForEach

        classDef.methods.forEach { method ->
            if (found != null) return@forEach

            val instructions = method.implementation?.instructions ?: return@forEach
            val references = instructions.filterIsInstance<ReferenceInstruction>()
                .mapNotNull { it.reference as? MethodReference }

            // take(Iterable, int) — the free-tier truncation.
            val truncates = references.any {
                it.parameterTypes == listOf("Ljava/lang/Iterable;", "I")
            }
            if (!truncates) return@forEach

            // ... and the same method compares that accessor's value for equality, which is the
            // exact shape we rewrite. Requiring the branch keeps helper methods that merely call
            // `take(...)` from being mistaken for the transform.
            val list = instructions.toList()
            val compared = list.indices.firstNotNullOfOrNull { index ->
                val invoke = list[index] as? ReferenceInstruction ?: return@firstNotNullOfOrNull null
                if (invoke.opcode != Opcode.INVOKE_STATIC) return@firstNotNullOfOrNull null

                val reference = invoke.reference as? MethodReference
                    ?: return@firstNotNullOfOrNull null
                if (reference.parameterTypes.isNotEmpty() || reference.returnType != "I") {
                    return@firstNotNullOfOrNull null
                }

                val isCompared = list.getOrNull(index + 1)?.opcode == Opcode.MOVE_RESULT &&
                    list.getOrNull(index + 2)?.opcode == Opcode.IF_NE

                reference.takeIf { isCompared }
            } ?: return@forEach

            found = compared
        }
    }

    return found ?: error("Enable Premium: marker accessor not found")
}

/**
 * Locates the premium feature accessor by usage: the no-argument static `int` getter that the most
 * gates branch on directly after `move-result` (`if (a() <= 0)` / `if (a() > 0)`).
 */
private fun app.morphe.patcher.patch.BytecodePatchContext.findGateAccessor(): MethodReference {
    val gateOpcodes = setOf(Opcode.IF_LEZ, Opcode.IF_GTZ, Opcode.IF_LTZ, Opcode.IF_GEZ)
    val hits = mutableMapOf<String, Int>()
    val references = mutableMapOf<String, MethodReference>()

    classDefForEach { classDef ->
        classDef.methods.forEach { method ->
            val instructions = method.implementation?.instructions?.toList() ?: return@forEach

            instructions.forEachIndexed { index, instruction ->
                val invoke = instruction as? ReferenceInstruction ?: return@forEachIndexed
                if (invoke.opcode != Opcode.INVOKE_STATIC) return@forEachIndexed

                val reference = invoke.reference as? MethodReference ?: return@forEachIndexed
                if (reference.parameterTypes.isNotEmpty() || reference.returnType != "I") {
                    return@forEachIndexed
                }

                if (instructions.getOrNull(index + 1)?.opcode != Opcode.MOVE_RESULT) {
                    return@forEachIndexed
                }
                val branch = instructions.getOrNull(index + 2) ?: return@forEachIndexed
                if (branch.opcode !in gateOpcodes) return@forEachIndexed

                val key = "${reference.definingClass}->${reference.name}"
                hits[key] = (hits[key] ?: 0) + 1
                references[key] = reference
            }
        }
    }

    val best = hits.maxByOrNull { it.value }
        ?: error("Enable Premium: premium accessor not found")
    println("Enable Premium: premium accessor ${best.key} used by ${best.value} gates")

    return references.getValue(best.key)
}
