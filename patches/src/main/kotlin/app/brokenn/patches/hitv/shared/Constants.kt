package app.brokenn.patches.hitv.shared

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

object Constants {
    val COMPATIBILITY_HITV = Compatibility(
        name = "HiTV",
        packageName = "com.captha.didymoi",
        appIconColor = 0xE50914,
        formFactor = FormFactor.MOBILE,
        targets = listOf(AppTarget(version = "2.1.1")),
    )
}
