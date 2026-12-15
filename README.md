# BT Printer

Offline Bluetooth printing bridge for Android to Windows.

## Intended workflow
1. Pair the Android phone and Windows PC in Bluetooth settings.
2. Start BT Printer Receiver on Windows. It listens for an RFCOMM/SPP connection.
3. In the Android app, choose a PDF or image and send it to the paired PC.
4. The receiver validates the transfer, saves it locally, and submits it to the selected Windows printer.

No Internet, Wi-Fi, or router is required for the transfer. The Windows PC still needs a Bluetooth adapter/driver that supports Bluetooth Classic RFCOMM server mode and a printer installed in Windows (initial target: Brother HL-B2100DB over USB).

## Important limitations
- Bluetooth pairing alone does not guarantee RFCOMM server support. This must be checked on the target PC.
- Silent printing and advanced print options depend on the Windows printer driver and the document renderer. The first version will prioritize safe file transfer and a reliable print-preview/print workflow.
- Brother HL-B2100DB is monochrome; a color option is not applicable.
- A successful transfer or Windows print submission is not proof that paper physically printed. Check the printer queue and device.

## Project layout
- `android/` — Android application.
- `windows-receiver/` — Windows Bluetooth receiver and print handoff.
- `.github/workflows/` — automated build checks.

## Development status
Initial project scaffold. Hardware testing on the user's phone, Windows PC, Bluetooth adapter, and printer is still required before calling this production-ready.

## Build prerequisites
- Android Studio with Android SDK (Android app).
- .NET 8 SDK on Windows (receiver).
