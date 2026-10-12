param([Parameter(Mandatory=$true)][string]$Adb, [Parameter(Mandatory=$true)][string]$Serial)
$ErrorActionPreference = 'Stop'
# Read-only device queries. Run only after the user connects and authorizes the device.
# Output may contain private system information; do not upload it or commit it to Git.
& $Adb -s $Serial shell getprop ro.product.model
& $Adb -s $Serial shell getprop ro.build.version.release
& $Adb -s $Serial shell getprop ro.build.version.sdk
& $Adb -s $Serial shell getprop ro.build.fingerprint
& $Adb -s $Serial shell pm list features
& $Adb -s $Serial shell settings get secure nfc_payment_default_component
& $Adb -s $Serial shell cmd role get-role-holders --user 0 android.app.role.WALLET
& $Adb -s $Serial shell dumpsys nfc
# A permission-denied result is evidence of unavailable read access; do not elevate on device.
