package app.brokenn.patches.bluetoothwidget.review

import app.morphe.patcher.Fingerprint

/** Shows the Play in-app review card; stopping it is the only place the card is triggered. */
internal object LaunchReviewFlowFingerprint : Fingerprint(
    definingClass = "Lcom/google/android/play/core/review/zzd;",
    name = "launchReviewFlow",
    returnType = "Lcom/google/android/gms/tasks/Task;",
    parameters = listOf(
        "Landroid/app/Activity;",
        "Lcom/google/android/play/core/review/ReviewInfo;",
    ),
)
