# Zebra Label Print

An independent label printing app for the Zebra ZQ610 Plus at 203 dpi. This project is unaffiliated with Zebra Technologies.

[Windows download](https://github.com/hassannawaz1210/zebra-label-print/releases/latest/download/ZebraLabelPrint.exe) · [Android APK](https://github.com/hassannawaz1210/zebra-label-print/releases/latest/download/ZebraLabelPrint.apk)

| Roll illustration | Sticker face | Detection |
| --- | --- | --- |
| Full stripe | 48 × 25.4 mm | Reflective black mark |
| Edge marks | 30 × 22.5 mm | Gap between stickers |

These profiles are for two specific stocks. Check dimensions and sensor position before using them with another roll. Selecting a roll fits the image without feeding paper. On Android, switching rolls also offers calibration. Cancel the prompt to leave the paper in place. Calibration requires confirmation and can advance several labels. The search distance setting does not guarantee a maximum sticker count.

## Android

Install the APK on Android 8 or newer. Choose Wi-Fi on the same network as your printer. The app tries Zebra discovery directly on your local Wi-Fi subnet (up to the local /24) and falls back to broadcast. If discovery fails, enter the address in Settings. A green check means that the printer responded in the last minute. Roll warnings are shown separately. For Bluetooth, pair in Android settings first and allow nearby device access.

Select the roll and open an image. The solid outline shows the sticker in the proportions of the selected roll. The dashed blue outline follows the artwork. Neither guide prints.

- Drag to move the image. The distances under the sticker show how far it moved from the center.
- Pinch or use **Size** to resize the image. Tap the percentage to return to the original fit.
- Tap **Center** to reset the position while keeping the size. Changing darkness preserves both. A new image, rotation or roll change resets both.

The preview and print job use the same black-and-white image. Print one copy to check the physical alignment before printing a batch.

The phone connects directly to the printer. The app checks GitHub for new versions when opened, at most once a day after a successful check. To check immediately, choose **Settings → Check for updates**. Download the APK and confirm the update in Android.

## Windows

Use the portable EXE from a writable folder on Windows 10 or 11 with .NET Framework 4.8. The app supports Wi-Fi, paired Bluetooth Classic and USB. Clicking USB or Bluetooth checks the configured printer and roll. Clicking Wi-Fi starts a new search. Click the selected connection again to retry. These checks do not feed paper. The app expects a device profile in `%ProgramData%\PrintSticker\zebra.txt`. Create this plain text file locally with three lines in order.

1. The printer serial number as reported by device.unique_id.
2. The Wi-Fi adapter MAC address with colon separators.
3. The Bluetooth MAC address with colon separators.

Keep this file private. Existing installations reuse their profiles. Windows checks the latest release on launch and every four hours. To check immediately, choose **Settings → Printer tools → Check for updates**. Newer signed packages are applied on normal exit. The next launch runs the updated version. An update leaves the previous executable next to the app with the .previous extension. Failed downloads leave the app usable offline.

## Build and test

- Windows — run `windows/build.ps1` in PowerShell. The compiler and WinForms come with .NET Framework. Run `ZebraLabelPrint.exe --layout image.png proof` with a sample PNG to test the layout without hardware.
- Android — set JAVA_HOME and ANDROID_HOME, put JDK 11 on PATH and install SDK platform 33 and build tools 33.0.0. Run `bash android/build.sh` with OpenSSL and zip installed. The first build creates a local signing identity under `~/.local/share/zebra-label-print`. Back it up privately. A different signing key cannot update an installed APK.
- Offline tests — run `javac -d dist android/Placement.java android/Printer.java tests/PrinterTest.java` and `java -cp dist app.zebralabelprint.mobile.PrinterTest` after building.
- Releases — increase the assembly version, copy the Windows build into dist, then run `sh windows/package.sh` using the private release key. Publish the EXE, update package, APK and android-version.txt together. Keep the versioned Android release at v{versionName} so phones can download it from the update prompt. The updater verifies a 384-byte RSA SHA-256 signature over the complete executable before checking its assembly name and version. Forks must change the release URL and public modulus to their own. Never commit private keys or printer settings.
