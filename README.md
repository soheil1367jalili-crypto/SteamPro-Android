# Device Scanner
Android Java project. Temporary app name: Device Scanner.
Change app/src/main/res/values/strings.xml to rename.
Build: GitHub Actions > Build Android APK > Run workflow; download DeviceScanner-APK artifact.
Android 5.0+ (API 21), HTTPS QR URLs only. Back from web page opens device manager. 
Camera permission is requested by ZXing. Device list is stored locally; clearing app data or uninstalling removes it.
Debug APK is for testing/sideloading, not a Play Store release. Test on real devices before distribution.
