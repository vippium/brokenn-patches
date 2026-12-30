package app.brokenn.patches.jiohotstartv.ad

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.util.returnEarly
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.brokenn.patches.shared.firstInstructionIndex
import app.brokenn.patches.shared.nextInstructionIndex
import app.brokenn.patches.shared.referenceText
import app.brokenn.patches.jiohotstartv.shared.Constants.COMPATIBILITY_HOTSTAR_TV
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction

@Suppress("unused")
val removeAdsPatch = bytecodePatch(
    name = "Remove ads",
    description = "Removes pre-roll, mid-roll, live-match and home-feed ads."
) {
    compatibleWith(COMPATIBILITY_HOTSTAR_TV)

    execute {

        // The constructor layout is assumed by the registers below, so confirm it first.
        val adMetadata = AdMetadataConstructorFingerprint.method
        val adParams = adMetadata.parameterTypes.map { it.toString() }
        require(adParams.size >= 6) { "Remove ads: unexpected ad metadata signature $adParams" }
        require(adParams.take(5).all { it == "Z" }) {
            "Remove ads: ad metadata flags are not five booleans $adParams"
        }
        require(adParams[5] == "Ljava/lang/String;") {
            "Remove ads: ad metadata first string is not the tag $adParams"
        }
        // 26.12.21.3 added a second string (the user segment) before the pod list.
        require(adParams.size == 8 && adParams[6] == "Ljava/lang/String;") {
            "Remove ads: ad metadata second string is not the user segment $adParams"
        }
        adMetadata.addInstructions(0, """
            const/4 p1, 0x1
            const/4 p2, 0x1
            const/4 p3, 0x0
            const/4 p4, 0x0
            const/4 p5, 0x0
            const-string p6, ""
        """)

        val liveAdsInit = WatchLiveAdsInitFingerprint.matchOrNull()?.method
            ?: WatchLiveAdsInitTvFingerprint.method
        liveAdsInit.returnEarly()
        DisplayAdComposableFingerprint.method.returnEarly()
        DisplayAdSlotFingerprint.matchOrNull()?.method?.returnEarly()

        SgaiPrefetcherGetAdFingerprint.matchOrNull()?.method?.addInstructions(0, """
            invoke-static {}, Ljava/util/Collections;->emptyList()Ljava/util/List;
            move-result-object v0
            return-object v0
        """)

        HotstarTvBillboardAdGateFingerprint.matchOrNull()?.method?.returnEarly(false)

        LiveAdsManagerProcessFingerprint.matchOrNull()?.method?.addInstructions(0, """
            const/4 v0, 0x0
            return-object v0
        """)

        val cuePoints = AdCuePointsConverterFingerprint.matchOrNull()?.method
            ?: throw PatchException("Remove ads: cue point converter not found")
        val fetchIndex = cuePoints.firstInstructionIndex {
            it.referenceText() == CUE_POINTS_GETTER
        }
        require(fetchIndex >= 0) {
            "Remove ads: cue point fetch not found in ${cuePoints.definingClass}"
        }
        val resultIndex = cuePoints.nextInstructionIndex(fetchIndex, 2) {
            it.opcode == Opcode.MOVE_RESULT_OBJECT
        }
        require(resultIndex >= 0) {
            "Remove ads: cue point result register not found in ${cuePoints.definingClass}"
        }
        val listRegister = cuePoints.getInstruction<OneRegisterInstruction>(resultIndex).registerA
        cuePoints.addInstructions(resultIndex + 1, """
            invoke-static {}, Ljava/util/Collections;->emptyList()Ljava/util/List;
            move-result-object v$listRegister
        """)
    }
}

private const val CUE_POINTS_GETTER =
    "Lcom/hotstar/ui/model/feature/intervention/AdBreakInterventionSource;->getCuePointsList()Ljava/util/List;"
