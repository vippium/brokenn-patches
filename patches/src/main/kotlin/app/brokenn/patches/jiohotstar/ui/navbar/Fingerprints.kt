package app.brokenn.patches.jiohotstar.ui.navbar

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.string

internal object NavItemsAssemblerFingerprint : Fingerprint(
    name = "invokeSuspend",
    returnType = "Ljava/lang/Object;",
    filters = listOf(
        string("DUMMY_EMPTY_MENU_ITEMS"),
        string("ui_starlight"),
    ),
)

internal object NavRenderFingerprint : Fingerprint(
    filters = listOf(
        string("\$this\$HSBottomNavigation"),
    ),
)
