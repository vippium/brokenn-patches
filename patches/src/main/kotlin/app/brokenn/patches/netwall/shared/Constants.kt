package app.brokenn.patches.netwall.shared

import app.morphe.patcher.patch.ApkFileType
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor

/**
 * Open-ended by design: a single target with a NULL version means "any version" (the patcher
 * rejects an empty target list with "Must declare at least one app target", and Manager turns the
 * resulting empty version set into `versions == null`, which its `supports()` treats as a match for
 * whatever is installed).
 *
 * That is safe because nothing here is keyed on a version-specific identifier — every fingerprint
 * is structural and every obfuscated name is discovered at patch time (see netwall/RECON.md,
 * "Surviving an app update"). If a release ever changes shape enough that a patch can't match, it
 * fails with a clear message instead of producing a broken APK.
 */
val COMPATIBILITY_NETWALL = Compatibility(
    name = "NetWall",
    packageName = "com.ysy.app.firewall",
    apkFileType = ApkFileType.APKM,
    appIconColor = 0x1F8FFF,
    formFactor = FormFactor.MOBILE,
    targets = listOf(AppTarget(version = null)),
)
