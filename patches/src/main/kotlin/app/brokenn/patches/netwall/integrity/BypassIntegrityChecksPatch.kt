package app.brokenn.patches.netwall.integrity

import app.brokenn.patches.netwall.shared.COMPATIBILITY_NETWALL
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.string
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.builder.BuilderInstruction
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11n
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21s
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

// ============================================================================================
// 1. PairIP licence check (Java side)
// ============================================================================================
// PairIP is a Google library, not obfuscated: these names are stable across app releases, which is
// exactly why they can be written down here.
private val licenseCheckFingerprint = Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    name = "checkLicense",
    parameters = listOf("Landroid/content/Context;"),
    returnType = "V",
)

// Watchdog posted from LicenseClient.<clinit>: because the bypassed check never flips the state to
// OK, the handler fires a few seconds in and calls System.exit(0) — the silent death after launch.
private val exitActionFingerprint = Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient\$1;",
    name = "run",
    parameters = emptyList(),
    returnType = "V",
)

// The error activity closes the whole process when it decides the licence failed.
private val exitAppFingerprint = Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseActivity;",
    name = "exitApp",
    parameters = emptyList(),
    returnType = "V",
)

// ============================================================================================
// 2. Signing-certificate allowlist
// ============================================================================================
// Startup coroutine: sha256(packageName) -> native moXXXXng(sig) -> compared against two developer
// hashes; a re-signed build never matches and reaches killProcess(myPid()) + System.exit().
//
// The gate is located by shape, not by name: the "SHA256" literal pins the method, and the patch
// then walks back from the killProcess() call to the nearest string comparison that feeds a branch.
// Whatever the comparison helper is called in the next release, the pattern holds.
private val KILL_PROCESS = "Landroid/os/Process;->killProcess(I)V"

private val signatureGateFingerprint = Fingerprint(
    returnType = "Ljava/lang/Object;",
    filters = listOf(string("SHA256")),
    custom = { method, _ ->
        method.implementation?.instructions
            ?.filterIsInstance<ReferenceInstruction>()
            ?.any { it.reference.toString() == KILL_PROCESS } == true
    },
)

// ============================================================================================
// 3. PairIP native core (libnetwall.so)
// ============================================================================================
// The renamed PairIP core is served by a JNI bridge the app calls as plain static natives. On a
// signature mismatch it writes to 0xdeadbeef (SIGSEGV) or silently kills the process. The library
// must stay loaded (mo104ng is also called outside any try block), so the seam is the bridge: every
// call is answered with a default value and never reaches native code.
//
// The bridge class AND its method names are regenerated on every release, so they are discovered
// from the dex instead of hardcoded: a class whose methods are largely `native` is a JNI bridge and
// nothing else in this app looks like that. The known 2.0.3 names are kept as a fast path.
private val KNOWN_GUARD_BRIDGES = mapOf(
    "Lp186q4/C2827Kt;" to setOf(
        "mo100ng", "mo101ng", "mo102ng", "mo103ng", "mo104ng", "mo105ng", "mo107ng",
    ),
    "Lp195s4/C2958k;" to setOf("mo301td"),
)

private val MOVE_RESULTS =
    setOf(Opcode.MOVE_RESULT, Opcode.MOVE_RESULT_OBJECT, Opcode.MOVE_RESULT_WIDE)

