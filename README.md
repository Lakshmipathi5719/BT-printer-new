# BT Printer

Offline Bluetooth printing bridge for Android to Windows.

## User workflow
1. Pair the Android phone and Windows PC in Bluetooth settings.
2. Install the Brother HL-B2100DB Windows printer driver separately and connect the printer by USB.
3. Set Brother HL-B2100DB as the Windows default printer.
4. Open `BTPrinterReceiver.exe` on Windows.
5. In the BT Printer window, click **RUN RECEIVER**. The status should show that it is waiting for a phone.
6. In the Android app, choose a supported file and send it to the paired PC.
7. Choose **Yes** in the Windows print confirmation dialog to print, or **No** to save the file only.
8. Click **OPEN RECEIVED FILES** in the Windows app to view received files.

No Internet, Wi-Fi, or router is required for Bluetooth transfer after installation. The PC Bluetooth adapter and driver must support Bluetooth Classic RFCOMM server mode.

## File formats
PDF, common image formats, Office/OpenDocument formats, TXT, RTF, CSV, HTML and XML are supported by the app's current extension allowlist. PDF printing requires SumatraPDF. Office/OpenDocument and supported text formats require LibreOffice. Actual rendering depends on installed software and file content.

## Important limitations
- The app does not install the Brother printer driver. Install the official Windows driver separately, connect the printer, and set it as default.
- Bluetooth pairing alone does not guarantee RFCOMM server support; this depends on the PC Bluetooth adapter and driver.
- A successful transfer or Windows print submission does not prove that paper physically printed. Check the Windows print queue and printer.
- This is a first test build. Validate it with the actual phone, Windows PC, Bluetooth adapter, Brother printer and supported document formats before relying on it.

## Project layout
- `android/` — Android application.
- `windows-receiver/` — Windows graphical receiver application.
- `.github/workflows/` — automated builds and combined package.
