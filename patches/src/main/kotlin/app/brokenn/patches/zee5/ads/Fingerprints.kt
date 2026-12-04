package app.brokenn.patches.zee5.ads

import app.morphe.patcher.Fingerprint

internal object AdTagUrlFingerprint : Fingerprint(
    definingClass = "Lcom/zee/mediaplayer/config/a;",
    name = "getAdTagUrl",
    parameters = listOf(),
    returnType = "Ljava/lang/String;",
)

internal object AdMediaItemFingerprint : Fingerprint(
    definingClass = "Lcom/zee/mediaplayer/exo/utils/b;",
    name = "toMediaItem",
    parameters = listOf(
        "Lcom/zee/mediaplayer/config/c;",
        "Ljava/util/List;",
        "Lcom/zee/mediaplayer/config/i;",
    ),
    returnType = "Landroidx/media3/common/MediaItem;",
)

internal object ImaSsaıMediaItemFingerprint : Fingerprint(
    definingClass = "Lcom/zee/mediaplayer/exo/utils/b;",
    name = "toImaServerSideMediaItem",
    parameters = listOf(
        "Lcom/zee/mediaplayer/config/a;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
    ),
    returnType = "Landroidx/media3/common/MediaItem;",
)

internal object AdEventCallbackFingerprint : Fingerprint(
    definingClass = "Lcom/zee/mediaplayer/events/b;",
    name = "onAdEvent",
    parameters = listOf("Lcom/google/ads/interactivemedia/v3/api/AdEvent;"),
    returnType = "V",
)