@Suppress("unused")
val bypassIntegrityChecksPatch = bytecodePatch(
    name = "Bypass integrity checks",
    description = "Bypasses the app's integrity checks so it runs on a re-signed build.",
    default = true,
) {
    compatibleWith(COMPATIBILITY_NETWALL)

    execute {
        // --- 1. PairIP licence check -----------------------------------------------------------
        licenseCheckFingerprint.method.returnEarly()
        exitActionFingerprint.method.returnEarly()
        exitAppFingerprint.method.returnEarly()

        // --- 2. Signing-certificate allowlist --------------------------------------------------
        run {
            val method = signatureGateFingerprint.method
            val instructions = method.implementation!!.instructions.toList()

            val killIndex = instructions.indexOfFirst {
                (it as? ReferenceInstruction)?.reference?.toString() == KILL_PROCESS
            }
            check(killIndex >= 0) { "Bypass integrity checks: killProcess call not found" }

            // The certificate compare is the first `<invoke -> Z> / move-result / if-*` in the
            // method: forcing that result to "does not match" takes the early edge out of the
            // coroutine, before the second compare can reach the kill. Matched by shape, so the
            // obfuscated comparison helper is irrelevant.
            val compare = instructions.indices.firstNotNullOfOrNull { index ->
                val branch = instructions[index]
                val moveResult = instructions.getOrNull(index - 1)
                val invoke = instructions.getOrNull(index - 2) as? ReferenceInstruction

                val isBranch = branch.opcode == Opcode.IF_NEZ || branch.opcode == Opcode.IF_EQZ
                val returnsBoolean = (invoke?.reference as? MethodReference)?.returnType == "Z"

                index.takeIf {
                    isBranch && moveResult?.opcode == Opcode.MOVE_RESULT && returnsBoolean &&
                        index < killIndex
                }
            }

            check(compare != null) {
                "Bypass integrity checks: certificate comparison not found"
            }

            val resultIndex = compare - 1
            val destination = method.getInstruction<OneRegisterInstruction>(resultIndex).registerA

            // "Does not match": IF_NEZ must not run, IF_EQZ must not run either (its body is the
            // kill), so the constant is the one that keeps execution on the fall-through edge.
            val value = when (instructions[compare].opcode) {
                Opcode.IF_NEZ -> 0
                else -> 1
            }

            method.replaceInstruction(
                resultIndex,
                BuilderInstruction11n(Opcode.CONST_4, destination, value),
            )
        }

        // --- 3. Native guard bridges -----------------------------------------------------------
        val bridges = discoverGuardBridges().toMutableMap()
        KNOWN_GUARD_BRIDGES.forEach { (type, names) ->
            bridges[type] = bridges[type].orEmpty() + names
        }

        var patched = 0

        classDefForEach { classDef ->
            val mutable = mutableClassDefBy(classDef)

            mutable.methods.forEach { method ->
                val implementation = method.implementation ?: return@forEach

                implementation.instructions.forEachIndexed { index, instruction ->
                    val reference = (instruction as? ReferenceInstruction)?.reference
                        as? MethodReference ?: return@forEachIndexed
                    val blocked = bridges[reference.definingClass] ?: return@forEachIndexed
                    if (reference.name !in blocked) return@forEachIndexed

                    val next = method.getInstruction<Instruction>(index + 1)
                    if (reference.returnType == "V" || next.opcode !in MOVE_RESULTS) {
                        // Void entry point, or nothing consumes a result: a nop keeps positions and
                        // try ranges valid.
                        method.replaceInstruction(index, BuilderInstruction10x(Opcode.NOP))
                        patched++
                        return@forEachIndexed
                    }

                    // The call feeds a move-result; dropping the invoke alone leaves an orphaned
                    // move-result and the verifier rejects the whole class (VerifyError).
                    val destination = (next as OneRegisterInstruction).registerA
                    val replacement = when (reference.returnType) {
                        "Z", "I", "B", "S", "C" ->
                            BuilderInstruction11n(Opcode.CONST_4, destination, 0)

                        "J", "D" ->
                            BuilderInstruction21s(Opcode.CONST_WIDE_16, destination, 0)

                        else -> BuilderInstruction21c(
                            Opcode.CONST_STRING,
                            destination,
                            com.android.tools.smali.dexlib2.immutable.reference
                                .ImmutableStringReference(""),
                        )
                    }

                    method.replaceInstruction(index, replacement)
                    method.replaceInstruction(index + 1, BuilderInstruction10x(Opcode.NOP))
                    patched++
                }
            }
        }

        check(patched > 0) { "Bypass integrity checks: no native guard call sites found" }
    }
}

/**
 * Finds the JNI bridge classes by shape: a class that declares native methods and whose methods are
 * mostly native (a bridge has a handful of wrappers, an app's real native engine never looks like
 * this). Returns class type -> native method names.
 */
private fun app.morphe.patcher.patch.BytecodePatchContext.discoverGuardBridges():
    Map<String, Set<String>> {
    val bridges = mutableMapOf<String, Set<String>>()

    // Library packages keep their names and their natives are real (androidx vector paths ship a
    // JNI converter). Only the app's own obfuscated classes are candidates.
    val libraryPrefixes = listOf(
        "Landroid/", "Landroidx/", "Ljava/", "Ljavax/", "Lkotlin/", "Lkotlinx/",
        "Lcom/google/", "Lorg/", "Ldalvik/", "Lcom/android/",
    )

    classDefForEach { classDef ->
        if (libraryPrefixes.any { classDef.type.startsWith(it) }) return@classDefForEach

        val methodCount = classDef.methods.count()
        val natives = classDef.methods.filter {
            it.implementation == null &&
                it.accessFlags and AccessFlags.NATIVE.value != 0 &&
                it.name != "<init>" &&
                it.name != "<clinit>"
        }

        if (natives.isEmpty()) return@classDefForEach

        // A bridge: two or more natives covering most of the class, or a one-native stub class.
        val mostlyNative = natives.size >= 2 && natives.size * 3 >= methodCount
        val tinyStub = methodCount <= 2 && natives.size == 1

        if (mostlyNative || tinyStub) {
            bridges[classDef.type] = natives.map { it.name }.toSet()
            println("Bypass integrity checks: JNI bridge ${classDef.type} (${natives.size} natives)")
        }
    }

    return bridges
}
