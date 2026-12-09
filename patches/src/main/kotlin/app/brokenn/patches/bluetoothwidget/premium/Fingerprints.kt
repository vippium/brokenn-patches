package app.brokenn.patches.bluetoothwidget.premium

import app.morphe.patcher.Fingerprint

/** The one place the app asks Play for its owned purchases, which decides the Pro state. */
internal object QueryPurchasesFingerprint : Fingerprint(
    definingClass = "Lcom/android/billingclient/api/BillingClientImpl;",
    name = "queryPurchasesAsync",
    returnType = "V",
    parameters = listOf(
        "Lcom/android/billingclient/api/QueryPurchasesParams;",
        "Lcom/android/billingclient/api/PurchasesResponseListener;",
    ),
)
