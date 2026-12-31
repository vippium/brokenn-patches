package app.brokenn.patches.jiohotstar.ads

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.util.returnEarly
import app.morphe.patcher.patch.bytecodePatch
import app.brokenn.patches.shared.firstInstructionIndex
import app.brokenn.patches.shared.nextInstructionIndex
import app.brokenn.patches.shared.referenceText
import app.brokenn.patches.jiohotstar.shared.Constants.COMPATIBILITY_JIOHOTSTAR
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

@Suppress("unused")
val removeAdsPatch = bytecodePatch(
    name = "Remove ads",
    description = "Removes pre-roll, mid-roll, live-match and home-feed ads."
) {
    compatibleWith(COMPATIBILITY_JIOHOTSTAR)

    execute {

        // Signature gained a trailing String (userSegment) in later builds, so check the shape
        // we rely on instead of pinning the whole parameter list.
        val adMetadata = AdMetadataConstructorFingerprint.method
        val adParams = adMetadata.parameterTypes.map { it.toString() }
        require(adParams.size >= 6) { "Remove ads: unexpected ad metadata signature $adParams" }
        require(adParams.take(5).all { it == "Z" }) {
            "Remove ads: ad metadata flags are not five booleans $adParams"
        }
        require(adParams[5] == "Ljava/lang/String;") {
            "Remove ads: ad metadata ssaiTag is not a String $adParams"
        }
        adMetadata.addInstructions(
            0,
            buildString {
                listOf(1, 1, 0, 0, 0).forEachIndexed { index, value ->
                    append("const/4 p${index + 1}, 0x$value\n")
                }
                append("const-string p6, \"\"\n")
            }
        )

        WatchLiveAdsInitFingerprint.method.returnEarly()
        DisplayAdComposableFingerprint.method.returnEarly()

        SgaiPrefetcherGetAdFingerprint.method.addInstructions(0, """
            invoke-static {}, Ljava/util/Collections;->emptyList()Ljava/util/List;
            move-result-object v0
            return-object v0
        """)

        LiveAdsManagerProcessFingerprint.method.addInstructions(0, """
            sget-object v0, Lkotlin/Unit;->a:Lkotlin/Unit;
            return-object v0
        """)

        val cuePoints = AdCuePointsConverterFingerprint.method
        val fetchIndex = cuePoints.firstInstructionIndex {
            it.referenceText() == CUE_POINTS_GETTER
        }
        require(fetchIndex >= 0) { "Remove ads: ad cue point fetch not found in ${cuePoints.definingClass}" }
        val resultIndex = cuePoints.nextInstructionIndex(fetchIndex, 2) {
            it.opcode == Opcode.MOVE_RESULT_OBJECT
        }
        require(resultIndex >= 0) { "Remove ads: ad cue point result register not found in ${cuePoints.definingClass}" }
        val listRegister = cuePoints.getInstruction<OneRegisterInstruction>(resultIndex).registerA
        cuePoints.addInstructions(resultIndex + 1, """
            invoke-static {}, Ljava/util/Collections;->emptyList()Ljava/util/List;
            move-result-object v$listRegister
        """)
    }
}

private const val CUE_POINTS_GETTER =
    "Lcom/hotstar/ui/model/feature/intervention/AdBreakInterventionSource;->getCuePointsList()Ljava/util/List;"
