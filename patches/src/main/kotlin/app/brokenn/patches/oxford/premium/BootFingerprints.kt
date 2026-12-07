package app.brokenn.patches.oxford.premium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.string

/**
 * Builds the boot preferences JSON handed to Flutter (theme, purchased flag, eula state).
 * Matched by the purchase key it reads, not by the obfuscated class name.
 */
internal object BootPreferencesFingerprint : Fingerprint(
    name = "onCreate",
    returnType = "V",
    filters = listOf(
        string("KEY_IN_APP_PURCHASED"),
        string("purchased_preference"),
    ),
    custom = { _, classDef -> classDef.superclass == "Landroid/app/Application;" },
)
