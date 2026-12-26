# Zebra Label Print

An independent label printing app for the Zebra ZQ610 Plus at 203 dpi. This project is unaffiliated with Zebra Technologies.

[Windows download](https://github.com/hassannawaz1210/zebra-label-print/releases/latest/download/ZebraLabelPrint.exe) · [Android APK](https://github.com/hassannawaz1210/zebra-label-print/releases/latest/download/ZebraLabelPrint.apk)

| Roll illustration | Sticker face | Detection |
| --- | --- | --- |
| Full stripe | 48 × 25.4 mm | Reflective black mark |
| Edge marks | 30 × 22.5 mm | Gap between stickers |

These presets are for two specific stocks. Check dimensions and sensor position before using them with another roll. Selecting a roll fits the image without feeding paper. On Android, switching rolls also offers calibration. Cancel the prompt to leave the paper in place. Calibration requires confirmation and can advance several labels. The search distance setting does not guarantee a maximum sticker count.

## Custom rolls

Measure the white sticker across the roll and along the feed direction in millimeters. Exclude the backing and gap. The app supports custom faces 12–48 mm wide and 10–100 mm high, rounded to printer dots. Check that the backing and roll diameter fit the printer. The ZQ610 Plus accepts a roll up to 55.8 mm in diameter. See [Zebra media specifications](https://docs.zebra.com/us/en/printers/mobile/zq610-plus-zq620-plus-zq630-plus-user-guide/r-zq6x0plus-specifications/r-zq6x0plus-media-specifications.html).

On Android, tap **+** beside **Loaded roll**. After you save your custom roll, use the pencil on its picture to edit it. On Windows, choose **Settings → Roll setup → Roll 3**. Choose gap sensing for separated stickers with clear gaps or black mark sensing for stripes crossing the sensor. Save before loading, then calibrate with the matching roll installed before printing. Calibration measures spacing along the feed, including the gap. It cannot determine sticker width. Use **Align this roll** on Android or the offsets in **Roll setup** on Windows for consistent placement errors.

## Fixing a consistent shift

For example, if every label prints 1 mm too far left on one roll, move that roll’s alignment 1 mm to the right. Each roll keeps its own correction. The range is ±4 mm. The printer moves in whole dots, about 0.125 mm each.

- **Android** — Open **Settings → Align this roll**. Drag the image against the fixed center lines, type the horizontal and vertical distances, or hold an arrow to move repeatedly. Negative values move left or up. **Show guide** switches from your design to a test pattern. **Print one guide** prints that pattern with the current adjustments. Tap **Save** to keep the correction.
- **Windows** — Open **Settings → Roll setup**. Drag the blue guide or type offsets. Double-click the guide to center it. **Test print** uses the draft position. **Save roll** keeps the change.
- For a single design, move the artwork on the main preview. On Android you can also tap the line under the image and type exact distances.

## Editing and printing

- Drag the image inside the sticker to move it. Double-click the sticker on Windows or tap **Center** on Android to return to the center. The dashed guide follows the artwork. Only the artwork prints.
- Open **Saved labels** using the folder icon on Android or the **Saved labels** button on Windows. Type part of a name in **Search labels** to filter the list as you type. Clear the search to see all designs again. Choose **Save label** in the editor to name and save your work. On Windows you can also press **Ctrl+S**. The app saves the source and preview locally. Restoring a design resets the copy count to one. Delete it from Saved labels when you no longer need it.
- Android shows undo and redo arrows next to the preview caption and **Invert** alongside **Darkness**. Windows has them in **Adjust**. Invert reverses black and white inside the image rectangle and leaves the surrounding paper white.
- **Check barcode** runs only when you choose it. Look beside **Save label** on Android or above the preview on Windows. It tries to read a single code in the preview and compares it with the original if readable. The Print button skips barcode checks. Scan a physical test sticker before a batch.
- Choose more than one copy to print one first, check the sticker and then print the remainder. After an interruption, count the physical stickers before choosing another quantity.
- A battery percentage after a printer check is the last reported charge, when available.

## Built-in product labels

Both apps include the Premio Plastic product labels, so they work without copying any files. Open **Saved labels** and look for **Built in** on Android, or scroll below your own labels on Windows. Search by product name or code. Opening one selects the 30 × 22.5 mm edge marks roll. On another roll the bars are resized, so scan a test sticker first. Built-in labels cannot be deleted.

The images are in `labels/premio`, named `CODE-Product-Name.png`, and both builds package that folder. To add a product, add a 208 × 156 pixel black-and-white PNG. That size prints at exactly 100% on the edge marks roll. Then update the label counts in the tests and rebuild both apps.

## Android

Install the APK on Android 8 or newer. Opening the app checks Wi-Fi and paired Bluetooth printers in the background. If both respond, the last connection you used stays selected. If only one responds, the app selects it. Tap Bluetooth to grant permission or choose a device when needed. These checks do not move the paper. Choose Wi-Fi on the same network as your printer. The app tries Zebra discovery directly on your local Wi-Fi subnet (up to the local /24) and falls back to broadcast. If discovery fails, enter the address in Settings. Green **Connected** text means that the printer responded in the last minute. Roll warnings are shown separately. For Bluetooth, pair in Android settings first and allow nearby device access.

Select the roll and open an image. The solid outline shows the sticker in the proportions of the selected roll. The dashed blue outline follows the artwork. Neither guide prints.

- Drag to move the image. The distances under the sticker show how far it moved from the center.
- Pinch or use **Size** to resize the image. Tap the percentage to preview an exact size. Choose **100%** to restore the original fit, then tap **Apply**.
- Tap **Center** to reset the position while keeping the size. Changing darkness preserves both. A new image, rotation or roll change resets both.
- Tap the copy count to enter 1–99 or choose a preset. Tap **Darkness** to try an exact value from 20 to 245, then choose **Done** or **Cancel**.
- For custom rolls, drag the blue corner of the sticker or enter the measured dimensions. Check the dimensions against the physical roll before saving.

The preview and print job use the same black-and-white image. Print one copy to check the physical alignment before printing a batch.

The phone connects directly to the printer. The app checks GitHub for new versions when opened, at most once a day after a successful check. To check immediately, choose **Settings → Check for updates**. Download the APK and confirm the update in Android.

## Windows

In **Adjust**, type the image size or darkness in the number boxes or use the sliders.

Use the portable EXE from a writable folder on Windows 10 or 11 with .NET Framework 4.8. The app supports Wi-Fi, paired Bluetooth Classic and USB. Clicking USB or Bluetooth checks the configured printer and roll. Clicking Wi-Fi starts a new search. Click the selected connection again to retry. These checks do not feed paper. On first use connect the Zebra via USB, approve reading its details and confirm its serial number. The app stores a local printer profile under `%LocalAppData%\PrintSticker`. Repeat with **Settings → Wi-Fi → Set up printer via USB**. Existing installations can still use `%ProgramData%\PrintSticker\zebra.txt`. Keep both files private. Windows checks the latest release on launch and every four hours. To check immediately, choose **Settings → Printer tools → Check for updates**. Newer signed packages are applied on normal exit. The next launch runs the updated version. An update leaves the previous executable next to the app with the .previous extension. Failed downloads leave the app usable offline.

## Barcode readers

The builds download [ZXing Core 3.5.3](https://github.com/zxing/zxing) and [ZXing.Net 0.16.11](https://github.com/micjahn/ZXing.Net) from Maven Central and NuGet and check their SHA-256 digests. See [third-party notices](THIRD-PARTY-NOTICES.txt). Barcode reading runs locally.

## Build and test

- Windows — run `windows/build.ps1` in PowerShell. The compiler and WinForms come with .NET Framework. Run `ZebraLabelPrint.exe --layout image.png proof` with a sample PNG to test the layout without hardware.
- Android — set JAVA_HOME and ANDROID_HOME, put JDK 11 on PATH and install SDK platform 33 and build tools 33.0.0. Run `bash android/build.sh` with OpenSSL and zip installed. The first build creates a local signing identity under `~/.local/share/zebra-label-print`. Back it up privately. A different signing key cannot update an installed APK.
- Offline tests — run `javac -d dist android/Placement.java android/Printer.java tests/PrinterTest.java` and `java -cp dist app.zebralabelprint.mobile.PrinterTest` after building.
- Releases — increase the assembly version, copy the Windows build into dist, then run `sh windows/package.sh` using the private release key. Publish the EXE, update package, APK and android-version.txt together. Keep the versioned Android release at v{versionName} so phones can download it from the update prompt. The updater verifies a 384-byte RSA SHA-256 signature over the complete executable before checking its assembly name and version. Forks must change the release URL and public modulus to their own. Never commit private keys or printer settings.
