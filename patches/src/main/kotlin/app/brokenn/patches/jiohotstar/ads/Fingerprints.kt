package app.brokenn.patches.jiohotstar.ads

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.methodCall
import app.morphe.patcher.string
import com.android.tools.smali.dexlib2.AccessFlags

internal object AdMetadataConstructorFingerprint : Fingerprint(
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.CONSTRUCTOR),
    filters = listOf(
        string("ssaiTag"),
        string("perPodPositions")
    )
)

// Anchored on the class plus the PlaybackParams read it makes, not on the obfuscated method name.
internal object WatchLiveAdsInitFingerprint : Fingerprint(
    definingClass = "Lcom/hotstar/ads/watch/WatchLiveAdsViewModel;",
    returnType = "V",
    filters = listOf(
        methodCall(definingClass = "Lcom/hotstar/player/models/media/PlaybackParams;", name = "getPlaybackTags")
    ),
)

internal object DisplayAdComposableFingerprint : Fingerprint(
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
    filters = listOf(
        string("DisplayAd"),
    )
)

internal object AdCuePointsConverterFingerprint : Fingerprint(
    parameters = listOf("Lcom/hotstar/ui/model/feature/intervention/InterventionSource;"),
    filters = listOf(
        string("getCuePointsList(...)")
    )
)

internal object SgaiPrefetcherGetAdFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    filters = listOf(
        string("SGAI_Prefetcher"),
        string("getAd: ")
    )
)

internal object LiveAdsManagerProcessFingerprint : Fingerprint(
    returnType = "Ljava/lang/Object;",
    filters = listOf(
        string("LiveAdsManager"),
        string("Removed stale ad at %d")
    )
)
