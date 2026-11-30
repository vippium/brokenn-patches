package app.brokenn.patches.adguardmini.premium

import app.brokenn.patches.adguardmini.shared.Constants.COMPATIBILITY_ADGUARD_MINI
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode

/**
 * The licence screens and the feature gates (Statistics, DNS management) read the
 * `LB/e` licence model ("MobileStatusResponse"), not the `z.Y2` state objects the
 * core manager circulates. Every `LB/e` is built from a server response, so rewriting
 * its constructor to emit a valid lifetime premium licence unlocks everything at the
 * source, exactly like a genuine response would.
 */
@Suppress("unused")
val unlockLifetimePremiumPatch = bytecodePatch(
    name = "Unlock lifetime premium",
    description = "Unlocks the features behind the subscription paywall."
) {
    compatibleWith(COMPATIBILITY_ADGUARD_MINI)

    execute {
        forcePremiumState(LicenceModelCtorFingerprint)
    }
}

/**
 * Appends the premium field writes to the end of the `LB/e` constructor, after the
 * original body has stored the response values, so the forced values win. `v1` is safe
 * to clobber: it is a parameter register and nothing reads the parameters past this point.
 */
private fun BytecodePatchContext.forcePremiumState(fingerprint: Fingerprint) {
    val method = fingerprint.method
    val instructions = method.implementation?.instructions?.toList()
        ?: throw PatchException("Licence model has no bytecode.")
    val returnIndex = instructions.withIndex()
        .lastOrNull { it.value.opcode == Opcode.RETURN_VOID }?.index
        ?: throw PatchException("Licence model constructor has no return.")
    method.addInstructions(
        returnIndex,
        """
            sget-object v1, LB/d;->Premium:LB/d;
            iput-object v1, v0, LB/e;->a:LB/d;
            sget-object v1, LB/b;->Valid:LB/b;
            iput-object v1, v0, LB/e;->b:LB/b;
            const-string v1, "Lifetime"
            iput-object v1, v0, LB/e;->c:Ljava/lang/String;
            const/4 v1, 0x1
            iput v1, v0, LB/e;->f:I
            const/16 v1, 0xa
            iput v1, v0, LB/e;->g:I
            const/4 v1, 0x1
            iput-boolean v1, v0, LB/e;->h:Z
        """
    )
}
