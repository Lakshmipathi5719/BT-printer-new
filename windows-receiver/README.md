# BT Printer - Windows Receiver

This Windows console receiver listens for Bluetooth Classic RFCOMM/SPP using the same standard UUID as the Android app:

`00001101-0000-1000-8000-00805F9B34FB`

## What this milestone does

- Starts an RFCOMM/SPP service on the Windows PC.
- Receives the Android app's 4-byte big-endian length header and file bytes.
- Accepts PDF, JPG, and PNG files up to 25 MiB.
- Checks the file signature before saving.
- Saves received files in **Documents\\BTPrinter\\Received**.
- Keeps listening for the next file.

This milestone receives and saves files. It does not yet automate printing. Open the received file and use the Print command in its associated Windows application. The Brother HL-B2100DB is a monochrome printer.

## Requirements

- Windows 10 or Windows 11.
- Bluetooth adapter and Windows driver that support Bluetooth Classic RFCOMM server mode.
- Phone paired with the PC.
- .NET 8 SDK to build from source (or use the packaged release when available).

Pairing alone does not guarantee that the Bluetooth driver can host an RFCOMM service. Some adapters/drivers may not support server mode.

## Build

From this folder, run:

```powershell
dotnet restore
dotnet build -c Release
dotnet run -c Release
```

Keep the receiver window open. In the Android app, select the paired PC, choose a PDF/JPG/PNG file, and tap **Send to PC**.

Received files are saved under:

```
%USERPROFILE%\\Documents\\BTPrinter\\Received
```

Only send files from a trusted paired phone. This first protocol version does not yet include a transfer acknowledgement or cryptographic file-integrity check.
