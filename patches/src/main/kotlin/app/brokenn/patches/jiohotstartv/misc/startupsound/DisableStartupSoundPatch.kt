package app.brokenn.patches.jiohotstartv.misc.startupsound

import app.brokenn.patches.jiohotstartv.shared.Constants.COMPATIBILITY_HOTSTAR_TV
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch

@Suppress("unused")
val disableStartupSoundPatch = bytecodePatch(
    name = "Disable startup sound",
    description = "Silences the splash-screen sound played when the app starts.",
) {
    compatibleWith(COMPATIBILITY_HOTSTAR_TV)

    execute {
        // The sound is loaded and played by this one coroutine; completing it without doing
        // anything leaves the splash silent while the rest of the launch flow is unchanged.
        StartupSoundFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return-object v0
            """,
        )
    }
}
