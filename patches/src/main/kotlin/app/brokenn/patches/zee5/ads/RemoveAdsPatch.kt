package app.brokenn.patches.zee5.ads

import app.brokenn.patches.zee5.shared.Constants.COMPATIBILITY_ZEE5
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch

@Suppress("unused")
val removeAdsPatch = bytecodePatch(
    name = "Remove ads",
    description = "Stops ZEE5 from requesting video ads, so no pre-roll, mid-roll or DAI ad breaks are played.",
) {
    compatibleWith(COMPATIBILITY_ZEE5)

    execute {
        AdTagUrlFingerprint.method.addInstructions(
            0,
            """
                const/4 p0, 0x0
                return-object p0
            """,
        )

        AdMediaItemFingerprint.method.addInstructions(
            0,
            """
                const-string v0, "BrokennPatches"
                const-string v1, "ZEE5: media item built without ad tag"
                invoke-static {v0, v1}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
            """,
        )

        ImaSsaıMediaItemFingerprint.method.addInstructions(
            0,
            """
                const-string v0, "BrokennPatches"
                const-string v1, "ZEE5: DAI/SSAI media item requested"
                invoke-static {v0, v1}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
            """,
        )

        AdEventCallbackFingerprint.method.addInstructions(
            0,
            """
                const-string v0, "BrokennPatches"
                invoke-interface {p1}, Lcom/google/ads/interactivemedia/v3/api/AdEvent;->getType()Lcom/google/ads/interactivemedia/v3/api/AdEvent${'$'}AdEventType;
                move-result-object v1
                invoke-virtual {v1}, Ljava/lang/Object;->toString()Ljava/lang/String;
                move-result-object v1
                invoke-static {v0, v1}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
            """,
        )
    }
}
